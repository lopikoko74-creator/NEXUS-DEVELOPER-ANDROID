package com.nexus.developer.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ModelRuntimeContractTest {
    @Test
    fun runtimeStartsUnloaded() {
        assertFalse(LocalModelRuntime().isLoaded)
    }

    @Test
    fun rejectsMissingModelBeforeNativeCall() {
        val runtime = LocalModelRuntime()
        val result = runtime.load(File("missing-model.gguf"))
        assertTrue(result.isFailure)
    }

    @Test
    fun rejectsWrongFileExtensionBeforeNativeCall() {
        val wrongFile = File.createTempFile("nexus-model", ".bin")
        try {
            assertTrue(LocalModelRuntime().load(wrongFile).isFailure)
        } finally {
            wrongFile.delete()
        }
    }

    @Test
    fun rejectsGenerationWhenModelIsNotLoaded() {
        assertTrue(LocalModelRuntime().generate("Привет").isFailure)
    }
}
