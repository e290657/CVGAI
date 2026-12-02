package com.cvgai.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cvgai.app.core.provider.ChatMessageRequest
import com.cvgai.app.core.provider.ChatRequest
import com.cvgai.app.core.provider.ProviderErrorKind
import com.cvgai.app.data.provider.OpenAiCompatibleAdapter
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.toList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProviderAdapterTest {

    private val baseUrl = "http://10.0.2.2:18991/v1"
    private val key = "test-key"

    @Test
    fun validateSendAndStreamAgainstMockServer() = runBlocking {
        val adapter = OpenAiCompatibleAdapter()

        val validation = adapter.validate(baseUrl, key)
        assertTrue(validation.isSuccess)
        assertEquals(true, validation.getOrNull())

        val request = ChatRequest(
            model = "mock-model",
            messages = listOf(ChatMessageRequest("user", "hello")),
            requestId = "m5-test-1"
        )
        val result = adapter.send(request, baseUrl, key)
        assertTrue(result.isSuccess)
        assertTrue(result.getOrThrow().text.contains("hello"))

        val chunks = adapter.stream(request.copy(requestId = "m5-test-2"), baseUrl, key).toList()
        assertTrue(chunks.isNotEmpty())
        assertTrue(chunks.any { it.text.isNotEmpty() })
        assertTrue(chunks.last().done)
    }

    @Test
    fun missingKeyIsNormalizedToAuth() = runBlocking {
        val adapter = OpenAiCompatibleAdapter()
        val result = adapter.validate(baseUrl, "")
        assertTrue(result.isFailure)
        assertEquals(ProviderErrorKind.AUTH, (result.exceptionOrNull() as? com.cvgai.app.core.provider.ProviderError)?.kind)
    }
}
