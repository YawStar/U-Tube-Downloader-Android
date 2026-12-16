import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
// Version comes from ../version.properties (edit VERSION_NAME there)
val appVersionName: String = Properties().apply {
    rootProject.file("version.properties").inputStream().use { load(it) }
}.getProperty("VERSION_NAME").trim()
val appVersionCode: Int = run {
    val m = Regex("""^(\d+)\.(\d+)\.(\d+)$""").matchEntire(appVersionName)
        ?: throw GradleException("version.properties: VERSION_NAME must look like 1.0.0 (got '$appVersionName')")
    val (major, minor, patch) = m.destructured.toList().map { it.toInt() }
    require(minor in 0..99 && patch in 0..99) { "version.properties: MINOR and PATCH must be 0-99" }
    major * 10000 + minor * 100 + patch
}

android {
    namespace = "com.yawstar.utubedownloader"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.yawstar.utubedownloader"
        minSdk = 29
        targetSdk = 34
        versionCode = appVersionCode
        versionName = appVersionName
    }
    // Patch 71: one APK for every CPU type + a universal APK that has them all.
    // (The old ndk { abiFilters } line had to go: Gradle refuses abiFilters together with splits.)
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
            isUniversalApk = true
        }
    }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
    packaging { jniLibs { useLegacyPackaging = true } }

    applicationVariants.all {
        val variant = this
        variant.outputs
            .map { it as com.android.build.gradle.internal.api.BaseVariantOutputImpl }
            .forEach { output ->
                val abiFilter = output.filters
                    .firstOrNull { it.filterType == "ABI" }
                    ?.identifier
                    ?: "universal"
                val baseName = "YawStar-UTube-Downloader"
                output.outputFileName = "${baseName}-v${variant.versionName}-${abiFilter}.apk"
            }
    }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("io.github.junkfood02.youtubedl-android:library:0.18.1")
    implementation("io.github.junkfood02.youtubedl-android:ffmpeg:0.18.1")
}