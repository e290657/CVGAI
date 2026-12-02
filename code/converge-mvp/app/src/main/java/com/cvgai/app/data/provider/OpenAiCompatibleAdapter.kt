package com.cvgai.app.data.provider

import com.cvgai.app.core.provider.ChatChunk
import com.cvgai.app.core.provider.ChatRequest
import com.cvgai.app.core.provider.ChatResult
import com.cvgai.app.core.provider.ProviderError
import com.cvgai.app.core.provider.ProviderErrorKind
import com.cvgai.app.core.provider.ProviderErrorNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/** OpenAI 兼容 Provider 适配器：非流式 + SSE 流式 + 错误归一 + 取消。 */
class OpenAiCompatibleAdapter {

    private val cancelled = ConcurrentHashMap<String, AtomicBoolean>()

    // 在途连接：取消时必须真正断开，否则读流会一直阻塞到 readTimeout。
    private val activeConnections = ConcurrentHashMap<String, HttpURLConnection>()

    // 已请求取消的 ID：处理"取消早于连接建立"的竞态，
    // 否则 cancel 先于建连时，本次建立的连接会漏掉这次取消。
    private val cancelRequested = ConcurrentHashMap.newKeySet<String>()

    fun cancel(requestId: String) {
        cancelRequested.add(requestId)
        cancelled[requestId]?.set(true)
        activeConnections[requestId]?.disconnect()
    }

    suspend fun validate(baseUrl: String, apiKey: String): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            requireKey(apiKey)
            val connection = open("$baseUrl/models", apiKey, "GET", null, false)
            try {
                val code = connection.responseCode
                if (code !in 200..299) return@runCatching throw HttpException(code)
                true
            } finally {
                connection.disconnect()
            }
        }.recoverCatching { throwable -> throw normalize(throwable) }
    }

    suspend fun send(
        request: ChatRequest,
        baseUrl: String,
        apiKey: String,
        timeoutMs: Int = 15_000
    ): Result<ChatResult> = withContext(Dispatchers.IO) {
        runCatching {
            requireKey(apiKey)
            val payload = JSONObject()
                .put("model", request.model)
                .put("stream", false)
                .put("messages", JSONArray().apply {
                    request.messages.forEach { put(JSONObject().put("role", it.role).put("content", it.content)) }
                })
                .toString()
            val connection = open("$baseUrl/chat/completions", apiKey, "POST", payload, false, timeoutMs)
            try {
                val code = connection.responseCode
                if (code !in 200..299) throw HttpException(code)
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val text = JSONObject(body)
                    .getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .optString("content", "")
                ChatResult(text, request.requestId)
            } finally {
                connection.disconnect()
            }
        }.recoverCatching { throwable -> throw normalize(throwable) }
    }

    fun stream(
        request: ChatRequest,
        baseUrl: String,
        apiKey: String,
        timeoutMs: Int = 15_000
    ): Flow<ChatChunk> = callbackFlow {
        val flag = AtomicBoolean(false)
        // 是否已收到正文：收尾阶段的断流或非标准尾帧不应把成功结果判为失败。
        var received = false
        cancelled[request.requestId] = flag
        try {
            requireKey(apiKey)
            val payload = JSONObject()
                .put("model", request.model)
                .put("stream", true)
                .put("messages", JSONArray().apply {
                    request.messages.forEach { put(JSONObject().put("role", it.role).put("content", it.content)) }
                })
                .toString()
            val connection = open("$baseUrl/chat/completions", apiKey, "POST", payload, true, timeoutMs)
            activeConnections[request.requestId] = connection
            // 取消若早于本次建连，此刻补断一次，避免连接空跑到超时。
            if (cancelRequested.contains(request.requestId)) {
                connection.disconnect()
                throw IOException("request cancelled")
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) throw HttpException(code)
                val reader = BufferedReader(InputStreamReader(connection.inputStream, StandardCharsets.UTF_8))
                reader.useLines { lines ->
                    for (line in lines) {
                        if (flag.get()) break
                        if (!line.startsWith("data:")) continue
                        val data = line.removePrefix("data:").trim()
                        // 心跳或空帧：跳过，不能当成 JSON 解析。
                        if (data.isEmpty()) continue
                        if (data == "[DONE]") {
                            trySend(ChatChunk("", true))
                            break
                        }
                        val delta = parseDelta(data) ?: continue
                        if (delta.isNotEmpty()) {
                            received = true
                            trySend(ChatChunk(delta, false))
                        }
                    }
                }
            } finally {
                connection.disconnect()
                activeConnections.remove(request.requestId)
            }
        } catch (throwable: Throwable) {
            if (received && throwable !is ProviderError) {
                android.util.Log.w("ConvergeChat", "stream tail error ignored after content", throwable)
            } else {
                close(normalize(throwable))
            }
        }
        cancelled.remove(request.requestId)
        cancelRequested.remove(request.requestId)
        close()
    }

    /** 解析单个 SSE 帧的增量文本；非标准帧（如厂商心跳对象）返回 null 直接跳过。 */
    private fun parseDelta(data: String): String? = runCatching {
        JSONObject(data)
            .optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("delta")
            ?.optString("content", "")
    }.getOrNull()

    private fun open(
        url: String,
        apiKey: String,
        method: String,
        payload: String?,
        stream: Boolean,
        timeoutMs: Int = 15_000
    ): HttpURLConnection {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = method
        connection.connectTimeout = timeoutMs
        connection.readTimeout = timeoutMs
        connection.setRequestProperty("Authorization", "Bearer $apiKey")
        connection.setRequestProperty("Content-Type", "application/json")
        if (stream) connection.setRequestProperty("Accept", "text/event-stream")
        if (payload != null) {
            connection.doOutput = true
            connection.outputStream.use { it.write(payload.toByteArray(StandardCharsets.UTF_8)) }
        }
        return connection
    }

    /** 密钥为空属于凭据问题，必须在建连前归一为 AUTH，避免被网络失败误判。 */
    private fun requireKey(apiKey: String) {
        if (apiKey.isBlank()) {
            throw ProviderError(ProviderErrorKind.AUTH, "密钥无效，请重新设置")
        }
    }

    private fun normalize(throwable: Throwable): ProviderError = when (throwable) {
        is ProviderError -> throwable
        is HttpException -> ProviderErrorNormalizer.fromHttp(throwable.status)
        else -> ProviderErrorNormalizer.fromException(throwable)
    }

    private class HttpException(val status: Int) : Exception("HTTP $status")
}
