import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

fun signingProp(name: String): String =
    System.getenv(name)?.trim()?.takeIf { it.isNotBlank() }
        ?: localProps.getProperty(name)?.trim()?.takeIf { it.isNotBlank() }
        ?: ""

val signingKeystorePath = signingProp("SIGNING_KEYSTORE_PATH")
val signingKeystoreFile = signingKeystorePath.takeIf { it.isNotBlank() }?.let { rootProject.file(it) }
val hasReleaseSigning = signingKeystoreFile != null && signingKeystoreFile.exists()

android {
    namespace = "com.snut.assistant"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.snut.assistant"
        minSdk = 26
        targetSdk = 35
        versionCode = 16
        versionName = "2.5"
        manifestPlaceholders["appLabel"] = "陕理工助手"
        buildConfigField("String", "CAMPUS_NET_KEY_B64", "\"${signingProp("CAMPUS_NET_KEY_B64")}\"")
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    androidResources {
        localeFilters += listOf("zh", "en")
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
                "META-INF/androidx/**",
                "META-INF/*.version",
                "META-INF/*.kotlin_module",
                "DebugProbesKt.bin",
                "kotlin/**/*.kotlin_builtins",
                "kotlin/**/*.kotlin_metadata"
            )
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = signingKeystoreFile
                storePassword = signingProp("SIGNING_STORE_PASSWORD")
                keyAlias = signingProp("SIGNING_KEY_ALIAS")
                keyPassword = signingProp("SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-beta"
            manifestPlaceholders["appLabel"] = "陕理工助手(测试)"
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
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
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    // Room local cache
    val roomVersion = "2.7.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    // WorkManager background sync
    implementation("androidx.work:work-runtime-ktx:2.10.0")

    // Encrypted storage for cookies/session
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    // Network & HTML parsing
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jsoup:jsoup:1.18.1")

    // Kyant0 AndroidLiquidGlass (Backdrop) for real-time refractive liquid glass UI (minSdk 21+)
    implementation("io.github.kyant0:backdrop:1.0.6")

    // Lightweight offline QR code generator & camera scanner (zero Google Play Services)
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")

    testImplementation("junit:junit:4.13.2")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
