package root

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import feature.redeem.notification.RedeemNotificationUseCase
import feature.setting.domain.ThemeUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainContainerViewModel(
    private val themeUseCase: ThemeUseCase,
    private val redeemNotificationUseCase: RedeemNotificationUseCase
) : ViewModel() {
    private var isDarkThemeJob: Job? = null

    init {
        // Re-apply the redeem-code push topic each launch: it follows the app language, and a
        // change that failed offline last time gets another try here.
        viewModelScope.launch { redeemNotificationUseCase.syncSubscription() }
    }

    private val _isDark = MutableStateFlow(true)
    val isDark =
        _isDark
            .onStart {
                observeIsDarkTheme()
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), _isDark.value)

    private fun observeIsDarkTheme() {
        isDarkThemeJob?.cancel()
        isDarkThemeJob =
            themeUseCase
                .getPreferenceIsDarkTheme()
                .onEach { isDark ->
                    _isDark.update { isDark }
                }.launchIn(viewModelScope)
    }

    suspend fun setIsDarkTheme(isDark: Boolean) {
        themeUseCase.setPreferenceIsDarkTheme(isDark)
    }
}
