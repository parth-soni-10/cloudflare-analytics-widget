package dev.parthsoni.cfwidget.widget

import java.text.NumberFormat
import java.util.Locale

/** Small text helpers shared by the card. */
object WidgetText {
    /** "contenttrackerdashboard.pages.dev" -> "contenttrackerdashboard", shortened to fit. */
    fun shortHost(host: String, maxChars: Int): String {
        val base = host.removeSuffix(".pages.dev")
        val limit = maxChars.coerceAtLeast(1)
        return if (base.length <= limit) base else base.take(limit - 1) + "…"
    }

    fun count(value: Long): String = NumberFormat.getIntegerInstance(Locale.US).format(value)
}
