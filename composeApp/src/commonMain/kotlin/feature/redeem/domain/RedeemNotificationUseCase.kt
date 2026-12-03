/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.redeem.domain

import com.mrfatworm.zzzarchive.ZzzConfig
import feature.redeem.data.push.PushTopicClient
import feature.redeem.data.push.awaitSubscribe
import feature.redeem.data.push.awaitUnsubscribe
import feature.setting.data.PreferencesRepository
import feature.setting.domain.LanguageUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import utils.Language

/**
 * Keeps the device subscribed to exactly one redeem-code push topic while notifications are on:
 * the one for the app's language and build variant. The Asset repo's workflow sends one message
 * per topic, each already in that language, so no translation happens on the device.
 */
class RedeemNotificationUseCase(
    private val preferencesRepository: PreferencesRepository,
    private val pushTopicClient: PushTopicClient,
    private val languageUseCase: LanguageUseCase,
    private val isLive: Boolean = ZzzConfig.IS_LIVE
) {
    /**
     * Every change to the subscription runs under this lock. Each one reads the stored topic, waits
     * on the network, then writes it back, so two at once (a quick on-off on the bell, or the bell
     * racing the launch sync or a token refresh) would leave the stored topic wrong.
     */
    private val mutex = Mutex()

    fun isEnabled(): Flow<Boolean> = preferencesRepository.getRedeemNotificationEnabled()

    /**
     * False when the topic change failed. The preference is then put back as it was, in either
     * direction, so the bell always shows what the device is really subscribed to.
     */
    suspend fun setEnabled(enabled: Boolean): Boolean = mutex.withLock {
        val previous = preferencesRepository.getRedeemNotificationEnabled().first()
        preferencesRepository.setRedeemNotificationEnabled(enabled)
        val synced = sync(force = false)
        if (!synced) preferencesRepository.setRedeemNotificationEnabled(previous)
        synced
    }

    /**
     * Moves the subscription to where the preference and language say it should be. Safe to call
     * on every launch: it does nothing once in place, and retries a change that failed offline.
     */
    suspend fun syncSubscription(): Boolean = mutex.withLock { sync(force = false) }

    /**
     * Subscribes again even when the stored topic already matches. Topics belong to the push token,
     * so the platform calls this whenever it hands out a new one.
     */
    suspend fun resubscribe(): Boolean = mutex.withLock { sync(force = true) }

    private suspend fun sync(force: Boolean): Boolean {
        val desired =
            if (preferencesRepository.getRedeemNotificationEnabled().first()) {
                topicFor(languageUseCase.getLanguage().first(), isLive)
            } else {
                ""
            }
        val current = preferencesRepository.getRedeemPushTopic().first()
        if (current == desired && !force) return true
        if (current.isNotEmpty() && current != desired) {
            if (!pushTopicClient.awaitUnsubscribe(current)) return false
            preferencesRepository.setRedeemPushTopic("")
        }
        if (desired.isNotEmpty()) {
            if (!pushTopicClient.awaitSubscribe(desired)) return false
            preferencesRepository.setRedeemPushTopic(desired)
        }
        return true
    }

    companion object {
        /** Must match the topics the Asset repo's notify workflow sends to. */
        fun topicFor(
            language: Language,
            isLive: Boolean
        ): String = "redeem_codes_${language.code}" + if (isLive) "" else "_dev"
    }
}
