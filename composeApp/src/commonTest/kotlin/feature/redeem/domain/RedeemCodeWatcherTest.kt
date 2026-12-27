/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

@file:OptIn(ExperimentalCoroutinesApi::class)

package feature.redeem.domain

import feature.redeem.data.database.FakeRedeemCodesDao
import feature.redeem.data.push.FakePushTopicClient
import feature.redeem.data.repository.RedeemCodeRepositoryImpl
import feature.setting.data.FakePreferenceRepository
import feature.setting.domain.FakeLanguageUseCase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import network.FakeZzzHttp

@OptIn(ExperimentalTime::class)
class RedeemCodeWatcherTest {
    private val preferences = FakePreferenceRepository()
    private val http = FakeZzzHttp()
    private val now = Instant.parse("2026-12-02T12:00:00+08:00")
    private val redeemCodeUseCase =
        RedeemCodeUseCase(
            RedeemCodeRepositoryImpl(http, FakeRedeemCodesDao(emptyList())),
            preferences,
            now = { now }
        )
    private val watcher =
        RedeemCodeWatcher(
            redeemCodeUseCase,
            RedeemNotificationUseCase(preferences, FakePushTopicClient(), FakeLanguageUseCase(), isLive = false)
        )

    private fun turnNotificationsOn() {
        preferences.redeemNotificationEnabled.value = true
        preferences.redeemPushTopic.value = "redeem_codes_en_dev"
    }

    @Test
    fun `Emits codes not announced before when notifications are on`() = runTest {
        turnNotificationsOn()
        preferences.announcedRedeemCodes.value = setOf("ZZZFOREVER")
        assertEquals(listOf("3BRINGER1202"), watcher.newCodes().first().map { it.code })
        assertEquals(setOf("ZZZFOREVER", "3BRINGER1202"), preferences.announcedRedeemCodes.value)
    }

    @Test
    fun `The first run only records the list`() = runTest {
        turnNotificationsOn()
        assertNull(withTimeoutOrNull(1.hours) { watcher.newCodes().first() })
        assertEquals(setOf("ZZZFOREVER", "3BRINGER1202"), preferences.announcedRedeemCodes.value)
    }

    @Test
    fun `With notifications off nothing is emitted but codes are still recorded`() = runTest {
        preferences.announcedRedeemCodes.value = emptySet()
        assertNull(withTimeoutOrNull(1.hours) { watcher.newCodes().first() })
        assertEquals(setOf("ZZZFOREVER", "3BRINGER1202"), preferences.announcedRedeemCodes.value)
    }

    @Test
    fun `A failed fetch records nothing so a later one does not announce the whole list`() = runTest {
        turnNotificationsOn()
        http.setError(true)
        val emitted = backgroundScope.async { watcher.newCodes(interval = 30.minutes).first() }
        advanceTimeBy(1.minutes)
        assertNull(preferences.announcedRedeemCodes.value)
        http.setError(false)
        advanceTimeBy(30.minutes)
        assertEquals(setOf("ZZZFOREVER", "3BRINGER1202"), preferences.announcedRedeemCodes.value)
        assertFalse(emitted.isCompleted)
    }
}
