pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "PingNative"
include(":app")
// The benchmark module (Baseline Profile + Macrobenchmarks) is only part of the build when asked for: `-Pbenchmarks`.
// Normal builds, tests and the release APKs never see it, so it cannot break them.
if (providers.gradleProperty("benchmarks").isPresent) include(":benchmark")
