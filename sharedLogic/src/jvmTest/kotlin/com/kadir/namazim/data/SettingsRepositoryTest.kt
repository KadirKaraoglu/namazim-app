package com.kadir.namazim.data

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.kadir.namazim.time.CalculationMethod
import com.kadir.namazim.time.CalculationSettings
import com.kadir.namazim.time.Coordinates
import com.kadir.namazim.time.MinuteAdjustments
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class SettingsRepositoryTest {
    private val dir: File = Files.createTempDirectory("namazim-settings").toFile()

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val corruptions = mutableListOf<Throwable>()

    /** Aynı dosya için süreçte tek DataStore olmalı; her test kendi dosyasını kullanır. */
    private fun storeAt(name: String = "settings.preferences_pb") =
        createSettingsDataStore(File(dir, name).absolutePath, onCorruption = { corruptions += it }, scope = scope)

    private val istanbul =
        SavedLocation(
            districtId = "963211",
            city = "İstanbul",
            district = "Fatih",
            coordinates = Coordinates(41.010, 28.970),
            timeZoneId = "Europe/Istanbul",
            source = LocationSource.DEVICE,
        )

    @AfterTest
    fun cleanup() {
        scope.cancel()
        dir.deleteRecursively()
    }

    @Test
    fun varsayilanlar() =
        runTest {
            assertEquals(UserSettings(), SettingsRepository(storeAt()).current())
        }

    @Test
    fun ayarlarYazilipOkunur() =
        runTest {
            val repo = SettingsRepository(storeAt())
            val calc = CalculationSettings(CalculationMethod.ISNA, MinuteAdjustments(imsak = -3, yatsi = 30))
            repo.setLocation(istanbul)
            repo.setMinPrayersPerDay(5)
            repo.setVibration(false)
            repo.setCalculation(calc)
            repo.setOnboardingCompleted(true)
            repo.setWidgetText(large = true, background = true)
            repo.setStatusNotification(true)
            assertEquals(
                UserSettings(
                    location = istanbul,
                    minPrayersPerDay = 5,
                    vibration = false,
                    calculation = calc,
                    onboardingCompleted = true,
                    widgetLargeText = true,
                    widgetTextBackground = true,
                    statusNotification = true,
                ),
                repo.current(),
            )
            repo.setLocation(null)
            assertNull(repo.current().location)
        }

    @Test
    fun kurulumGunuBirKezYazilir() =
        runTest {
            val repo = SettingsRepository(storeAt())
            repo.setSetupDateIfAbsent(LocalDate(2027, 4, 10))
            repo.setSetupDateIfAbsent(LocalDate(2027, 5, 1))
            assertEquals(LocalDate(2027, 4, 10), repo.current().setupDate)
        }

    @Test
    fun seriHosgorusuAralikDisiReddedilir() =
        runTest {
            val repo = SettingsRepository(storeAt())
            assertFailsWith<IllegalArgumentException> { repo.setMinPrayersPerDay(0) }
            assertFailsWith<IllegalArgumentException> { repo.setMinPrayersPerDay(6) }
        }

    @Test
    fun gecersizSaklananDegerVarsayilanaDoner() =
        runTest {
            val store = storeAt()
            val repo = SettingsRepository(store)
            repo.setLocation(istanbul)
            store.edit {
                it[intPreferencesKey("streak_min_prayers")] = 9
                it[stringPreferencesKey("location_time_zone")] = "Mars/Olympus"
            }
            repo.setCalculation(CalculationSettings(adjustments = MinuteAdjustments(imsak = -3)))
            store.edit {
                it[intPreferencesKey("adjust_ogle")] = 99
                it[stringPreferencesKey("calc_method")] = "BILINMEYEN"
            }
            val settings = repo.current()
            assertEquals(UserSettings.DEFAULT_MIN_PRAYERS, settings.minPrayersPerDay)
            // Geçersiz yöntem varsayılana döner; geçersiz öğle düzeltmesi 0 olur, imsak düzeltmesi korunur.
            assertEquals(CalculationSettings(adjustments = MinuteAdjustments(imsak = -3)), settings.calculation)
            assertNull(settings.location)
        }

    @Test
    fun bozukDosyaVarsayilanlaAcilir() =
        runTest {
            File(dir, "bozuk.preferences_pb").writeBytes(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8))
            val repo = SettingsRepository(storeAt("bozuk.preferences_pb"))
            assertEquals(UserSettings(), repo.current())
            assertEquals(1, corruptions.size)
            repo.setVibration(false)
            assertEquals(false, repo.current().vibration)
        }

    @Test
    fun tumAyarlarSilinir() =
        runTest {
            val repo = SettingsRepository(storeAt())
            repo.setLocation(istanbul)
            repo.setMinPrayersPerDay(1)
            repo.clear()
            assertEquals(UserSettings(), repo.current())
        }
}
