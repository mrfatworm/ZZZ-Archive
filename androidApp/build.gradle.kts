plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.jetbrainsCompose)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlinter)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.google.services)
}

dependencies {
    implementation(projects.composeApp)

    implementation(libs.androidx.activity.compose)
    implementation(libs.koin.android)
    implementation(libs.koin.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.cryptography.provider.jdk)
    implementation(libs.compose.uiToolingPreview)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    debugImplementation(libs.compose.uiTooling)
}

val zzzVariant = project.extra["zzzVariant"] as String

android {
    namespace = "com.mrfatworm.zzzarchive"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = libs.versions.zzzPackageId.get()
        minSdk = 26
        targetSdk = 36
        versionCode = project.extra["zzzVersionCode"] as Int
        versionName = project.extra["zzzVersionName"] as String
    }

    // Only the flavor named by zzz.variant is created, so `assembleLiveRelease` exists only under
    // -Pzzz.variant=Live. A mismatch fails as an unknown task instead of quietly shipping the wrong
    // asset branch.
    flavorDimensions.add("variant")
    productFlavors {
        create(zzzVariant) {
            isDefault = true
            dimension = "variant"
            if (zzzVariant == "Dev") {
                applicationIdSuffix = ".dev"
                versionNameSuffix = " Beta"
                resValue("string", "app_name_variant", "ZZZ Archive-Beta")
            } else {
                resValue("string", "app_name_variant", "ZZZ Archive")
            }
        }
    }

    buildFeatures {
        resValues = true
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro"
            )
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}
