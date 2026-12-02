package com.cvgai.app

import android.content.Context
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cvgai.app.core.a11y.TestTags
import com.cvgai.app.core.state.AppState
import com.cvgai.app.data.local.AppDatabase
import com.cvgai.app.data.mock.ProviderStatus
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.nio.charset.StandardCharsets
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 主对话真实链路仪器测：设备内嵌 mock provider，不依赖外部服务和真机。
 *
 * 关键修复（对比失败版本）：
 * 1 HTTP 请求体按 Content-Length 的“字节数”从原始 InputStream 精确读取。
 *   旧实现用字符 Reader 读 length 个 char，中文 UTF-8 是 3 字节/char，
 *   实际 char 数少于字节数会一直阻塞到 soTimeout，服务端不回包，
 *   客户端随即得到“网络不可用”，且 requests 记录永远为 0。
 * 2 删除只会抛异常的诊断用例。
 */
@RunWith(AndroidJUnit4::class)
class RealChatFlowTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private lateinit var context: Context
    private var state: AppState? = null
    private var server: LocalMockProvider? = null
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        clearStorage()
    }

    @After
    fun tearDown() = clearStorage()

    private fun clearStorage() {
        state?.close()
        state = null
        try { scenario?.close() } catch (_: Throwable) { }
        scenario = null
        server?.stop()
        server = null
        AppDatabase.resetForTest()
        context.deleteDatabase("cvgai.db")
        context.deleteSharedPreferences("cvgai_secure_prefs")
        context.deleteSharedPreferences("cvgai_settings")
    }

    private fun newState(): AppState {
        val s = AppState(context)
        state = s
        kotlinx.coroutines.runBlocking { s.loadFromDisk() }
        return s
    }

    private fun startProvider(
        s: AppState,
        mode: LocalMockProvider.Mode = LocalMockProvider.Mode.STREAM,
        key: String = "test-key-cvgai-9527"
    ): LocalMockProvider {
        val mock = LocalMockProvider(mode).also { server = it }
        val index = s.providers.indexOfFirst { it.id == "p1" }
        assertTrue("fixture p1 missing", index >= 0)
        s.providers[index] = s.providers[index].copy(
            baseUrl = mock.baseUrl,
            model = "mock-model",
            status = ProviderStatus.READY
        )
        s.saveApiKey("p1", key.toCharArray())
        assertNotNull(s.activeChatProvider())
        return mock
    }

    private fun waitForStreamDone(s: AppState, timeoutMs: Long = 15_000) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (s.streaming && System.currentTimeMillis() < deadline) Thread.sleep(50)
        assertFalse("stream did not finish within ${timeoutMs}ms", s.streaming)
    }

    private fun clickText(label: String) {
        var lastError: AssertionError? = null
        repeat(30) {
            try {
                composeRule.onAllNodesWithText(label)[0].performClick()
                composeRule.waitForIdle()
                return
            } catch (e: AssertionError) {
                lastError = e
                Thread.sleep(100)
            }
        }
        throw (lastError ?: AssertionError("Text not found: $label"))
    }

    @Test
    fun withKeyUsesRealStreamReplyAndMarksNotMock() {
        val s = newState()
        val mock = startProvider(s)

        assertTrue(s.sendMessage("真实链路测试"))
        waitForStreamDone(s)

        assertFalse(s.usingMock)
        assertEquals(context.getString(R.string.chat_real_done), s.statusLine)
        val reply = s.currentSession.messages.last().text
        assertTrue(reply.contains("[mock-stream]"))
        assertTrue(reply.contains("真实链路测试"))
        assertEquals(1, mock.requests.size)
        assertTrue(mock.authHeaders.any { it.contains("test-key-cvgai-9527") })
    }

    @Test
    fun withoutKeyFallsBackToMockAndShowsBadge() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        clickText(context.getString(R.string.onboarding_start))
        clickText(context.getString(R.string.workbench_new_task))

        composeRule.onNodeWithTag(TestTags.CHAT_INPUT).performTextInput("无密钥回退测试")
        clickText(context.getString(R.string.workspace_send))

        // 无密钥必须走 mock 回退，界面出现“测试数据”标注。
        val badge = context.getString(R.string.common_mock_badge)
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(badge).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(
            "无密钥回退时 MockBadge 必须出现",
            composeRule.onAllNodesWithText(badge).fetchSemanticsNodes().isNotEmpty()
        )
        // 用户消息立即上屏；mock 回复由 WorkspaceScreen 的 1s 定时收尾。
        assertTrue(
            composeRule.onAllNodesWithText("无密钥回退测试").fetchSemanticsNodes().isNotEmpty()
        )
        val mockReply = context.getString(R.string.mock_message_ai_reply)
        composeRule.waitUntil(timeoutMillis = 6_000) {
            composeRule.onAllNodesWithText(mockReply).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(
            "mock 回退回复必须上屏",
            composeRule.onAllNodesWithText(mockReply).fetchSemanticsNodes().isNotEmpty()
        )
    }

    @Test
    fun errorNormalizationDoesNotLeakKey() {
        val s = newState()
        val secret = "sk-leak-check-7758"
        val mock = startProvider(s, LocalMockProvider.Mode.UNAUTHORIZED_ECHO, secret)

        assertTrue(s.sendMessage("错误归一测试"))
        waitForStreamDone(s)

        assertEquals("密钥无效，请重新设置", s.statusLine)
        assertFalse(s.statusLine.contains(secret))
        assertFalse(s.currentSession.messages.any { it.text.contains(secret) })
        assertTrue(mock.authHeaders.any { it.contains(secret) })
    }

    @Test
    fun emptyKeyIsNormalizedToAuthWithoutRequest() {
        val s = newState()
        val mock = startProvider(s, key = "")

        assertTrue(s.sendMessage("空密钥测试"))
        waitForStreamDone(s)

        assertEquals("密钥无效，请重新设置", s.statusLine)
        assertEquals(0, mock.requests.size)
    }

    @Test
    fun secondTurnCarriesFirstReplyInHistory() {
        val s = newState()
        val mock = startProvider(s)
        val sessionId = s.createSession("多轮上下文测试")
        s.selectSession(sessionId)

        assertTrue(s.sendMessage("第一轮问题"))
        waitForStreamDone(s)
        val firstReply = s.currentSession.messages.last().text
        assertTrue(firstReply.contains("第一轮问题"))

        assertTrue(s.sendMessage("第二轮问题"))
        waitForStreamDone(s)

        assertEquals(2, mock.requests.size)
        val second = mock.requests.last()
        assertTrue(second.any { it.first == "user" && it.second == "第一轮问题" })
        assertTrue(second.any { it.first == "assistant" && it.second == firstReply })
        assertTrue(second.any { it.first == "user" && it.second == "第二轮问题" })
    }

    /**
     * 回归：默认会话 s1 自带 mock 种子消息。
     * 有 Key 走真实链路时，种子不得被当作真实历史一并 POST 给 Provider，
     * 否则模型上下文被示例对话污染，用户也会误以为模型答过这些话。
     */
    @Test
    fun mockSeedMessagesDoNotLeakIntoRealHistory() {
        val s = newState()
        val mock = startProvider(s)
        val seedUser = context.getString(R.string.mock_message_user_1)
        val seedAi = context.getString(R.string.mock_message_ai_1)
        assertTrue(s.currentSession.messages.any { it.text == seedUser })
        assertTrue(s.currentSession.messages.any { it.text == seedAi })

        assertTrue(s.sendMessage("种子泄漏审计"))
        waitForStreamDone(s)

        assertEquals(1, mock.requests.size)
        val history = mock.requests.first()
        assertFalse(
            "mock 种子消息不得作为真实历史发送给 Provider",
            history.any { it.second == seedUser || it.second == seedAi }
        )
    }

    /**
     * 回归：stopStreaming 必须真正断开 HTTP 连接。
     * 只置取消标志的话，读流会一直阻塞到 readTimeout（15s），
     * 用户点了"停止生成"，连接还在后台空跑。
     */
    @Test
    fun cancelDisconnectsHttpConnectionPromptly() {
        val s = newState()
        val mock = startProvider(s, LocalMockProvider.Mode.BLOCK, "cancel-audit-key")

        assertTrue(s.sendMessage("取消审计"))
        val deadline = System.currentTimeMillis() + 3_000
        while (!mock.connectionOpened.get() && System.currentTimeMillis() < deadline) Thread.sleep(50)
        assertTrue("server never received connection", mock.connectionOpened.get())
        assertTrue(s.streaming)

        s.stopStreaming()
        assertFalse(s.streaming)
        assertEquals(context.getString(R.string.chat_stopped), s.statusLine)

        Thread.sleep(1_500)
        assertTrue("取消应在 1.5s 内断开 HTTP 连接", mock.connectionClosed.get())
    }

    /** 设备内 OpenAI 兼容 mock：SSE 流式 + 401 回显 Key + 阻塞连接（测取消断连）。 */
    private class LocalMockProvider(private val mode: Mode = Mode.STREAM) {
        enum class Mode { STREAM, UNAUTHORIZED_ECHO, BLOCK }

        private val serverSocket = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        val baseUrl: String = "http://127.0.0.1:${serverSocket.localPort}/v1"
        val requests = CopyOnWriteArrayList<List<Pair<String, String>>>()
        val authHeaders = CopyOnWriteArrayList<String>()
        val connectionOpened = AtomicBoolean(false)
        val connectionClosed = AtomicBoolean(false)

        private val running = AtomicBoolean(true)
        private val serverThread = Thread {
            while (running.get()) {
                try {
                    handle(serverSocket.accept())
                } catch (_: SocketException) {
                    break
                } catch (_: Throwable) {
                }
            }
        }.apply { isDaemon = true; start() }

        fun stop() {
            running.set(false)
            try { serverSocket.close() } catch (_: Throwable) { }
            try { serverThread.join(1_500) } catch (_: Throwable) { }
        }

        private fun handle(socket: Socket) {
            connectionOpened.set(true)
            try {
                socket.soTimeout = 5_000
                socket.use { s ->
                    // 协议首部是 ASCII；正文按 Content-Length 的字节数读，不能用字符 Reader。
                    val input = BufferedInputStream(s.getInputStream())
                    fun readAsciiLine(): String? {
                        val buffer = ByteArrayOutputStream()
                        var b = input.read()
                        if (b < 0) return null
                        while (b >= 0 && b != '\n'.code) {
                            if (b != '\r'.code) buffer.write(b)
                            b = input.read()
                        }
                        return String(buffer.toByteArray(), StandardCharsets.US_ASCII)
                    }

                    val requestLine = readAsciiLine() ?: return@use
                    val headers = mutableMapOf<String, String>()
                    while (true) {
                        val line = readAsciiLine() ?: break
                        if (line.isEmpty()) break
                        val i = line.indexOf(':')
                        if (i > 0) headers[line.substring(0, i).trim().lowercase()] = line.substring(i + 1).trim()
                    }

                    val length = headers["content-length"]?.toIntOrNull() ?: 0
                    val bodyBytes = ByteArray(length)
                    var offset = 0
                    while (offset < length) {
                        val read = input.read(bodyBytes, offset, length - offset)
                        if (read < 0) break
                        offset += read
                    }
                    val body = String(bodyBytes, 0, offset, StandardCharsets.UTF_8)

                    val auth = headers["authorization"].orEmpty()
                    authHeaders.add(auth)
                    val out = s.getOutputStream()
                    if (mode == Mode.BLOCK) {
                        // 持续读 socket：客户端断开时读返回 -1（EOF），据此判定连接真断。
                        while (running.get()) {
                            val read = try { input.read() } catch (_: Throwable) { -1 }
                            if (read < 0) break
                            Thread.sleep(50)
                        }
                        return@use
                    }
                    if (requestLine.startsWith("POST") && requestLine.contains("/chat/completions")) {
                        val payload = JSONObject(body)
                        val array = payload.optJSONArray("messages") ?: JSONArray()
                        val recorded = mutableListOf<Pair<String, String>>()
                        for (i in 0 until array.length()) {
                            val item = array.optJSONObject(i) ?: continue
                            recorded.add(item.optString("role") to item.optString("content"))
                        }
                        requests.add(recorded)
                        if (mode == Mode.UNAUTHORIZED_ECHO) writeUnauthorized(out, auth)
                        else writeStream(out, payload.optString("model", "mock-model"), recorded)
                    } else {
                        out.write(
                            "HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                                .toByteArray(StandardCharsets.US_ASCII)
                        )
                        out.flush()
                    }
                }
            } catch (_: Throwable) {
            } finally {
                connectionClosed.set(true)
            }
        }

        private fun writeStream(out: OutputStream, model: String, recorded: List<Pair<String, String>>) {
            val lastUser = recorded.filter { it.first == "user" }.lastOrNull()?.second.orEmpty()
            val reply = "[mock-stream] model=$model count=${recorded.size} last=$lastUser"
            val headers = "HTTP/1.1 200 OK\r\n" +
                "Content-Type: text/event-stream; charset=utf-8\r\n" +
                "Cache-Control: no-cache\r\nConnection: close\r\n\r\n"
            out.write(headers.toByteArray(StandardCharsets.US_ASCII))
            out.flush()
            reply.chunked(12).forEach { part ->
                val data = JSONObject().put(
                    "choices",
                    JSONArray().put(JSONObject().put("delta", JSONObject().put("content", part)))
                ).toString()
                out.write(("data: $data\n\n").toByteArray(StandardCharsets.UTF_8))
                out.flush()
                Thread.sleep(10)
            }
            out.write("data: [DONE]\n\n".toByteArray(StandardCharsets.US_ASCII))
            out.flush()
        }

        private fun writeUnauthorized(out: OutputStream, auth: String) {
            val body = JSONObject().put("error", JSONObject().put("message", "bad key: $auth"))
                .toString().toByteArray(StandardCharsets.UTF_8)
            val headers = "HTTP/1.1 401 Unauthorized\r\n" +
                "Content-Type: application/json; charset=utf-8\r\n" +
                "Content-Length: ${body.size}\r\nConnection: close\r\n\r\n"
            out.write(headers.toByteArray(StandardCharsets.US_ASCII))
            out.write(body)
            out.flush()
        }
    }
}
