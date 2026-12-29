import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.compose.desktop.application.tasks.AbstractJPackageTask

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.jetbrainsCompose)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlinter)
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    implementation(projects.composeApp)

    // Replaces the deprecated compose.desktop.currentOs: the desktop artifacts now carry every OS's
    // native binaries, and packaging strips the ones the target OS does not need.
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.components.resources)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.cryptography.provider.jdk)
    implementation(libs.compose.uiToolingPreview)
    // Windows/Linux draw their title bar through FlatLaf so it can take the app theme's colors.
    implementation(libs.flatlaf)
}
val zzzPackageId = libs.versions.zzzPackageId.get()
val isLive = project.extra["zzzVariant"] == "Live"
val desktopPackageId = if (isLive) zzzPackageId else "$zzzPackageId.dev"
val zzzVersionName = project.extra["zzzVersionName"] as String
val zzzVersionCode = project.extra["zzzVersionCode"] as Int

// The certificate's common name without its "3rd Party Mac Developer Application: " /
// "Developer ID Application: " prefix, which jpackage and Compose add themselves. The default is
// the maintainer's; a fork signs with its own through -Pzzz.macSigningIdentity.
val macSigningIdentity = providers.gradleProperty("zzz.macSigningIdentity").getOrElse("JHAN CHENG LI")

// Only the Mac App Store deploy sets this. Its certificates live in a keychain the workflow builds
// for the run; a local build leaves it unset and signs from the default keychain search list.
val macSigningKeychain = providers.gradleProperty("zzz.macSigningKeychain").orNull
val macExtraPlistKeys: String
    get() = """
      <key>ITSAppUsesNonExemptEncryption</key>
      <false/>
    """.trimIndent()

compose.desktop {
    application {
        mainClass = "MainKt"

        val isAppStoreRelease = project.property("macOsAppStoreRelease").toString().toBoolean()

        nativeDistributions {
            // java.management is required by KSafe for OS-backed key custody in packaged
            // distributables; without it the JVM key vault falls back to the software vault.
            modules("jdk.unsupported", "java.management")
            if (isAppStoreRelease) {
                appResourcesRootDir.set(project.layout.projectDirectory.dir("resources"))
            }
            targetFormats(TargetFormat.Dmg, TargetFormat.Pkg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = desktopPackageId
            packageVersion = zzzVersionName
            description = "Zenless Zone Zero Wiki App"
            copyright = "© 2024 mrfatworm. All rights reserved."
            linux {
                iconFile.set(project.file("desktopLogo/Logo.png"))
            }
            windows {
                iconFile.set(project.file("desktopLogo/Logo.ico"))
            }
            // Ref: https://sujanpoudel.me/blogs/managing-configurations-for-different-environments-in-kmp/
            macOS {
                iconFile.set(project.file("desktopLogo/Logo.icns"))
                bundleID = desktopPackageId
                // CFBundleVersion. Without it Compose reuses packageVersion, and a macOS build
                // number has to keep rising across versions, not only within one. The tag counter
                // in the deploy workflow guarantees that; a version string does not.
                packageBuildVersion = zzzVersionCode.toString()
                signing {
                    sign.set(true)
                    identity.set(macSigningIdentity)
                    macSigningKeychain?.let { keychain.set(it) }
                }
                minimumSystemVersion = "12.0"
                appStore = isAppStoreRelease

                if (isAppStoreRelease) {
                    provisioningProfile.set(project.file("config/macos/embedded.provisionprofile"))
                    runtimeProvisioningProfile.set(project.file("config/macos/runtime.provisionprofile"))
                    entitlementsFile.set(project.file("config/macos/entitlements.plist"))
                    runtimeEntitlementsFile.set(project.file("config/macos/runtime-entitlements.plist"))
                }

                infoPlist {
                    extraKeysRawXml = macExtraPlistKeys
                }
            }
        }
    }
}

// Compose builds a macOS installer in two jpackage runs and hands --resource-dir only to the first,
// the one that makes the app image. The second, which wraps it in the .pkg, then never sees the
// product-def.plist Compose wrote from minimumSystemVersion and falls back to jpackage's own, whose
// minimum is 10.11. App Store Connect rejects that upload (90264): the lowest minimum system
// version in the .pkg has to equal LSMinimumSystemVersion. The directory is the plugin's own
// `jpackageResources`, which it does not expose.
tasks.withType<AbstractJPackageTask>().configureEach {
    if (targetFormat == TargetFormat.Pkg) {
        freeArgs.addAll(
            "--resource-dir",
            layout.buildDirectory.dir("compose/tmp/resources").get().asFile.absolutePath,
        )
    }
}
