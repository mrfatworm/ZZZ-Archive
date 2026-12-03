package utils

enum class Language(val localName: String, val code: String, val officialCode: String) {
    English(localName = "English", code = "en", officialCode = "en-us"),
    ChineseTraditional(localName = "繁體中文", code = "zh", officialCode = "zh-tw"),
    ChineseSimplified(localName = "简体中文", code = "zh-cn", officialCode = "zh-cn"),
    Japanese(localName = "日本語", code = "ja", officialCode = "ja-jp")
}

expect fun changePlatformLanguage(langCode: String)

/**
 * The BCP 47 tag of the language the OS is set to, read when the user has not picked one in the app.
 * Compose's `Locale.current` used to serve this, but it is deprecated outside composition.
 */
expect fun systemLanguageTag(): String
