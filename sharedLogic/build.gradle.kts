import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
    alias(libs.plugins.kover)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

kotlin {
    // Yalnızca testler için: Room ve DataStore testleri bilgisayarda (JVM) Android'siz çalışır.
    jvm()

    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "SharedLogic"
            isStatic = true
        }
    }

    android {
        namespace = "com.kadir.namazim.sharedLogic"
        compileSdk =
            libs.versions.android.compileSdk
                .get()
                .toInt()
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()

        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        // Saf Kotlin modülü: Android kaynakları yok (CLAUDE.md, "Platform ve teknoloji").
        withHostTest {}
    }

    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.datetime)
            api(libs.kotlinx.coroutines.core)
            implementation(libs.adhan)
            api(libs.room.runtime)
            api(libs.datastore.preferences.core)
            api(libs.okio)
        }
        androidMain.dependencies {
            // Android'in kendi SQLite sürücüsü; sürümü Room ile aynı yerden gelsin diye burada.
            api(libs.sqlite.framework)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        jvmTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.sqlite.bundled)
            implementation(libs.room.testing)
        }
    }
}

// Room: şema her sürümde JSON olarak dışa aktarılır, göç testleri bunları kullanır (G-150).
room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    // Room'un ürettiği veritabanı kurucusu her hedef için ayrı üretilir.
    listOf("kspAndroid", "kspJvm", "kspIosArm64", "kspIosSimulatorArm64").forEach { add(it, libs.room.compiler) }
}

// İş mantığı satır kapsamı en az %90 (G-171). CI `koverVerify` ile denetler.
kover {
    reports {
        // Room'un ürettiği kod sayılmaz; kapsam yalnızca bizim yazdığımız kodu ölçer.
        filters {
            excludes {
                classes("*_Impl", "*_Impl\$*", "*DatabaseConstructor")
            }
        }
        verify {
            rule {
                minBound(90)
            }
        }
    }
}
