/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package feature.setting.domain

import androidx.compose.ui.text.intl.Locale
import feature.setting.data.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import utils.Language
import utils.changePlatformLanguage
import utils.systemLanguageTag

interface LanguageUseCase {
    fun getLanguage(): Flow<Language>

    suspend fun setLanguage(langCode: String)
}

class LanguageUseCaseImpl(
    private val preferencesRepository: PreferencesRepository,
    private val systemLanguageTag: () -> String = ::systemLanguageTag
) : LanguageUseCase {
    override fun getLanguage(): Flow<Language> = flow {
        val langCode = preferencesRepository.getLanguageCode().first()
        val currentLocale = Locale(systemLanguageTag())
        val language =
            if (langCode == "") {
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
        emit(language)
    }

    override suspend fun setLanguage(langCode: String) {
        preferencesRepository.setLanguage(langCode)
        changePlatformLanguage(langCode)
    }
}
