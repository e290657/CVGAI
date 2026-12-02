package com.cvgai.app.core.bridge

import android.content.Context
import android.content.Intent
import com.cvgai.app.core.debate.DebateEngine
import com.cvgai.app.core.debate.DebateSender
import com.cvgai.app.core.debate.IndependentReport

/**
 * M7 Bridge 管理器：校验调用方、执行任务、广播结果。
 * 执行器可注入：App 内接真实讨论；测试用本地假执行器，保证可重复。
 */
object BridgeManager {

    data class Result(
        val ok: Boolean,
        val reportCount: Int = 0,
        val summary: String = "",
        val error: String = ""
    )

    var lastResult: Result? = null
        private set
    var lastCaller: String? = null
        private set

    private var executor: suspend (String, Int) -> List<IndependentReport> = ::localExecutor

    fun setExecutor(value: suspend (String, Int) -> List<IndependentReport>) {
        executor = value
    }

    /** 仅用于测试隔离：清空最近一次结果。 */
    fun clearForTest() {
        lastResult = null
        lastCaller = null
    }

    /**
     * @param enforceTrust false 用于广播接收器：上游已通过 UID 反查确认 caller 可信，跳过重复包名校验。
     */
    suspend fun submit(
        context: Context,
        topic: String,
        rounds: Int,
        caller: String,
        enforceTrust: Boolean = true
    ): Result {
        if (enforceTrust && !BridgeContract.isTrustedCaller(context, caller)) {
            lastCaller = caller
            lastResult = Result(false, error = "unauthorized caller: $caller")
            return lastResult!!
        }
        if (topic.isBlank()) {
            return finish(context, caller, Result(false, error = "empty topic"))
        }
        return try {
            val reports = executor(topic.trim(), rounds.coerceIn(1, 5))
            val summary = reports.joinToString(" | ") { it.conclusion.take(80) }
            finish(context, caller, Result(true, reports.size, summary))
        } catch (e: Exception) {
            finish(context, caller, Result(false, error = e.message ?: "unknown"))
        }
    }

    /** 身份真实但声明不一致时的拒绝：只回投给真实调用方，不执行任务。 */
    fun reject(context: Context, caller: String, reason: String): Result {
        if (BridgeContract.isTrustedCaller(context, caller)) {
            return finish(context, caller, Result(false, error = reason))
        }
        // caller 不可信：完全忽略，不回应。
        return Result(false, error = reason)
    }

    private fun finish(context: Context, caller: String, result: Result): Result {
        lastResult = result
        lastCaller = caller
        val intent = Intent(BridgeContract.ACTION_RESULT)
            .setPackage(caller)
            .putExtra(BridgeContract.EXTRA_OK, result.ok)
            .putExtra(BridgeContract.EXTRA_REPORT_COUNT, result.reportCount)
            .putExtra(BridgeContract.EXTRA_SUMMARY, result.summary)
            .putExtra(BridgeContract.EXTRA_ERROR, result.error)
        context.sendBroadcast(intent)
        return result
    }

    /** 默认本地执行器：用 DebateEngine + 假 sender 产出两份独立报告。 */
    private suspend fun localExecutor(topic: String, rounds: Int): List<IndependentReport> {
        val sender = DebateSender { _, model, _ -> "[$model] bridge report for: $topic (rounds=$rounds)" }
        return DebateEngine(sender).discuss(topic, rounds, listOf(
            com.cvgai.app.core.debate.DebateParticipant("bridge-a", "Bridge A", "bridge-model-a"),
            com.cvgai.app.core.debate.DebateParticipant("bridge-b", "Bridge B", "bridge-model-b")
        )).reports
    }
}



