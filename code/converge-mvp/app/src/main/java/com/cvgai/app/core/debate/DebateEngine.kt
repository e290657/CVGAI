package com.cvgai.app.core.debate

/** M6 多模型讨论引擎：纯 Kotlin，网络通过 DebateSender 注入，便于 JVM 单测。 */

data class DebateParticipant(
    val id: String,
    val name: String,
    val model: String
)

data class DebateMessage(val role: String, val content: String)

data class DebateTurnResult(
    val round: Int,
    val speakerId: String,
    val speaker: String,
    val text: String,
    val isQuestion: Boolean
)

data class IndependentReport(
    val participantId: String,
    val participantName: String,
    val model: String,
    val conclusion: String,
    val evidence: List<String>,
    val confidence: String
)

data class DiscussionResult(
    val turns: List<DebateTurnResult>,
    val reports: List<IndependentReport>
)

/** 发送函数：参与者 ID + 模型 + 上下文消息 -> 回复文本。失败请抛异常。 */
fun interface DebateSender {
    suspend fun send(participantId: String, model: String, messages: List<DebateMessage>): String
}

/**
 * 两模型参与同一任务：首轮各自开场，后续轮交叉质疑，最后各自出独立报告。
 * 报告不共享对方结论，保证"独立"语义。
 */
class DebateEngine(private val sender: DebateSender) {

    suspend fun discuss(
        topic: String,
        rounds: Int,
        participants: List<DebateParticipant>,
        onTurn: (DebateTurnResult) -> Unit = {}
    ): DiscussionResult {
        require(participants.size >= 2) { "at least two models required" }
        require(rounds >= 1) { "rounds must be positive" }

        val turns = mutableListOf<DebateTurnResult>()
        val transcripts = mutableMapOf<String, MutableList<String>>()

        fun record(turn: DebateTurnResult) {
            turns += turn
            transcripts.getOrPut(turn.speakerId) { mutableListOf() } += turn.text
            onTurn(turn)
        }

        // 第 1 轮：各自开场，不参考对方
        participants.forEach { p ->
            val prompt = "Task: $topic. Give your opening view and the basis for it."
            val text = sender.send(p.id, p.model, listOf(
                DebateMessage("system", "You are one participant in a multi-model discussion."),
                DebateMessage("user", prompt)
            ))
            record(DebateTurnResult(1, p.id, p.name, text, false))
        }

        // 第 2..N 轮：交叉质疑，引用对方上一轮发言
        for (round in 2..rounds) {
            participants.forEachIndexed { index, p ->
                val other = participants[(index + 1) % participants.size]
                val otherLast = turns.lastOrNull {
                    it.round == round - 1 && it.speakerId == other.id
                }?.text.orEmpty()
                val prompt = "Task: $topic. Round $round. Challenge or extend ${other.name}'s view: $otherLast"
                val text = sender.send(p.id, p.model, listOf(
                    DebateMessage("system", "You challenge other models with reasons."),
                    DebateMessage("user", prompt)
                ))
                record(DebateTurnResult(round, p.id, p.name, text, true))
            }
        }

        // 独立报告：每个模型只基于自己的判断
        val reports = participants.map { p ->
            val prompt = "Task: $topic. Write your independent report: conclusion, key evidence, your stance."
            val text = sender.send(p.id, p.model, listOf(
                DebateMessage("system", "You write an independent report based only on your own judgment."),
                DebateMessage("user", prompt)
            ))
            IndependentReport(
                participantId = p.id,
                participantName = p.name,
                model = p.model,
                conclusion = text,
                evidence = transcripts[p.id].orEmpty().take(3),
                confidence = "MEDIUM"
            )
        }
        return DiscussionResult(turns, reports)
    }
}
