package com.cvgai.app.data.mock

import com.cvgai.app.R

/** 全部初始内容为测试数据，界面必须显式标注，禁止让用户误认为真实 AI 回答。 */
enum class ProviderStatus { READY, NO_KEY, DISABLED }

data class ProviderItem(
    val id: String,
    val name: String,
    val model: String,
    var status: ProviderStatus,
    var baseUrl: String = "",
    var keyConfigured: Boolean = false
)

data class SessionItem(
    val id: String,
    var title: String,
    var time: String,
    val messages: MutableList<ChatMessage>
)

data class ChatMessage(
    val id: Int,
    val fromUser: Boolean,
    val text: String,
    // 样本消息（Mock 种子与 Mock 回退回复）：只用于界面演示，不得当作真实历史发给 Provider。
    val sample: Boolean = false
)

data class DebateTurn(
    val round: Int,
    val speaker: String,
    val text: String
)

data class ReportSection(
    val title: String,
    val body: String
)

data class Report(
    val chief: String,
    val sections: List<ReportSection>
)

data class CompareItem(
    val text: String,
    val evidence: String,
    val confidence: String
)

data class CompareGroup(
    val title: String,
    val items: List<CompareItem>
)

object MockRepository {

    fun sessions(context: android.content.Context): List<SessionItem> = listOf(
        SessionItem(
            "s1",
            context.getString(R.string.mock_session_1_title),
            context.getString(R.string.mock_session_1_time),
            mutableListOf(
                ChatMessage(1, true, context.getString(R.string.mock_message_user_1), sample = true),
                ChatMessage(2, false, context.getString(R.string.mock_message_ai_1), sample = true)
            )
        ),
        SessionItem(
            "s2",
            context.getString(R.string.mock_session_2_title),
            context.getString(R.string.mock_session_2_time),
            mutableListOf(
                ChatMessage(3, true, context.getString(R.string.mock_message_user_2), sample = true),
                ChatMessage(4, false, context.getString(R.string.mock_message_ai_2), sample = true)
            )
        ),
        SessionItem(
            "s3",
            context.getString(R.string.mock_session_3_title),
            context.getString(R.string.mock_session_3_time),
            mutableListOf()
        )
    )

    fun providers(context: android.content.Context): List<ProviderItem> = listOf(
        ProviderItem(
            "p1",
            context.getString(R.string.mock_provider_1_name),
            context.getString(R.string.mock_provider_1_model),
            ProviderStatus.READY,
            "https://api.deepseek.com/v1",
            true
        ),
        ProviderItem(
            "p2",
            context.getString(R.string.mock_provider_2_name),
            context.getString(R.string.mock_provider_2_model),
            ProviderStatus.NO_KEY,
            "https://api.openai.com/v1",
            false
        ),
        ProviderItem(
            "p3",
            context.getString(R.string.mock_provider_3_name),
            context.getString(R.string.mock_provider_3_model),
            ProviderStatus.DISABLED,
            "http://127.0.0.1:11434/v1",
            true
        )
    )

    fun reply(context: android.content.Context): String = context.getString(R.string.mock_message_ai_reply)

    fun debateTurns(context: android.content.Context): List<DebateTurn> = listOf(
        DebateTurn(
            1,
            context.getString(R.string.mock_turn_1_speaker),
            context.getString(R.string.mock_turn_1_text)
        ),
        DebateTurn(
            1,
            context.getString(R.string.mock_turn_2_speaker),
            context.getString(R.string.mock_turn_2_text)
        ),
        DebateTurn(
            2,
            context.getString(R.string.mock_turn_3_speaker),
            context.getString(R.string.mock_turn_3_text)
        ),
        DebateTurn(
            2,
            context.getString(R.string.mock_turn_4_speaker),
            context.getString(R.string.mock_turn_4_text)
        )
    )

    fun reports(context: android.content.Context): List<Report> = listOf(
        Report(
            context.getString(R.string.mock_report_a_chief),
            listOf(
                ReportSection(
                    context.getString(R.string.mock_report_conclusion),
                    context.getString(R.string.mock_report_a_conclusion)
                ),
                ReportSection(
                    context.getString(R.string.mock_report_risk),
                    context.getString(R.string.mock_report_a_risk)
                )
            )
        ),
        Report(
            context.getString(R.string.mock_report_b_chief),
            listOf(
                ReportSection(
                    context.getString(R.string.mock_report_conclusion),
                    context.getString(R.string.mock_report_b_conclusion)
                ),
                ReportSection(
                    context.getString(R.string.mock_report_risk),
                    context.getString(R.string.mock_report_b_risk)
                )
            )
        )
    )

    fun compareGroups(context: android.content.Context): List<CompareGroup> {
        fun item(textRes: Int, evidenceRes: Int, confidenceRes: Int) = CompareItem(
            context.getString(textRes),
            context.getString(evidenceRes),
            context.getString(confidenceRes)
        )
        return listOf(
            CompareGroup(
                context.getString(R.string.compare_consensus),
                listOf(
                    item(R.string.mock_cmp_consensus_1, R.string.mock_evidence_1, R.string.compare_confidence_high),
                    item(R.string.mock_cmp_consensus_2, R.string.mock_evidence_2, R.string.compare_confidence_high),
                    item(R.string.mock_cmp_consensus_3, R.string.mock_evidence_3, R.string.compare_confidence_mid)
                )
            ),
            CompareGroup(
                context.getString(R.string.compare_unique),
                listOf(
                    item(R.string.mock_cmp_unique_1, R.string.mock_evidence_4, R.string.compare_confidence_mid),
                    item(R.string.mock_cmp_unique_2, R.string.mock_evidence_5, R.string.compare_confidence_low)
                )
            ),
            CompareGroup(
                context.getString(R.string.compare_conflict),
                listOf(
                    item(R.string.mock_cmp_conflict_1, R.string.mock_evidence_6, R.string.compare_confidence_mid),
                    item(R.string.mock_cmp_conflict_2, R.string.mock_evidence_7, R.string.compare_confidence_low)
                )
            ),
            CompareGroup(
                context.getString(R.string.compare_risk),
                listOf(
                    item(R.string.mock_cmp_risk_1, R.string.mock_evidence_8, R.string.compare_confidence_high),
                    item(R.string.mock_cmp_risk_2, R.string.mock_evidence_9, R.string.compare_confidence_mid)
                )
            ),
            CompareGroup(
                context.getString(R.string.compare_unverified),
                listOf(
                    item(R.string.mock_cmp_unverified_1, R.string.mock_evidence_10, R.string.compare_confidence_low),
                    item(R.string.mock_cmp_unverified_2, R.string.mock_evidence_11, R.string.compare_confidence_low)
                )
            )
        )
    }
}

object DebateRules {
    const val MIN_ROUNDS: Int = 2
    const val MAX_ROUNDS: Int = 5
    const val MIN_PARTICIPANTS: Int = 2

    fun canStart(selectedParticipants: Int): Boolean = selectedParticipants >= MIN_PARTICIPANTS

    fun clampRounds(value: Int): Int = value.coerceIn(MIN_ROUNDS, MAX_ROUNDS)
}
