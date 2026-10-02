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
        versionCode = 1
        versionName = "0.1.0-SNAPSHOT"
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

// The analyze-site skill passes a config file to ConfigCheckTest with -Pconfig=...
// LiveSitesTest hits real sites, so it only runs with -Plive (never in CI).
tasks.withType<Test>().configureEach {
    systemProperty("config", project.findProperty("config")?.toString() ?: "")
    systemProperty("live", project.hasProperty("live").toString())
    outputs.upToDateWhen { false }
    testLogging { showStandardStreams = true }
}
