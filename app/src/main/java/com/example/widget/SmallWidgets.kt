package com.example.widget

import android.content.Context
import android.widget.RemoteViews
import com.example.R
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.SaidText
import com.example.data.models.ChecklistItem
import com.example.domain.TripDay
import com.example.domain.TripGlance

/** One cell: when the next stop is, or how many days are left. */
class SmallTripWidget : TripWidget() {
    companion object {
        internal fun views(context: Context, glance: TripGlance, language: AppLanguage): RemoteViews =
            RemoteViews(context.packageName, R.layout.widget_small).apply {
                setTextViewText(R.id.widget_title, SaidText.say(glance.shortTitle, language))
                setTextViewText(R.id.widget_headline, SaidText.say(glance.short, language))
                setTextViewText(R.id.widget_next, SaidText.say(glance.shortNext, language))
                setContentDescription(R.id.widget_root, SaidText.say(glance.headline, language) + " " + SaidText.say(glance.next, language))
                setOnClickPendingIntent(R.id.widget_root, openApp(context))
            }
    }
}

/** How many things are still to be packed, and which come first. */
class PackingWidget : TripWidget() {
    companion object {
        internal fun views(context: Context, things: List<ChecklistItem>, language: AppLanguage): RemoteViews {
            fun say(text: String) = SaidText.say(text, language)
            val packing = things.filterNot { it.name.startsWith(TripDay.CHECKOUT_PREFIX) }
            val open = packing.filterNot { it.isChecked }
            return RemoteViews(context.packageName, R.layout.widget_packing).apply {
                setTextViewText(R.id.widget_title, say("持ち物"))
                setTextViewText(
                    R.id.widget_headline,
                    say(if (packing.isEmpty()) "まだありません" else if (open.isEmpty()) "準備完了" else "あと${open.size}件")
                )
                setTextViewText(R.id.widget_next, open.take(2).joinToString("\n") { it.name.trim() })
                setProgressBar(R.id.widget_water_bar, packing.size.coerceAtLeast(1), packing.size - open.size, false)
                setOnClickPendingIntent(R.id.widget_root, openApp(context))
            }
        }
    }
}
