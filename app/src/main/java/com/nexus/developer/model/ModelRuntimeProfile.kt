package com.nexus.developer.model

data class ModelRuntimeProfile(val contextSize: Int, val threads: Int) {
    companion object {
        private const val LOW_MEMORY_THRESHOLD_BYTES = 6L * 1024L * 1024L * 1024L

        fun forDevice(totalMemoryBytes: Long, availableProcessors: Int): ModelRuntimeProfile {
            val safeThreads = availableProcessors.coerceIn(1, 4)
            return if (totalMemoryBytes in 1 until LOW_MEMORY_THRESHOLD_BYTES) {
                ModelRuntimeProfile(contextSize = 1024, threads = safeThreads.coerceAtMost(2))
            } else {
                ModelRuntimeProfile(contextSize = 2048, threads = safeThreads)
            }
        }
    }
}
