package com.nisredvoznje.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.nisredvoznje.app.data.BusLine
import com.nisredvoznje.app.data.LineGroup
import com.nisredvoznje.app.widget.EXTRA_LINE_ID

/**
 * Long-press the app icon: My stops, your first favorite stops, then your top pinned lines
 * (most launchers show 4).
 */
object Shortcuts {

    fun update(context: Context, pinned: List<BusLine>, stops: List<com.nisredvoznje.app.data.FavoriteStop> = emptyList()) {
        runCatching {
            val max = ShortcutManagerCompat.getMaxShortcutCountPerActivity(context).coerceIn(1, 4)
            fun open(route: String) = Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_VIEW)
                .putExtra(com.nisredvoznje.app.widget.EXTRA_ROUTE, route)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val myStops = ShortcutInfoCompat.Builder(context, "my-stops")
                .setShortLabel(context.getString(R.string.tab_favorites))
                .setIcon(IconCompat.createWithAdaptiveBitmap(symbol(star = true)))
                .setIntent(open("favorites"))
                .build()
            // Up to 2 stops, leaving room for at least one pinned line when there is one
            val stopRoom = (max - 1 - if (pinned.isNotEmpty()) 1 else 0).coerceIn(0, 2)
            val stopShortcuts = stops.take(stopRoom).map { s ->
                ShortcutInfoCompat.Builder(context, "stop-${s.key}")
                    .setShortLabel(s.name.take(12))
                    .setLongLabel(s.name.take(25))
                    .setIcon(IconCompat.createWithAdaptiveBitmap(symbol(star = false)))
                    .setIntent(open("station?lat=${s.lat}&lon=${s.lon}"))
                    .build()
            }
            val lineShortcuts = pinned.take(max - 1 - stopShortcuts.size).map { line ->
                ShortcutInfoCompat.Builder(context, "line-${line.id}")
                    .setShortLabel(context.getString(R.string.shortcut_label, line.number))
                    .setLongLabel("${line.number} · ${line.name}".take(25))
                    .setIcon(IconCompat.createWithAdaptiveBitmap(badge(line.number, line.group == LineGroup.SUBURBAN)))
                    .setIntent(
                        Intent(context, MainActivity::class.java)
                            .setAction(Intent.ACTION_VIEW)
                            .putExtra(EXTRA_LINE_ID, line.id)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    )
                    .build()
            }
            val shortcuts = (listOf(myStops) + stopShortcuts + lineShortcuts).mapIndexed { i, s ->
                ShortcutInfoCompat.Builder(context, s.id).setShortLabel(s.shortLabel).setLongLabel(s.longLabel ?: s.shortLabel)
                    .setIcon(s.icon).setIntent(s.intent).setRank(i).build()
            }
            ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)
        }
    }

    /** Adaptive-icon bitmap on the app's blue: a star (My stops) or a map pin (a stop). */
    private fun symbol(star: Boolean): Bitmap {
        val size = 216
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(0xFF415F91.toInt())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
        val c = size / 2f
        val path = android.graphics.Path()
        if (star) {
            // Five-pointed star in the safe middle of the adaptive icon
            val outer = 46f
            val inner = 19f
            for (i in 0 until 10) {
                val r = if (i % 2 == 0) outer else inner
                val a = Math.toRadians(-90.0 + i * 36.0)
                val x = c + (r * Math.cos(a)).toFloat()
                val y = c + 4f + (r * Math.sin(a)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            canvas.drawPath(path, paint)
        } else {
            // Map pin: a round head with a point, and a hole in the middle
            val r = 30f
            val top = c - 18f
            path.addCircle(c, top, r, android.graphics.Path.Direction.CW)
            path.moveTo(c - r * 0.85f, top + r * 0.5f)
            path.lineTo(c, top + r + 34f)
            path.lineTo(c + r * 0.85f, top + r * 0.5f)
            path.close()
            canvas.drawPath(path, paint)
            paint.color = 0xFF415F91.toInt()
            canvas.drawCircle(c, top, 11f, paint)
        }
        return bmp
    }

    /** Adaptive-icon bitmap: line number on the app's blue (lavender for suburban lines). */
    private fun badge(number: String, suburban: Boolean): Bitmap {
        val size = 216
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(if (suburban) 0xFF705575.toInt() else 0xFF415F91.toInt())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            textSize = when (number.length) { 1, 2 -> 72f; 3 -> 60f; else -> 48f }
        }
        val y = size / 2f - (paint.descent() + paint.ascent()) / 2
        canvas.drawText(number, size / 2f, y, paint)
        return bmp
    }
}
