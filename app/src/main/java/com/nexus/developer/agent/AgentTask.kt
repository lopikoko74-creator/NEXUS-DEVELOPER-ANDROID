package com.nexus.developer.agent

/**
 * A task draft is data only. Creating it never executes tools or modifies a project.
 */
data class AgentTask(
    val instruction: String,
    val status: Status = Status.DRAFT
) {
    enum class Status { DRAFT, PLANNED, RUNNING, WAITING_FOR_APPROVAL, SUCCEEDED, FAILED }

    companion object {
        fun create(instruction: String): Result<AgentTask> {
            val normalized = instruction.trim()
            if (normalized.isEmpty()) return Result.failure(
                IllegalArgumentException("Опиши задачу перед запуском.")
            )
            if (normalized.length > MAX_INSTRUCTION_LENGTH) return Result.failure(
                IllegalArgumentException("Задача слишком длинная: максимум $MAX_INSTRUCTION_LENGTH символов.")
            )
            return Result.success(AgentTask(instruction = normalized))
        }

        const val MAX_INSTRUCTION_LENGTH = 12_000
    }
}

/** Explicit tool categories make approval requirements testable and hard to bypass accidentally. */
enum class AgentAction {
    READ_PROJECT,
    SEARCH_FILES,
    RUN_TESTS,
    EDIT_SOURCE,
    INSTALL_DEPENDENCY,
    DELETE_FILES,
    CHANGE_PERMISSIONS,
    CHANGE_SECRETS,
    DELETE_REPOSITORY,
    PUBLISH_RELEASE
}

object AgentSafetyPolicy {
    private val approvalRequired = setOf(
        AgentAction.DELETE_FILES,
        AgentAction.INSTALL_DEPENDENCY,
        AgentAction.CHANGE_PERMISSIONS,
        AgentAction.CHANGE_SECRETS,
        AgentAction.DELETE_REPOSITORY,
        AgentAction.PUBLISH_RELEASE
    )

    fun requiresApproval(action: AgentAction): Boolean = action in approvalRequired
}
