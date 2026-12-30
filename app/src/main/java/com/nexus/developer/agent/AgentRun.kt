package com.nexus.developer.agent

/** Persistable orchestration state. Transitions are validated before a new revision is made. */
data class AgentRun(
    val id: String,
    val task: AgentTask,
    val status: Status = Status.CREATED,
    val revision: Long = 0,
    val detail: String? = null
) {
    enum class Status {
        CREATED,
        PLANNING,
        READY,
        EXECUTING,
        WAITING_FOR_APPROVAL,
        COMPLETED,
        FAILED,
        CANCELLED
    }

    init {
        require(id.isNotBlank()) { "Run id cannot be blank." }
        require(revision >= 0) { "Run revision cannot be negative." }
    }

    fun transition(next: Status, detail: String? = null): AgentRun {
        require(next in allowedTransitions.getValue(status)) {
            "Illegal agent run transition: $status -> $next"
        }
        return copy(status = next, revision = revision + 1, detail = detail)
    }

    companion object {
        private val allowedTransitions = mapOf(
            Status.CREATED to setOf(Status.PLANNING, Status.FAILED, Status.CANCELLED),
            Status.PLANNING to setOf(Status.READY, Status.FAILED, Status.CANCELLED),
            Status.READY to setOf(Status.EXECUTING, Status.CANCELLED),
            Status.EXECUTING to setOf(
                Status.WAITING_FOR_APPROVAL, Status.COMPLETED, Status.FAILED, Status.CANCELLED
            ),
            Status.WAITING_FOR_APPROVAL to setOf(Status.EXECUTING, Status.FAILED, Status.CANCELLED),
            Status.COMPLETED to emptySet(),
            Status.FAILED to emptySet(),
            Status.CANCELLED to emptySet()
        )
    }
}
