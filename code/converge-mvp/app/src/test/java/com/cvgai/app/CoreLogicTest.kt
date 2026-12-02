package com.cvgai.app

import com.cvgai.app.core.i18n.LocalePolicy
import com.cvgai.app.data.mock.DebateRules
import com.cvgai.app.data.mock.MockRepository
import com.cvgai.app.data.mock.ProviderStatus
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

class MockRepositoryTest {

    @Test
    fun sessionsArePresent() {
        assertEquals(3, MockRepository.sessions.size)
        assertTrue(MockRepository.sessions.all { it.messageCount > 0 })
    }

    @Test
    fun providersCoverThreeStates() {
        assertEquals(3, MockRepository.providers.size)
        assertEquals(
            setOf(ProviderStatus.READY, ProviderStatus.NO_KEY, ProviderStatus.DISABLED),
            MockRepository.providers.map { it.status }.toSet()
        )
    }

    @Test
    fun reportsHaveSections() {
        assertEquals(2, MockRepository.reports.size)
        assertTrue(MockRepository.reports.all { it.sections.isNotEmpty() })
    }

    @Test
    fun compareCoversFiveGroups() {
        assertEquals(5, MockRepository.compareGroups.size)
        assertTrue(MockRepository.compareGroups.all { it.items.isNotEmpty() })
    }

    @Test
    fun debateHasTwoRounds() {
        assertEquals(setOf(1, 2), MockRepository.debateTurns.map { it.round }.toSet())
    }
}
