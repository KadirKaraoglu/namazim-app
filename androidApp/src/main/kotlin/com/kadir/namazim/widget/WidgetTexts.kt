package com.kadir.namazim.widget

import android.content.Context
import com.kadir.namazim.Prayer
import com.kadir.namazim.R
import com.kadir.namazim.stage.PrayerTitle
import com.kadir.namazim.stage.WidgetText

/** `sharedLogic`'in yazı türlerini kaynak dosyasındaki metinlere çevirir (metin koda gömülmez). */
internal fun PrayerTitle.label(context: Context): String =
    context.getString(
        when (this) {
            PrayerTitle.SABAH -> R.string.prayer_sabah
            PrayerTitle.OGLE -> R.string.prayer_ogle
            PrayerTitle.CUMA -> R.string.prayer_cuma
            PrayerTitle.IKINDI -> R.string.prayer_ikindi
            PrayerTitle.AKSAM -> R.string.prayer_aksam
            PrayerTitle.YATSI -> R.string.prayer_yatsi
        },
    )

internal fun WidgetText.toLabel(context: Context): String? =
    when (this) {
        WidgetText.None -> null
        WidgetText.Accepted -> context.getString(R.string.widget_accepted)
        is WidgetText.Name -> title.label(context)
        is WidgetText.NameWithRemaining -> context.getString(R.string.widget_remaining, title.label(context), minutes)
    }

/** TalkBack için durum cümlesi; "kılındı" cümlesinde vaktin adı [scenePrayer]'dan gelir (cuma öğlesi "Cuma"). */
internal fun WidgetText.toDescription(
    context: Context,
    scenePrayer: Prayer,
    friday: Boolean,
): String =
    when (this) {
        WidgetText.None -> context.getString(R.string.widget_a11y_app)
        WidgetText.Accepted ->
            context.getString(
                R.string.widget_a11y_accepted,
                scenePrayer.title(friday).label(context),
            )
        is WidgetText.Name -> context.getString(R.string.widget_a11y_prayer, title.label(context))
        is WidgetText.NameWithRemaining ->
            context.resources.getQuantityString(
                R.plurals.widget_a11y_prayer_remaining,
                minutes,
                title.label(context),
                minutes,
            )
    }

private fun Prayer.title(friday: Boolean): PrayerTitle =
    when (this) {
        Prayer.SABAH -> PrayerTitle.SABAH
        Prayer.OGLE -> if (friday) PrayerTitle.CUMA else PrayerTitle.OGLE
        Prayer.IKINDI -> PrayerTitle.IKINDI
        Prayer.AKSAM -> PrayerTitle.AKSAM
        Prayer.YATSI -> PrayerTitle.YATSI
    }
