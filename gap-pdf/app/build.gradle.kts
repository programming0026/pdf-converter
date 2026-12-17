import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

/**
 * Reads a setting from an environment variable and, if it is not set, from a Gradle property
 * (`~/.gradle/gradle.properties` or `-P`).
 */
fun setting(env: String, property: String): String? =
    System.getenv(env)?.takeIf { it.isNotBlank() } ?: providers.gradleProperty(property).orNull?.takeIf { it.isNotBlank() }

val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
fun signingValue(env: String, key: String): String? =
    System.getenv(env)?.takeIf { it.isNotBlank() } ?: keystoreProperties.getProperty(key)

val signingStoreFile = signingValue("GAP_KEYSTORE_FILE", "storeFile")
val signingStorePassword = signingValue("GAP_KEYSTORE_PASSWORD", "storePassword")
val signingKeyAlias = signingValue("GAP_KEY_ALIAS", "keyAlias")
val signingKeyPassword = signingValue("GAP_KEY_PASSWORD", "keyPassword")
val hasSigning = listOf(signingStoreFile, signingStorePassword, signingKeyAlias, signingKeyPassword).all { !it.isNullOrBlank() }

val releaseAdIds = mapOf(
    "GAP_ADMOB_APP_ID" to setting("GAP_ADMOB_APP_ID", "gap.admob.appId"),
    "GAP_ADMOB_BANNER_ID" to setting("GAP_ADMOB_BANNER_ID", "gap.admob.bannerId"),
    "GAP_ADMOB_INTERSTITIAL_ID" to setting("GAP_ADMOB_INTERSTITIAL_ID", "gap.admob.interstitialId"),
)
val googleTestAdPrefix = "ca-app-pub-3940256099942544"

val testAppId = "ca-app-pub-3940256099942544~3347511713"
val testBannerId = "ca-app-pub-3940256099942544/9214589741"
val testInterstitialId = "ca-app-pub-3940256099942544/1033173712"

android {
    namespace = "com.juniverse.gap"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.juniverse.gap.pdf"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        manifestPlaceholders["admobAppId"] = testAppId
        buildConfigField("String", "ADMOB_BANNER_ID", "\"$testBannerId\"")
        buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"$testInterstitialId\"")
    }

    signingConfigs {
        if (hasSigning) {
            create("release") {
                storeFile = rootProject.file(signingStoreFile!!)
                storePassword = signingStorePassword
                keyAlias = signingKeyAlias
                keyPassword = signingKeyPassword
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
            if (hasSigning) signingConfig = signingConfigs.getByName("release")
            manifestPlaceholders["admobAppId"] = releaseAdIds["GAP_ADMOB_APP_ID"] ?: testAppId
            buildConfigField("String", "ADMOB_BANNER_ID", "\"${releaseAdIds["GAP_ADMOB_BANNER_ID"] ?: testBannerId}\"")
            buildConfigField(
                "String", "ADMOB_INTERSTITIAL_ID", "\"${releaseAdIds["GAP_ADMOB_INTERSTITIAL_ID"] ?: testInterstitialId}\"",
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
                    "Set the environment variables GAP_ADMOB_APP_ID, GAP_ADMOB_BANNER_ID and GAP_ADMOB_INTERSTITIAL_ID.",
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

    testImplementation(libs.junit)
}
