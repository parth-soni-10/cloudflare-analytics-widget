package dev.parthsoni.cfwidget.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import dev.parthsoni.cfwidget.data.SevenDay

/**
 * Draws the 7-day chart as a local bitmap with Android's own Canvas. No remote
 * image and no chart library. Pixel-style bars: blue for page views, teal for
 * visits. Cloudflare's RUM dataset has no click field, so no click series is
 * drawn.
 */
object GraphBitmap {
    const val WIDTH = 720
    const val HEIGHT = 320

    private const val COLOR_VIEWS = 0xFF6FA8FF.toInt()
    private const val COLOR_VISITS = 0xFF5FE3C0.toInt()
    private const val COLOR_MUTED = 0xFFA9B8CF.toInt()
    private const val COLOR_GRID = 0x40A9B8CF.toInt()
    private const val COLOR_BASE = 0xFF3B5273.toInt()

    fun render(series: SevenDay.Series): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val legendText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val square = Paint(Paint.ANTI_ALIAS_FLAG)
        square.color = COLOR_VIEWS
        canvas.drawRect(RectF(8f, 10f, 26f, 28f), square)
        canvas.drawText("Page views", 34f, 28f, legendText)
        square.color = COLOR_VISITS
        canvas.drawRect(RectF(196f, 10f, 214f, 28f), square)
        canvas.drawText("Visits", 222f, 28f, legendText)

        val left = 8f
        val right = WIDTH - 8f
        val top = 54f
        val bottom = HEIGHT - 48f
        val chartHeight = bottom - top

        val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_GRID
            strokeWidth = 2f
        }
        val base = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BASE
            strokeWidth = 4f
        }
        canvas.drawLine(left, top, right, top, grid)
        canvas.drawLine(left, (top + bottom) / 2f, right, (top + bottom) / 2f, grid)
        canvas.drawLine(left, bottom, right, bottom, base)

        val max = series.maxValue
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 24f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        if (max <= 0L) {
            val empty = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_MUTED
                textSize = 28f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("No page loads in these 7 days", WIDTH / 2f, (top + bottom) / 2f, empty)
        }

        val slot = (right - left) / 7f
        val barWidth = slot * 0.27f
        val gap = slot * 0.06f
        val views = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_VIEWS }
        val visits = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_VISITS }

        for ((index, day) in series.days.withIndex()) {
            val center = left + slot * (index + 0.5f)
            if (day.pageViews > 0L) {
                val height = chartHeight * (day.pageViews.toFloat() / max.toFloat())
                canvas.drawRect(
                    center - gap / 2f - barWidth, bottom - height,
                    center - gap / 2f, bottom,
                    views
                )
            }
            if (day.visits > 0L) {
                val height = chartHeight * (day.visits.toFloat() / max.toFloat())
                canvas.drawRect(
                    center + gap / 2f, bottom - height,
                    center + gap / 2f + barWidth, bottom,
                    visits
                )
            }
            canvas.drawText(day.label, center, HEIGHT - 12f, label)
        }
        return bitmap
    }
}
