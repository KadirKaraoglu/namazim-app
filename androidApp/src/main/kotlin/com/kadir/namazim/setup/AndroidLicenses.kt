package com.kadir.namazim.setup

import android.content.Context
import com.kadir.namazim.R
import com.kadir.namazim.settings.LibraryInfo
import com.kadir.namazim.settings.LicenseText
import com.kadir.namazim.settings.OpenSourceLicenses
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Kütüphane lisansları: AboutLibraries eklentisinin derlemede ürettiği `res/raw/aboutlibraries.json` (CLAUDE.md,
 * "Kalite ve teslim": lisanslar derlemede üretilir). Ayrıştırma Android'in kendi `org.json`'ıyla; ek kütüphane yok.
 */
object AndroidLicenses {
    suspend fun load(context: Context): OpenSourceLicenses =
        withContext(Dispatchers.IO) {
            val json =
                JSONObject(
                    context.resources
                        .openRawResource(R.raw.aboutlibraries)
                        .bufferedReader()
                        .use { it.readText() },
                )
            val libraries = json.getJSONArray("libraries")
            val licenses = json.getJSONObject("licenses")
            OpenSourceLicenses(
                libraries =
                    (0 until libraries.length())
                        .map { i ->
                            val lib = libraries.getJSONObject(i)
                            val ids = lib.optJSONArray("licenses")
                            LibraryInfo(
                                name = lib.optString("name").ifBlank { lib.getString("uniqueId") },
                                version = lib.optString("artifactVersion").ifBlank { null },
                                licenseIds = ids?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty(),
                            )
                        }
                        // KMP kütüphaneleri platform başına ayrı paket (ör. ripple, ripple-android) ama aynı ad ve
                        // sürümle gelir; tek satır gösterilir. Liste bu ikiliyi anahtar kullanır, tekrarı çöker.
                        .groupBy { it.name to it.version }
                        .map { (_, same) -> same.first().copy(licenseIds = same.flatMap { it.licenseIds }.distinct()) }
                        .sortedBy { it.name.lowercase() },
                licenses =
                    licenses.keys().asSequence().associateWith { key ->
                        val license = licenses.getJSONObject(key)
                        LicenseText(license.optString("name", key), license.optString("content").ifBlank { null })
                    },
            )
        }
}
