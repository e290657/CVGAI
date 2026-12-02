package com.cvgai.app

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cvgai.app.core.a11y.TestTags
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppFlowTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>
    private val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun text(@StringRes id: Int): String = context.getString(id)

    @Before
    fun setUp() {
        context.getSharedPreferences("cvgai_settings", Context.MODE_PRIVATE)
            .edit().clear().commit()
        com.cvgai.app.data.local.AppDatabase.resetForTest()
        context.deleteDatabase("cvgai.db")
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun tearDown() {
        scenario.close()
    }

    private fun assertPage(@StringRes titleRes: Int) {
        composeRule.onNodeWithTag(TestTags.PAGE_TITLE).assertTextEquals(text(titleRes))
    }

    private fun click(@StringRes labelRes: Int) {
        // 首次启动/页面切换时元素可能延迟出现，重试消除偶发失败。
        val label = text(labelRes)
        var lastError: AssertionError? = null
        repeat(20) {
            try {
                composeRule.onAllNodesWithText(label)[0].performClick()
                composeRule.waitForIdle()
                return
            } catch (e: AssertionError) {
                lastError = e
                composeRule.waitForIdle()
                Thread.sleep(100)
            }
        }
        throw lastError!!
    }

    private fun back() = click(R.string.common_back)

    @Test
    fun onboardingLeadsToWorkbench() {
        assertPage(R.string.onboarding_title)
        click(R.string.onboarding_start)
        assertPage(R.string.workbench_title)
    }

    @Test
    fun allNinePagesAreReachable() {
        click(R.string.onboarding_start)
        assertPage(R.string.workbench_title)

        click(R.string.workbench_open_providers)
        assertPage(R.string.providers_title)
        back()

        click(R.string.workbench_open_debate)
        assertPage(R.string.debate_setup_title)
        click(R.string.debate_start)
        assertPage(R.string.debate_run_title)
        click(R.string.debate_run_report)
        assertPage(R.string.report_title)
        back()
        back()
        back()

        assertPage(R.string.workbench_title)

        click(R.string.workbench_open_compare)
        assertPage(R.string.compare_title)
        back()

        click(R.string.workbench_open_reports)
        assertPage(R.string.report_title)
        back()

        click(R.string.workbench_open_settings)
        assertPage(R.string.settings_title)
        back()

        click(R.string.workbench_new_task)
        assertPage(R.string.workspace_title)
        back()

        assertPage(R.string.workbench_title)
    }

    @Test
    fun everyClickableNodeHasALabel() {
        click(R.string.onboarding_start)
        auditCurrentPage()

        click(R.string.workbench_open_providers)
        auditCurrentPage()
        back()

        click(R.string.workbench_open_debate)
        auditCurrentPage()
        click(R.string.debate_start)
        auditCurrentPage()
        click(R.string.debate_run_report)
        auditCurrentPage()
        back()
        back()
        back()

        click(R.string.workbench_open_compare)
        auditCurrentPage()
        back()

        click(R.string.workbench_open_settings)
        auditCurrentPage()
        back()

        click(R.string.workbench_new_task)
        auditCurrentPage()
        back()
    }

    @Test
    fun chatSendAddsSampleMessage() {
        click(R.string.onboarding_start)
        click(R.string.workbench_new_task)
        composeRule.onNodeWithTag(TestTags.CHAT_INPUT).performTextInput("离线可用吗")
        click(R.string.workspace_send)
        assertTrue(
            composeRule.onAllNodesWithText("离线可用吗").fetchSemanticsNodes().isNotEmpty()
        )
    }

    @Test
    fun chatImeActionSendsMessage() {
        // 无障碍反馈：输入框回车无反应。此用例锁定 IME 发送动作可用。
        click(R.string.onboarding_start)
        click(R.string.workbench_new_task)
        composeRule.onNodeWithTag(TestTags.CHAT_INPUT).performTextInput("回车发送测试")
        composeRule.onNodeWithTag(TestTags.CHAT_INPUT).performImeAction()
        assertTrue(
            composeRule.onAllNodesWithText("回车发送测试").fetchSemanticsNodes().isNotEmpty()
        )
    }

    @Test
    fun oneEnterAddsExactlyOneUserMessage() {
        // 防止 IME 发送与物理回车两条链路重复发送（复审 P2-1）。
        click(R.string.onboarding_start)
        click(R.string.workbench_new_task)
        composeRule.onNodeWithTag(TestTags.CHAT_INPUT).performTextInput("只应一条")
        composeRule.onNodeWithTag(TestTags.CHAT_INPUT).performImeAction()
        composeRule.waitForIdle()
        assertEquals(
            "一次发送只能新增一条用户消息",
            1,
            composeRule.onAllNodesWithText("只应一条").fetchSemanticsNodes().size
        )
    }

    @Test
    fun sendButtonIsFocusableEvenWhenDraftEmpty() {
        // 无障碍反馈：tab 切换不到发送按钮。禁用态按钮 focusable=false 会被读屏跳过。
        click(R.string.onboarding_start)
        click(R.string.workbench_new_task)
        val sendLabel = text(R.string.workspace_send)
        val nodes = composeRule.onAllNodesWithText(sendLabel).fetchSemanticsNodes()
        assertTrue("发送按钮应存在且可聚焦（草稿为空时也要能被 tab 到）", nodes.isNotEmpty())
        assertTrue(
            "发送按钮不能是 disabled 禁用态，否则读屏 tab 会跳过",
            nodes.any { it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Disabled) == null }
        )
    }

    @Test
    fun sessionCanBeCreatedAndDeleted() {
        click(R.string.onboarding_start)
        click(R.string.workbench_new_task)
        click(R.string.session_new)
        composeRule.onAllNodes(hasSetTextAction())[0].performTextInput("M2测试会话")
        click(R.string.common_confirm)
        assertTrue(
            composeRule.onAllNodesWithText("M2测试会话").fetchSemanticsNodes().isNotEmpty()
        )
        click(R.string.session_delete)
        click(R.string.common_confirm)
    }


    @Test
    fun debateRoundsAndReportGenerationWork() {
        click(R.string.onboarding_start)
        click(R.string.workbench_open_debate)
        click(R.string.debate_start)
        assertPage(R.string.debate_run_title)
        click(R.string.debate_next_round)
        click(R.string.debate_run_report)
        assertPage(R.string.report_title)
        assertTrue(
            composeRule.onAllNodesWithText(text(R.string.mock_report_a_chief))
                .fetchSemanticsNodes().isNotEmpty()
        )
    }


    @Test
    fun sessionPersistsAfterActivityRecreate() {
        click(R.string.onboarding_start)
        click(R.string.workbench_new_task)
        click(R.string.session_new)
        val dialogFields = composeRule.onAllNodes(hasSetTextAction())
        dialogFields[dialogFields.fetchSemanticsNodes().size - 1].performTextInput("持久化会话")
        click(R.string.common_confirm)
        Thread.sleep(1000)
        val db = context.openOrCreateDatabase("cvgai.db", Context.MODE_PRIVATE, null)
        val cursor = db.rawQuery("select count(*) from session", null)
        cursor.moveToFirst()
        val rowCount = cursor.getInt(0)
        cursor.close()
        db.close()
        assertTrue("session row count=$rowCount", rowCount == 4)
        composeRule.onNodeWithTag(TestTags.CHAT_INPUT).performTextClearance()
        composeRule.onNodeWithTag(TestTags.CHAT_INPUT).performTextInput("持久化消息")
        click(R.string.workspace_send)
        Thread.sleep(1500)
        composeRule.waitForIdle()
        scenario.recreate()
        composeRule.waitForIdle()
        assertTrue(
            composeRule.onAllNodesWithText("持久化会话").fetchSemanticsNodes().isNotEmpty()
        )
    }

    @Test
    fun largestFontKeepsTitleReadable() {
        click(R.string.onboarding_start)
        click(R.string.workbench_open_settings)
        click(R.string.settings_font_huge)
        assertPage(R.string.settings_title)
        assertTrue(
            composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes().isNotEmpty()
        )
    }

    private fun auditCurrentPage() {
        val nodes = composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        assertTrue("no clickable nodes on current page", nodes.isNotEmpty())
        nodes.forEach { node ->
            val label = node.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ")
                ?: node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ")
                ?: ""
            assertTrue("clickable node without label: $node", label.isNotBlank())
        }
    }
}
