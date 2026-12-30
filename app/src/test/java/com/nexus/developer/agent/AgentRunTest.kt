package com.nexus.developer.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AgentRunTest {
    private fun run() = AgentRun("run-1", AgentTask.create("Создай проект").getOrThrow())

    @Test
    fun acceptsNormalLifecycleAndIncrementsRevision() {
        val created = run()
        val planning = created.transition(AgentRun.Status.PLANNING)
        val ready = planning.transition(AgentRun.Status.READY)
        val executing = ready.transition(AgentRun.Status.EXECUTING)
        val completed = executing.transition(AgentRun.Status.COMPLETED, "Готово")

        assertEquals(4L, completed.revision)
        assertEquals(AgentRun.Status.COMPLETED, completed.status)
        assertEquals("Готово", completed.detail)
        assertEquals(AgentRun.Status.CREATED, created.status)
    }

    @Test
    fun approvalCanResumeExecution() {
        val waiting = run()
            .transition(AgentRun.Status.PLANNING)
            .transition(AgentRun.Status.READY)
            .transition(AgentRun.Status.EXECUTING)
            .transition(AgentRun.Status.WAITING_FOR_APPROVAL)
        val resumed = waiting.transition(AgentRun.Status.EXECUTING)

        assertEquals(AgentRun.Status.EXECUTING, resumed.status)
        assertNotEquals(waiting.revision, resumed.revision)
    }

    @Test(expected = IllegalArgumentException::class)
    fun terminalRunCannotRestart() {
        run()
            .transition(AgentRun.Status.PLANNING)
            .transition(AgentRun.Status.FAILED)
            .transition(AgentRun.Status.PLANNING)
    }

    @Test(expected = IllegalArgumentException::class)
    fun cannotSkipPlanning() {
        run().transition(AgentRun.Status.EXECUTING)
    }
}
