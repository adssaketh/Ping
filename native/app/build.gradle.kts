plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Same numbers as today's Ping: `package.json` says 2.2.0, the build file says versionName "2.2", and Settings in the
// installed app shows "Version 2.2 (build 52)", so the installed versionCode is 52 (it came from GITHUB_RUN_NUMBER of
// the old workflow). A NEW workflow starts counting from 1 again, so the native build adds an offset: its versionCode
// must always be higher than 52 for the `prod` APK to install over the current Ping.
val runNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
val versionCodeOffset = 1000

android {
    namespace = "com.ping.sms"
    compileSdk { version = release(37) }

    defaultConfig {
        applicationId = "com.ping.sms"
        minSdk = 33
        targetSdk = 37
        versionCode = versionCodeOffset + runNumber
        versionName = "3.0.0-native"
        // Logo.dev PUBLISHABLE key (pk_...; made to sit in image URLs). Comes from the GitHub secret LOGO_DEV_KEY in CI, never from the code;
        // empty = no Logo.dev lookup (Google's favicon service and the bundled logos still work).
        buildConfigField("String", "LOGO_DEV_KEY", "\"${System.getenv("LOGO_DEV_KEY") ?: ""}\"")
    }

    signingConfigs {
        create("ping") {
            val path = System.getenv("PING_KEYSTORE_PATH")
            if (!path.isNullOrEmpty()) {
                storeFile = file(path)
                storePassword = System.getenv("PING_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("PING_KEY_ALIAS")
                keyPassword = System.getenv("PING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // Phase 7: R8 shrinks and optimises (names stay readable, see proguard-rules.pro); unused resources are removed.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (!System.getenv("PING_KEYSTORE_PATH").isNullOrEmpty()) {
                signingConfig = signingConfigs.getByName("ping")
            }
        }
    }

    flavorDimensions += "channel"
    productFlavors {
        // Test build that lives NEXT TO the current Ping and can only read (see master prompt A1b).
        create("dev") {
            dimension = "channel"
            applicationId = "com.ping.sms.dev"
            resValue("string", "app_name", "Ping Dev")
            buildConfigField("boolean", "READ_ONLY", "true")
        }
        // The real app: installs over the current Ping. Built in CI from Phase 1, installed on the phone in Phase 7.
        create("prod") {
            dimension = "channel"
            applicationId = "com.ping.sms"
            resValue("string", "app_name", "Ping")
            buildConfigField("boolean", "READ_ONLY", "false")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }

    testOptions {
        unitTests {
            isReturnDefaultValues = true
            isIncludeAndroidResources = true // Robolectric (Room and provider tests on the JVM)
            all { t ->
                // Robolectric reaches into JDK internals
                listOf("java.io", "java.lang", "java.util", "java.net", "java.nio", "sun.nio.ch", "java.text", "java.lang.reflect")
                    .forEach { t.jvmArgs("--add-opens=java.base/$it=ALL-UNNAMED") }
                t.jvmArgs("--add-exports=java.base/jdk.internal.access=ALL-UNNAMED")
                // Robolectric downloads its Android jars while testing; Maven Central often refuses GitHub's runners, so use Google's mirror of it.
                t.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
            }
        }
    }

    // Tests that must give the same answer on the JVM and on a real Android regex/ICU engine live in `src/sharedTest`
    // and are compiled into both the JVM tests and the instrumented tests (run on an emulator in CI).
    sourceSets {
        getByName("test") {
            kotlin.directories.add("src/sharedTest/java")
            resources.directories.add("src/sharedTest/resources")
        }
        getByName("androidTest") {
            kotlin.directories.add("src/sharedTest/java")
            resources.directories.add("src/test/resources")
            resources.directories.add("src/sharedTest/resources")
            assets.directories.add("schemas")
        }
    }
    defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
}

ksp {
    // Room writes its schema JSON here (committed): migrations are tested against it.
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.text)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.profileinstaller) // installs the Baseline Profile on first start (also for APKs installed outside a store)
    implementation(libs.haze)
    implementation(libs.haze.blur)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation("androidx.compose.ui:ui-test-junit4") // renders screens to PNG on the JVM (Robolectric native graphics)
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.icu4j)
    testImplementation(libs.androidx.work.testing)

    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}
