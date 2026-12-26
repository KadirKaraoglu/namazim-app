# Namazım – Test planı

Kapsam: `sharedLogic` iş mantığı (aşama çizelgesi, vakit hesaplama, seri, sahne seçici) ve bunların Android'deki karşılıkları. Kurallar özel geliştirme deposundaki belgelerdedir. **Bu depoda Diyanet tabloları yoktur:** T-001 regresyon testi, T-602 hesap noktasıyla karşılaştırma olarak çalışır, T-002 burada yoktur; tablolarla karşılaştırma özel depoda yapılır. Test kimlikleri (T-xxx) kodda test adının başında kullanılır ki plan ile kod eşleşsin.

## İlkeler

- **Piramit:** Testlerin büyük çoğunluğu `sharedLogic/src/commonTest` içinde hızlı birim testleridir. Android tarafında az sayıda entegrasyon testi, cihazda da birkaç uzun süreli elle test yapılır.
- **Saf fonksiyonlar:** Aşama, seri ve sahne hesapları girdi alıp çıktı veren fonksiyonlardır. Sistem saati doğrudan okunmaz; `kotlin.time.Clock` (ya da `now: Instant` parametresi) dışarıdan verilir. Testlerde sabit ya da ileri sarılabilen sahte saat kullanılır.
- **Rastgelelik:** Sahne seçici `kotlin.random.Random` alır; testlerde tohumlu (`Random(42)`) verilir. Böylece sonuçlar tekrarlanabilir olur.
- **Saat dilimi:** Testler her zaman açık bir `TimeZone` ile yazılır; makinenin saat dilimine bağımlı test yazılmaz.
- **Araçlar:** `kotlin.test` kullanılır. Ek bağımlılık yoktur; gerekirse ileride özellik tabanlı (property-based) test kütüphanesi değerlendirilir.
- **Platform:** `commonTest` hem Android host'ta hem iOS simülatöründe çalışır (`./gradlew :sharedLogic:testAndroidHostTest`, `:sharedLogic:iosSimulatorArm64Test`).

## Kapsama hedefleri

| Alan | Hedef |
|---|---|
| Aşama çizelgesi, seri, sahne seçici | Satır kapsaması ≥ %90. **Bu plandaki her kenar durum için en az bir test.** |
| Vakit hesaplama uyarlama katmanı | Referans tablolardaki her ilçe/tarih için test (G-038). |
| Android widget/alarm kodu | Kritik yollar için entegrasyon testi; geri kalanı elle test listesi. |
| Arayüz ekranları | Sonraki aşamada belirlenecek (Tur 8). |

---

## 1. Vakit hesaplama (`PrayerTimeEngine`) – birim

| No | Durum | Beklenen |
|---|---|---|
| T-001 | Referans tablo: her ilçe × tarih × vakit (İstanbul, Ankara, Van, Edirne, Trabzon, Antalya; dört mevsim) | Diyanet ile **aynı dakika**. En fazla 1 dk fark ancak listelenmiş istisna olarak geçer (G-041). |
| T-002 | Berlin referans verisi | İlk sürüm (yalnızca Türkiye, G-203): normal dönemde (Eylül–Mart) 6 vakit ≤ 1 dk. 45° ötesi yaz dönemi ikinci sürümde (A-013); o zaman tüm yıl ≤ 2 dk. |
| T-003 | Yuvarlama sınırı: saniyesi tam :30 olan bir vakit | Diyanet kuralına göre yuvarlanır (kural doğrulama testinde netleşir, G-035). |
| T-004 | Kullanıcı düzeltmesi: öğle +3 dk | Yalnızca öğle 3 dk kayar, diğerleri değişmez. |
| T-005 | Düzeltme sınırları: ±30 | Kabul edilir; ±31 reddedilir ya da kırpılır. |
| T-006 | Yatsının bitişi | Ertesi günün imsakıdır (G-033). |
| T-007 | Yüksek enlem (Oslo, 21 Haziran) | Hata fırlatılmaz, tüm vakitler tanımlı ve sıralıdır (G-031). |
| T-008 | Her gün için sıra kontrolü | imsak < güneş < öğle < ikindi < akşam < yatsı < ertesi imsak. |
| T-009 | Saat dilimi: yurt dışı konum, yaz saati geçiş günü (Berlin, Mart son pazar) | Vakitler doğru yerel saatte; geçiş günü kaymaz. |

## 2. Aşama çizelgesi – birim

Örneklerde varsayılan yarılama düzeni kullanılır (%50 / %75 / %87,5; yatsıda gece yarısı 00:00; kalan süre 45 dk kala). Test, değerleri kendi `StageConfig`'iyle verir; varsayılanlar değişince testler kırılmaz.

### 2.1 Temel geçişler

| No | Durum | Beklenen |
|---|---|---|
| T-101 | Öğle 13:00 → ikindi 15:40 (160 dk) | 1: 13:00–14:20, 2: –15:00, 3: –15:20, 4: 15:20–15:40 (G-082). |
| T-102 | Akşam 18:40 → yatsı 20:00 (80 dk) | 1: –19:20, 2: –19:40, 3: –19:50, 4: 19:50–20:00. |
| T-103 | Her geçiş anının tam üstünde (sınır değeri) | Sınır anı **yeni** aşamaya aittir (başlangıç dahil, bitiş hariç). |
| T-104 | Günün tüm geçiş anları listesi | Kronolojik sıralı, tekrarsız, ≈20 eleman. |
| T-105 | Saniyeli oranlar (ör. 185 dk × 0,875) | Geçiş anları tutarlı biçimde saniyeye/dakikaya yuvarlanır; plan ile anlık hesap aynı sonucu verir. |

### 2.2 Kenar durumlar

| No | Durum | Beklenen |
|---|---|---|
| T-110 | `MinutesBeforeEnd` geçersiz kılma ile sırasız eşikler (ör. aşama 4 başlangıcı aşama 3'ten önce) | Sıfır uzunlukta aşama üretilmez, ilgili aşama atlanır. |
| T-111 | Çok kısa vakit (ör. 8 dk) | Dört aşama da oranlarla üretilir ya da sıfır uzunluklu olanlar atlanır; hata yok. |
| T-113 | Vakte özel geçersiz kılma (ör. akşam için `MinutesBeforeEnd(15)`) | Yalnızca o vakit etkilenir. |
| T-114 | Vakte özel geçersiz kılma tanımlı değil | Genel varsayılan kullanılır. |
| T-115 | `StageConfig` değişiyor | Başka hiçbir kod değişmeden yeni eşikler uygulanır (kabul kriteri). |

### 2.3 Yatsı ve gece yarısı (G-064, G-083)

| No | Durum | Beklenen |
|---|---|---|
| T-120 | Yatsı 20:00, imsak 05:50, gece yarısı 00:00 | 1: 20:00–22:00, 2: –23:00, 3: –00:00, 4: 00:00–05:50. |
| T-121 | Aynı durumda 23:20 ve 05:10 | 23:20'de kalan süre görünmez; 05:10'da "Yatsı · 40 dk" (G-084). |
| T-122 | Gece yarısı yatsı girişinden önce (ör. yaz, kuzey ülkesi: yatsı 00:40) | Normal yarılama (bitiş = imsak). |
| T-123 | Gece yarısı yatsı girişine çok yakın | Normal yarılama. "Çok yakın" sınırı yapılandırmada tanımlıdır (`yatsiMidnightMinGapMinutes`, varsayılan 60 dk). |
| T-124 | `Midnight.Islamic` | Gece yarısı = akşam ile imsakın tam ortası. |
| T-125 | Gece yarısını aşan hesap (tarih değişimi) | Aşamalar doğru tarihe yerleşir; ertesi günün planıyla çakışmaz. |

### 2.4 Kalan süre yazısı (G-060)

| No | Durum | Beklenen |
|---|---|---|
| T-130 | 42 dk 10 sn kaldı | "43 dk" (yukarı yuvarlama). |
| T-131 | 30 sn kaldı | "1 dk"; "0 dk" asla üretilmez. |
| T-132 | Tam 40 dk 0 sn kaldı | "40 dk". |
| T-133 | Akşam (80 dk), 44 dk kaldı (aşama 1) | Kalan süre görünür: "Akşam · 44 dk"; kalan süre aşamaya bağlı değildir (G-084). |
| T-137 | Bitişe 46 dk kala | Kalan süre görünmez. 45:00 kala görünür. |
| T-134 | Aşama 5, bekleme hâli, ara ver modu | Kalan süre yazısı asla üretilmez. |
| T-135 | Cuma, öğle vakti | Vakit adı "Cuma" (G-004). |
| T-136 | Sabah vakti | Vakit adı "Sabah" (G-003). |

### 2.5 Kılındı, geri alma, ara ver, bekleme hâli

| No | Durum | Beklenen |
|---|---|---|
| T-140 | Aşama 3'te kılındı | Aşama 5, "Allah kabul etsin"; bir sonraki vaktin girişine kadar sürer. |
| T-141 | Kılındı sonrası geri alma (vakit içinde) | O anki zamana karşılık gelen aşama (ör. aşama 4). |
| T-142 | Vakit bittikten sonra işaretleme | Widget çıktısı değişmez; kayıt kaza olarak tutulur. |
| T-143 | Bekleme hâli, sabah kılındı | Aşama 5 görünümü, "Allah kabul etsin", geri sayım yok (G-062). |
| T-144 | Bekleme hâli, sabah kılınmadı | Aşama 1 arka planı, **yazı yok**. |
| T-145 | Bekleme hâlinde dokunuş | Eylem "uygulamayı aç"; işaretleme yok (G-066). |
| T-146 | Ara ver modu, aşama 4 zamanı | Aşama 1 görünümü, yalnızca vakit adı, kalan süre yok, dokunuş "uygulamayı aç" (G-063). |
| T-147 | Kılınmış vakitte dokunuş | Eylem "uygulamayı aç" (G-065). |
| T-148 | Önceki vakit kılınmadan yeni vakit girdi | Yeni vakit aşama 1'den başlar; önceki vaktin izi yok. |

## 3. Seri – birim

| No | Durum | Beklenen |
|---|---|---|
| T-201 | 3 gün art arda 3/5 vakit, eşik 3 | Seri 3. |
| T-202 | Bir gün 2/5, eşik 3 | O günün sonunda seri 0'a döner; mesaj ya da olay üretilmez. |
| T-203 | Eşik 1..5 için aynı veri | Her eşikte beklenen seri. |
| T-204 | Namaz günü sınırı: yatsı 01:30'da kılındı | Önceki namaz gününe sayılır (G-022). |
| T-205 | Aynı gün içinde kaza işaretlendi | Seriye sayılır (G-023). |
| T-206 | Geçmiş güne sonradan kaza işaretlendi | Kayıt güncellenir, kırılmış seri geri gelmez. |
| T-207 | Ara ver günleri arada | Seri donar: ne artar ne kırılır (G-024). |
| T-208 | Bugün henüz bitmedi ve eşik henüz tutmadı | Seri bugünü kırık saymaz (gün bitene kadar bekler). |
| T-209 | En uzun seri | Doğru hesaplanır; mevcut seri sıfırlansa da korunur. |
| T-210 | Saat dilimi değişimi ile gün sınırı | Gün iki kez sayılmaz, atlanmaz. |

## 4. Sahne seçici – birim ve simülasyon

| No | Durum | Beklenen |
|---|---|---|
| T-300 | Sahne seçim dağılımı (10.000 seçim) | Her sahne yaklaşık eşit sıklıkta (G-072). |
| T-301 | 100 vakitlik simülasyon, tohumlu rastgele | Hiçbir sahne son 10 vakit içinde tekrar etmez. |
| T-302 | Aynı simülasyon | Art arda iki vakit aynı mevsim olmaz. |
| T-303 | 1.000 farklı tohumla T-301/T-302 | İhlal yok. |
| T-304 | Sahne sayısı değişiyor (ör. 15 → 20, ya da bir mevsimde tek sahne) | Mantık değişmeden çalışır; kurallar sağlanamıyorsa tanımlı bir geri düşüş davranışı var ve test edilir. |
| T-305 | Aynı vakit için tekrar sorgu | Kaydedilmiş sahne döner; yeniden seçim yapılmaz. |
| T-306 | 10'dan az sahne (ör. toplam 8) ya da tek mevsim | Önce "son 10" kuralı gevşer (en eski kullanılan sahne), mevsim kuralı en son; hata ya da sonsuz döngü yok (G-073). |

## 4.5 Konum – birim (10. adım, G-222)

| No | Durum | Beklenen |
|---|---|---|
| T-601 | Gömülü ilçe listesinin bütünlüğü | 81 il, 973 ilçe (resmî sayı); il ve ilçe adları il içinde tekrarsız, her ilde en az bir ilçe, koordinatlar Türkiye sınırlarında; adlar Türkçe büyük/küçük harfle, iller ve ilçeler Türkçe alfabeyle. |
| T-602 | İlçe merkezleriyle Diyanet tabloları | Referans şehirlerde (`testdata/diyanet`) ilçe merkeziyle hesaplanan vakit Diyanet'ten en fazla 1 dk ayrılır, 2 dk fark hiç yoktur; 1 dk farkların oranı raporlanır (beklenen ~%7). Her ilçe kendi koordinatında kendisine en yakındır. |
| T-604 | En yakın ilçe | İlçe merkezine yakın nokta o ilçeyi, sınır kapısı ve uzak ilçe doğru ili verir. |
| T-605 | Türkiye dışı (Berlin, Atina, Tiflis, Şam, Tahran) | İlçe yok (G-203); kayıtlı konum değişmez. |
| T-606 | Arama | Büyük/küçük harf ve Türkçe karakter fark etmez ("uskudar" = "Üsküdar"); önce adı aramayla başlayanlar, sonra içerenler, sonra il adıyla eşleşenler; tekrar yok. |
| T-607 | Listeden seçim | İlçe kimliği, adı, ilçe merkezi koordinatı ve `Europe/Istanbul` kaydedilir. |
| T-608 | "Konumumu bul" | En yakın ilçe kaydedilir; cihazın kendi konumu saklanmaz. |
| T-609 | Uygulama açılışında cihaz konumu | Yalnızca "Konumumu bul" ile seçilmiş konum ve başka ilçeye düşmüşse güncellenir, değişim döner; listeden seçilmişe ve Türkiye dışına dokunulmaz. |
| T-610 | İlçe listesinden önceki kayıt (geliştirme sürümündeki konumlar) | En yakın ilçeye taşınır, kaynak korunur, bir kez. |

## 5. Android entegrasyon testleri

| No | Durum | Tür |
|---|---|---|
| T-401 | Plan üretilince alarmlar doğru zamanlara kuruluyor | Cihaz testi + `nextUpdateTimes` birim testleri (`UpdateTimesTest`). ✅ 2026-10-17 |
| T-402 | Yeniden başlatma, saat dilimi, saat değişimi olayları planı yeniden kuruyor | Cihaz testi: yeniden başlatma ✅ 2026-10-17; saat dilimi T-503'te. |
| T-403 | Tam zamanlı alarm izni yokken esnek alarma düşülüyor | Cihaz testi (`appops`): 10 dk pencere ✅ 2026-10-17 |
| T-404 | Widget dokunuşu ile kılındı kaydı ve 1 sn içinde aşama 5 | Cihaz testi ✅ 2026-10-17: 56 ms, uygulama açılmadı. |
| T-405 | Uygulama ve widget aynı depoyu görüyor | Entegrasyon |
| T-406 | Sahne ve seri widget'ı (G-230): aşama 1–4 ve bekleme/özel hâlde sahne, kılınınca seri kartı | Birim test (`WidgetModelLoaderTest`) + cihaz ✅ 2026-10-22: dokunuşla seri kartına geçti, öğlenin noktası büyük; diğer widget'lar değişmedi. |
| T-407 | Bildirim satırı kaydırınca (G-232): "Hep dursun" kalıcı; "Kaydırınca gitsin"de kaydırılan satır ilk kılınmamış vaktin son 45 dk'sında geri gelir, kılınmış vakit atlanır, geri gelen satır kaydırılana kadar durur, seçim değişince kaydırma unutulur | Birim test (`StatusLineTest`, `WidgetModelLoaderTest`) + cihaz 2026-10-26 (S20 FE, Android 13, debug): kalıcı bayrağı seçime göre değişti, kaydırma sonrası satır gitti ve alarm ertesi sabahın son 45 dk'sına kuruldu (yatsı kılınmıştı); geri gelme anı cihazda bekliyor. Android 17 emülatörü (release, 2026-10-31): "Hep dursun"da kaydırılan satır hemen geri kondu; "Kaydırınca gitsin"de satır gitti, alarm ertesi sabahın son 45 dk'sına kuruldu. |
| T-408 | Ana ekranın sahnesine dokunuş (G-233): aşama 1–4'te görünen vakit işaretlenir, titreşim, sahne 5. aşamaya geçer, widget yenilenir; kılınmış vakitte sahne dokunulmaz | Cihaz 2026-10-31 (S20 FE, debug): kılınmış yatsıda sahne `clickable=false`; saat 5 sa ileri (sabah, "Sabah · 52 dk", `clickable=true`) → dokunuş: "Allah kabul etsin", İmsak "vaktinde", 70 ms titreşim (widget'la aynı), `sync: app`; deneme kaydı geri alındı, saat gerçeğe döndü. Dönüm noktası günü cihazda denenmedi. |

## 6. Elle cihaz testleri

| No | Durum | Kabul |
|---|---|---|
| T-501 | 24 saat, uygulama açılmadan | Tüm geçişler ≤ 2 dk (alarm izni yoksa ≤ 10 dk) sapma, zamanlama günlüğünden okunur (G-105); pil tüketimi kaydedilir. ✅ 2026-10-22 (S20 FE, `tools/cihaz/olcum.sh`): 25,6 saatte 13 geçiş, en çok 1,8 sn gecikme, hata yok; Namazım 3,8 mAh / telefon 3247 mAh (~%0,1). Sabah, öğle, ikindinin 2–4. aşamaları eski deneme kayıtları yüzünden ölçülmedi (vakitler kılınmış görünüyordu). |
| T-502 | Ekran kapalı 30 dk, sonra açılış | Kalan süre ekran açılınca hemen güncel (G-061). |
| T-503 | 30 gün, internetsiz, yeniden başlatma ve saat dilimi değişimi dahil | Widget her gün doğru (G-044). |
| T-504 | Üretici pil kısıtları (Xiaomi, Samsung vb.) | Tur 7'de liste çıkarılacak. |
| T-505 | Konum izni akışı: "Konumumu bul" → izin ver / reddet; konum kapalı | İzin yalnızca dokununca istenir; verilirse en yakın bölge seçilir; reddedilirse sessizce listede kalınır ve izin bir daha kendiliğinden sorulmaz; konum kapalıysa sakin bir satır. Widget ve vakitler yeni ilçeye geçer. | ✅ 2026-10-18 (yurt dışındaki cihazda: reddet, izin ver → Türkiye dışı; debug + R8). Türkiye içinde ilçe bulma kapalı testte. |

## Mevcut durum ve boşluklar

- Repoda yalnızca sihirbazın örnek testleri var; bu plandaki testlerin hiçbiri yazılmadı.
- Yarılama oranları ve 45 dk eşiği kullanılarak kesinleşecek; testler değerleri kendi `StageConfig`'iyle verir.
- Diyanet referans verisi (G-038) henüz toplanmadı; T-001..T-003 buna bağlı.
- Sahte saat için ortak yardımcı (`FakeClock`) `commonTest` altında yazılacak.
