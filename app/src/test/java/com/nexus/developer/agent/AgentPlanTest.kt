package com.nexus.developer.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentPlanTest {
    @Test
    fun identifiesApprovalStepsWithoutChangingPlanOrder() {
        val plan = AgentPlan("Подготовить релиз", listOf(
            AgentPlan.Step("Осмотр", "Проверить файлы", AgentAction.READ_PROJECT),
            AgentPlan.Step("Зависимости", "Установить библиотеку", AgentAction.INSTALL_DEPENDENCY),
            AgentPlan.Step("Публикация", "Опубликовать релиз", AgentAction.PUBLISH_RELEASE)
        ))
        assertEquals(
            listOf(AgentAction.INSTALL_DEPENDENCY, AgentAction.PUBLISH_RELEASE),
            plan.stepsRequiringApproval().map { it.action }
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBlankGoal() {
        AgentPlan(" ", listOf(AgentPlan.Step("Шаг", "Описание", AgentAction.READ_PROJECT)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsEmptySteps() {
        AgentPlan("Цель", emptyList())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBlankStepDescription() {
        AgentPlan("Цель", listOf(AgentPlan.Step("Шаг", " ", AgentAction.READ_PROJECT)))
    }

    @Test
    fun preservesAllValidSteps() {
        val steps = listOf(
            AgentPlan.Step("Первый", "Описание 1", AgentAction.READ_PROJECT),
            AgentPlan.Step("Второй", "Описание 2", AgentAction.RUN_TESTS)
        )
        assertTrue(AgentPlan("Цель", steps).steps == steps)
    }
}
