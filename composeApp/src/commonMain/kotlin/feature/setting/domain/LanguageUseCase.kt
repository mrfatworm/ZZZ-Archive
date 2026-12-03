/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package feature.setting.domain

import androidx.compose.ui.text.intl.Locale
import feature.setting.data.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import utils.Language
import utils.systemLanguageTag

interface LanguageUseCase {
    /** Emits again whenever the user picks another language, so the UI can switch without a restart. */
    fun getLanguage(): Flow<Language>

    /** True while the user has not picked a language, so [getLanguage] resolves the system one. */
    fun isFollowingSystem(): Flow<Boolean>

    /**
     * Only stores the choice. Applying it to the platform is `InitViewModel`'s job, which observes
     * [getLanguage] and rebuilds the UI once the platform reports the new locale.
     */
    suspend fun setLanguage(langCode: String)
}

class LanguageUseCaseImpl(
    private val preferencesRepository: PreferencesRepository,
    private val systemLanguageTag: () -> String = ::systemLanguageTag
) : LanguageUseCase {
    override fun getLanguage(): Flow<Language> = preferencesRepository
        .getLanguageCode()
        .map(::resolveLanguage)
        .distinctUntilChanged()

    override fun isFollowingSystem(): Flow<Boolean> = preferencesRepository
        .getLanguageCode()
        .map { it == "" }
        .distinctUntilChanged()

    private fun resolveLanguage(langCode: String): Language = if (langCode == "") {
        // Only here: on iOS reading the system language briefly lifts the app's own override.
        val currentLocale = Locale(systemLanguageTag())
        if (currentLocale.language == "zh") {
            if (currentLocale.region == "CN" || currentLocale.region == "SG" ||
                currentLocale.script == "Hans"
            ) {
                Language.ChineseSimplified
            } else {
                Language.ChineseTraditional
            }
        } else {
            Language.entries.firstOrNull { it.code == currentLocale.language }
                ?: Language.English
        }
    } else {
        Language.entries.firstOrNull { it.code == langCode } ?: Language.English
    }

    override suspend fun setLanguage(langCode: String) {
        preferencesRepository.setLanguage(langCode)
    }
}
