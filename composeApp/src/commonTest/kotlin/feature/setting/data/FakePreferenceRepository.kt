/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.setting.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import utils.Language

class FakePreferenceRepository(
    private var defaultHoYoLabAccountUid: Int = 0,
    private var isDarkTheme: Boolean = true,
    private var uiScale: Float = 1f,
    private var fontScale: Float = 1f,
    private var hoYoLabCredentialsMigrated: Boolean = false
) : PreferencesRepository {
    private val language = MutableStateFlow(Language.English.code)

    /** A StateFlow rather than a one-shot flow, so a test sees the change a toggle makes. */
    val redeemedCodes = MutableStateFlow<Set<String>>(emptySet())
    val redeemNotificationEnabled = MutableStateFlow(false)
    val redeemPushTopic = MutableStateFlow("")
    val unsettledRedeemPushTopic = MutableStateFlow("")
    val redeemNotificationAsked = MutableStateFlow(false)
    val announcedRedeemCodes = MutableStateFlow<Set<String>?>(null)

    override fun getIsDarkTheme(): Flow<Boolean> = flow {
        emit(isDarkTheme)
    }

    override suspend fun setIsDarkTheme(value: Boolean) {
        isDarkTheme = value
    }

    override fun getLanguageCode(): Flow<String> = language

    override suspend fun setLanguage(langCode: String) {
        language.value = langCode
    }

    override fun getUiScale(): Flow<Float> = flow {
        emit(uiScale)
    }

    override suspend fun setUiScale(value: Float) {
        uiScale = value
    }

    override fun getFontScale(): Flow<Float> = flow {
        emit(fontScale)
    }

    override suspend fun setFontScale(value: Float) {
        fontScale = value
    }

    override fun getDefaultHoYoLabAccountUid(): Flow<Int> = flow {
        emit(defaultHoYoLabAccountUid)
    }

    override suspend fun setDefaultHoYoLabAccountUid(value: Int) {
        defaultHoYoLabAccountUid = value
    }

    override fun getHoYoLabCredentialsMigrated(): Flow<Boolean> = flow {
        emit(hoYoLabCredentialsMigrated)
    }

    override suspend fun setHoYoLabCredentialsMigrated(value: Boolean) {
        hoYoLabCredentialsMigrated = value
    }

    override fun getRedeemedCodes(): Flow<Set<String>> = redeemedCodes

    override suspend fun setCodeRedeemed(
        code: String,
        isRedeemed: Boolean
    ) {
        redeemedCodes.value = if (isRedeemed) redeemedCodes.value + code else redeemedCodes.value - code
    }

    override fun getRedeemNotificationEnabled(): Flow<Boolean> = redeemNotificationEnabled

    override suspend fun setRedeemNotificationEnabled(value: Boolean) {
        redeemNotificationEnabled.value = value
    }

    override fun getRedeemPushTopic(): Flow<String> = redeemPushTopic

    override suspend fun setRedeemPushTopic(value: String) {
        redeemPushTopic.value = value
    }

    override fun getUnsettledRedeemPushTopic(): Flow<String> = unsettledRedeemPushTopic

    override suspend fun setUnsettledRedeemPushTopic(value: String) {
        unsettledRedeemPushTopic.value = value
    }

    override fun getRedeemNotificationAsked(): Flow<Boolean> = redeemNotificationAsked

    override suspend fun setRedeemNotificationAsked(value: Boolean) {
        redeemNotificationAsked.value = value
    }

    override fun getAnnouncedRedeemCodes(): Flow<Set<String>?> = announcedRedeemCodes

    override suspend fun setAnnouncedRedeemCodes(value: Set<String>) {
        announcedRedeemCodes.value = value
    }
}
