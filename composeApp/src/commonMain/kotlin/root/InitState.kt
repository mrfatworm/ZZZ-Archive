package root

import utils.Language

data class InitState(
    val isDark: Boolean = true,
    val uiScale: Float = 1f,
    val fontScale: Float = 1f,
    val appVersion: String = "",
    val isLoading: Boolean = true,
    /** Null until read; the UI is not shown before it is, so it never starts in the wrong one. */
    val language: Language? = null,
    /** The user picked another language in this session, so the rebuilt UI reopens Settings. */
    val isLanguageSwitched: Boolean = false,
    /**
     * How many HoYoLab accounts the credential migration had to unlink because their stored
     * cookies could not be decrypted. Non-zero means the user has to link them again.
     */
    val unlinkedHoYoLabAccounts: Int = 0
)
