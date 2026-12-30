package com.nexus.developer.model

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File

/** Copies user-selected GGUF files into private app storage using an atomic temp-file swap. */
class ModelFileStore(context: Context) {
    private val appContext = context.applicationContext
    private val modelDirectory = File(appContext.filesDir, "models")

    fun import(uri: Uri): Result<File> = runCatching {
        val displayName = appContext.contentResolver.query(
            uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: "selected-model.gguf"

        require(displayName.endsWith(".gguf", ignoreCase = true)) {
            "Выберите файл с расширением .gguf."
        }
        modelDirectory.mkdirs()
        val destination = File(modelDirectory, "nexus-model.gguf")
        val temporary = File(modelDirectory, "nexus-model.gguf.part")
        appContext.contentResolver.openInputStream(uri)?.use { input ->
            temporary.outputStream().buffered().use { output -> input.copyTo(output) }
        } ?: error("Android не смог открыть выбранный файл.")

        require(temporary.length() > 0L) { "Выбранный файл пустой." }
        if (destination.exists() && !destination.delete()) {
            temporary.delete()
            error("Не удалось заменить предыдущую модель.")
        }
        if (!temporary.renameTo(destination)) {
            temporary.delete()
            error("Не удалось сохранить GGUF в хранилище приложения.")
        }
        destination
    }

    fun currentModel(): File = File(modelDirectory, "nexus-model.gguf")
}
