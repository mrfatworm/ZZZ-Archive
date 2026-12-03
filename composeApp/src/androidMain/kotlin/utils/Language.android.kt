/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package utils

import java.util.Locale

/** The language the user picked in the app; null while they follow the system one. */
private var pickedLocale: Locale? = null

actual fun changePlatformLanguage(
    langCode: String,
    isFollowingSystem: Boolean
) {
    val locale = Locale.forLanguageTag(langCode)
    pickedLocale = if (isFollowingSystem) null else locale
    Locale.setDefault(locale)
}

/**
 * Android sets the default locale back to the system one on every configuration change, rotation
 * included, and Compose re-reads it when it recomposes for that change. Call this from
 * `onConfigurationChanged` before anything else, so the recomposition still sees the picked language.
 */
fun restorePickedLanguage() {
    pickedLocale?.let(Locale::setDefault)
}

actual fun systemLanguageTag(): String = Locale.getDefault().toLanguageTag()
