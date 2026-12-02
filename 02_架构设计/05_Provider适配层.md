---
DOC_ID: ARCH_PROVIDER
VER: 1.0
UPDATED: 2026-12-02
STYLE: TGS
TRIGGER: Provider 接入 / 流式 / 错误归一
SUMMARY: 统一适配器接口与能力矩阵
---
# Provider 适配层

## 1 统一接口（domain 层，纯 Kotlin）
```
interface ProviderAdapter {
  val id: String
  suspend fun initialize(config: ProviderConfig)
  suspend fun validateConfiguration(): ValidationResult
  suspend fun listModels(): List<ModelInfo>
  fun getModelCapabilities(modelId: String): ModelCapabilities
  suspend fun sendMessage(req: ChatRequest): ChatResult
  fun streamMessage(req: ChatRequest): Flow<ChatChunk>
  fun cancelRequest(requestId: String)
  fun normalizeError(e: Throwable): ProviderError
}
```

## 2 能力模型（每模型记录）
1 流式 2 图片 3 文件 4 音频 5 工具调用 6 结构化输出
7 上下文长度 8 计费口径 9 服务商限制与使用条款
- !能力缺失=显式 false;禁猜测;UI 按能力置灰并给出原因

## 3 错误归一（ProviderError）
1 AUTH=密钥无效/过期
2 QUOTA=额度/限流
3 NETWORK=超时/断网
4 INPUT=内容不合规/超长
5 SERVER=服务端 5xx
6 UNKNOWN=其他
- !错误文案给用户=中文短句 + 可操作建议;禁回显堆栈与原始 Key

## 4 首批接入顺序
1 批一：OpenAI、Anthropic、Gemini、DeepSeek
2 批二：Qwen、豆包、OpenRouter、OpenAI-compatible 自定义
3 批三：本地模型、更多开放模型

## 5 接入方式区分（UI 必须显式标注）
A 官方 API；B 用户授权的订阅/应用连接；C 用户主动分享的网页内容；D 用户手动导入回答；E 本地模型。
- !页面额度≠API 能力;禁自动转换;禁以破解/Cookie 方式接入无官方 API 的服务
