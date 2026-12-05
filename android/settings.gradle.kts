// SOCCER LAB for Android (2026-12-05): the iOS app (../SoccerMax) rebuilt in Kotlin + Jetpack Compose.
// Same backend (Supabase), same purchases (RevenueCat, Google Play billing), same words (the iOS string catalog),
// same pictures and drill library (copied from ../SoccerMax/Resources at build time, see app/build.gradle.kts).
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
rootProject.name = "SoccerLab"
include(":app")
