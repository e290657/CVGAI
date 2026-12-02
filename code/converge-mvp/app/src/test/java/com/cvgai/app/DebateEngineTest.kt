package com.cvgai.app

import com.cvgai.app.core.debate.DebateEngine
import com.cvgai.app.core.debate.DebateParticipant
import com.cvgai.app.core.debate.DebateSender
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DebateEngineTest {

    private val alpha = DebateParticipant("p1", "Alpha", "mock-model-a")
    private val beta = DebateParticipant("p2", "Beta", "mock-model-b")

    private fun engine() = DebateEngine(DebateSender { _, model, messages ->
        "[$model] " + messages.last().content
    })

    @Test
    fun twoModelsSpeakAndProduceIndependentReports() = runBlocking {
        val result = engine().discuss("pick a database", 2, listOf(alpha, beta))

        // 2 轮 x 2 模型 = 4 条发言
        assertEquals(4, result.turns.size)
        assertEquals(2, result.reports.size)

        val models = result.reports.map { it.model }.toSet()
        assertEquals(2, models.size)
        assertTrue(models.contains("mock-model-a"))
        assertTrue(models.contains("mock-model-b"))

        // 报告按模型区分，互不共享结论
        assertTrue(result.reports[0].conclusion.contains("mock-model-a"))
        assertTrue(result.reports[1].conclusion.contains("mock-model-b"))
    }

    @Test
    fun onTurnCallbackFiresForEveryTurn() = runBlocking {
        var count = 0
        engine().discuss("topic", 3, listOf(alpha, beta), onTurn = { count++ })

        assertEquals(6, count) // 3 轮 x 2 模型
    }

    @Test
    fun crossQuestionReferencesOtherModel() = runBlocking {
        val result = engine().discuss("topic", 2, listOf(alpha, beta))
        val betaQuestion = result.turns.first { it.round == 2 && it.speakerId == beta.id }

        assertTrue(betaQuestion.isQuestion)
        assertTrue(betaQuestion.text.contains("Alpha"))
    }

    @Test
    fun singleModelIsRejected() = runBlocking {
        var thrown = false
        try {
            engine().discuss("topic", 1, listOf(alpha))
        } catch (e: IllegalArgumentException) {
            thrown = true
        }
        assertTrue(thrown)
    }
}
