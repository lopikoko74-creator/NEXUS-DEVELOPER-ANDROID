package com.nexus.developer.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ModelRuntimeProfileTest {
    @Test
    fun lowMemoryDevicesUseConservativeContextAndThreads() {
        val profile = ModelRuntimeProfile.forDevice(4L * 1024 * 1024 * 1024, 8)
        assertEquals(1024, profile.contextSize)
        assertEquals(2, profile.threads)
    }

    @Test
    fun higherMemoryDevicesUseLargerContextAndBoundedThreads() {
        val profile = ModelRuntimeProfile.forDevice(8L * 1024 * 1024 * 1024, 12)
        assertEquals(2048, profile.contextSize)
        assertEquals(4, profile.threads)
    }

    @Test
    fun processorCountIsNeverZeroOrAboveFour() {
        assertEquals(1, ModelRuntimeProfile.forDevice(8L * 1024 * 1024 * 1024, 0).threads)
        assertEquals(4, ModelRuntimeProfile.forDevice(8L * 1024 * 1024 * 1024, 64).threads)
    }

    @Test
    fun unknownMemoryUsesConservativeProfile() {
        assertEquals(1024, ModelRuntimeProfile.forDevice(0, 4).contextSize)
    }
}
