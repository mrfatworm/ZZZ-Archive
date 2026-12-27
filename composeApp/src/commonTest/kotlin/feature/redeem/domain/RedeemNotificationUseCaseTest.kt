/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

@file:OptIn(ExperimentalCoroutinesApi::class)

package feature.redeem.domain

import feature.redeem.data.push.FakePushTopicClient
import feature.redeem.data.push.PUSH_TOPIC_TIMEOUT
import feature.setting.data.FakePreferenceRepository
import feature.setting.domain.FakeLanguageUseCase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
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
            runCurrent()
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

    @Test
    fun `Notifications only count as on once the subscribe went through`() = runTest {
        pushClient.holdResults = true
        val turnOn = async { useCase.setEnabled(true) }
        runCurrent()
        assertTrue(useCase.isChanging.value)
        assertFalse(useCase.isEnabled().first())

        pushClient.releaseResults()
        assertTrue(turnOn.await())
        assertFalse(useCase.isChanging.value)
        assertTrue(useCase.isEnabled().first())
    }

    @Test
    fun `Leaving the screen while it waits still turns notifications on`() = runTest {
        pushClient.holdResults = true
        val turnOn = launch { useCase.setEnabled(true) }
        runCurrent()
        turnOn.cancel()
        pushClient.releaseResults()
        turnOn.join()
        assertTrue(useCase.isEnabled().first())
        assertFalse(useCase.isChanging.value)
    }

    @Test
    fun `A subscribe that never answers times out and stays off`() = runTest {
        pushClient.holdResults = true
        assertFalse(useCase.setEnabled(true))
        assertFalse(useCase.isEnabled().first())
        assertFalse(useCase.isChanging.value)
        assertFalse(preferences.redeemNotificationEnabled.value)
    }

    @Test
    fun `A subscribe that lands after the timeout is undone by the next sync`() = runTest {
        pushClient.holdResults = true
        useCase.setEnabled(true)
        pushClient.releaseResults()
        assertEquals(setOf("redeem_codes_en_dev"), pushClient.subscribedTopics)

        pushClient.holdResults = false
        assertTrue(useCase.syncSubscription())
        assertTrue(pushClient.subscribedTopics.isEmpty())
        assertEquals("", preferences.unsettledRedeemPushTopic.value)
    }

    @Test
    fun `An unsubscribe that lands after the timeout is undone by the next sync`() = runTest {
        useCase.setEnabled(true)
        pushClient.holdResults = true
        assertFalse(useCase.setEnabled(false))
        assertTrue(useCase.isEnabled().first())
        pushClient.releaseResults()
        assertTrue(pushClient.subscribedTopics.isEmpty())

        pushClient.holdResults = false
        assertTrue(useCase.syncSubscription())
        assertEquals(setOf("redeem_codes_en_dev"), pushClient.subscribedTopics)
    }

    @Test
    fun `A language change after a timeout leaves only the new topic`() = runTest {
        pushClient.holdResults = true
        useCase.setEnabled(true)
        pushClient.releaseResults()
        pushClient.holdResults = false

        languageUseCase.setLanguage(Language.Japanese.code)
        assertTrue(useCase.setEnabled(true))
        assertEquals(setOf("redeem_codes_ja_dev"), pushClient.subscribedTopics)
    }

    @Test
    fun `A stored on that never subscribed shows as off until sync completes it`() = runTest {
        // What 1.8.0 left behind when its subscribe hung: the preference was written up front.
        preferences.redeemNotificationEnabled.value = true
        assertFalse(useCase.isEnabled().first())
        assertTrue(useCase.syncSubscription())
        assertTrue(useCase.isEnabled().first())
    }

    @Test
    fun `A hung launch sync does not block the bell for good`() = runTest {
        preferences.redeemNotificationEnabled.value = true
        pushClient.holdResults = true
        val started = testTimeSource.markNow()
        val launchSync = async { useCase.syncSubscription() }
        val turnOn = async { useCase.setEnabled(true) }
        assertFalse(launchSync.await())
        assertFalse(turnOn.await())
        assertEquals(PUSH_TOPIC_TIMEOUT * 2, started.elapsedNow())
    }

    @Test
    fun `Asks once unless the user already decided`() = runTest {
        assertTrue(useCase.shouldAsk().first())
        useCase.markAsked()
        assertFalse(useCase.shouldAsk().first())
    }

    @Test
    fun `Does not ask someone who has them on or turned them off`() = runTest {
        preferences.redeemNotificationEnabled.value = true
        assertFalse(useCase.shouldAsk().first())
        useCase.setEnabled(false)
        assertFalse(useCase.shouldAsk().first())
    }
}
