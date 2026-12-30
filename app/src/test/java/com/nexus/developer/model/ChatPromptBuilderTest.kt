package com.nexus.developer.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatPromptBuilderTest {
    @Test fun preservesChronologicalOrderAndRoles() {
        val prompt = ChatPromptBuilder.build(listOf(
            ChatMessage(role = ChatRole.USER, content = "Привет"),
            ChatMessage(role = ChatRole.ASSISTANT, content = "Здравствуйте"),
            ChatMessage(role = ChatRole.USER, content = "Напиши код")
        ))
        assertTrue(prompt.indexOf("Пользователь:\nПривет") < prompt.indexOf("NEXUS:\nЗдравствуйте"))
        assertTrue(prompt.endsWith("Пользователь:\nНапиши код"))
    }

    @Test fun keepsNewestMessagesWithinCountLimit() {
        val messages = (1..5).map { ChatMessage(role = ChatRole.USER, content = "Сообщение $it") }
        val prompt = ChatPromptBuilder.build(messages, maxMessages = 2)
        assertTrue(prompt.contains("Сообщение 4"))
        assertTrue(prompt.contains("Сообщение 5"))
        assertTrue(!prompt.contains("Сообщение 3"))
    }

    @Test fun enforcesCharacterBudget() {
        val messages = listOf(
            ChatMessage(role = ChatRole.USER, content = "A".repeat(200)),
            ChatMessage(role = ChatRole.ASSISTANT, content = "B".repeat(200))
        )
        val prompt = ChatPromptBuilder.build(messages, maxChars = 256)
        assertTrue(prompt.length <= 256 + 40)
        assertTrue(prompt.contains("B"))
    }

    @Test fun emptyHistoryProducesEmptyPrompt() {
        assertEquals("", ChatPromptBuilder.build(emptyList()))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidMessageLimit() { ChatPromptBuilder.build(emptyList(), maxMessages = 0) }
}
