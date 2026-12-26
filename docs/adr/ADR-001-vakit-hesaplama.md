# ADR-001: Vakit hesaplama motoru

**Durum:** Kabul edildi (2026-10-16): Diyanet yöntemi için **Seçenek B** (kendi hesabımız), diğer yöntemler için Seçenek A (adhan). Aşağıdaki "Doğrulama sonucu" bölümüne bakın.
**Tarih:** 2026-10-15 (öneri), 2026-10-16 (karar)
**Karar verenler:** Kadir Karaoğlu (ürün sahibi), Claude (uygulayıcı)
**İlgili gereksinimler:** G-029, G-030, G-031, G-033, G-035, G-040, G-041, G-043, G-046

## Bağlam

Namazım'ın her şeyi vakit saatlerine dayanır: widget aşamaları, alarmlar, seri. Saat yanlışsa ürün değersizleşir. Kısıtlar:

- **Tamamen çevrimdışı.** Uygulama hiçbir servise bağlanmaz (G-046). Diyanet API'si bu yüzden baştan elendi: istek limiti tüm kullanıcılara ortak olurdu, anahtar APK'dan çıkarılabilirdi, kendi sunucumuz gerekirdi.
- **KMP `commonMain`.** Hesap `sharedLogic` modülünde, Android ve iOS'ta aynı kodla çalışmalı.
- **Doğruluk.** Türkiye'de Diyanet takvimiyle **aynı dakika**, en fazla 1 dk istisna (G-041). Yurt dışında ve diğer yöntemlerde en fazla 2 dk.
- **Girdi** Türkiye'de ilçe merkezi koordinatıdır (G-040). Dakikaya yuvarlama Diyanet ile aynı kuralla yapılır (G-035).
- **Kapsam:** Yurt dışı desteklenir ve diğer yöntemler seçilebilir (G-029, G-030). Yüksek enlem için görünmez bir varsayılan kural gerekir (G-031). Yatsının bitişi imsaktır (G-033).

Diyanet'in yayımladığı saatler saf astronomik değerler değildir. Bildiğimiz kadarıyla imsak için 18°, yatsı için 17° açı kullanılır ve vakitlere birkaç dakikalık **temkin** payları eklenir. Bu payların kesin değerleri hafızadan alınmayacak, referans tablolarla ölçülerek bulunacak.

## Karar

Hesaplama motoru olarak **adhan-kotlin (`com.batoulapps.adhan:adhan2`)** kullanılır. Kütüphane, projeye ait bir arayüzün (`PrayerTimeEngine`) arkasına yerleştirilir. Diyanet ile aynı dakikayı tutturmak için kütüphanenin `TURKEY` yöntemi temel alınır; üzerine **ölçülerek bulunan temkin düzeltmeleri** (`prayerAdjustments`) ve Diyanet yuvarlaması bizim katmanımızda uygulanır.

Doğrulama testi G-041'i tutturamazsa ya da kütüphane projenin Kotlin ve kotlinx-datetime sürümleriyle derlenemezse, aynı arayüzün arkasına **kendi güneş konumu hesabımız** yazılır (Seçenek B). Uygulamanın geri kalanı bu değişiklikten etkilenmez.

## Değerlendirilen seçenekler

### Seçenek A: adhan-kotlin (adhan2)

| Boyut | Değerlendirme |
|---|---|
| Karmaşıklık | Düşük. Hazır API; yalnızca uyarlama katmanını biz yazarız. |
| Maliyet | Yok (MIT lisansı). |
| Platform | KMP kütüphanesi; JVM, iOS, JS, Wasm vb. hedefler yayımlanıyor. Android'de kotlinx-datetime için API 26 ya da desugaring gerekiyor; minSdk 26 bu şartı karşılar. |
| Olgunluk | Batoul Apps'in Adhan ailesi (Swift, JS, Java) yıllardır yaygın kullanımda. Kotlin MP sürümü ise hâlâ 0.0.x serisinde (son sürüm 0.0.7). |
| Diyanet uyumu | `TURKEY` yöntemi kütüphanede açıkça "Diyanet approximation" (yaklaşık) olarak tanımlı: imsak 18°, yatsı 17°, yönteme özel düzeltme yok. Temkin payları bizim eklememiz gerekir. |

**Artıları:** Hızlı başlangıç. Test edilmiş astronomi kodu. Diğer yöntemler (MWL, ISNA, Ümmü'l-Kurâ…) ve yüksek enlem kuralları (`MIDDLE_OF_THE_NIGHT`, `SEVENTH_OF_THE_NIGHT`, `TWILIGHT_ANGLE`) hazır geliyor; G-030 ve G-031 bedavaya karşılanıyor.

**Eksileri:** Sürüm 1.0 öncesi olduğu için API değişebilir. kotlinx-datetime sürüm uyumu riski var (0.7 sürümünde `Instant` türü `kotlin.time`'a taşındı; kütüphanenin hangi sürüme bağlı olduğu doğrulanmalı). Diyanet uyumu "yaklaşık" olduğundan ek katmanımız şart.

### Seçenek B: Kendi güneş konumu hesabımız

| Boyut | Değerlendirme |
|---|---|
| Karmaşıklık | Orta. 200–300 satırlık, iyi bilinen formüller (güneş sapması, zaman denklemi, saat açısı). Asıl iş, kenar durumların testi. |
| Maliyet | Geliştirme süresi; bağımlılık yok. |
| Platform | Saf Kotlin, her hedefte çalışır. |
| Diyanet uyumu | Her ayrıntı (temkin, yuvarlama, rakım) tamamen bizim kontrolümüzde. |

**Artıları:** Dış bağımlılık ve sürüm riski yok. Diyanet'in kurallarını birebir modelleyebiliriz.

**Eksileri:** Diğer yöntemleri ve yüksek enlem kurallarını da kendimiz yazmamız gerekir. Hata riski bizde. Bakım yükü kalıcıdır.

### Seçenek C: Diyanet API'si (reddedildi)

G-046 ile reddedildi. İnternet ve sunucu gerektirir, istek limiti ortak olur, anahtar güvenliği sağlanamaz, kullanım şartları belirsizdir.

## Ödünleşim analizi

Belirleyici soru şu: **Kütüphanenin astronomik hesabı, bizim eklediğimiz temkin ve yuvarlama katmanıyla Diyanet'i dakikası dakikasına tutturabiliyor mu?**

- Tutturuyorsa A açık ara üstündür: daha az kod, diğer yöntemler hazır, astronomi kısmı yıllarca sahada denenmiş.
- Tutturamıyorsa sorun büyük ihtimalle temkinde ya da yuvarlamada olur ve bu iki şey zaten bizim katmanımızda. Yani A'dan B'ye geçme ihtimali düşük ama sıfır değil. Örneğin Diyanet rakım ya da farklı bir güneş konumu modeli kullanıyorsa B gerekebilir.

Bu yüzden karar "A ile başla, ama arayüzün arkasında" şeklinde. B'ye geçiş maliyeti sadece motor sınıfıyla sınırlı kalır.

## Sonuçlar

**Kolaylaşan:** 2. geliştirme adımı (vakit hesaplama) hızlı başlar. Diğer yöntemler ve yüksek enlem kuralları ek iş gerektirmez.

**Zorlaşan:** Temkin değerlerini veriyle bulup gerekçelendirmek gerekir. Kütüphane sürümleri dikkatle sabitlenmeli.

**Sonra yeniden bakılacak:**
- adhan2 1.0'a çıktığında ya da API'si değiştiğinde.
- Diyanet hesap yöntemini değiştirirse; referans testleri bunu yakalar.

## Arayüz taslağı (sharedLogic)

```kotlin
interface PrayerTimeEngine {
    /** Verilen namaz günü için vakitler; Diyanet yuvarlaması ve kullanıcı düzeltmeleri uygulanmış. */
    fun timesFor(date: LocalDate, location: Coordinates, settings: CalculationSettings): DailyPrayerTimes
}

data class DailyPrayerTimes(
    val imsak: Instant, val gunes: Instant, val ogle: Instant,
    val ikindi: Instant, val aksam: Instant, val yatsi: Instant,
    val ertesiImsak: Instant,   // yatsının bitişi (G-033)
)
```

Adlar uygulama sırasında kodun geri kalanına göre ayarlanabilir; önemli olan tek giriş noktası olması.

## Eylemler

1. [x] Diyanet'in sitesinden referans vakitleri al (G-038): İstanbul, Ankara, Van, Edirne, Trabzon, Antalya ve Berlin; dört mevsime yayılan tarihler. `sharedLogic/src/commonTest/resources/` altında test verisi olarak sakla.
2. [x] adhan2'nin güncel sürümünü Maven Central'dan doğrula, kotlinx-datetime ve Kotlin 2.4 uyumunu bir deneme derlemesiyle kontrol et.
3. [x] Doğrulama testi: `TURKEY` yöntemi + yuvarlama ile farkları ölç; temkin değerlerini veriden çıkar ve aynı dakika hedefini (G-041) test et.
4. [x] Sonuca göre bu ADR'nin durumunu "Kabul edildi" yap ya da B'ye geç ve gerekçeyi buraya ekle.
5. [x] `PrayerTimeEngine` ve testlerini yaz, `folderinfo.md`'yi güncelle.

## Doğrulama sonucu (2026-10-16)

Diyanet'in 6 Türk şehri × 396 gün (16.632 değer) tablosu ile ölçüldü.

- adhan2 0.0.7'nin `TURKEY` yöntemi temkini içeriyor (güneş −7, öğle +5, ikindi +4, akşam +7) ama Diyanet'i tutturamıyor: imsak/güneş/öğle ~%88, ikindi %66, **akşam %37, yatsı %26** aynı dakika.
- Sebep: adhan güneş konumunu her vakit için ayrı hesaplıyor; **Diyanet ise günde bir kez, 00:00 UT'de** hesaplayıp bütün vakitlerde aynı değeri kullanıyor. Akşam vakitlerinde bu, mevsime göre ±1 dk'lık bir dalga yaratıyor.
- Bu modelle (temkin resmî kaynakla doğrulandı: imsak 0, güneş −7, öğle +5, ikindi +4, akşam +7, yatsı 0) ve Diyanet'e en iyi uyan bölge koordinatlarıyla **%98,4 aynı dakika**; kalan %1,6'nın tamamı ±1 dk ve hesaplanan an dakikanın tam ortasına (±3,6 sn) düşüyor.
- adhan'ın iç astronomi fonksiyonları dışarıya açık olmadığından model kendi koddur (`DiyanetEngine`, ~150 satır).
- Yurt dışı: yatsı 16°; 45° ötesinin yaz takdir kuralı çözülmedi → ikinci sürüm (G-203, A-013).

Ek bulgu: Diyanet her ilçe için ayrı vakit vermiyor ve bölge koordinatlarını yayımlamıyor → konum modeli Diyanet bölge listesi oldu (G-199). **Sonra (G-222, 2026-10-18):** Diyanet'in sitesi toplu indirmeyi engellediği için açık kaynak ilçe listesine (OpenStreetMap) dönüldü; ilçe merkezi Diyanet'in noktasından birkaç km farklı olabildiği için Türkiye'de zaman zaman 1 dk fark kabul edildi. Motor değişmedi.

## Kaynaklar

- adhan-kotlin deposu: https://github.com/batoulapps/adhan-kotlin
- klibs.io paket sayfası: https://klibs.io/project/batoulapps/adhan-kotlin
- Diyanet temkin: https://vakithesaplama.diyanet.gov.tr/temkin.php
- Diyanet Avrupa takvimleri açıklaması: https://www.diyanet.be (İmsak ve yatsı vakitlerine ilişkin açıklama, PDF)
