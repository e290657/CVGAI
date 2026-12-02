package com.cvgai.app.data.mock

import androidx.annotation.StringRes
import com.cvgai.app.R

/** 全部内容为测试数据，界面必须显式标注，禁止让用户误认为真实 AI 回答。 */
enum class ProviderStatus { READY, NO_KEY, DISABLED }

data class ProviderItem(
    val id: String,
    @StringRes val nameRes: Int,
    @StringRes val modelRes: Int,
    val status: ProviderStatus
)

data class SessionItem(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val timeRes: Int,
    val messageCount: Int
)

data class ChatMessage(
    val id: Int,
    val fromUser: Boolean,
    @StringRes val textRes: Int,
    val arg: String? = null
)

data class DebateTurn(
    val round: Int,
    @StringRes val speakerRes: Int,
    @StringRes val textRes: Int
)

data class ReportSection(
    @StringRes val titleRes: Int,
    @StringRes val bodyRes: Int
)

data class Report(
    @StringRes val chiefRes: Int,
    val sections: List<ReportSection>
)

data class CompareGroup(
    @StringRes val titleRes: Int,
    val items: List<Int>
)

object MockRepository {

    val sessions: List<SessionItem> = listOf(
        SessionItem("s1", R.string.mock_session_1_title, R.string.mock_session_1_time, 12),
        SessionItem("s2", R.string.mock_session_2_title, R.string.mock_session_2_time, 8),
        SessionItem("s3", R.string.mock_session_3_title, R.string.mock_session_3_time, 5)
    )

    val providers: List<ProviderItem> = listOf(
        ProviderItem("p1", R.string.mock_provider_1_name, R.string.mock_provider_1_model, ProviderStatus.READY),
        ProviderItem("p2", R.string.mock_provider_2_name, R.string.mock_provider_2_model, ProviderStatus.NO_KEY),
        ProviderItem("p3", R.string.mock_provider_3_name, R.string.mock_provider_3_model, ProviderStatus.DISABLED)
    )

    val initialMessages: List<ChatMessage> = listOf(
        ChatMessage(1, true, R.string.mock_message_user_1),
        ChatMessage(2, false, R.string.mock_message_ai_1),
        ChatMessage(3, true, R.string.mock_message_user_2),
        ChatMessage(4, false, R.string.mock_message_ai_2)
    )

    val replyRes: Int = R.string.mock_message_ai_reply

    val debateTurns: List<DebateTurn> = listOf(
        DebateTurn(1, R.string.mock_turn_1_speaker, R.string.mock_turn_1_text),
        DebateTurn(1, R.string.mock_turn_2_speaker, R.string.mock_turn_2_text),
        DebateTurn(2, R.string.mock_turn_3_speaker, R.string.mock_turn_3_text),
        DebateTurn(2, R.string.mock_turn_4_speaker, R.string.mock_turn_4_text)
    )

    val reports: List<Report> = listOf(
        Report(
            R.string.mock_report_a_chief,
            listOf(
                ReportSection(R.string.mock_report_conclusion, R.string.mock_report_a_conclusion),
                ReportSection(R.string.mock_report_risk, R.string.mock_report_a_risk)
            )
        ),
        Report(
            R.string.mock_report_b_chief,
            listOf(
                ReportSection(R.string.mock_report_conclusion, R.string.mock_report_b_conclusion),
                ReportSection(R.string.mock_report_risk, R.string.mock_report_b_risk)
            )
        )
    )

    val compareGroups: List<CompareGroup> = listOf(
        CompareGroup(
            R.string.compare_consensus,
            listOf(
                R.string.mock_cmp_consensus_1,
                R.string.mock_cmp_consensus_2,
                R.string.mock_cmp_consensus_3
            )
        ),
        CompareGroup(
            R.string.compare_unique,
            listOf(R.string.mock_cmp_unique_1, R.string.mock_cmp_unique_2)
        ),
        CompareGroup(
            R.string.compare_conflict,
            listOf(R.string.mock_cmp_conflict_1, R.string.mock_cmp_conflict_2)
        ),
        CompareGroup(
            R.string.compare_risk,
            listOf(R.string.mock_cmp_risk_1, R.string.mock_cmp_risk_2)
        ),
        CompareGroup(
            R.string.compare_unverified,
            listOf(R.string.mock_cmp_unverified_1, R.string.mock_cmp_unverified_2)
        )
    )
}

object DebateRules {
    const val MIN_ROUNDS: Int = 2
    const val MAX_ROUNDS: Int = 5
    const val MIN_PARTICIPANTS: Int = 2

    fun canStart(selectedParticipants: Int): Boolean = selectedParticipants >= MIN_PARTICIPANTS

    fun clampRounds(value: Int): Int = value.coerceIn(MIN_ROUNDS, MAX_ROUNDS)
}
