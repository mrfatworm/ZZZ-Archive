/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package feature.setting.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import utils.Language

class FakeLanguageUseCase : LanguageUseCase {
    private val language = MutableStateFlow(Language.English)

    override fun getLanguage(): Flow<Language> = language

    override fun isFollowingSystem(): Flow<Boolean> = flowOf(false)

    override suspend fun setLanguage(langCode: String) {
        language.value = Language.entries.firstOrNull { it.code == langCode } ?: Language.English
    }
}
