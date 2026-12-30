package com.nexus.developer.model

import java.io.File

/**
 * App-facing model runtime. GGUF weights remain in app-private storage; no cloud inference.
 */
class LocalModelRuntime {\n    companion object {\n        const val DEFAULT_SYSTEM_PROMPT = "Ты NEXUS, автономный Android-разработчик. Отвечай по-русски, точно и честно. Не утверждай, что выполнял инструменты, если они не запускались."\n    }
    @Volatile
    private var loaded = false

    val isLoaded: Boolean get() = loaded
    val isAvailable: Boolean get() = NativeLlama.available

    fun load(modelFile: File, contextSize: Int = 2048, threads: Int = 4): Result<Unit> {
        if (!NativeLlama.available) {
            return Result.failure(IllegalStateException("Нативный движок NEXUS не загружен в APK."))
        }
        if (!modelFile.isFile || modelFile.length() <= 0L) {
            return Result.failure(IllegalArgumentException("Файл GGUF не найден или пустой."))
        }
        if (!modelFile.name.endsWith(".gguf", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Поддерживаются только файлы .gguf."))
        }
        val error = NativeLlama.nativeLoadModel(modelFile.absolutePath, contextSize, threads)
        if (error != null) {
            loaded = false
            return Result.failure(IllegalStateException(error))
        }
        loaded = true
        return Result.success(Unit)
    }

    fun generate(\n        prompt: String,\n        maxTokens: Int = 256,\n        systemPrompt: String = DEFAULT_SYSTEM_PROMPT\n    ): Result<String> {
        if (!loaded) return Result.failure(IllegalStateException("Сначала загрузите GGUF-модель."))
        if (prompt.isBlank()) return Result.failure(IllegalArgumentException("Введите запрос."))
        if (prompt.length > 48_000) {
            return Result.failure(IllegalArgumentException("Запрос слишком длинный для мобильного режима."))
        }
        return runCatching {
            NativeLlama.nativeGenerate(systemPrompt, prompt, maxTokens).also {
                if (it.startsWith("Ошибка") || it.startsWith("Модель не") ||
                    it.startsWith("Запрос слишком") || it.startsWith("Не удалось") ||
                    it.startsWith("Пустой")) {
                    throw IllegalStateException(it)
                }
            }
        }
    }

    fun unload() {
        if (NativeLlama.available && loaded) NativeLlama.nativeUnloadModel()
        loaded = false
    }
}
