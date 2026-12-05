import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

/** Keys and ids come from the environment (CI secrets) or android/local.properties, never from git. */
fun secret(name: String): String {
    System.getenv(name)?.takeIf { it.isNotBlank() }?.let { return it }
    val f = rootProject.file("local.properties")
    if (f.exists()) {
        val p = Properties().apply { f.inputStream().use { load(it) } }
        p.getProperty(name)?.let { return it }
    }
    return ""
}

android {
    namespace = "com.skillerai.soccerlab"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.skillerai.soccerlab"
        minSdk = 26
        targetSdk = 36
        versionCode = (System.getenv("VERSION_CODE") ?: "1").toInt()
        versionName = "1.0.0"
        buildConfigField("String", "REVENUECAT_API_KEY", "\"${secret("REVENUECAT_GOOGLE_API_KEY")}\"")
        buildConfigField("String", "POSTHOG_PROJECT_TOKEN", "\"${secret("POSTHOG_PROJECT_TOKEN")}\"")
        buildConfigField("String", "POSTHOG_HOST", "\"${secret("POSTHOG_HOST").ifBlank { "https://us.i.posthog.com" }}\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${secret("GOOGLE_WEB_CLIENT_ID")}\"")
    }

    // Release signing: the upload key from CI secrets (ANDROID_KEYSTORE_BASE64 is decoded to upload.jks by the
    // workflow). Without it the release build is unsigned and only the debug build installs.
    signingConfigs {
        create("upload") {
            val ks = rootProject.file("upload.jks")
            if (ks.exists()) {
                storeFile = ks
                storePassword = secret("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = secret("ANDROID_KEY_ALIAS").ifBlank { "upload" }
                keyPassword = secret("ANDROID_KEY_PASSWORD").ifBlank { secret("ANDROID_KEYSTORE_PASSWORD") }
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (rootProject.file("upload.jks").exists()) signingConfig = signingConfigs.getByName("upload")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    androidResources {
        noCompress += listOf("json", "mp4", "webp", "jpg", "png")
    }
    sourceSets["main"].assets.srcDirs(layout.buildDirectory.dir("generated/ios"))
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

// ---- one source for both apps ------------------------------------------------------------------------------------
// The pictures, videos, fonts, drill library and 3D stage are the iOS app's own files, copied in at build time; the
// words come from the iOS string catalog (Localizable.xcstrings), turned into one JSON table per language.
val ios = rootProject.file("../SoccerMax")
val iosAssets = layout.buildDirectory.dir("generated/ios")

val copyIosResources by tasks.registering(Sync::class) {
    from(File(ios, "Resources")) {
        include("library.json", "Players/**", "Technique/**", "Stadiums/**", "Mascot/**", "Gear/**", "Covers/**",
            "Portraits/**", "DrillVideos/**", "Matchday/**", "Fonts/*.ttf")
    }
    from(File(ios, "Stage")) { into("Stage") }
    into(iosAssets)
    preserve { include("i18n/**") }
}

val makeStrings by tasks.registering {
    val catalog = File(ios, "Resources/Localizable.xcstrings")
    // strings only the Android app has (Play Store wording), with their translations
    val extra = file("i18n-android.json")
    val out = iosAssets.map { it.dir("i18n") }
    inputs.file(catalog)
    inputs.file(extra)
    outputs.dir(out)
    doLast {
        // iOS formats (%lld, %@, %1$@) become Java ones (%d, %s, %1$s); plurals are {"one":..,"other":..}
        fun java(s: String) = s.replace(Regex("%(\\d+\\$)?lld")) { "%" + it.groupValues[1] + "d" }
            .replace(Regex("%(\\d+\\$)?ld")) { "%" + it.groupValues[1] + "d" }
            .replace(Regex("%(\\d+\\$)?@")) { "%" + it.groupValues[1] + "s" }
        @Suppress("UNCHECKED_CAST")
        val strings = (JsonSlurper().parse(catalog) as Map<String, Any?>)["strings"] as Map<String, Map<String, Any?>>
        val langs = listOf("en", "de", "nl", "pt", "es", "fr", "it")
        val dir = out.get().asFile.apply { mkdirs() }
        for (lang in langs) {
            val table = sortedMapOf<String, Any>()
            for ((key, entry) in strings) {
                @Suppress("UNCHECKED_CAST")
                val loc = (entry["localizations"] as? Map<String, Map<String, Any?>>)?.get(lang) ?: continue
                @Suppress("UNCHECKED_CAST")
                val unit = loc["stringUnit"] as? Map<String, Any?>
                @Suppress("UNCHECKED_CAST")
                val plural = ((loc["variations"] as? Map<String, Any?>)?.get("plural")) as? Map<String, Map<String, Map<String, Any?>>>
                when {
                    unit != null -> table[java(key)] = java(unit["value"] as String)
                    plural != null -> table[java(key)] = plural.mapValues { java(it.value["stringUnit"]!!["value"] as String) }
                }
            }
            @Suppress("UNCHECKED_CAST")
            for ((key, byLang) in JsonSlurper().parse(extra) as Map<String, Map<String, String>>) {
                table[key] = if (lang == "en") key else (byLang[lang] ?: key)
            }
            File(dir, "$lang.json").writeText(JsonOutput.toJson(table))
        }
    }
}
makeStrings { mustRunAfter(copyIosResources) }
tasks.named("preBuild") { dependsOn(copyIosResources, makeStrings) }

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.06.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.1")
    implementation("androidx.navigation:navigation-compose:2.9.1")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    // pictures, video, the camera (film review, food scan) and on-device pose (ML Kit, as Apple Vision on iOS)
    implementation("io.coil-kt.coil3:coil-compose:3.2.0")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.2.0")
    implementation("androidx.media3:media3-exoplayer:1.7.1")
    implementation("androidx.media3:media3-ui:1.7.1")
    implementation("com.google.mlkit:pose-detection:18.0.0-beta5")

    // backend: Supabase (auth, database, edge functions), RevenueCat (Google Play billing), PostHog
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.browser:browser:1.8.0")
    implementation("androidx.credentials:credentials:1.5.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.5.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("com.revenuecat.purchases:purchases:9.1.0")
    implementation("com.revenuecat.purchases:purchases-ui:9.1.0")
    implementation("com.posthog:posthog-android:3.18.0")
}
