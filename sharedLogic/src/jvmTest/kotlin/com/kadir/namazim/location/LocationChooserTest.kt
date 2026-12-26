package com.kadir.namazim.location

import com.kadir.namazim.data.LocationSource
import com.kadir.namazim.data.SavedLocation
import com.kadir.namazim.data.SettingsRepository
import com.kadir.namazim.data.createSettingsDataStore
import com.kadir.namazim.time.Coordinates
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
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class LocationChooserTest {
    private val dir: File = Files.createTempDirectory("namazim-location").toFile()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val settings =
        SettingsRepository(createSettingsDataStore(File(dir, "s.preferences_pb").absolutePath, scope = scope))

    // 2026-10-18 23:30 İstanbul = 20:30 UTC.
    private var now = Instant.parse("2026-10-18T20:30:00Z")
    private val chooser = LocationChooser(settings) { now }

    private fun city(name: String) = Districts.cities.first { it.name == name }

    private val fatih get() = city("İstanbul").districts.first { it.name == "Fatih" }
    private val ipekyolu get() = city("Van").districts.first { it.name == "İpekyolu" }

    @AfterTest
    fun cleanup() {
        scope.cancel()
        dir.deleteRecursively()
    }

    @Test
    fun t607_listedenSecimIlceVeMerkezKoordinatiniKaydeder() =
        runTest {
            chooser.choose(ipekyolu)
            val saved = settings.current().location!!
            assertEquals(ipekyolu.id, saved.districtId)
            assertEquals("İpekyolu", saved.district)
            assertEquals(ipekyolu.coordinates, saved.coordinates)
            assertEquals(TURKIYE_TIME_ZONE, saved.timeZoneId)
            assertEquals(LocationSource.LIST, saved.source)
        }

    @Test
    fun t608_konumumuBulEnYakinIlceyiKaydederCihazKonumunuSaklamaz() =
        runTest {
            val near = Coordinates(ipekyolu.coordinates.latitude + 0.01, ipekyolu.coordinates.longitude)
            val result = chooser.chooseFromDevice(near)
            assertEquals(DeviceLocationResult.Saved(ipekyolu), result)
            val saved = settings.current().location!!
            assertEquals(
                ipekyolu.coordinates,
                saved.coordinates,
                "Cihazın konumu değil, ilçe merkezinin koordinatı saklanır",
            )
            assertEquals(LocationSource.DEVICE, saved.source)
        }

    @Test
    fun t608_turkiyeDisiKayitliKonumuDegistirmez() =
        runTest {
            chooser.choose(fatih)
            assertIs<DeviceLocationResult.OutsideTurkey>(chooser.chooseFromDevice(Coordinates(52.52, 13.405)))
            assertEquals(fatih.id, settings.current().location!!.districtId)
        }

    @Test
    fun t609_acilistaIlceDegistiyseGunceller() =
        runTest {
            chooser.chooseFromDevice(fatih.coordinates)
            val change = chooser.refreshFromDevice(ipekyolu.coordinates)
            assertEquals(DistrictChange(from = "Fatih, İstanbul", to = ipekyolu), change)
            assertEquals(ipekyolu.id, settings.current().location!!.districtId)
            assertNull(chooser.refreshFromDevice(ipekyolu.coordinates), "Aynı ilçede değişiklik yok")
        }

    @Test
    fun t609_listedenSecilmisKonumaVeTurkiyeDisinaDokunulmaz() =
        runTest {
            chooser.choose(fatih)
            assertNull(chooser.refreshFromDevice(ipekyolu.coordinates))
            assertEquals(fatih.id, settings.current().location!!.districtId)

            chooser.chooseFromDevice(fatih.coordinates)
            assertNull(chooser.refreshFromDevice(Coordinates(52.52, 13.405)))
            assertEquals(fatih.id, settings.current().location!!.districtId)
        }

    @Test
    fun t609_konumYokkenAcilistaBirSeyYapilmaz() =
        runTest {
            assertNull(chooser.refreshFromDevice(ipekyolu.coordinates))
            assertFalse(chooser.migrateLegacy())
            assertNull(settings.current().location)
        }

    @Test
    fun t610_eskiKayitEnYakinIlceyeTasinirKaynakKorunur() =
        runTest {
            val legacy =
                SavedLocation(
                    districtId = "istanbul",
                    city = "İstanbul",
                    district = "İstanbul",
                    coordinates = Coordinates(41.019, 28.948),
                    timeZoneId = TURKIYE_TIME_ZONE,
                    source = LocationSource.DEVICE,
                )
            settings.setLocation(legacy)
            assertTrue(chooser.migrateLegacy())
            val saved = settings.current().location!!
            assertEquals(fatih.id, saved.districtId)
            assertEquals(LocationSource.DEVICE, saved.source)
            assertFalse(chooser.migrateLegacy(), "İkinci kez taşınmaz")
        }

    @Test
    fun t610_ilceKimligiOlmayanKayitDaTasinir() =
        runTest {
            settings.setLocation(
                SavedLocation(null, "Van", "Van", ipekyolu.coordinates, TURKIYE_TIME_ZONE, LocationSource.LIST),
            )
            assertTrue(chooser.migrateLegacy())
            assertEquals(ipekyolu.id, settings.current().location!!.districtId)
        }

    @Test
    fun kayitliKonumunAdiListedekiyleAyni() {
        assertEquals("Fatih, İstanbul", fatih.toSavedLocation(LocationSource.LIST).displayName)
        val kirsehir = city("Kırşehir").districts.first { it.name == MERKEZ }
        assertEquals("Kırşehir", kirsehir.toSavedLocation(LocationSource.LIST).displayName)
    }

    @Test
    fun ilkSecimKurulumGunuOlurSonrakilerDegistirmez() =
        runTest {
            chooser.choose(fatih)
            assertEquals(LocalDate(2026, 10, 18), settings.current().setupDate)
            now = Instant.parse("2026-10-25T09:00:00Z")
            chooser.chooseFromDevice(ipekyolu.coordinates)
            assertEquals(LocalDate(2026, 10, 18), settings.current().setupDate)
        }

    @Test
    fun turkiyeDisiKurulumGunuYazmaz() =
        runTest {
            chooser.chooseFromDevice(Coordinates(52.52, 13.405))
            assertNull(settings.current().setupDate)
        }
}
