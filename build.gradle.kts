plugins {
    // this is necessary to avoid the plugins to be loaded multiple times
    // in each subproject's classloader
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidMultiplatformLibrary) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.kover) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.aboutLibrariesAndroid) apply false
}

subprojects {
    // ktlint ve detekt yalnızca bizim yazdığımız kodu denetler; Compose kaynak üreticisinin
    // ürettiği dosyalar hariç. ktlint için dışlama .editorconfig'de ([**/build/generated/**]),
    // çünkü eklentinin `filter` ayarı KMP kaynak kümesi görevlerinde Windows'ta işlemiyor.

    // detekt: varsayılan kurallar + config/detekt/detekt.yml'deki ayarlar.
    // KMP modüllerinde düz `detekt` görevi kaynak bulamaz; kaynak kümesi görevlerine bağlanır.
    pluginManager.withPlugin("dev.detekt") {
        extensions.configure<dev.detekt.gradle.extensions.DetektExtension> {
            buildUponDefaultConfig.set(true)
            config.setFrom(rootProject.file("config/detekt/detekt.yml"))
        }
        tasks.withType<dev.detekt.gradle.Detekt>().configureEach {
            // Üretilmiş kod (Compose kaynakları, Room/KSP) denetlenmez. Desen, kaynak kökünden göreli yola
            // bakar; KSP klasörü kökün kendisi olduğundan mutlak yol da denetlenir.
            exclude("**/generated/**")
            exclude { it.file.invariantSeparatorsPath.contains("/build/generated/") }
        }
        tasks.named("detekt") {
            dependsOn(
                tasks.matching {
                    it.name.startsWith("detekt") &&
                        it.name.endsWith("SourceSet") &&
                        !it.name.startsWith("detektBaseline")
                },
            )
        }
    }
}
