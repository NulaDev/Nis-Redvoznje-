package com.nisredvoznje.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.Arrival
import com.nisredvoznje.app.data.TimeUtils

/** Gaps this long (minutes) with no bus get a warning on the strip. */
private const val LONG_GAP = 15

/**
 * The next half hour at a stop as one line: each bus a badge in its line's colour at the moment it comes,
 * clock times under the line, and a warning where nothing comes for a long time ("18 min ništa").
 * When the half hour is (almost) empty, it shows the next hour instead.
 * Tap a badge: that line alone on the map (tap again for all), the same as its chip.
 */
@Composable
fun TimeStrip(
    arrivals: List<Arrival>,
    now: Int,
    colorOf: (String) -> Color?,
    selected: String?,
    onTap: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val window = remember(arrivals, now) {
        val in30 = arrivals.count { it.minutes - now in 0..30 }
        val in60 = arrivals.count { it.minutes - now in 0..60 }
        if (in30 < 2 && in60 > in30) 60 else 30
    }
    // Each bus once (same line, same minute = one badge), soonest first
    val buses = remember(arrivals, now, window) {
        arrivals.filter { it.minutes - now in 0..window }
            .distinctBy { it.badge to it.minutes }
            .sortedBy { it.minutes }
    }
    if (buses.isEmpty()) return
    // Long waits: between two buses, and from the last bus to the end of the strip
    val gaps = remember(buses, now, window) {
        val times = buses.map { it.minutes - now } + window
        times.zipWithNext().filter { (a, b) -> b - a >= LONG_GAP }
    }
    val step = if (window <= 30) 10 else 15
    val ticks = remember(now, window) {
        val first = (now / step + 1) * step
        generateSequence(first) { it + step }.takeWhile { it - now <= window }.toList()
    }

    Column(modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.strip_title, window),
            style = MaterialTheme.typography.labelMedium,
            color = cs.onSurfaceVariant,
        )
        BoxWithConstraints(Modifier.fillMaxWidth().height(112.dp).padding(top = 4.dp)) {
            val side = 16.dp
            val width = maxWidth - side * 2
            fun xOf(min: Int): Dp = side + width * (min.toFloat() / window)
            val lineY = 70.dp
            // The line, now-mark, gaps and ticks
            Canvas(Modifier.fillMaxWidth().height(112.dp)) {
                val y = lineY.toPx()
                val left = side.toPx()
                val right = size.width - side.toPx()
                drawLine(cs.outlineVariant, Offset(left, y), Offset(right, y), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
                gaps.forEach { (a, b) ->
                    val x1 = left + (right - left) * a / window
                    val x2 = left + (right - left) * b / window
                    drawRoundRect(
                        cs.tertiaryContainer,
                        topLeft = Offset(x1, y - 7.dp.toPx()),
                        size = Size(x2 - x1, 14.dp.toPx()),
                        cornerRadius = CornerRadius(4.dp.toPx()),
                    )
                }
                drawLine(cs.onSurface, Offset(left, y - 8.dp.toPx()), Offset(left, y + 8.dp.toPx()), strokeWidth = 2.dp.toPx())
                ticks.forEach { t ->
                    val x = left + (right - left) * (t - now) / window
                    drawLine(cs.outline, Offset(x, y + 12.dp.toPx()), Offset(x, y + 17.dp.toPx()), strokeWidth = 1.dp.toPx())
                }
                // A thin stem from each badge down to its moment on the line
                buses.forEach { a ->
                    val x = left + (right - left) * (a.minutes - now) / window
                    drawLine(colorOf(a.badge) ?: cs.primary, Offset(x, y - 16.dp.toPx()), Offset(x, y), strokeWidth = 2.dp.toPx())
                }
            }
            // Clock times under the line: now first (bold), then every 10 (or 15) minutes
            val timeY = lineY + 20.dp
            Text(
                TimeUtils.format(now),
                style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                modifier = Modifier.offset(x = side - 14.dp, y = timeY),
            )
            ticks.filter { (it - now).toFloat() / window > 0.12f }.forEach { t ->
                Text(
                    TimeUtils.format(t),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.offset(x = xOf(t - now) - 18.dp, y = timeY).width(36.dp),
                )
            }
            // Long waits: "18 min ništa" just above the line, in the gap (no badges there)
            gaps.forEach { (a, b) ->
                val mid = xOf((a + b) / 2).coerceIn(side + 40.dp, maxWidth - side - 40.dp)
                Text(
                    stringResource(R.string.strip_gap, b - a),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onTertiaryContainer,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.offset(x = mid - 40.dp, y = lineY - 26.dp).width(80.dp)
                        .clip(RoundedCornerShape(6.dp)).background(cs.tertiaryContainer),
                )
            }
            // Badges above the line; one that would cover the one before it goes up a row
            var lastX = -100.dp
            var lastRow = 0
            buses.forEach { a ->
                val x = xOf(a.minutes - now)
                val row = if (x - lastX < 40.dp && lastRow == 0) 1 else 0
                lastX = x
                lastRow = row
                val color = colorOf(a.badge) ?: cs.primary
                val on = selected == null || selected == a.badge
                Box(
                    Modifier
                        .offset(x = (x - 18.dp).coerceIn(0.dp, maxWidth - 48.dp), y = lineY - 42.dp - (row * 28).dp)
                        .widthIn(min = 36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(color.copy(alpha = if (on) 1f else 0.35f))
                        .clickable { onTap(a.badge) }
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        a.badge,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
