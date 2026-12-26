package com.kadir.namazim.widget

import android.content.Context
import android.util.Log
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.action.ActionCallback
import com.kadir.namazim.Haptics
import com.kadir.namazim.Prayer
import com.kadir.namazim.alarm.WidgetAlarms
import com.kadir.namazim.appGraph
import com.kadir.namazim.marking.MarkResult
import kotlinx.datetime.LocalDate
import kotlin.time.TimeSource

/**
 * Widget'a tek dokunuşla "kıldım" (CLAUDE.md, "Android widget davranışı"): widget'ın **ekranda gösterdiği**
 * vakit işaretlenir (geç güncellenmiş widget bir sonraki vakti işaretlemesin), kısa hafif titreşim (ayarlardan
 * kapatılabilir), widget hemen 5. aşamaya geçer, uygulama açılmaz. Alarmlar yeniden kurulur.
 */
class MarkPrayedAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val started = TimeSource.Monotonic.markNow()
        val graph = context.appGraph
        val date = parameters[DATE]?.let(LocalDate::fromEpochDays)
        val prayer = parameters[PRAYER]?.let { name -> Prayer.entries.firstOrNull { it.name == name } }
        val result =
            if (date == null || prayer == null) {
                null
            } else {
                graph.runLogged(
                    "widget",
                    "İşaretlenemedi",
                ) { graph.marking.markDisplayed(date, prayer, graph.clock.now()) }
            }
        if (result is MarkResult.Marked && graph.settings.current().vibration) Haptics.pulse(context)
        // Durum her ne olursa olsun widget güncellenir (ör. çift dokunuşta zaten 5. aşama).
        WidgetAlarms.sync(context, "tap")
        Log.i(TAG, "dokunuş → $result, ${started.elapsedNow().inWholeMilliseconds} ms")
    }

    companion object {
        private const val TAG = "MarkPrayedAction"

        /** Anahtar adları kutlama etkinliğine niyet ekstrası olarak da gider (G-217). */
        const val EXTRA_DATE = "namaz_day"
        const val EXTRA_PRAYER = "prayer"
        private val DATE = ActionParameters.Key<Long>(EXTRA_DATE)
        private val PRAYER = ActionParameters.Key<String>(EXTRA_PRAYER)

        /** Widget'ın gösterdiği vakit: dokunuşla birlikte gönderilir. */
        fun parametersFor(
            date: LocalDate,
            prayer: Prayer,
        ): ActionParameters = actionParametersOf(DATE to date.toEpochDays(), PRAYER to prayer.name)
    }
}
