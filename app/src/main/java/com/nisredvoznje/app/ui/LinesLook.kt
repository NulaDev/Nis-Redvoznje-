package com.nisredvoznje.app.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.Arrival
import com.nisredvoznje.app.data.BusLine
import com.nisredvoznje.app.data.LineColors
import com.nisredvoznje.app.data.LineGroup
import com.nisredvoznje.app.data.TimeUtils
import com.nisredvoznje.app.data.upcomingAt

/**
 * How the Lines list looks (Settings → Appearance → Layout). [CLASSIC] is the original card;
 * the others are new looks to try. Colors still come from the chosen theme.
 */
enum class LinesLook(val key: String, @StringRes val title: Int, @StringRes val desc: Int) {
    CLASSIC("classic", R.string.look_classic, R.string.look_classic_desc),
    BOARD("board", R.string.look_board, R.string.look_board_desc),
    COLORED("colored", R.string.look_colored, R.string.look_colored_desc),
    CLEAN("clean", R.string.look_clean, R.string.look_clean_desc),
    HERO("hero", R.string.look_hero, R.string.look_hero_desc);

    companion object {
        fun of(key: String?): LinesLook = entries.firstOrNull { it.key == key } ?: CLASSIC
    }
}

/** Minutes until the next bus of this line in any direction (null = no more today). */
fun nextWait(line: BusLine, now: Int): Int? =
    line.directions.mapNotNull { d -> d.upcomingAt(0, now, 1).minOrNull()?.let { it - now } }.minOrNull()

/** A line's own color: the one you picked, otherwise one from the palette by its number (always the same). */
fun lineColor(line: BusLine, picked: Int?): Color =
    LineColors.of(picked) ?: LineColors.palette[Math.floorMod(line.number.filter { it.isDigit() }.toIntOrNull() ?: line.number.hashCode(), LineColors.palette.size - 1)]

@Composable
private fun waitText(wait: Int?): String = when {
    wait == null -> "—"
    wait <= 0 -> stringResource(R.string.due_now)
    else -> "$wait'"
}

/** One line in the list, in the chosen [look] ([LinesLook.CLASSIC] = the original [LineCard]). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LookLineRow(
    look: LinesLook,
    line: BusLine,
    isPinned: Boolean,
    pickedColor: Int?,
    subtitle: AnnotatedString?,
    now: Int,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    val cs = MaterialTheme.colorScheme
    when (look) {
        LinesLook.CLASSIC, LinesLook.HERO -> LineCard(
            line = line, isFavorite = isPinned, badgeColor = LineColors.of(pickedColor), subtitle = subtitle,
            onClick = onClick, onLongClick = onLongClick,
        )
        // Like the boards at a bus station: dark strip, amber number, fixed-width letters, minutes on the right
        LinesLook.BOARD -> {
            val amber = Color(0xFFEF9F27)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF16181C))
                    .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                    .heightIn(min = 60.dp).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.widthIn(min = 48.dp).clip(RoundedCornerShape(6.dp)).background(LineColors.of(pickedColor) ?: amber)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(line.number, color = if (pickedColor != null) Color.White else Color(0xFF412402),
                        fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
                Spacer(Modifier.width(14.dp))
                Text(
                    line.name, Modifier.weight(1f), color = Color(0xFFECECEC), fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                if (isPinned) Icon(Icons.Rounded.PushPin, null, Modifier.padding(horizontal = 6.dp).size(16.dp), tint = amber)
                Text(waitText(nextWait(line, now)), color = amber, fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        }
        // Every line in its own color: tinted card, strong badge
        LinesLook.COLORED -> {
            val c = lineColor(line, pickedColor)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = c.copy(alpha = 0.16f).compositeOver(cs.surface),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .combinedClickable(onClick = onClick, onLongClick = onLongClick),
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    LineNumberBadge(line.number, customColor = c, height = 52.dp, corner = 16.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(line.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        subtitle?.let { Text(it, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold) }
                    }
                    if (isPinned) Icon(Icons.Rounded.PushPin, null, Modifier.padding(start = 8.dp).size(20.dp), tint = c)
                }
            }
        }
        // Flat rows with a thin line between them: more lines on one screen
        LinesLook.CLEAN -> Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).combinedClickable(onClick = onClick, onLongClick = onLongClick),
        ) {
            Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 6.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    line.number, Modifier.widthIn(min = 52.dp), style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = LineColors.of(pickedColor) ?: if (line.group == LineGroup.SUBURBAN) cs.tertiary else cs.onSurface,
                )
                Text(line.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (isPinned) Icon(Icons.Rounded.PushPin, null, Modifier.padding(horizontal = 6.dp).size(16.dp), tint = cs.primary)
                Text(waitText(nextWait(line, now)), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
            }
            HorizontalDivider(color = cs.outlineVariant)
        }
    }
}

/** A small square tile for the big-hero look: number, where it goes, next bus. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HeroLineTile(line: BusLine, pickedColor: Int?, now: Int, modifier: Modifier, onClick: () -> Unit, onLongClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cs.surfaceContainerHigh,
        modifier = modifier.clip(RoundedCornerShape(22.dp)).combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LineNumberBadge(line.number, height = 40.dp, corner = 12.dp, suburban = line.group == LineGroup.SUBURBAN,
                customColor = LineColors.of(pickedColor), textStyle = MaterialTheme.typography.titleMedium)
            Text(line.name.substringAfterLast(" - ").substringAfterLast(" – ").trim(), style = MaterialTheme.typography.bodyMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(waitText(nextWait(line, now)), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary)
        }
    }
}

/** The big card on top of the hero look: the next bus at your first stop, in huge numbers. */
@Composable
fun HeroNextCard(stopName: String?, next: Arrival?, then: Arrival?, now: Int, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(32.dp),
        color = cs.primaryContainer,
        contentColor = cs.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(22.dp)) {
            Text(
                if (stopName == null) stringResource(R.string.hero_no_stop) else stringResource(R.string.hero_from, stopName),
                style = MaterialTheme.typography.labelLarge,
            )
            if (next != null) {
                val wait = TimeUtils.waitMinutes(next.minutes, now).coerceAtLeast(0)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(if (wait == 0) stringResource(R.string.due_now) else "$wait", fontSize = 64.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 66.sp)
                    if (wait > 0) Text(" min", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 10.dp))
                    Spacer(Modifier.weight(1f))
                    LineNumberBadge(next.badge, height = 52.dp, corner = 16.dp, modifier = Modifier.padding(bottom = 6.dp))
                }
                Text(
                    next.towards + " · " + TimeUtils.format(next.minutes) + (then?.let { " · " + stringResource(R.string.hero_then, TimeUtils.format(it.minutes)) } ?: ""),
                    style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            } else if (stopName != null) {
                Text(stringResource(R.string.tile_no_buses), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}
