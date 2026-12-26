package com.kadir.namazim.settings

/** Bir kütüphane: adı, sürümü ve lisanslarının anahtarları ([OpenSourceLicenses.licenses]). */
data class LibraryInfo(
    val name: String,
    val version: String?,
    val licenseIds: List<String>,
)

data class LicenseText(
    val name: String,
    val content: String?,
)

/** Derlemede üretilen kütüphane listesi (Android: AboutLibraries eklentisinin `res/raw/aboutlibraries.json`'ı). */
data class OpenSourceLicenses(
    val libraries: List<LibraryInfo>,
    val licenses: Map<String, LicenseText>,
)
