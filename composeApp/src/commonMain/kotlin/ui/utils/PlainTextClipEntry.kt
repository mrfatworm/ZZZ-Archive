/*
 * Copyright 2026 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package ui.utils

import androidx.compose.ui.platform.ClipEntry

/**
 * A [ClipEntry] holding plain text, for `LocalClipboard`. Each platform builds its entry from a
 * different native type, so there is no common constructor to call.
 */
expect fun plainTextClipEntry(text: String): ClipEntry
