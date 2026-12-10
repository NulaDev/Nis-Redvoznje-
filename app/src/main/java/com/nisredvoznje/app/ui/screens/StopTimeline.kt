package com.nisredvoznje.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.Arrival
import com.nisredvoznje.app.data.TimeUtils

/** A wait this long (minutes) between two buses gets a small tag between their rows. */
private const val LONG_WAIT = 10

/** Where the timeline runs: row padding + clock-time column + gap + half a dot. */
private val RAIL_X = 8.dp + 42.dp + 10.dp + 5.dp

/**
 * The buses at a stop as a timeline down the card: clock time, a dot in the line's colour on a thin line
 * that joins them, the line badge, where it goes, and the minutes. A long wait shows as a tag between rows.
 * The row of the [picked] line is lit (its route is on the map). Tap a row: pick its line;
 * tap the lit row again: open the line ([onOpen]).
 */
@Composable
fun StopTimeline(
    arrivals: List<Arrival>,
    now: Int,
    colorOf: (String) -> Color?,
    picked: String?,
    onPick: (String) -> Unit,
    onOpen: (Arrival) -> Unit,
    maxRows: Int,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val dark = cs.surface.luminance() < 0.5f
    val rows = remember(arrivals, now) {
        arrivals.filter { it.minutes >= now }.distinctBy { it.badge to it.minutes }.sortedBy { it.minutes }
    }.take(maxRows)
    val rail = cs.outlineVariant
    // Only the first row of the picked line is lit (the bus whose route is drawn)
    val litIndex = rows.indexOfFirst { it.badge == picked }
    // Rows slide when the first bus leaves and the rest move up
    Column(modifier.fillMaxWidth().then(if (com.nisredvoznje.app.ui.LocalAnimations.current) Modifier.animateContentSize() else Modifier)) {
        rows.forEachIndexed { i, a ->
            if (i > 0) {
                val wait = a.minutes - rows[i - 1].minutes
                if (wait >= LONG_WAIT) Row(
                    Modifier.fillMaxWidth().drawBehind { drawRail(rail, top = 0f, bottom = size.height) }
                        .padding(start = RAIL_X + 15.dp, top = 2.dp, bottom = 2.dp),
                ) {
                    Text(
                        stringResource(R.string.strip_gap, wait),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onTertiaryContainer,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(cs.tertiaryContainer)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            val line = colorOf(a.badge) ?: cs.primary
            val lit = i == litIndex
            val wait = a.minutes - now
            Row(
                Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawRail(rail, top = if (i == 0) size.height / 2 else 0f, bottom = if (i == rows.lastIndex) size.height / 2 else size.height)
                    }
                    .clip(RoundedCornerShape(14.dp))
                    .background(litBg(lit, cs.secondaryContainer.copy(alpha = 0.7f)))
                    .clickable { if (lit) onOpen(a) else onPick(a.badge) }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    TimeUtils.format(a.minutes),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (lit) FontWeight.Bold else null,
                    color = if (lit) cs.onSurface else cs.onSurfaceVariant,
                    modifier = Modifier.width(42.dp),
                )
                Spacer(Modifier.width(10.dp))
                Box(Modifier.size(10.dp).clip(CircleShape).background(line))
                Spacer(Modifier.width(10.dp))
                // Badge in the line's colour: full colour with dark text at night, pale with dark text by day
                val bg = if (dark) line else lerp(line, Color.White, 0.55f)
                val fg = lerp(line, Color.Black, 0.72f)
                Box(
                    Modifier.widthIn(min = 38.dp).height(30.dp).clip(RoundedCornerShape(9.dp)).background(bg)
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(a.badge, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black, color = fg, maxLines = 1)
                }
                Spacer(Modifier.width(10.dp))
                com.nisredvoznje.app.ui.BusTowards(
                    a.towards,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                com.nisredvoznje.app.ui.RollingText(
                    if (wait <= 0) stringResource(R.string.due_now) else com.nisredvoznje.app.ui.durationText(wait),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (a.live) cs.tertiary else cs.onSurface,
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRail(color: Color, top: Float, bottom: Float) {
    val x = RAIL_X.toPx()
    drawLine(color, Offset(x, top), Offset(x, bottom), strokeWidth = 2.dp.toPx())
}

/** The lit row's background fades in and out as the picked bus changes. */
@Composable
private fun litBg(lit: Boolean, on: Color): Color =
    androidx.compose.animation.animateColorAsState(if (lit) on else Color.Transparent, label = "litRow").value
