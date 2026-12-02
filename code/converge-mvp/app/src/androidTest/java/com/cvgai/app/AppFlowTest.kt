package com.cvgai.app

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cvgai.app.core.a11y.TestTags
import org.junit.After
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
        composeRule.onNodeWithText(text(labelRes)).performClick()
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
        composeRule.onNodeWithText(context.getString(R.string.mock_message_user_echo, "离线可用吗"))
            .assertExists()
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
