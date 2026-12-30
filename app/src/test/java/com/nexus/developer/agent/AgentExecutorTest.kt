package com.nexus.developer.agent

import org.junit.Assert.*
import org.junit.Test

class AgentExecutorTest {
    private class RecordingTool(
        override val action: AgentAction,
        private val result: ToolResult = ToolResult.success("done"),
        private val onExecute: () -> Unit = {}
    ) : AgentTool {
        override fun execute(input: String): ToolResult {
            onExecute()
            return result
        }
    }

    @Test
    fun executesRegisteredSafeToolsInPlanOrder() {
        val calls = mutableListOf<AgentAction>()
        val registry = AgentToolRegistry(
            listOf(
                RecordingTool(AgentAction.READ_PROJECT, onExecute = { calls += AgentAction.READ_PROJECT }),
                RecordingTool(AgentAction.RUN_TESTS, onExecute = { calls += AgentAction.RUN_TESTS })
            )
        )
        val plan = AgentPlan("Проверить проект", listOf(
            AgentPlan.Step("Прочитать", "Файлы проекта", AgentAction.READ_PROJECT),
            AgentPlan.Step("Тесты", "Запустить тесты", AgentAction.RUN_TESTS)
        ))

        val report = AgentExecutor(registry).execute(plan)

        assertEquals(PlanExecutionStatus.SUCCEEDED, report.status)
        assertEquals(listOf(AgentAction.READ_PROJECT, AgentAction.RUN_TESTS), calls)
        assertEquals(2, report.completedCount)
    }

    @Test
    fun approvalGateBlocksDangerousAndFollowingSteps() {
        var executed = false
        val registry = AgentToolRegistry(listOf(
            RecordingTool(AgentAction.DELETE_FILES, onExecute = { executed = true }),
            RecordingTool(AgentAction.READ_PROJECT)
        ))
        val plan = AgentPlan("Удаление", listOf(
            AgentPlan.Step("Удалить", "Удалить временные файлы", AgentAction.DELETE_FILES),
            AgentPlan.Step("Проверить", "Проверить проект", AgentAction.READ_PROJECT)
        ))

        val report = AgentExecutor(registry).execute(plan)

        assertFalse(executed)
        assertEquals(PlanExecutionStatus.WAITING_FOR_APPROVAL, report.status)
        assertEquals(StepExecutionStatus.WAITING_FOR_APPROVAL, report.steps[0].status)
        assertEquals(StepExecutionStatus.NOT_RUN, report.steps[1].status)
    }

    @Test
    fun explicitApprovalAllowsDangerousToolForThisRun() {
        var executed = false
        val registry = AgentToolRegistry(listOf(
            RecordingTool(AgentAction.DELETE_FILES, onExecute = { executed = true })
        ))
        val plan = AgentPlan("Удалить", listOf(
            AgentPlan.Step("Удалить", "Удалить выбранные файлы", AgentAction.DELETE_FILES)
        ))

        val report = AgentExecutor(registry).execute(plan, setOf(AgentAction.DELETE_FILES))

        assertTrue(executed)
        assertEquals(PlanExecutionStatus.SUCCEEDED, report.status)
    }

    @Test
    fun missingToolProducesFailureInsteadOfPretendingSuccess() {
        val plan = AgentPlan("Сканирование", listOf(
            AgentPlan.Step("Поиск", "Найти файлы", AgentAction.SEARCH_FILES)
        ))

        val report = AgentExecutor(AgentToolRegistry(emptyList())).execute(plan)

        assertEquals(PlanExecutionStatus.FAILED, report.status)
        assertEquals(StepExecutionStatus.TOOL_UNAVAILABLE, report.steps.single().status)
    }

    @Test
    fun missingToolStopsAllFollowingSteps() {
        var laterStepExecuted = false
        val registry = AgentToolRegistry(listOf(
            RecordingTool(AgentAction.RUN_TESTS, onExecute = { laterStepExecuted = true })
        ))
        val plan = AgentPlan("Проверить проект", listOf(
            AgentPlan.Step("Чтение", "Прочитать проект", AgentAction.READ_PROJECT),
            AgentPlan.Step("Тесты", "Запустить тесты", AgentAction.RUN_TESTS)
        ))

        val report = AgentExecutor(registry).execute(plan)

        assertFalse(laterStepExecuted)
        assertEquals(PlanExecutionStatus.FAILED, report.status)
        assertEquals(StepExecutionStatus.TOOL_UNAVAILABLE, report.steps[0].status)
        assertEquals(StepExecutionStatus.NOT_RUN, report.steps[1].status)
    }

    @Test
    fun toolExceptionBecomesFailureResult() {
        val tool = object : AgentTool {
            override val action = AgentAction.RUN_TESTS
            override fun execute(input: String): ToolResult {
                error("runner crashed")
            }
        }
        val plan = AgentPlan("Тест", listOf(
            AgentPlan.Step("Тесты", "Запустить", AgentAction.RUN_TESTS)
        ))

        val report = AgentExecutor(AgentToolRegistry(listOf(tool))).execute(plan)

        assertEquals(PlanExecutionStatus.FAILED, report.status)
        assertEquals("runner crashed", report.steps.single().error)
    }

    @Test
    fun failedToolStopsAllFollowingSteps() {
        var laterStepExecuted = false
        val registry = AgentToolRegistry(listOf(
            RecordingTool(AgentAction.READ_PROJECT, ToolResult.failure("read failed")),
            RecordingTool(AgentAction.RUN_TESTS, onExecute = { laterStepExecuted = true })
        ))
        val plan = AgentPlan("Проверить проект", listOf(
            AgentPlan.Step("Чтение", "Прочитать проект", AgentAction.READ_PROJECT),
            AgentPlan.Step("Тесты", "Запустить тесты", AgentAction.RUN_TESTS)
        ))

        val report = AgentExecutor(registry).execute(plan)

        assertFalse(laterStepExecuted)
        assertEquals(PlanExecutionStatus.FAILED, report.status)
        assertEquals(StepExecutionStatus.FAILED, report.steps[0].status)
        assertEquals(StepExecutionStatus.NOT_RUN, report.steps[1].status)
    }

    @Test(expected = IllegalArgumentException::class)
    fun registryRejectsDuplicateHandlers() {
        AgentToolRegistry(listOf(
            RecordingTool(AgentAction.READ_PROJECT),
            RecordingTool(AgentAction.READ_PROJECT)
        ))
    }
}
