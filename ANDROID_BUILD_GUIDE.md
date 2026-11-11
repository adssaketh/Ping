# Building Ping (native Kotlin app)

Ping lives in `native/` (Kotlin, Jetpack Compose, Material 3; minSdk 33, target/compile SDK 37). Application id `com.ping.sms`.

## Two builds

| Build | Application id | Use |
|---|---|---|
| `dev` | `com.ping.sms.dev` ("Ping Dev") | Test build. Installs NEXT TO a real Ping, can only READ messages, never becomes the default SMS app, never talks to Paddhu Pusthakam (dry run). |
| `prod` | `com.ping.sms` | The real app. Installs OVER the previous Ping (same id, same signing key) and keeps its data. |

## Build with GitHub Actions (normal way)

1. Push to `native-rewrite`.
2. Actions > **Build native Ping (Kotlin)**. Artifacts: `ping-native-dev-release-apk` and `ping-native-prod-release-apk`.
3. Other workflows (all start on push to `native-rewrite`): **Native migration test** (old Ping to new Ping on an emulator),
   **Native messaging test** (Ping as default SMS app, debug build, 10 checks), **Native release smoke test** (the minified,
   signed prod APK starts and handles an SMS).

The version code is `1000 + GITHUB_RUN_NUMBER`, always above the old app's 52, so the prod APK installs over it.

## Build locally

```
sudo apt-get install openjdk-21-jdk-headless          # a JDK, not only a JRE
# Android command-line tools in ~/android-sdk, then:
sdkmanager "platforms;android-37.0" "build-tools;37.0.0" platform-tools
echo "sdk.dir=$HOME/android-sdk" > native/local.properties
npm ci && node --experimental-strip-types --no-warnings native/tools/golden/gen-golden.mjs   # golden vectors, see native/tools/golden
cd native && ./gradlew :app:testDevDebugUnitTest :app:testProdDebugUnitTest
./gradlew :app:assembleDevRelease :app:assembleProdRelease
```

Allow 3 to 5 minutes per Gradle run and 4 GB of memory (the Gradle daemon dies on less).

## Release builds

R8 shrinks and optimises release builds and unused resources are removed. Class names stay readable (`proguard-rules.pro`,
`-dontobfuscate`) so crash traces in Settings > Logs can be read without a mapping file.

## Default SMS app

Ping meets Android's requirements for the default SMS role (`SMS_DELIVER`, `WAP_PUSH_DELIVER`, `RESPOND_VIA_MESSAGE`, `SENDTO`
filters; all in the `prod` manifest only). Set it in the app (Settings > Default SMS App) or in Android Settings > Apps >
Default apps > SMS app.
