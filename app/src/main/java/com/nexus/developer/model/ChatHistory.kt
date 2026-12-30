package com.nexus.developer.model

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

enum class ChatRole { USER, ASSISTANT }

data class ChatMessage(
    val id: Long = 0,
    val role: ChatRole,
    val content: String,
    val createdAt: Long = System.currentTimeMillis()
) {
    init { require(content.isNotBlank()) { "Chat message cannot be blank." } }
}

object ChatPromptBuilder {
    const val DEFAULT_MAX_MESSAGES = 8
    const val DEFAULT_MAX_CHARS = 10_000

    fun build(messages: List<ChatMessage>, maxMessages: Int = DEFAULT_MAX_MESSAGES,
              maxChars: Int = DEFAULT_MAX_CHARS): String {
        require(maxMessages in 1..32) { "maxMessages must be between 1 and 32." }
        require(maxChars in 256..48_000) { "maxChars must be between 256 and 48000." }
        val selected = mutableListOf<ChatMessage>()
        var usedChars = 0
        for (message in messages.asReversed()) {
            if (selected.size >= maxMessages) break
            val role = if (message.role == ChatRole.USER) "Пользователь" else "NEXUS"
            val prefixLength = role.length + 2
            val separatorLength = if (selected.isEmpty()) 0 else 2
            val remaining = maxChars - usedChars - prefixLength - separatorLength
            if (remaining <= 0) break
            val content = message.content.take(remaining)
            if (content.isBlank()) continue
            selected += message.copy(content = content)
            usedChars += prefixLength + content.length + separatorLength
        }
        return selected.asReversed().joinToString("\n\n") {
            val role = if (it.role == ChatRole.USER) "Пользователь" else "NEXUS"
            "$role:\n${it.content}"
        }
    }
}

class ChatHistoryStore(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE $TABLE (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            role TEXT NOT NULL,
            content TEXT NOT NULL,
            created_at INTEGER NOT NULL
        )""".trimIndent())
        db.execSQL("CREATE INDEX idx_nexus_chat_created ON $TABLE(created_at DESC, id DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        throw IllegalStateException("Unsupported chat history migration: $oldVersion -> $newVersion")
    }

    @Synchronized
    fun append(role: ChatRole, content: String): ChatMessage {
        val normalized = content.trim()
        require(normalized.isNotEmpty()) { "Chat message cannot be blank." }
        require(normalized.length <= MAX_MESSAGE_CHARS) { "Chat message is too long." }
        val timestamp = System.currentTimeMillis()
        val values = ContentValues().apply {
            put("role", role.name)
            put("content", normalized)
            put("created_at", timestamp)
        }
        val db = writableDatabase
        val id = db.insertOrThrow(TABLE, null, values)
        // Keep local storage bounded while retaining a useful recent conversation.
        db.execSQL(
            "DELETE FROM $TABLE WHERE id NOT IN (SELECT id FROM $TABLE ORDER BY id DESC LIMIT $MAX_STORED_MESSAGES)"
        )
        return ChatMessage(id, role, normalized, timestamp)
    }

    @Synchronized
    fun listRecent(limit: Int = 20): List<ChatMessage> {
        require(limit in 1..200) { "Chat history limit must be between 1 and 200." }
        val result = mutableListOf<ChatMessage>()
        readableDatabase.query(TABLE, arrayOf("id", "role", "content", "created_at"),
            null, null, null, null, "id DESC", limit.toString()).use { cursor ->
            while (cursor.moveToNext()) {
                result += ChatMessage(cursor.getLong(0), ChatRole.valueOf(cursor.getString(1)),
                    cursor.getString(2), cursor.getLong(3))
            }
        }
        return result.asReversed()
    }

    @Synchronized
    fun clear() { writableDatabase.delete(TABLE, null, null) }

    companion object {
        private const val DB_NAME = "nexus_chat_history.db"
        private const val DB_VERSION = 1
        private const val TABLE = "chat_messages"
        private const val MAX_MESSAGE_CHARS = 48_000
        private const val MAX_STORED_MESSAGES = 500
    }
}
