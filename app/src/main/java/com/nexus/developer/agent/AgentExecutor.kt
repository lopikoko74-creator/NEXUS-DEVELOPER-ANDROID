package com.nexus.developer.agent

/** A tool returns data; it must not report success unless its operation actually completed. */
data class ToolResult(
    val output: String = "",
    val error: String? = null
) {
    val succeeded: Boolean get() = error == null

    companion object {
        fun success(output: String = "") = ToolResult(output = output)
        fun failure(error: String) = ToolResult(error = error)
    }
}

/** Implementations must be narrowly scoped and validate their own inputs. */
interface AgentTool {
    val action: AgentAction
    fun execute(input: String): ToolResult
}

/** Immutable registry: duplicate action handlers are rejected instead of silently overwritten. */
class AgentToolRegistry(tools: Iterable<AgentTool>) {
    private val byAction: Map<AgentAction, AgentTool>

    init {
        val entries = tools.toList()
        require(entries.map { it.action }.distinct().size == entries.size) {
            "Only one tool may be registered for each action."
        }
        byAction = entries.associateBy { it.action }
    }

    fun find(action: AgentAction): AgentTool? = byAction[action]
    fun registeredActions(): Set<AgentAction> = byAction.keys
}

enum class StepExecutionStatus {
    SUCCEEDED,
    FAILED,
    WAITING_FOR_APPROVAL,
    TOOL_UNAVAILABLE,
    NOT_RUN
}

data class StepExecution(
    val index: Int,
    val action: AgentAction,
    val title: String,
    val status: StepExecutionStatus,
    val output: String? = null,
    val error: String? = null
)

enum class PlanExecutionStatus { SUCCEEDED, FAILED, WAITING_FOR_APPROVAL }

data class PlanExecutionReport(
    val goal: String,
    val status: PlanExecutionStatus,
    val steps: List<StepExecution>
) {
    val completedCount: Int get() = steps.count { it.status == StepExecutionStatus.SUCCEEDED }
    val failedCount: Int get() = steps.count {
        it.status == StepExecutionStatus.FAILED || it.status == StepExecutionStatus.TOOL_UNAVAILABLE
    }
    val approvalRequiredCount: Int get() = steps.count {
        it.status == StepExecutionStatus.WAITING_FOR_APPROVAL
    }
}

/**
 * Executes only registered tools, in plan order. A missing approval blocks the current
 * step and every later step. Approval is supplied per action for this execution only;
 * it is never persisted or inferred from a previous run.
 */
class AgentExecutor(private val registry: AgentToolRegistry) {
    fun execute(
        plan: AgentPlan,
        approvedActions: Set<AgentAction> = emptySet()
    ): PlanExecutionReport {
        val results = mutableListOf<StepExecution>()
        var blocked = false

        plan.steps.forEachIndexed { index, step ->
            if (blocked) {
                results += StepExecution(
                    index, step.action, step.title, StepExecutionStatus.NOT_RUN,
                    error = "Не запускалось: предыдущий шаг не завершился успешно."
                )
                return@forEachIndexed
            }

            if (AgentSafetyPolicy.requiresApproval(step.action) && step.action !in approvedActions) {
                blocked = true
                results += StepExecution(
                    index, step.action, step.title, StepExecutionStatus.WAITING_FOR_APPROVAL,
                    error = "Требуется явное подтверждение пользователя."
                )
                return@forEachIndexed
            }

            val tool = registry.find(step.action)
            if (tool == null) {
                results += StepExecution(
                    index, step.action, step.title, StepExecutionStatus.TOOL_UNAVAILABLE,
                    error = "Для действия ${step.action} инструмент не зарегистрирован."
                )
                blocked = true
                return@forEachIndexed
            }

            val result = try {
                tool.execute(step.description)
            } catch (exception: Exception) {
                ToolResult.failure(exception.message ?: exception::class.java.simpleName)
            }

            results += StepExecution(
                index = index,
                action = step.action,
                title = step.title,
                status = if (result.succeeded) StepExecutionStatus.SUCCEEDED else StepExecutionStatus.FAILED,
                output = result.output.takeIf { result.succeeded },
                error = result.error
            )
            if (!result.succeeded) blocked = true
        }

        val status = when {
            results.any { it.status == StepExecutionStatus.WAITING_FOR_APPROVAL } ->
                PlanExecutionStatus.WAITING_FOR_APPROVAL
            results.any {
                it.status == StepExecutionStatus.FAILED ||
                    it.status == StepExecutionStatus.TOOL_UNAVAILABLE
            } -> PlanExecutionStatus.FAILED
            else -> PlanExecutionStatus.SUCCEEDED
        }
        return PlanExecutionReport(plan.goal, status, results)
    }
}
