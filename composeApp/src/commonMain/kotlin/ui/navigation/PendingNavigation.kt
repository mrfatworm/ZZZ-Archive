/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package ui.navigation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Where a tapped notification wants to go. A platform shell (Android's activity, iOS's
 * AppDelegate) records it here, and MainContainer navigates once it is composed. A StateFlow, so a
 * tap that arrives before the UI exists is still there when it does.
 */
object PendingNavigation {
    /** Key and value of the data field the redeem-code push carries. */
    const val SCREEN_KEY = "screen"
    const val SCREEN_REDEEM_CODES = "redeem_codes"

    private val _destination = MutableStateFlow<MainFlow?>(null)
    val destination: StateFlow<MainFlow?> = _destination.asStateFlow()

    fun openScreen(screen: String?) {
        if (screen == SCREEN_REDEEM_CODES) _destination.value = MainFlow.Redeem
    }

    fun consume() {
        _destination.value = null
    }
}
