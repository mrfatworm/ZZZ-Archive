/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package utils

import java.util.Locale

actual fun changePlatformLanguage(langCode: String) {
    val locale = if (langCode == "") {
        Locale.getDefault()
    } else {
        Locale.forLanguageTag(langCode)
    }
    Locale.setDefault(locale)
}

actual fun systemLanguageTag(): String = Locale.getDefault().toLanguageTag()
