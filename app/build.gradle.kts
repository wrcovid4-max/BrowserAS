import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.thebrowser"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.thebrowser"
        minSdk = 30
        targetSdk = 36
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 2 // rises with every cloud build
        versionName = "0.2.0"
        // GeckoView ships native libraries for four CPU types (hundreds of MB in a debug APK, so installs crawl or stall).
        // Only matters when Gecko is included (hydrogen.gecko=true). arm64 covers nearly every phone; add "armeabi-v7a" for very old 32-bit phones or "x86_64" for an emulator.
        ndk { abiFilters += listOf("arm64-v8a") }
        // Gemini key is injected at build time from local.properties (untracked) or the GEMINI_API_KEY
        // environment variable (GitHub Actions secret). It is never committed, and users cannot enter their own.
        val geminiKey = localProps.getProperty("GEMINI_API_KEY") ?: System.getenv("GEMINI_API_KEY") ?: ""
        buildConfigField("String", "GEMINI_API_KEY", "\"$geminiKey\"")
        // Daily Business News keys (Twelve Data quotes, ExchangeRate-API). Same rule: build-time only, never committed.
        val twelveKey = localProps.getProperty("TWELVE_DATA_API_KEY") ?: System.getenv("TWELVE_DATA_API_KEY") ?: ""
        val fxKey = localProps.getProperty("FX_API_KEY") ?: System.getenv("FX_API_KEY") ?: ""
        buildConfigField("String", "TWELVE_DATA_API_KEY", "\"$twelveKey\"")
        buildConfigField("String", "FX_API_KEY", "\"$fxKey\"")
        // Optional proxy URL.
        buildConfigField("String", "GEMINI_PROXY_URL", "\"${localProps.getProperty("GEMINI_PROXY_URL", "")}\"")
    }
    // CI passes the saved keystore's path: the runner's default lookup is elsewhere and made a new key each build.
    signingConfigs {
        getByName("debug") {
            System.getenv("DEBUG_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }?.let { storeFile = file(it) }
        }
    }
    buildTypes {
        debug {
            // Installs next to any older "com.thebrowser" already on the phone, instead of clashing with its signature or version.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint { abortOnError = false }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":engine-chromium"))
    // Passkeys in WebView go through Credential Manager (WebView looks for it on the app classpath).
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    if (providers.gradleProperty("hydrogen.gecko").orNull != "false") implementation(project(":engine-gecko"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.biometric)
    implementation(libs.pdfbox.android) // saves PDF edits (annotations, forms, page changes); viewing uses the platform PdfRenderer
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation("androidx.compose.ui:ui-text-google-fonts:1.12.1")
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material3.adaptive)
    implementation(libs.compose.icons.core)
}
