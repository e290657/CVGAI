package com.cvgai.app.core.provider

/** Provider 领域模型：纯 Kotlin，不含 Android/网络类型。 */

enum class ProviderErrorKind { AUTH, QUOTA, NETWORK, INPUT, SERVER, UNKNOWN }

data class ProviderError(
    val kind: ProviderErrorKind,
    override val message: String
) : Exception(message)

data class ChatMessageRequest(
    val role: String,
    val content: String
)

data class ChatRequest(
    val model: String,
    val messages: List<ChatMessageRequest>,
    val requestId: String
)

data class ChatChunk(
    val text: String,
    val done: Boolean
)

data class ChatResult(
    val text: String,
    val requestId: String
)

/** 错误归一：只给中文短句 + 可操作建议，禁回显原始响应或 Key。 */
object ProviderErrorNormalizer {
    fun fromHttp(status: Int): ProviderError = when (status) {
        401, 403 -> ProviderError(ProviderErrorKind.AUTH, "密钥无效，请重新设置")
        408, 429 -> ProviderError(ProviderErrorKind.QUOTA, "请求过多或超时，请稍后重试")
        400, 413, 422 -> ProviderError(ProviderErrorKind.INPUT, "内容不被接受，请缩短后重试")
        in 500..599 -> ProviderError(ProviderErrorKind.SERVER, "服务暂时不可用，请稍后重试")
        else -> ProviderError(ProviderErrorKind.UNKNOWN, "连接失败，请检查地址")
    }

    fun fromException(throwable: Throwable): ProviderError =
        ProviderError(ProviderErrorKind.NETWORK, "网络不可用，请检查连接")
}
