// SPDX-License-Identifier: GPL-3.0-only
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "org.myonionfamily"
    compileSdk = 35
    defaultConfig {
        applicationId = "org.myonionfamily"
        minSdk = 26
        targetSdk = 35
        versionCode = 4
        versionName = "0.3.1-beta.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    bundle { language { enableSplit = false } }
    buildFeatures { compose = true; buildConfig = true }
    testOptions { unitTests.isIncludeAndroidResources = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint {
        abortOnError = true
        fatal += setOf("HardcodedText", "MissingTranslation")
    }
}
kotlin { jvmToolchain(17) }

dependencies {
    implementation(libs.work.runtime)
    implementation(libs.datastore)
    testImplementation(libs.work.testing)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.compose.ui)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.serialization.json)
    implementation(libs.okhttp)
    testImplementation(libs.junit)
    testImplementation(libs.mockwebserver)
    testImplementation(libs.robolectric)
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.junit)
}

apply(from = rootProject.file("gradle/verify-ui.gradle.kts"))

val licenseAssets = tasks.register<Sync>("prepareLicenseAssets") {
    from(rootProject.file("LICENSE")) { into("licenses") }
    from(rootProject.file("third_party")) { into("licenses") }
    into(layout.buildDirectory.dir("generated/licenseAssets"))
}
android.sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("generated/licenseAssets"))
tasks.named("preBuild") { dependsOn(licenseAssets) }
