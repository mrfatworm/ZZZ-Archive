/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

@file:OptIn(ExperimentalCoroutinesApi::class)

package feature.redeem.domain

import feature.redeem.data.push.FakePushTopicClient
import feature.setting.data.FakePreferenceRepository
import feature.setting.domain.FakeLanguageUseCase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import utils.Language

class RedeemNotificationUseCaseTest {
    private val preferences = FakePreferenceRepository()
    private val pushClient = FakePushTopicClient()
    private val languageUseCase = FakeLanguageUseCase()
    private val useCase = RedeemNotificationUseCase(preferences, pushClient, languageUseCase, isLive = false)

    @Test
    fun `Topic follows language and variant`() {
        val live = RedeemNotificationUseCase.topicFor(Language.ChineseTraditional, isLive = true)
        val dev = RedeemNotificationUseCase.topicFor(Language.ChineseSimplified, isLive = false)
        assertEquals("redeem_codes_zh", live)
        assertEquals("redeem_codes_zh-cn_dev", dev)
    }

    @Test
    fun `Turning on subscribes to the language topic`() = runTest {
        assertTrue(useCase.setEnabled(true))
        assertEquals(setOf("redeem_codes_en_dev"), pushClient.subscribedTopics)
        assertEquals("redeem_codes_en_dev", preferences.redeemPushTopic.value)
        assertTrue(preferences.redeemNotificationEnabled.value)
    }

    @Test
    fun `Turning off unsubscribes`() = runTest {
        useCase.setEnabled(true)
        assertTrue(useCase.setEnabled(false))
        assertTrue(pushClient.subscribedTopics.isEmpty())
        assertEquals("", preferences.redeemPushTopic.value)
    }

    @Test
    fun `A failed subscribe leaves notifications off`() = runTest {
        pushClient.isError = true
        assertFalse(useCase.setEnabled(true))
        assertFalse(preferences.redeemNotificationEnabled.value)
        assertEquals("", preferences.redeemPushTopic.value)
    }

    @Test
    fun `Sync moves the subscription when the language changed`() = runTest {
        useCase.setEnabled(true)
        languageUseCase.setLanguage(Language.Japanese.code)
        assertTrue(useCase.syncSubscription())
        assertEquals(setOf("redeem_codes_ja_dev"), pushClient.subscribedTopics)
    }

    @Test
    fun `A failed unsubscribe leaves notifications on`() = runTest {
        useCase.setEnabled(true)
        pushClient.isError = true
        assertFalse(useCase.setEnabled(false))
        // Still subscribed, so the bell must still say so.
        assertTrue(preferences.redeemNotificationEnabled.value)
        assertEquals("redeem_codes_en_dev", preferences.redeemPushTopic.value)
    }

    @Test
    fun `Sync retries a language change that failed earlier`() = runTest {
        useCase.setEnabled(true)
        languageUseCase.setLanguage(Language.Japanese.code)
        pushClient.isError = true
        assertFalse(useCase.syncSubscription())
        pushClient.isError = false
        assertTrue(useCase.syncSubscription())
        assertEquals(setOf("redeem_codes_ja_dev"), pushClient.subscribedTopics)
        assertEquals("redeem_codes_ja_dev", preferences.redeemPushTopic.value)
    }

    @Test
    fun `A quick on then off ends unsubscribed`() = runTest {
        pushClient.holdResults = true
        val turnOn = async { useCase.setEnabled(true) }
        val turnOff = async { useCase.setEnabled(false) }
        repeat(2) {
            advanceUntilIdle()
            pushClient.releaseResults()
        }
        assertTrue(turnOn.await())
        assertTrue(turnOff.await())
        assertFalse(preferences.redeemNotificationEnabled.value)
        assertEquals("", preferences.redeemPushTopic.value)
        assertTrue(pushClient.subscribedTopics.isEmpty())
    }

    @Test
    fun `Resubscribe subscribes again even when the topic is stored`() = runTest {
        useCase.setEnabled(true)
        pushClient.calls.clear()
        assertTrue(useCase.resubscribe())
        assertEquals(listOf("subscribe:redeem_codes_en_dev"), pushClient.calls)
    }

    @Test
    fun `Resubscribe does nothing while notifications are off`() = runTest {
        assertTrue(useCase.resubscribe())
        assertTrue(pushClient.calls.isEmpty())
    }
}
