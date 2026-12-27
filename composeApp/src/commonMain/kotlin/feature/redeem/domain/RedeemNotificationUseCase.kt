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
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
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

    private val _isChanging = MutableStateFlow(false)

    /** True while a change the user asked for waits on the network. */
    val isChanging = _isChanging.asStateFlow()

    /**
     * Whether the device is really subscribed, not just whether the user wants it to be: a stored
     * "on" whose subscribe never went through counts as off until [syncSubscription] completes it.
     */
    fun isEnabled(): Flow<Boolean> = combine(
        preferencesRepository.getRedeemNotificationEnabled(),
        preferencesRepository.getRedeemPushTopic()
    ) { enabled, topic -> enabled && topic.isNotEmpty() }.distinctUntilChanged()

    /** Whether to offer notifications at launch: once per install, unless the user already decided. */
    fun shouldAsk(): Flow<Boolean> = combine(
        preferencesRepository.getRedeemNotificationAsked(),
        preferencesRepository.getRedeemNotificationEnabled()
    ) { asked, enabled -> !asked && !enabled }.distinctUntilChanged()

    suspend fun markAsked() = preferencesRepository.setRedeemNotificationAsked(true)

    /**
     * False when the topic change failed or timed out. The preference is only written once the
     * change went through, so the bell never claims something the device is not subscribed to.
     *
     * Runs to the end even if the caller goes away, such as a screen the user leaves while it waits:
     * nothing would retry a half-done change, as the preference is not written yet. The wait is
     * bounded by the push client's timeout.
     */
    suspend fun setEnabled(enabled: Boolean): Boolean = withContext(NonCancellable) {
        _isChanging.value = true
        try {
            markAsked()
            mutex.withLock {
                val synced = sync(enabled = enabled, force = false)
                if (synced) preferencesRepository.setRedeemNotificationEnabled(enabled)
                synced
            }
        } finally {
            _isChanging.value = false
        }
    }

    /**
     * Moves the subscription to where the preference and language say it should be. Safe to call
     * on every launch: it does nothing once in place, and retries a change that failed offline.
     */
    suspend fun syncSubscription(): Boolean = mutex.withLock { sync(enabled = isWanted(), force = false) }

    /**
     * Subscribes again even when the stored topic already matches. Topics belong to the push token,
     * so the platform calls this whenever it hands out a new one.
     */
    suspend fun resubscribe(): Boolean = mutex.withLock { sync(enabled = isWanted(), force = true) }

    private suspend fun isWanted(): Boolean = preferencesRepository.getRedeemNotificationEnabled().first()

    /**
     * Each topic is recorded as unsettled before the platform is asked to change it, and cleared
     * once the result is in. A change that timed out, or that the app was killed in the middle of,
     * may still land later, so the next sync settles that topic instead of trusting the stored one.
     */
    private suspend fun sync(
        enabled: Boolean,
        force: Boolean
    ): Boolean {
        val desired = if (enabled) topicFor(languageUseCase.getLanguage().first(), isLive) else ""
        val current = preferencesRepository.getRedeemPushTopic().first()
        val unsettled = preferencesRepository.getUnsettledRedeemPushTopic().first()
        if (current == desired && unsettled.isEmpty() && !force) return true
        // Never two different ones: a topic is only subscribed to after the last one is gone.
        val leftover = current.ifEmpty { unsettled }
        if (leftover.isNotEmpty() && leftover != desired) {
            preferencesRepository.setUnsettledRedeemPushTopic(leftover)
            if (!pushTopicClient.awaitUnsubscribe(leftover)) return false
            preferencesRepository.setRedeemPushTopic("")
            preferencesRepository.setUnsettledRedeemPushTopic("")
        }
        if (desired.isNotEmpty()) {
            preferencesRepository.setUnsettledRedeemPushTopic(desired)
            if (!pushTopicClient.awaitSubscribe(desired)) return false
            preferencesRepository.setRedeemPushTopic(desired)
            preferencesRepository.setUnsettledRedeemPushTopic("")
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
