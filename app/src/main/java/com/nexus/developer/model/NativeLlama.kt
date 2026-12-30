package com.nexus.developer.model

/**
 * Thin JNI boundary. All calls are blocking and must be dispatched off the Android main thread.
 */
internal object NativeLlama {
    val available: Boolean = runCatching {
        System.loadLibrary("nexus_llama")
        true
    }.getOrDefault(false)

    external fun nativeLoadModel(path: String, contextSize: Int, threads: Int): String?
    external fun nativeGenerate(systemPrompt: String, prompt: String, maxTokens: Int): String
    external fun nativeUnloadModel()
}
