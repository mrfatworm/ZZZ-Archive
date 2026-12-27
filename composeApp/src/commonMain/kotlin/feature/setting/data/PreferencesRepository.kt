/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.setting.data

import kotlinx.coroutines.flow.Flow

interface PreferencesRepository {
    fun getIsDarkTheme(): Flow<Boolean>

    suspend fun setIsDarkTheme(value: Boolean)

    fun getLanguageCode(): Flow<String>

    suspend fun setLanguage(langCode: String)

    fun getUiScale(): Flow<Float>

    suspend fun setUiScale(value: Float)

    fun getFontScale(): Flow<Float>

    suspend fun setFontScale(value: Float)

    fun getDefaultHoYoLabAccountUid(): Flow<Int>

    suspend fun setDefaultHoYoLabAccountUid(value: Int)

    /** Whether `HoYoLabCredentialMigrationUseCase` has already run. */
    fun getHoYoLabCredentialsMigrated(): Flow<Boolean>

    suspend fun setHoYoLabCredentialsMigrated(value: Boolean)

    /** Redeem codes the user has marked as redeemed. */
    fun getRedeemedCodes(): Flow<Set<String>>

    suspend fun setCodeRedeemed(
        code: String,
        isRedeemed: Boolean
    )

    fun getRedeemNotificationEnabled(): Flow<Boolean>

    suspend fun setRedeemNotificationEnabled(value: Boolean)

    /** The push topic this device is subscribed to, or "" for none. */
    fun getRedeemPushTopic(): Flow<String>

    suspend fun setRedeemPushTopic(value: String)

    /**
     * The topic of a subscribe or unsubscribe whose result never came back, or "" for none. The
     * platform may still carry it out later, so whether the device is on this topic is unknown.
     */
    fun getUnsettledRedeemPushTopic(): Flow<String>

    suspend fun setUnsettledRedeemPushTopic(value: String)

    /** Whether the user has been asked, or decided on their own, about redeem-code notifications. */
    fun getRedeemNotificationAsked(): Flow<Boolean>

    suspend fun setRedeemNotificationAsked(value: Boolean)

    /** Codes already announced by the desktop watcher; null until it first ran. */
    fun getAnnouncedRedeemCodes(): Flow<Set<String>?>

    suspend fun setAnnouncedRedeemCodes(value: Set<String>)
}
