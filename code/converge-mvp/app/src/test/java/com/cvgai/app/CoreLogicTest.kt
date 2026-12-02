package com.cvgai.app

import com.cvgai.app.core.i18n.LocalePolicy
import com.cvgai.app.data.mock.ChatMessage
import com.cvgai.app.data.mock.CompareItem
import com.cvgai.app.data.mock.DebateRules
import com.cvgai.app.data.mock.DebateTurn
import com.cvgai.app.data.mock.ProviderStatus
import com.cvgai.app.data.mock.Report
import com.cvgai.app.data.mock.ReportSection
import com.cvgai.app.data.mock.SessionItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalePolicyTest {

    @Test
    fun systemLocaleIsNull() {
        assertNull(LocalePolicy.normalize(null))
        assertNull(LocalePolicy.normalize(""))
        assertNull(LocalePolicy.normalize("   "))
    }

    @Test
    fun chineseVariantsNormalize() {
        assertEquals(LocalePolicy.TAG_ZH, LocalePolicy.normalize("zh"))
        assertEquals(LocalePolicy.TAG_ZH, LocalePolicy.normalize("zh-Hans-CN"))
    }

    @Test
    fun englishVariantsNormalize() {
        assertEquals(LocalePolicy.TAG_EN, LocalePolicy.normalize("en"))
        assertEquals(LocalePolicy.TAG_EN, LocalePolicy.normalize("en-US"))
    }

    @Test
    fun unsupportedFallsBackToSystem() {
        assertNull(LocalePolicy.normalize("fr-FR"))
    }

    @Test
    fun supportedListHasThreeEntries() {
        assertEquals(3, LocalePolicy.supportedTags.size)
    }
}

class DebateRulesTest {

    @Test
    fun needsTwoParticipants() {
        assertFalse(DebateRules.canStart(0))
        assertFalse(DebateRules.canStart(1))
        assertTrue(DebateRules.canStart(2))
    }

    @Test
    fun roundsAreClamped() {
        assertEquals(DebateRules.MIN_ROUNDS, DebateRules.clampRounds(0))
        assertEquals(3, DebateRules.clampRounds(3))
        assertEquals(DebateRules.MAX_ROUNDS, DebateRules.clampRounds(99))
    }
}

class MockDataContractTest {

    @Test
    fun sessionCarriesOwnMessages() {
        val session = SessionItem("s1", "title", "time", mutableListOf(ChatMessage(1, true, "hello")))
        assertEquals(1, session.messages.size)
        assertEquals("hello", session.messages.first().text)
    }

    @Test
    fun providerStatusesAreDistinct() {
        assertEquals(3, ProviderStatus.values().size)
    }

    @Test
    fun reportHasSections() {
        val report = Report("chief", listOf(ReportSection("title", "body")))
        assertTrue(report.sections.isNotEmpty())
    }

    @Test
    fun compareItemCarriesEvidence() {
        val item = CompareItem("claim", "evidence", "confidence")
        assertEquals("evidence", item.evidence)
    }

    @Test
    fun debateTurnRoundIsTracked() {
        val turn = DebateTurn(2, "speaker", "text")
        assertEquals(2, turn.round)
    }
}
