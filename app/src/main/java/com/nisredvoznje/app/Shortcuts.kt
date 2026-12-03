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

/** Long-press the app icon → your top pinned lines (in your order). */
object Shortcuts {

    fun update(context: Context, pinned: List<BusLine>) {
        runCatching {
            val max = ShortcutManagerCompat.getMaxShortcutCountPerActivity(context).coerceIn(1, 4)
            val shortcuts = pinned.take(max).mapIndexed { i, line ->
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
                    .setRank(i)
                    .build()
            }
            ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)
        }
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
