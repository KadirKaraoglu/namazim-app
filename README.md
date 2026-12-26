# Namazım – Mevsimler Değişir

[![CI](https://github.com/KadirKaraoglu/namazim-app/actions/workflows/ci.yml/badge.svg)](https://github.com/KadirKaraoglu/namazim-app/actions/workflows/ci.yml)

*Mevsimler değişir, namaz kalır.* · *Seasons change, prayer remains.*

[Türkçe](#türkçe) · [English](#english)

![Namazım: dört mevsimden birer sahne](docs/magaza/one-cikan-1024x500.png)

| Ana ekran<br>Home | Tek dokunuş: "kıldım"<br>One tap: "prayed" | Önceki günler<br>Previous days | Ayarlar<br>Settings |
|:---:|:---:|:---:|:---:|
| <img src="docs/readme/ana-ekran.webp" width="200" alt="Ana ekran: vaktin sahnesi, kalan süre ve günün vakitleri"> | <img src="docs/readme/kildim.webp" width="200" alt="Kıldım dendikten sonra sulanmış fidan ve Allah kabul etsin yazısı"> | <img src="docs/readme/onceki-gunler.webp" width="200" alt="Önceki günlerin vakit kayıtları ve seri"> | <img src="docs/readme/ayarlar.webp" width="200" alt="Ayarlar listesi"> |

---

## Türkçe

Namazım, ana ekranda duran küçük bir widget'tır. Ortada her zaman yeşil bir fidan, arkada her vakit değişen mevsimli bir sahne vardır. Vakit daraldıkça hava bozar; widget'a tek dokunuşla "kıldım" dersin, fidan sulanır, hava açar.

- Tamamen çevrimdışı: vakitler telefonda hesaplanır, uygulama internete bağlanmaz.
- Reklam, hesap, analitik yok. Tüm veriler telefonda kalır.
- İlk sürüm: Android, Türkçe, yalnızca Türkiye'deki konumlar. Yurt dışı ikinci sürümde.
- Durum: yayın hazırlığında, henüz mağazada değil.

### Sahne vakitle birlikte değişir

![Dört mevsimde beş aşama](docs/readme/asamalar.webp)

Her satır bir mevsim. Soldan sağa: vakit girdi, yarısı geçti, son çeyrek, bitmek üzere, kılındı. İlk sürümde 15 sahne var; her vakit için biri rastgele seçilir, aynı sahne son 10 vakit içinde tekrar etmez.

### Widget'lar

<img src="androidApp/src/main/res/drawable-nodpi/widget_genis_onizleme.webp" height="150" alt="Geniş widget: sahne ve seri yan yana"> <img src="androidApp/src/main/res/drawable-nodpi/widget_birlesik_onizleme.webp" height="150" alt="Sahne ve seri widget'ı: kılınana kadar sahne, kılınınca seri">

Dört widget var: sahne, seri, geniş (ikisi yan yana) ve kılınana kadar sahneyi, kılınınca seriyi gösteren birleşik widget.

### Teknik öne çıkanlar

- **Kotlin Multiplatform:** iş mantığı saf Kotlin'de, platformdan bağımsız ve testli; ekranlar Compose Multiplatform, widget'lar Jetpack Glance.
- **Kendi vakit hesabı:** Diyanet yöntemi 6 şehir × 396 günlük tabloyla (16.632 değer) karşılaştırılarak çözüldü. Diyanet'in hesap noktalarında değerlerin %98,4'ü aynı dakika, kalanı ±1 dk ([ADR-001](docs/adr/ADR-001-vakit-hesaplama.md)). Uygulama ilçe merkezini kullandığı için zaman zaman 1 dk fark olabilir.
- **Zamanında güncellenen widget:** geçişler `AlarmManager` ile planlanır, WorkManager eksikleri onarır. Gerçek telefonda kaydedilen 61 geçişin hepsi planlanan andan en fazla 3,2 sn sonra gerçekleşti.
- **Gizlilik:** internet izni yok; veriler Room ve DataStore ile telefonda durur.
- **Kalite:** `sharedLogic` testlerinde yaklaşık %99 satır kapsamı (CI'da en az %90 zorunlu), ktlint, detekt ve Android Lint her push'ta çalışır.

### Nasıl geliştirildi

Kod, [Claude Code](https://claude.com/claude-code) ile birlikte yazıldı. Ürün kararları ve her adımın onayı geliştiricide; vakit motoru kararının gerekçesi ve test planı `docs/` altında.

### Proje yapısı

| Modül | Görev |
|---|---|
| `sharedLogic` | Platformdan bağımsız iş mantığı (Kotlin Multiplatform): vakit hesabı, aşamalar, seri, sahne seçici, veri modeli |
| `sharedUI` | Uygulama ekranları (Compose Multiplatform) |
| `androidApp` | Android giriş noktası, Glance widget'ları, alarm planlayıcı |
| `iosApp` | iOS uygulaması (sonraki sürüm) |

### Derleme

Gereken: Android Studio (içindeki JDK yeterli) ve Android SDK.

```bash
./gradlew :androidApp:assembleDebug        # debug APK
./gradlew :sharedLogic:testAndroidHostTest # iş mantığı testleri
./gradlew :sharedLogic:jvmTest             # iş mantığı + yerel depo (Room, DataStore) testleri
./gradlew ktlintCheck detekt               # kod biçimi ve statik analiz
./gradlew :androidApp:lintDebug            # Android Lint
```

Windows'ta `gradlew.bat` kullanılır. Sürüm numarası `gradle.properties` içindeki `namazim.versionName` değeridir.

### Belgeler

| Belge | İçerik |
|---|---|
| [`docs/adr/`](docs/adr/) | Mimari karar kaydı: vakit hesaplama motoru |
| [`docs/test-plani.md`](docs/test-plani.md) | Test durumları (T-xxx) |
| [`docs/tasarim/`](docs/tasarim/) | Ekran tasarımları |

Bu depo, özel geliştirme deposunun paylaşıma hazırlanmış kopyasıdır; commit geçmişi, iç planlama belgeleri, ham görsel kaynakları ve Diyanet'in vakit tabloları burada yoktur. Kod yorumlarındaki `CLAUDE.md`, `G-xxx`, `A-xxx`, `D-xxx` ve `docs/gelistirme-gunlugu.md` göndermeleri o depodaki belgelere aittir.

### Lisans

Tüm hakları saklıdır. Namazım, Diyanet İşleri Başkanlığı ile bağlantılı değildir. İl ve ilçe konumları: © OpenStreetMap katkıcıları (ODbL). Kullanılan kütüphanelerin lisansları uygulamada Ayarlar › Hakkında › Lisanslar bölümündedir.

---

## English

Namazım is a small home-screen widget for the five daily prayers. A green sapling always stands in the middle of a seasonal scene that changes with every prayer time. As the time runs out the weather turns; one tap on the widget says "prayed", the sapling is watered and the sky clears.

- Fully offline: prayer times are calculated on the phone; the app never connects to the internet.
- No ads, accounts or analytics. All data stays on the phone.
- First release: Android, Turkish, locations in Türkiye only. Other countries follow in the second release.
- Status: preparing for release, not in the store yet.

### The scene follows the time

![Five stages in four seasons](docs/readme/asamalar.webp)

Each row is a season. Left to right: time has begun, half passed, last quarter, about to end, prayed. The first release has 15 scenes; one is picked at random for each prayer, and a scene does not repeat within the last 10 prayers.

### Widgets

<img src="androidApp/src/main/res/drawable-nodpi/widget_genis_onizleme.webp" height="150" alt="Wide widget: scene and streak side by side"> <img src="androidApp/src/main/res/drawable-nodpi/widget_birlesik_onizleme.webp" height="150" alt="Scene and streak widget: scene until prayed, then the streak">

There are four widgets: scene, streak, wide (both side by side), and a combined one that shows the scene until you pray and the streak afterwards.

### Technical highlights

- **Kotlin Multiplatform:** logic is pure, platform-independent, tested Kotlin; screens use Compose Multiplatform and widgets use Jetpack Glance.
- **Own prayer time engine:** the method of Diyanet (Türkiye's Directorate of Religious Affairs) was worked out by comparing against tables for 6 cities × 396 days (16,632 values). At Diyanet's own calculation points 98.4% of values match to the minute and the rest are within ±1 minute ([ADR-001](docs/adr/ADR-001-vakit-hesaplama.md), Turkish). The app uses district centres, so it can occasionally differ by 1 minute.
- **Widgets that update on time:** transitions are scheduled with `AlarmManager`, and WorkManager repairs anything missing. All 61 transitions logged on a real phone happened within 3.2 seconds of the planned time.
- **Privacy:** no internet permission; data stays on the phone in Room and DataStore.
- **Quality:** about 99% line coverage in `sharedLogic` (CI requires at least 90%); ktlint, detekt and Android Lint run on every push.

### How it was built

The code was written together with [Claude Code](https://claude.com/claude-code). Product decisions and the approval of every step are the developer's; the reasoning behind the prayer time engine and the test plan are under `docs/` (Turkish).

### Project structure

| Module | Responsibility |
|---|---|
| `sharedLogic` | Platform-independent logic (Kotlin Multiplatform): prayer times, stages, streak, scene picker, data model |
| `sharedUI` | App screens (Compose Multiplatform) |
| `androidApp` | Android entry point, Glance widgets, alarm scheduler |
| `iosApp` | iOS app (later release) |

### Building

Requires Android Studio (its bundled JDK is enough) and the Android SDK.

```bash
./gradlew :androidApp:assembleDebug        # debug APK
./gradlew :sharedLogic:testAndroidHostTest # logic tests
./gradlew :sharedLogic:jvmTest             # logic + local storage (Room, DataStore) tests
./gradlew ktlintCheck detekt               # formatting and static analysis
./gradlew :androidApp:lintDebug            # Android Lint
```

Use `gradlew.bat` on Windows. The version number is `namazim.versionName` in `gradle.properties`.

### Documentation

Project documents are written in Turkish; see the table in the Turkish section above.

This repository is a copy of the private development repository, prepared for sharing. The commit history, internal planning documents, raw artwork and Diyanet's timetables are not included. References in code comments to `CLAUDE.md`, `G-xxx`, `A-xxx`, `D-xxx` and `docs/gelistirme-gunlugu.md` point to documents in that repository.

### License

All rights reserved. Namazım is not affiliated with Diyanet. Province and district locations: © OpenStreetMap contributors (ODbL). Licenses of the libraries used are listed in the app under Settings › About › Licenses.
