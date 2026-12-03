/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package ui.utils

import androidx.compose.runtime.Composable

fun interface NotificationPermissionRequester {
    /** Asks the OS when needed; true when the app may show notifications. */
    suspend fun request(): Boolean
}

/** Asking needs the platform UI (Android's activity-result launcher), so it lives in composition. */
@Composable
expect fun rememberNotificationPermissionRequester(): NotificationPermissionRequester
