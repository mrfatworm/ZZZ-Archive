plugins {
    // this is necessary to avoid the plugins to be loaded multiple times
    // in each subproject's classloader
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidMultiplatformLibrary) apply false
    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.androidBuiltInKotlin) apply false
    alias(libs.plugins.jetbrainsCompose) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinter) apply false
    alias(libs.plugins.buildConfig) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.google.services) apply false
}

// Resolved once here so the Android flavor, desktop packaging and ZzzConfig can never disagree
// about which asset branch a build targets. Every module reads it back from its own `extra`.
val zzzVariant = providers.gradleProperty("zzz.variant").orNull ?: "Dev"
require(zzzVariant in setOf("Dev", "Live")) {
    "zzz.variant must be \"Dev\" or \"Live\" but was \"$zzzVariant\". " +
        "Set it in gradle.properties or pass -Pzzz.variant=Live."
}

// The app version lives in gradle.properties rather than the version catalog, because a deploy
// workflow has to override the build number from the command line (-Pzzz.versionCode=N) and a
// catalog entry cannot be overridden that way. iOS and the MSIX packaging script read the same file.
val zzzVersionName = providers.gradleProperty("zzz.version").orNull?.trim().orEmpty()
require(Regex("""[1-9]\d*\.\d+\.\d+""").matches(zzzVersionName)) {
    "zzz.version must look like 1.8.0 but was \"$zzzVersionName\". " +
        "jpackage and the MSIX manifest both reject anything that is not three plain numbers."
}
val zzzVersionCode = providers.gradleProperty("zzz.versionCode").orNull?.trim()?.toIntOrNull() ?: 0
require(zzzVersionCode > 0) {
    "zzz.versionCode must be a positive integer. Set it in gradle.properties or pass -Pzzz.versionCode=N."
}

subprojects {
    extra["zzzVariant"] = zzzVariant
    extra["zzzVersionName"] = zzzVersionName
    extra["zzzVersionCode"] = zzzVersionCode

    // On macOS a test JVM that touches AWT/Skiko grows a Dock icon and steals the foreground.
    // UIElement turns it into a background process; AWT still works and other platforms ignore it.
    tasks.withType<Test>().configureEach {
        systemProperty("apple.awt.UIElement", "true")
    }
}
