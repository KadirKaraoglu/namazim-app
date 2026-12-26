package com.kadir.namazim

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.kadir.namazim.Prayer
import com.kadir.namazim.alarm.WidgetAlarms
import com.kadir.namazim.data.ErrorEntry
import com.kadir.namazim.data.LocationSource
import com.kadir.namazim.data.PrayerRecord
import com.kadir.namazim.data.PrayerStatus
import com.kadir.namazim.data.TimingEntry
import com.kadir.namazim.data.deleteAllData
import com.kadir.namazim.location.Districts
import com.kadir.namazim.scene.SceneCatalog
import com.kadir.namazim.stage.UpdateTimes
import com.kadir.namazim.stage.WidgetMode
import com.kadir.namazim.stage.planDay
import com.kadir.namazim.widget.CombinedWidgetReceiver
import com.kadir.namazim.widget.WidgetModel
import com.kadir.namazim.widget.sceneImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Geliştirici ekranı (yalnızca debug, G-067): konum seç, saati bir aşama geçişine al, widget'ı yenile,
 * saati hızlandır, aşama eşiklerini (`StageConfig`) canlı değiştir, her sahnenin 5 aşamasını önizle. Metinler bilerek koda gömülü: mağaza sürümünde bu ekran yok.
 */
class DevActivity : ComponentActivity() {
    /** Ekran her öne geldiğinde artar; veriler (saat, alarmlar, günlük) yeniden okunur. */
    private val resumes = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) { DevScreen(resumes.intValue) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumes.intValue++
    }
}

/** Hızlı konum seçimi: ilçeler (ilçe listesinden). */
private val presets =
    listOf("İstanbul" to "Fatih", "Ankara" to "Çankaya", "Van" to "İpekyolu").mapNotNull { (city, name) ->
        Districts.cities
            .firstOrNull { it.name == city }
            ?.districts
            ?.firstOrNull { it.name == name }
    }

@Suppress("LongMethod")
@Composable
private fun DevScreen(resumeTick: Int) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val graph = context.appGraph
    val clock = graph.clock as DebugClock
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    var model by remember { mutableStateOf<WidgetModel?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var next by remember { mutableStateOf<UpdateTimes?>(null) }
    var timings by remember { mutableStateOf<List<TimingEntry>>(emptyList()) }
    var errors by remember { mutableStateOf<List<ErrorEntry>>(emptyList()) }
    var vibration by remember { mutableStateOf(true) }
    // Saat hızlıyken ekran saniyede bir yeniden okunur; alarmlar widget'ı zaten kendisi günceller.
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1.seconds)
            if (clock.speed > 1) tick++
        }
    }

    fun apply(action: suspend () -> Unit) {
        scope.launch {
            action()
            // Widget yenilenir ve alarmlar kaydırılmış saate göre yeniden kurulur.
            WidgetAlarms.sync(context, "dev")
            refresh++
        }
    }

    LaunchedEffect(refresh, resumeTick, tick) {
        vibration = runCatching { graph.settings.current().vibration }.getOrDefault(true)
        next = runCatching { graph.widgetLoader.nextUpdates(clock.now()) }.getOrNull()
        timings =
            runCatching { graph.timingLog.since(clock.now() - 2.days).take(TIMING_ROWS) }.getOrDefault(emptyList())
        errors =
            runCatching { graph.errorLog.since(clock.now() - 7.days).take(TIMING_ROWS) }.getOrDefault(emptyList())
        runCatching { graph.widgetLoader.load(clock.now()) }
            .onSuccess {
                model = it
                error = null
            }.onFailure { error = it.toString() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text("Geliştirici ekranı", style = MaterialTheme.typography.titleLarge)
            Text("Saat: ${clock.now().local()} (kayma ${clock.offsetMillis / 60_000} dk, hız ${clock.speed}×)")
            Text("Durum: ${describe(model)}${error?.let { "\nHata: $it" } ?: ""}")
        }
        item {
            Text("Alarmlar", style = MaterialTheme.typography.titleMedium)
            val exact = WidgetAlarms.canScheduleExact(context)
            val permission = if (exact) "var" else "YOK (10 dk esnek)"
            Text("Tam zamanlı alarm izni: $permission · widget: ${WidgetAlarms.hasWidgets(context)}")
            Text("Sıradaki geçiş: ${next?.transition?.local() ?: "-"} · dakika: ${next?.minuteTick?.local() ?: "-"}")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { apply { } }) { Text("Alarmları yeniden kur") }
                // Sahne ve seri widget'ı (G-230) seçiciden de eklenir; burada denemek için doğrudan.
                OutlinedButton(onClick = {
                    AppWidgetManager.getInstance(context).requestPinAppWidget(
                        ComponentName(context, CombinedWidgetReceiver::class.java),
                        null,
                        null,
                    )
                }) { Text("Sahne ve seri widget'ını ekle") }
                // İzin yalnızca Android 12+'da yok olabilir.
                if (!exact) {
                    OutlinedButton(onClick = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                "package:${context.packageName}".toUri(),
                            ),
                        )
                    }) { Text("İzin ayarını aç") }
                }
            }
            Text("Zamanlama günlüğü (son ${TIMING_ROWS})", style = MaterialTheme.typography.titleSmall)
            timings.forEach { Text("${it.planned.local()} → +${it.delay.inWholeSeconds} sn") }
            Text("Hata günlüğü (son ${TIMING_ROWS})", style = MaterialTheme.typography.titleSmall)
            if (errors.isEmpty()) Text("Kayıt yok")
            errors.forEach { Text("${it.at.local()} · ${it.place} · ${it.message}") }
            Button(onClick = {
                graph.logError("geliştirici", "Deneme", IllegalStateException("deneme hatası"))
            }) { Text("Deneme hatası yaz") }
        }
        item {
            Text("Konum", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                presets.forEach { district ->
                    OutlinedButton(onClick = {
                        apply {
                            val loc = district.toSavedLocation(LocationSource.LIST)
                            graph.settings.setLocation(loc)
                            graph.settings.setSetupDateIfAbsent(clock.now().toLocalDateTime(loc.timeZone).date)
                        }
                    }) { Text(district.name) }
                }
            }
            // Denemelerden kalan (ör. ileri tarihli) kayıtları temizler; konum ve ayarlar korunur.
            OutlinedButton(onClick = {
                apply {
                    graph.database.deleteAllData()
                    graph.located.current()?.let { here ->
                        graph.settings.setSetupDate(clock.now().toLocalDateTime(here.timeZone).date)
                    }
                }
            }) { Text("Kayıtları sil, kurulumu bugüne al") }
            // İlk açılışı yeniden denemek için; konum ve kayıtlar korunur.
            OutlinedButton(onClick = { apply { graph.settings.setOnboardingCompleted(false) } }) {
                Text("İlk açılışı yeniden göster")
            }
        }
        item {
            Text("Saat", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { apply { clock.reset() } }) { Text("Gerçek saat") }
                OutlinedButton(onClick = { apply { clock.setNow(clock.now() - 2.minutes) } }) { Text("−2 dk") }
                OutlinedButton(onClick = { apply { clock.setNow(clock.now() - 1.hours) } }) { Text("−1 sa") }
                OutlinedButton(onClick = { apply { clock.setNow(clock.now() + 1.hours) } }) { Text("+1 sa") }
                OutlinedButton(onClick = { apply { clock.setNow(clock.now() + 1.days) } }) { Text("+1 gün") }
            }
            // Hızlı saatte alarmlar da gerçek zamanda o kadar erken çalar; zamanlama günlüğündeki gecikmeler
            // uygulama saatiyle yazıldığı için hız katı kadar büyük görünür.
            Text("Hız (uygulama saati gerçeğin kaç katı akar)")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SPEEDS.forEach { speed ->
                    val label = if (speed == clock.speed) "[$speed×]" else "$speed×"
                    OutlinedButton(onClick = { apply { clock.setSpeed(speed) } }) { Text(label) }
                }
            }
        }
        item { StageEditor(onApplied = { apply { } }) }
        val live = model as? WidgetModel.Live
        if (live != null) {
            // Eşikler değişince model aynı kalabilir; plan her yenilemede yeniden kurulur.
            val plan = refresh.let { planDay(live.times, graph.widgetLoader.stageConfig(), live.timeZone) }
            item { Text("Aşama geçişine git", style = MaterialTheme.typography.titleMedium) }
            items(plan.segments) { seg ->
                OutlinedButton(onClick = { apply { clock.setNow(seg.start) } }) {
                    val minutes = (seg.end - seg.start).inWholeMinutes
                    Text("${seg.prayer} aşama ${seg.stage} · ${seg.start.local()} ($minutes dk)")
                }
            }
            item {
                OutlinedButton(onClick = { apply { clock.setNow(live.times.gunes) } }) {
                    Text("Bekleme hâli (güneş) · ${live.times.gunes.local()}")
                }
            }
            item {
                Text("Kayıt ve ara ver", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Dönüm noktası titreşim ritimleri: elde hissedip seçmek için.
                    Haptics.Rhythm.entries.forEach { rhythm ->
                        OutlinedButton(
                            onClick = { Haptics.celebrate(context, rhythm) },
                        ) { Text("Ritim: ${rhythm.name}") }
                    }
                    // Dönüm noktası denemesi (G-217): bir sonraki "kıldım" seriyi 10'a taşır.
                    OutlinedButton(onClick = { apply { seedNineDayStreak(graph, live) } }) { Text("Seriyi 9 güne kur") }
                    // Gerçek aç/kapa ayarlar ekranında (11. adım); burada denemek için.
                    OutlinedButton(onClick = { apply { graph.settings.setVibration(!vibration) } }) {
                        Text("Titreşim: ${if (vibration) "açık" else "kapalı"}")
                    }
                    Button(onClick = {
                        apply {
                            graph.records.mark(
                                PrayerRecord(
                                    live.times.date,
                                    live.state.scenePrayer,
                                    // Bekleme hâlinde sabah vakti geçmiştir: kaza.
                                    if (live.state.mode ==
                                        WidgetMode.WAITING
                                    ) {
                                        PrayerStatus.KAZA
                                    } else {
                                        PrayerStatus.ON_TIME
                                    },
                                    clock.now(),
                                ),
                            )
                        }
                    }) { Text("Bu vakti kıldım") }
                    OutlinedButton(onClick = {
                        apply { graph.records.unmark(live.times.date, live.state.scenePrayer) }
                    }) { Text("Geri al") }
                    OutlinedButton(onClick = { apply { graph.pauses.startPause(clock.now(), clock.now() + 7.days) } }) {
                        Text("Ara ver başlat")
                    }
                    OutlinedButton(onClick = { apply { graph.pauses.endPause(clock.now()) } }) { Text("Döndüm") }
                }
            }
        }
        item {
            HorizontalDivider()
            Text("Sahneler (aşama 1–5)", style = MaterialTheme.typography.titleMedium)
        }
        items(SceneCatalog.scenes) { scene ->
            Column {
                Text("${scene.id} · ${scene.group.name}")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..5).forEach { stage ->
                        sceneImage(scene.id, stage)?.let {
                            Image(painterResource(it), contentDescription = null, modifier = Modifier.size(64.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun describe(model: WidgetModel?): String =
    when (model) {
        null -> "yükleniyor"
        WidgetModel.NeedsSetup -> "konum seçilmedi (Kurulum için dokun)"
        is WidgetModel.Live -> {
            val s = model.state
            "${s.mode} · ${s.scenePrayer} · görsel ${s.visualStage} · ${model.sceneId} · ${s.text}"
        }
    }

private fun Instant.local(): String =
    toLocalDateTime(TimeZone.of("Europe/Istanbul")).let {
        "%02d.%02d %02d:%02d".format(it.day, it.month.ordinal + 1, it.hour, it.minute)
    }

private const val TIMING_ROWS = 10

private val SPEEDS = listOf(1, 10, 60, 300)

/**
 * Aşama eşiklerini canlı değiştirir (CLAUDE.md, "Aşama kuralları"). "Uygula" girişleri kaydeder; widget,
 * ana ekran ve alarmlar yeni eşiklerle yeniden kurulur. Geçersiz girişte varsayılanlar geçerli kalır.
 */
@Suppress("LongMethod")
@Composable
private fun StageEditor(onApplied: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = remember { DevStageStore(context.getSharedPreferences("debug_stage", 0)) }
    var scope by remember { mutableStateOf(DevStageStore.Scope.DEFAULT) }
    var version by remember { mutableIntStateOf(0) }
    val fields =
        DevStageStore.Kind.entries.map { DevStageStore.Field(scope, it) } +
            if (scope == DevStageStore.Scope.DEFAULT) {
                listOf(DevStageStore.MIDNIGHT, DevStageStore.MIDNIGHT_GAP, DevStageStore.STEP)
            } else {
                emptyList()
            }
    // Kaydedilmemiş alan metinleri; kapsam değişince korunur, kayıttan sonra depodan yeniden okunur.
    val drafts = remember(version) { mutableStateMapOf<DevStageStore.Field, String>() }
    val parsed = remember(version) { store.parse() }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Aşama eşikleri (StageConfig)", style = MaterialTheme.typography.titleMedium)
        Text("Eşik: 0.5 = vaktin yarısı, 30m = bitişe 30 dk kala. Boş = varsayılan. Gece yarısı: 00:00 ya da islami.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf(DevStageStore.Scope.DEFAULT) + Prayer.entries.map { DevStageStore.Scope.of(it) }).forEach {
                val label = if (it == scope) "[${it.label}]" else it.label
                OutlinedButton(onClick = { scope = it }) { Text(label) }
            }
        }
        fields.forEach { field ->
            OutlinedTextField(
                value = drafts[field] ?: store.get(field),
                onValueChange = { drafts[field] = it },
                label = { Text(field.label) },
                singleLine = true,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                drafts.forEach { (field, text) -> store.set(field, text) }
                version++
                onApplied()
            }) { Text("Uygula") }
            OutlinedButton(onClick = {
                store.reset()
                version++
                onApplied()
            }) { Text("Tümünü varsayılana döndür") }
        }
        parsed
            .onSuccess { Text("Etkin: $it", style = MaterialTheme.typography.bodySmall) }
            .onFailure { Text("Geçersiz, varsayılanlar kullanılıyor: ${it.message}") }
    }
}

/** Geçmiş 9 namaz gününe 3'er vakit, bugüne sabah + öğle yazar; kurulum gününü 9 gün geri alır. */
private suspend fun seedNineDayStreak(
    graph: AppGraph,
    live: WidgetModel.Live,
) {
    val here = graph.located.current() ?: return
    val today = live.times.date
    graph.settings.setSetupDate(LocalDate.fromEpochDays(today.toEpochDays() - SEED_DAYS))
    for (back in SEED_DAYS downTo 0) {
        val date = LocalDate.fromEpochDays(today.toEpochDays() - back)
        val t = here.timesFor(date)
        val prayed =
            if (back ==
                0
            ) {
                listOf(Prayer.SABAH to t.imsak, Prayer.OGLE to t.ogle)
            } else {
                listOf(
                    Prayer.SABAH to t.imsak,
                    Prayer.OGLE to t.ogle,
                    Prayer.IKINDI to t.ikindi,
                )
            }
        prayed.forEach { (prayer, start) ->
            graph.records.mark(
                PrayerRecord(
                    date,
                    prayer,
                    PrayerStatus.ON_TIME,
                    start + 5.minutes,
                ),
            )
        }
    }
}

private const val SEED_DAYS = 9
