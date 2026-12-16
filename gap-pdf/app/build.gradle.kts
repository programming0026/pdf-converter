import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

fun adProperty(name: String, testValue: String): String =
    providers.gradleProperty(name).orElse(testValue).get()

// Upload key of the release build: keystore.properties (storeFile, storePassword, keyAlias, keyPassword), which is
// not in git. Without it the release is built unsigned.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

// Real AdMob ids of the release build, from ~/.gradle/gradle.properties or -P; the release build refuses to use
// the test ids, so a store build never goes out with test ads.
val releaseAdIds = listOf("gap.admob.appId", "gap.admob.bannerId", "gap.admob.interstitialId")
    .associateWith { providers.gradleProperty(it).orNull }
val googleTestAdPrefix = ""

val testAppId = ""
val testBannerId = ""
val testInterstitialId = ""

android {
    namespace = "com.juniverse.gap"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.juniverse.gap.pdf"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        manifestPlaceholders["admobAppId"] = adProperty("gap.admob.appId", testAppId)
        buildConfigField("String", "ADMOB_BANNER_ID", "\"${adProperty("gap.admob.bannerId", testBannerId)}\"")
        buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"${adProperty("gap.admob.interstitialId", testInterstitialId)}\"")
    }

    signingConfigs {
        if (keystoreProperties.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            manifestPlaceholders["admobAppId"] = testAppId
            buildConfigField("String", "ADMOB_BANNER_ID", "\"$testBannerId\"")
            buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"$testInterstitialId\"")
        }
        release {
            if (keystoreProperties.isNotEmpty()) signingConfig = signingConfigs.getByName("release")
            manifestPlaceholders["admobAppId"] = releaseAdIds["gap.admob.appId"] ?: testAppId
            buildConfigField("String", "ADMOB_BANNER_ID", "\"${releaseAdIds["gap.admob.bannerId"] ?: testBannerId}\"")
            buildConfigField(
                "String", "ADMOB_INTERSTITIAL_ID", "\"${releaseAdIds["gap.admob.interstitialId"] ?: testInterstitialId}\"",
            )
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

kotlin {
    jvmToolchain(21)
}

val checkReleaseAdIds by tasks.registering {
    group = "verification"
    description = "Fails if the release build would use missing or Google test AdMob ids."
    val ids = releaseAdIds
    val prefix = googleTestAdPrefix
    doLast {
        val bad = ids.filterValues { it.isNullOrBlank() || it.startsWith(prefix) }.keys
        if (bad.isNotEmpty()) {
            throw GradleException(
                "The release build needs the real AdMob ids; missing or test ids for: ${bad.joinToString()}. " +
                    "Set them in ~/.gradle/gradle.properties or pass them with -P.",
            )
        }
    }
}

afterEvaluate {
    tasks.named("preReleaseBuild") { dependsOn(checkReleaseAdIds) }
}

dependencies {
    implementation(project(":pdf-engine"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.play.services.ads)
    implementation(libs.google.ump)
}
