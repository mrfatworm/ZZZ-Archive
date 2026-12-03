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

    private fun resolveLanguage(langCode: String): Language {
        val currentLocale = Locale(systemLanguageTag())
        return if (langCode == "") {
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
    }

    override suspend fun setLanguage(langCode: String) {
        preferencesRepository.setLanguage(langCode)
    }
}
