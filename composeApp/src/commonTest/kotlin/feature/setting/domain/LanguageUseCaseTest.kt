/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT
 */

package feature.setting.domain

import feature.setting.data.FakePreferenceRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import utils.Language

class LanguageUseCaseTest {
    private val settingRepository = FakePreferenceRepository()
    private val languageUseCase = LanguageUseCaseImpl(settingRepository) { "en-US" }

    /** With no language picked in the app, the OS language reported as [systemTag] decides. */
    private suspend fun languageForSystem(systemTag: String): Language {
        settingRepository.setLanguage("")
        return LanguageUseCaseImpl(settingRepository) { systemTag }.getLanguage().first()
    }

    @Test
    fun `Get language`() = runTest {
        val result = languageUseCase.getLanguage().first()
        assertEquals(Language.English, result)
    }

    @Test
    fun `Set language`() = runTest {
        languageUseCase.setLanguage(Language.ChineseTraditional.code)
        val result = languageUseCase.getLanguage().first()
        assertEquals(Language.ChineseTraditional, result)
    }

    @Test
    fun `Follow the system language when none is picked`() = runTest {
        assertEquals(Language.Japanese, languageForSystem("ja-JP"))
        assertEquals(Language.English, languageForSystem("en-GB"))
    }

    @Test
    fun `Fall back to English for an unsupported system language`() = runTest {
        assertEquals(Language.English, languageForSystem("fr-FR"))
    }

    @Test
    fun `Tell simplified from traditional Chinese by region or script`() = runTest {
        assertEquals(Language.ChineseSimplified, languageForSystem("zh-CN"))
        assertEquals(Language.ChineseSimplified, languageForSystem("zh-SG"))
        assertEquals(Language.ChineseSimplified, languageForSystem("zh-Hans-HK"))
        assertEquals(Language.ChineseTraditional, languageForSystem("zh-TW"))
        assertEquals(Language.ChineseTraditional, languageForSystem("zh-Hant-HK"))
    }
}
