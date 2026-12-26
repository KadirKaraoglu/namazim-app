import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
    alias(libs.plugins.aboutLibrariesAndroid)
}

// Geliştirici onayı olmadan açılmaz (G-228, G-229; gradle.properties). Namazım+ kapalıyken faturalandırma
// kütüphanesi ve Play kodu (src/plus) derlemeye girmez; yerine "yakında" deposu (src/noplus).
val plusEnabled = providers.gradleProperty("namazim.plus").map(String::toBoolean).getOrElse(false)
val emailEnabled = providers.gradleProperty("namazim.email").map(String::toBoolean).getOrElse(false)

// Yükleme anahtarı depoya asla girmez (Tur 10). `namazim.signing`, kullanıcının kendi ~/.gradle/gradle.properties
// dosyasında depo dışındaki imza dosyasının yolunu verir (storeFile, storePassword, keyAlias, keyPassword).
// "debug": mağaza sürümünü debug anahtarıyla imzalar, yalnızca cihaz denemesi için. Ayar yoksa mağaza sürümü
// imzasız derlenir (CI).
val signing = providers.gradleProperty("namazim.signing").orNull

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}
dependencies {
    implementation(project(":sharedUI"))
    implementation(project(":sharedLogic"))
    implementation(libs.glance.appwidget)
    if (plusEnabled) implementation(libs.billing.ktx)
    implementation(libs.work.runtime.ktx)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)

    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)
    // Geliştirici ekranı yalnızca debug sürümünde (G-067).
    debugImplementation(libs.compose.material3)
    debugImplementation(libs.compose.foundation)
}

android {
    namespace = "com.kadir.namazim"
    compileSdk =
        libs.versions.android.compileSdk
            .get()
            .toInt()

    defaultConfig {
        applicationId = "com.kadir.namazim"
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()
        targetSdk =
            libs.versions.android.targetSdk
                .get()
                .toInt()
        // Sürüm tek yerden (gradle.properties) gelir; versionCode ondan türetilir: 1.2.3 -> 10203 (G-168).
        val appVersion = providers.gradleProperty("namazim.versionName").get()
        val parts = Regex("""(\d+)\.(\d+)\.(\d+)""").matchEntire(appVersion)?.destructured?.toList()
        require(parts != null) { "namazim.versionName X.Y.Z biçiminde olmalı, bulunan: $appVersion" }
        val (major, minor, patch) = parts.map { it.toInt() }
        require(minor < 100 && patch < 100) { "Küçük sürüm ve yama 100'den küçük olmalı (versionCode çakışır)" }
        versionCode = major * 10000 + minor * 100 + patch
        versionName = appVersion
        buildConfigField("boolean", "NAMAZIM_PLUS", plusEnabled.toString())
        buildConfigField("boolean", "FEEDBACK_EMAIL", emailEnabled.toString())
    }
    sourceSets {
        getByName("main") {
            kotlin.directories.add(if (plusEnabled) "src/plus/kotlin" else "src/noplus/kotlin")
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    signingConfigs {
        if (signing != null && signing != "debug") {
            val props = Properties().apply { file(signing).inputStream().use(::load) }
            create("upload") {
                storeFile = file(props.getProperty("storeFile"))
                storePassword = props.getProperty("storePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        release {
            signingConfig =
                when (signing) {
                    null -> null
                    "debug" -> signingConfigs.getByName("debug")
                    else -> signingConfigs.getByName("upload")
                }
            // R8 + kaynak küçültme (Tur 10); kurallar kütüphanelerden gelir, gerekirse proguard-rules.pro'ya eklenir.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}
