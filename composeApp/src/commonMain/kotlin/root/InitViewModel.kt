package root

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import feature.hoyolab.domain.HoYoLabCredentialMigrationUseCase
import feature.setting.domain.AppInfoUseCase
import feature.setting.domain.LanguageUseCase
import feature.setting.domain.ThemeUseCase
import feature.setting.domain.UiScaleUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import utils.Language
import utils.changePlatformLanguage

class InitViewModel(
    private val themeUseCase: ThemeUseCase,
    private val uiScaleUseCase: UiScaleUseCase,
    private val languageUseCase: LanguageUseCase,
    private val appInfoUseCase: AppInfoUseCase,
    private val hoYoLabCredentialMigrationUseCase: HoYoLabCredentialMigrationUseCase
) : ViewModel() {
    private val _uiState = MutableStateFlow(InitState())
    val uiState = _uiState.asStateFlow()

    /**
     * One store per language the UI was built in. Navigation keeps a back stack's ViewModels in the
     * store it was created under and never clears them when its `NavHost` leaves composition, so
     * without these, every language switch would leave the previous UI's ViewModels running.
     */
    private val contentStores = mutableMapOf<Language, ViewModelStore>()

    init {
        // settingsRepository.clear() // For test
        viewModelScope.launch {
            // Ahead of everything else, and not in a child coroutine: `isLoading` drops as soon as
            // the theme arrives, and no screen may read a credential before it has been moved.
            migrateHoYoLabCredentials()
            launch { observeIsDarkTheme() }
            launch { initUiScale() }
            launch { observeLanguage() }
            launch { getAppVersion() }
        }
    }

    private suspend fun observeIsDarkTheme() {
        themeUseCase.getPreferenceIsDarkTheme().collect { isDark ->
            _uiState.update {
                it.copy(isDark = isDark, isLoading = false)
            }
        }
    }

    private suspend fun initUiScale() {
        val uiScale = uiScaleUseCase.getUiScale().first()
        val fontScale = uiScaleUseCase.getFontScale().first()
        _uiState.update {
            it.copy(uiScale = uiScale, fontScale = fontScale)
        }
    }

    /**
     * Applies the language to the platform before publishing it: the UI rebuilds itself on the new
     * value, and Compose Resources picks strings by the platform locale it reads at that moment.
     */
    private suspend fun observeLanguage() {
        languageUseCase.getLanguage().collect { language ->
            changePlatformLanguage(language.code, languageUseCase.isFollowingSystem().first())
            _uiState.update {
                it.copy(language = language, isLanguageSwitched = it.language != null)
            }
        }
    }

    /** Where the UI built for [language] keeps its ViewModels. Outlives a configuration change. */
    fun contentViewModelStore(language: Language): ViewModelStore =
        contentStores.getOrPut(language) { ViewModelStore() }

    /**
     * Called when the UI built for [language] leaves composition. Its ViewModels are cleared only if
     * the language has since changed: a configuration change also disposes the UI, and rebuilds it
     * in the same language on top of the same store.
     */
    fun releaseContentViewModelStore(language: Language) {
        if (language != _uiState.value.language) contentStores.remove(language)?.clear()
    }

    override fun onCleared() {
        contentStores.values.forEach { it.clear() }
        contentStores.clear()
    }

    /**
     * One-shot move of the HoYoLab cookies into the platform key store. A key store that refuses
     * to answer must not hold the splash screen: the migrated flag then stays unset and the move
     * is retried on the next launch.
     */
    private suspend fun migrateHoYoLabCredentials() {
        val result = runCatching { hoYoLabCredentialMigrationUseCase.migrateIfNeeded() }.getOrNull() ?: return
        _uiState.update {
            it.copy(unlinkedHoYoLabAccounts = result.droppedAccounts)
        }
    }

    private fun getAppVersion() {
        val appInfo = appInfoUseCase.getAppVersion()
        _uiState.update {
            it.copy(appVersion = appInfo)
        }
    }
}
