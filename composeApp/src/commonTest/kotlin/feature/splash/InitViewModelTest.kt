/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package feature.splash

import MainDispatcherTest
import feature.hoyolab.data.credential.FakeHoYoLabCredentialStore
import feature.hoyolab.data.crypto.FakeZzzCrypto
import feature.hoyolab.data.repository.FakeHoYoLabConfigRepository
import feature.hoyolab.domain.HoYoLabCredentialMigrationUseCase
import feature.hoyolab.domain.HoYoLabManageUseCase
import feature.setting.data.FakePreferenceRepository
import feature.setting.domain.FakeAppInfoUseCase
import feature.setting.domain.FakeLanguageUseCase
import feature.setting.domain.ThemeUseCase
import feature.setting.domain.UiScaleUseCase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import root.InitViewModel
import utils.Language

class InitViewModelTest : MainDispatcherTest() {
    // All three differ from `InitState`'s defaults, so the assertions fail if the ViewModel never
    // reads the preferences.
    private val preferencesRepository =
        FakePreferenceRepository(isDarkTheme = false, uiScale = 1.5f, fontScale = 0.8f)
    private val appInfoUseCase = FakeAppInfoUseCase()
    private val hoYoLabConfigRepository = FakeHoYoLabConfigRepository()
    private val credentialStore = FakeHoYoLabCredentialStore()
    private val languageUseCase = FakeLanguageUseCase()
    private val viewModel =
        InitViewModel(
            themeUseCase = ThemeUseCase(preferencesRepository),
            uiScaleUseCase = UiScaleUseCase(preferencesRepository),
            languageUseCase = languageUseCase,
            appInfoUseCase = appInfoUseCase,
            hoYoLabCredentialMigrationUseCase =
                HoYoLabCredentialMigrationUseCase(
                    hoYoLabConfigRepository = hoYoLabConfigRepository,
                    credentialStore = credentialStore,
                    legacyCrypto = FakeZzzCrypto(),
                    preferencesRepository = preferencesRepository,
                    hoYoLabManageUseCase =
                        HoYoLabManageUseCase(hoYoLabConfigRepository, credentialStore, preferencesRepository)
                )
        )

    @Test
    fun `Init Data Success`() {
        val uiState = viewModel.uiState.value
        assertFalse(uiState.isDark)
        assertEquals(1.5f, uiState.uiScale)
        assertEquals(0.8f, uiState.fontScale)
        assertEquals(appInfoUseCase.getAppVersion(), uiState.appVersion)
        assertEquals(Language.English, uiState.language)
        assertFalse(uiState.isLanguageSwitched)
    }

    @Test
    fun `Switch language without a restart`() = withLanguageRestored {
        languageUseCase.setLanguage(Language.Japanese.code)
        val uiState = viewModel.uiState.value
        assertEquals(Language.Japanese, uiState.language)
        assertTrue(uiState.isLanguageSwitched)
    }

    @Test
    fun `Keep the UI's ViewModels across a rebuild in the same language`() {
        val store = viewModel.contentViewModelStore(Language.English)
        viewModel.releaseContentViewModelStore(Language.English)
        assertSame(store, viewModel.contentViewModelStore(Language.English))
    }

    @Test
    fun `Drop the old UI's ViewModels once the language changed`() = withLanguageRestored {
        val store = viewModel.contentViewModelStore(Language.English)
        languageUseCase.setLanguage(Language.Japanese.code)
        viewModel.releaseContentViewModelStore(Language.English)
        assertNotSame(store, viewModel.contentViewModelStore(Language.English))
    }

    /**
     * The ViewModel applies the language to the platform: `Locale.setDefault` on the test JVM, the
     * app's `AppleLanguages` on iOS. Put English back so no other test runs in Japanese.
     */
    private fun withLanguageRestored(body: suspend () -> Unit) = runTest {
        try {
            body()
        } finally {
            languageUseCase.setLanguage(Language.English.code)
        }
    }
}
