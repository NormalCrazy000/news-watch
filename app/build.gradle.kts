plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.newswatch"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.newswatch"
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = "1.0.2-SNAPSHOT"
    }

    signingConfigs {
        // Only the release pipeline sets these variables. Empty instead of null when missing: with
        // null, the Android plugin skips signing and silently builds an unsigned APK.
        create("release") {
            storeFile = File(System.getenv("NEWSWATCH_KEYSTORE_FILE").orEmpty())
            storePassword = System.getenv("NEWSWATCH_KEYSTORE_PASSWORD").orEmpty()
            keyAlias = "newswatch"
            // PKCS12 keystores have one password for both the file and the key.
            keyPassword = storePassword
        }
    }
    buildTypes {
        debug {
            // Signed with another key, so it must be another app to install next to the official one.
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.okhttp)
    implementation(libs.jsoup)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    // Real org.json for JVM tests; the Android one is a stub there.
    testImplementation(libs.org.json)
}

// Fail with a clear message when the key is missing. Checked when signing, not at configuration
// time, so that debug builds and tests work without the key.
tasks.matching { it.name == "validateSigningRelease" }.configureEach {
    val signing = android.signingConfigs.getByName("release")
    // The password is not a task input: without this, a past success would skip the check.
    outputs.upToDateWhen { false }
    doFirst {
        if (signing.storeFile?.isFile != true || signing.storePassword.isNullOrEmpty()) {
            throw GradleException(
                "Release signing key missing: set NEWSWATCH_KEYSTORE_FILE to an existing keystore " +
                    "and NEWSWATCH_KEYSTORE_PASSWORD to its password. For local use, build the debug variant."
            )
        }
    }
}

// The analyze-site skill passes a config file to ConfigCheckTest with -Pconfig=...
// LiveSitesTest hits real sites, so it only runs with -Plive (never in CI).
tasks.withType<Test>().configureEach {
    systemProperty("config", project.findProperty("config")?.toString() ?: "")
    systemProperty("live", project.hasProperty("live").toString())
    outputs.upToDateWhen { false }
    testLogging { showStandardStreams = true }
}
