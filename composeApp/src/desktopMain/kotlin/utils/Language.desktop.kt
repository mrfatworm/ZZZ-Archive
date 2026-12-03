/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package utils

import java.util.Locale

actual fun changePlatformLanguage(
    langCode: String,
    isFollowingSystem: Boolean
) {
    Locale.setDefault(Locale.forLanguageTag(langCode))
}

actual fun systemLanguageTag(): String = Locale.getDefault().toLanguageTag()
