/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package ui.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** Tray notifications need no permission on the desktop. */
@Composable
actual fun rememberNotificationPermissionRequester(): NotificationPermissionRequester =
    remember { NotificationPermissionRequester { true } }
