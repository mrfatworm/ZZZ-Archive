import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.jetbrainsCompose)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlinter)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
    alias(libs.plugins.buildConfig)
}

// Sketch builds its Ktor client without naming an engine, so Ktor takes the first one on the
// classpath. Left alone, sketch-http-ktor3 brings Ktor's Java engine beside our OkHttp, and a
// packaged Windows app lists it first: it needs java.net.http, which the packaged runtime does not
// carry, and the app dies at its first image. OkHttp is the one engine we ship;
// DesktopHttpEngineTest fails if another turns up.
configurations.configureEach {
    exclude(group = "io.ktor", module = "ktor-client-java")
}

kotlin {
    compilerOptions {
        // expect/actual classes (the Room constructors, the database and DataStore factories) are
        // still Beta; opting in silences the per-declaration warning the compiler prints for each.
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    listOf(
        iosArm64(), iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
            binaryOption("bundleId", "com.mrfatworm.zzzarchive")
        }
    }

    jvm("desktop")

    android {
        namespace = "com.mrfatworm.zzzarchive.composeApp"
        compileSdk {
            version = release(37) { minorApiLevel = 1 }
        }
        minSdk = 26

        androidResources {
            enable = true
        }
        withHostTest {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.navigation.compose)
            implementation(libs.compose.adaptive)
            implementation(libs.kotlinx.coroutines)
            implementation(libs.bundles.ktor)
            implementation(libs.sketch.compose)
            implementation(libs.sketch.http.ktor3)
            implementation(libs.sketch.animated.webp)
            api(libs.koin.core)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.androidx.lifecycle.viewmodel)
            implementation(libs.androidx.lifecycle.runtime.compose)
            implementation(libs.okio)
            implementation(libs.androidx.room.runtime)
            implementation(libs.sqlite.bundled)
            implementation(libs.cryptography.core)
            implementation(libs.ksafe)
            implementation(libs.kotlinx.datetime)
            implementation(libs.androidx.datastore.core)
        }

        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
        }

        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation(libs.androidx.core)
            implementation(libs.androidx.activity.compose)
            implementation(libs.compose.uiToolingPreview)
        }

        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
            implementation(libs.cryptography.provider.apple)
        }

        named("desktopMain") {
            dependencies {
                implementation(libs.ktor.client.okhttp)
            }
        }

        room {
            schemaDirectory("$projectDir/schemas")
        }
    }
}

compose.resources {
    publicResClass = true
}

dependencies {
    // KSP no longer accepts the shared `ksp` configuration in KMP; Room's compiler runs per target.
    listOf("kspAndroid", "kspDesktop", "kspIosArm64", "kspIosSimulatorArm64").forEach {
        add(it, libs.androidx.room.compiler)
    }
    androidRuntimeClasspath(libs.compose.uiTooling)
}


kotlinter {
    ignoreFormatFailures = false
    ignoreLintFailures = false
    reporters = arrayOf("checkstyle", "plain")
}

val localPropertiesFile = project.rootProject.file("local.properties")
val aesKey: String = if (localPropertiesFile.exists()) {
    localPropertiesFile.readLines()
        .firstOrNull { it.startsWith("AES_KEY=") }
        ?.substringAfter("=")
        ?: "eryuQ00pQZ16die2sfaPerkoGwQVM9jXACLNAMPHM/M="
} else {
    "eryuQ00pQZ16die2sfaPerkoGwQVM9jXACLNAMPHM/M=" // Fake key for open-source
}

val zzzVersionName = project.extra["zzzVersionName"] as String
val isLive = project.extra["zzzVariant"] == "Live"

// Live reads the ZZZ-Archive-Asset repo's main, Dev its dev. The repo publishes both to a Cloudflare
// R2 bucket, as Live/ and Dev/ under zzz.assetHost. jsDelivr is what is used while that is blank: it
// refuses GitHub repos over 50 MB whenever it cannot fetch a single file, and this one is past that.
val assetBranch = if (isLive) "main" else "dev"
val assetHost = providers.gradleProperty("zzz.assetHost").orNull?.trim().orEmpty()
require(assetHost.isEmpty() || Regex("""https://[a-z0-9.-]+""").matches(assetHost)) {
    "zzz.assetHost must look like https://assets.example.com, without a path or trailing slash, " +
        "but was \"$assetHost\"."
}
val assetRepoUrl = if (assetHost.isEmpty()) {
    "https://cdn.jsdelivr.net/gh/mrfatworm/ZZZ-Archive-Asset@$assetBranch"
} else {
    "$assetHost/${if (isLive) "Live" else "Dev"}"
}

// The one exception: the redeem-code list changes several times an hour around a livestream, and
// jsDelivr caches a branch for 12 hours and throttles repeated purges. raw.githubusercontent.com
// caches for at most 5 minutes, and the file is a few KB, well clear of its large-file throttling.
val redeemCodesUrl =
    "https://raw.githubusercontent.com/mrfatworm/ZZZ-Archive-Asset/$assetBranch/Api/RedeemCodes.json"

buildConfig {
    packageName = libs.versions.zzzPackageId.get()
    className = "ZzzConfig"

    buildConfigField<String>("ASSET_URL", "$assetRepoUrl/Asset")
    buildConfigField<String>("API_URL", "$assetRepoUrl/Api")
    buildConfigField<String>("REDEEM_CODES_URL", redeemCodesUrl)
    buildConfigField<Boolean>("IS_LIVE", isLive)
    buildConfigField<String>(
        "VERSION",
        if (isLive) zzzVersionName else "$zzzVersionName-Beta"
    )
    buildConfigField<String>("AES_KEY", aesKey)
}

