package com.nexus.developer.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentTaskTest {
    @Test
    fun trimsTaskAndCreatesDraft() {
        val task = AgentTask.create("  Исправь тесты  ").getOrThrow()
        assertEquals("Исправь тесты", task.instruction)
        assertEquals(AgentTask.Status.DRAFT, task.status)
    }

    @Test
    fun rejectsBlankTask() {
        assertTrue(AgentTask.create("  ").isFailure)
    }

    @Test
    fun acceptsMaximumLengthTask() {
        assertTrue(AgentTask.create("x".repeat(AgentTask.MAX_INSTRUCTION_LENGTH)).isSuccess)
    }

    @Test
    fun rejectsOversizedTask() {
        assertTrue(AgentTask.create("x".repeat(AgentTask.MAX_INSTRUCTION_LENGTH + 1)).isFailure)
    }

    @Test
    fun readAndTestActionsDoNotRequireApproval() {
        listOf(AgentAction.READ_PROJECT, AgentAction.SEARCH_FILES, AgentAction.RUN_TESTS)
            .forEach { assertFalse("$it should be non-destructive", AgentSafetyPolicy.requiresApproval(it)) }
    }

    @Test
    fun destructiveAndExternalActionsRequireApproval() {
        listOf(
            AgentAction.DELETE_FILES,
            AgentAction.INSTALL_DEPENDENCY,
            AgentAction.CHANGE_PERMISSIONS,
            AgentAction.CHANGE_SECRETS,
            AgentAction.DELETE_REPOSITORY,
            AgentAction.PUBLISH_RELEASE
        ).forEach { assertTrue("$it must require approval", AgentSafetyPolicy.requiresApproval(it)) }
    }
}
