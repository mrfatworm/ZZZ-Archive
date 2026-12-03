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

    /** Codes already announced by the desktop watcher; null until it first ran. */
    fun getAnnouncedRedeemCodes(): Flow<Set<String>?>

    suspend fun setAnnouncedRedeemCodes(value: Set<String>)

    suspend fun clear()
}
