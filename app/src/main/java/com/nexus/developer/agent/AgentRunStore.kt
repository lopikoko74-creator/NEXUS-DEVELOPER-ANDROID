package com.nexus.developer.agent

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Durable storage for task/run state. Updating a run is compare-and-set on revision,
 * preventing an older screen or worker from silently overwriting newer state.
 */
interface AgentRunStore {
    fun create(run: AgentRun)
    fun update(run: AgentRun)
    fun findById(id: String): AgentRun?
    fun listRecent(limit: Int = 50): List<AgentRun>
}

class SqliteAgentRunStore(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION),
    AgentRunStore {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE $TABLE_RUNS (
                id TEXT PRIMARY KEY NOT NULL,
                instruction TEXT NOT NULL,
                task_status TEXT NOT NULL,
                run_status TEXT NOT NULL,
                revision INTEGER NOT NULL,
                detail TEXT,
                updated_at INTEGER NOT NULL
            )""".trimIndent()
        )
        db.execSQL("CREATE INDEX idx_agent_runs_updated ON $TABLE_RUNS(updated_at DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Schema migrations must be added explicitly; never drop user task history.
        throw IllegalStateException("Unsupported database upgrade: $oldVersion -> $newVersion")
    }

    @Synchronized
    override fun create(run: AgentRun) {
        require(run.revision == 0L && run.status == AgentRun.Status.CREATED) {
            "A new run must start at revision 0 in CREATED state."
        }
        writableDatabase.insertOrThrow(TABLE_RUNS, null, run.toValues())
    }

    @Synchronized
    override fun update(run: AgentRun) {
        require(run.revision > 0L) { "Updated run revision must be greater than zero." }
        val changed = writableDatabase.update(
            TABLE_RUNS,
            run.toValues(),
            "id = ? AND revision = ?",
            arrayOf(run.id, (run.revision - 1).toString())
        )
        if (changed != 1) {
            throw IllegalStateException(
                "Run update conflict for ${run.id}: expected revision ${run.revision - 1}."
            )
        }
    }

    @Synchronized
    override fun findById(id: String): AgentRun? {
        readableDatabase.query(
            TABLE_RUNS,
            null,
            "id = ?",
            arrayOf(id),
            null,
            null,
            null,
            "1"
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toAgentRun() else null
        }
    }

    @Synchronized
    override fun listRecent(limit: Int): List<AgentRun> {
        require(limit in 1..500) { "History limit must be between 1 and 500." }
        val result = mutableListOf<AgentRun>()
        readableDatabase.query(
            TABLE_RUNS,
            null,
            null,
            null,
            null,
            null,
            "updated_at DESC",
            limit.toString()
        ).use { cursor ->
            while (cursor.moveToNext()) result += cursor.toAgentRun()
        }
        return result
    }

    private fun AgentRun.toValues(): ContentValues = ContentValues().apply {
        put("id", id)
        put("instruction", task.instruction)
        put("task_status", task.status.name)
        put("run_status", status.name)
        put("revision", revision)
        put("detail", detail)
        put("updated_at", System.currentTimeMillis())
    }

    private fun android.database.Cursor.toAgentRun(): AgentRun {
        val task = AgentTask(
            instruction = getString(getColumnIndexOrThrow("instruction")),
            status = AgentTask.Status.valueOf(getString(getColumnIndexOrThrow("task_status")))
        )
        return AgentRun(
            id = getString(getColumnIndexOrThrow("id")),
            task = task,
            status = AgentRun.Status.valueOf(getString(getColumnIndexOrThrow("run_status"))),
            revision = getLong(getColumnIndexOrThrow("revision")),
            detail = getString(getColumnIndexOrThrow("detail"))
        )
    }

    companion object {
        private const val DATABASE_NAME = "nexus_agent_runs.db"
        private const val DATABASE_VERSION = 1
        private const val TABLE_RUNS = "agent_runs"
    }
}
