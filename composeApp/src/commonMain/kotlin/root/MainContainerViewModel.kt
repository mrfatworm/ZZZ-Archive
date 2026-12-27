package root

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import feature.redeem.domain.RedeemNotificationUseCase
import feature.redeem.model.RedeemMessage
import feature.setting.domain.ThemeUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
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

    /** Whether to offer redeem-code notifications: the first launch of a version that can ask. */
    val isNotificationPromptVisible = redeemNotificationUseCase
        .shouldAsk()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    private val _notificationMessage = MutableStateFlow<RedeemMessage?>(null)

    /** One-shot outcome of accepting the prompt, cleared once shown. */
    val notificationMessage = _notificationMessage.asStateFlow()

    /** Closes the prompt for good, whatever the answer was. */
    fun closeNotificationPrompt() {
        viewModelScope.launch { redeemNotificationUseCase.markAsked() }
    }

    fun enableNotification() {
        viewModelScope.launch {
            val succeeded = redeemNotificationUseCase.setEnabled(true)
            _notificationMessage.value =
                if (succeeded) RedeemMessage.NotificationOn else RedeemMessage.NotificationFailed
        }
    }

    fun consumeNotificationMessage() {
        _notificationMessage.value = null
    }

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
