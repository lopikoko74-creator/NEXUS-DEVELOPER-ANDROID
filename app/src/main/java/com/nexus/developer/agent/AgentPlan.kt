package com.nexus.developer.agent

/**
 * Structured plan returned by a future local planner. Steps are descriptions only;
 * an executor must separately authorize and run each action.
 */
data class AgentPlan(
    val goal: String,
    val steps: List<Step>
) {
    data class Step(
        val title: String,
        val description: String,
        val action: AgentAction
    )

    init {
        require(goal.isNotBlank()) { "Plan goal cannot be blank." }
        require(steps.isNotEmpty()) { "Plan must contain at least one step." }
        require(steps.all { it.title.isNotBlank() && it.description.isNotBlank() }) {
            "Every plan step needs a title and description."
        }
    }

    fun stepsRequiringApproval(): List<Step> =
        steps.filter { AgentSafetyPolicy.requiresApproval(it.action) }
}
