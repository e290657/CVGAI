package com.cvgai.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cvgai.app.core.state.AppState
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class M6DebateFlowTest {

    @Test
    fun twoModelsProduceIndependentReports() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val state = AppState(ctx)
        try {
            val baseUrl = "http://10.0.2.2:18991/v1"
            val offset = state.providers.size
            state.addProvider("Model A", baseUrl, "mock-model-a")
            state.addProvider("Model B", baseUrl, "mock-model-b")
            val p1 = state.providers[offset]
            val p2 = state.providers[offset + 1]
            state.saveApiKey(p1.id, "test-key".toCharArray())
            state.saveApiKey(p2.id, "test-key".toCharArray())

            state.participants.clear()
            state.participants.add(p1.id)
            state.participants.add(p2.id)
            state.topic = "pick a database"
            state.rounds = 2

            state.startRealDebate()

            val deadline = System.currentTimeMillis() + 30_000
            while (state.independentReports.isEmpty() && System.currentTimeMillis() < deadline) {
                delay(250)
            }

            assertEquals("two independent reports", 2, state.independentReports.size)
            assertEquals("2 rounds x 2 models = 4 turns", 4, state.debateTurns.size)
            assertTrue(state.independentReports.any { it.conclusion.contains("mock-model-a") })
            assertTrue(state.independentReports.any { it.conclusion.contains("mock-model-b") })
            assertTrue(state.realCompareGroups.isNotEmpty())
        } finally {
            state.close()
        }
    }
}
