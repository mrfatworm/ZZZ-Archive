package utils

enum class Language(val localName: String, val code: String, val officialCode: String) {
    English(localName = "English", code = "en", officialCode = "en-us"),
    ChineseTraditional(localName = "繁體中文", code = "zh", officialCode = "zh-tw"),
    ChineseSimplified(localName = "简体中文", code = "zh-cn", officialCode = "zh-cn"),
    Japanese(localName = "日本語", code = "ja", officialCode = "ja-jp")
}

/**
 * Makes [langCode] the locale Compose Resources reads strings by. [isFollowingSystem] says the user
 * never picked a language, so a platform that resets the locale behind the app's back (Android, on a
 * configuration change) should let the system one stand rather than put this one back.
 */
expect fun changePlatformLanguage(
    langCode: String,
    isFollowingSystem: Boolean
)

/**
 * The BCP 47 tag of the language the OS is set to, read when the user has not picked one in the app.
 * Compose's `Locale.current` used to serve this, but it is deprecated outside composition.
 */
expect fun systemLanguageTag(): String
