plugins {
    alias(libs.plugins.android.test)
}

// Baseline Profile generator + Macrobenchmarks for the `prod` RELEASE build (master prompt Phase 7).
// Only part of the build with `-Pbenchmarks` (settings.gradle.kts). Run by .github/workflows/native-benchmark.yml.
android {
    namespace = "com.ping.sms.benchmark"
    compileSdk { version = release(37) }

    defaultConfig {
        minSdk = 33
        targetSdk = 37
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    targetProjectPath = ":app"
    experimentalProperties["android.experimental.self-instrumenting"] = true

    flavorDimensions += "channel"
    productFlavors {
        create("dev") { dimension = "channel" }
        create("prod") { dimension = "channel" }
    }

    buildTypes {
        // measures the app's RELEASE variant (R8 on); this module's own APK is debug-signed
        create("release") {
            isDebuggable = true
            matchingFallbacks += listOf("release")
            signingConfig = signingConfigs.getByName("debug")
        }
    }
}

dependencies {
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.uiautomator)
    implementation(libs.androidx.benchmark.macro)
}

androidComponents {
    beforeVariants(selector().all()) { it.enable = it.buildType == "release" }
}
