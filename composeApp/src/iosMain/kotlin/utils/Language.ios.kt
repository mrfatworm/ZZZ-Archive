/*
 * Copyright 2024 The ZZZ Archive Open Source Project by mrfatworm
 * License: MIT License
 */

package utils

import platform.Foundation.NSBundle
import platform.Foundation.NSLocale
import platform.Foundation.NSUserDefaults
import platform.Foundation.preferredLanguages

private const val APPLE_LANGUAGES = "AppleLanguages"

actual fun changePlatformLanguage(
    langCode: String,
    isFollowingSystem: Boolean
) {
    NSUserDefaults.standardUserDefaults.setObject(arrayListOf(langCode), APPLE_LANGUAGES)
}

/**
 * The app writes its language into its own `AppleLanguages`, which persists across launches and
 * shadows the device setting in [NSLocale.preferredLanguages]; read as is, an app following the
 * system would stay on whatever language it resolved the first time. So the override is lifted for
 * the read and put back. The global domain cannot be read directly from inside the sandbox.
 */
actual fun systemLanguageTag(): String {
    val defaults = NSUserDefaults.standardUserDefaults
    val appLanguages =
        NSBundle.mainBundle.bundleIdentifier
            ?.let { defaults.persistentDomainForName(it) }
            ?.get(APPLE_LANGUAGES)
    if (appLanguages != null) defaults.removeObjectForKey(APPLE_LANGUAGES)
    val deviceLanguage = NSLocale.preferredLanguages.firstOrNull() as? String
    if (appLanguages != null) defaults.setObject(appLanguages, APPLE_LANGUAGES)
    return deviceLanguage ?: "en"
}
