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

    // Skiko's native half for the OS that builds. Compose 1.12 does not bring it with the ui
    // artifact; 1.13 does, for every OS at once, and deprecates this accessor.
    implementation(compose.desktop.currentOs)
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

// The native libraries a sandboxed build loads from inside the app, where they are signed with it.
// A library normally unpacks its native half to a temporary file first, and a sandboxed app's own
// files are quarantined: Gatekeeper refuses to load that copy and tells the user it could not check
// "jna….tmp" for malware. `configureSandboxedNativeLibraries` in Main.kt points each library here.
//
// Each is taken from its jar on the classpath, so it is always the version the classes beside it
// were built for: a copy kept in the repository goes stale at the next dependency bump, and JNA
// refuses a native library of another version than its jar. SQLite's is Room's; JNA's is what KSafe
// reaches the Keychain through. Only arm64 is taken, which is all the Mac App Store build ships.
//
// JNA's is renamed to .dylib, which JNA looks for as well: packaging signs a .dylib in this
// directory and leaves a .jnilib with the ad-hoc signature it came with.
fun nativeLibraryJar(
    group: String,
    module: String,
) = configurations.runtimeClasspath.map { classpath ->
    classpath.incoming
        .artifactView {
            componentFilter { it is ModuleComponentIdentifier && it.group == group && it.module == module }
        }.files
        .map { zipTree(it) }
}
val macAppStoreResources = tasks.register<Sync>("macAppStoreResources") {
    // Path inside the jar to the file name the app loads.
    val libraries = mapOf(
        "natives/osx_arm64/libsqliteJni.dylib" to "libsqliteJni.dylib",
        "com/sun/jna/darwin-aarch64/libjnidispatch.jnilib" to "libjnidispatch.dylib",
    )
    // Gradle does not see what an eachFile block does, so without this a changed name leaves the
    // task up to date.
    inputs.property("libraries", libraries)
    val jars = listOf(
        nativeLibraryJar("androidx.sqlite", "sqlite-bundled-jvm"),
        nativeLibraryJar("net.java.dev.jna", "jna"),
    )
    from(jars) {
        include(libraries.keys)
        eachFile { path = "macos-arm64/${libraries.getValue(path)}" }
        includeEmptyDirs = false
    }
    into(layout.buildDirectory.dir("macAppStoreResources"))
}

compose.desktop {
    application {
        mainClass = "MainKt"

        val isAppStoreRelease = project.property("macOsAppStoreRelease").toString().toBoolean()

        nativeDistributions {
            // java.management is required by KSafe for OS-backed key custody in packaged
            // distributables; without it the JVM key vault falls back to the software vault.
            modules("jdk.unsupported", "java.management")
            if (isAppStoreRelease) {
                appResourcesRootDir.set(layout.dir(macAppStoreResources.map { it.destinationDir }))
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

// Compose builds a macOS installer in two jpackage runs, and its 1.13.0 plugin hands --resource-dir
// only to the first, the one that makes the app image. The second, which wraps it in the .pkg, then
// never sees the product-def.plist Compose wrote from minimumSystemVersion and falls back to
// jpackage's own, whose minimum is 10.11. App Store Connect rejects that upload (90264): the lowest
// minimum system version in the .pkg has to equal LSMinimumSystemVersion. The directory is the
// plugin's own `jpackageResources`, which it does not expose. The 1.12 plugin passes the argument
// itself; jpackage takes it twice without complaint, so this stays for the next upgrade.
tasks.withType<AbstractJPackageTask>().configureEach {
    if (targetFormat == TargetFormat.Pkg) {
        freeArgs.addAll(
            "--resource-dir",
            layout.buildDirectory.dir("compose/tmp/resources").get().asFile.absolutePath,
        )
    }
}
