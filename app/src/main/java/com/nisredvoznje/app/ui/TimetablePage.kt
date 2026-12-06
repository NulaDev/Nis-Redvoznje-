package com.nisredvoznje.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.AppClock
import com.nisredvoznje.app.data.SchoolCalendar
import java.time.temporal.ChronoUnit

/**
 * Settings → Timetable (option C1). Three tiles, emitted straight into the tile group:
 * a big countdown to the next Zimski/Letnji change, three big buttons, and all periods folded.
 */
@Composable
fun TimetableTiles(vm: MainViewModel) {
    val ctx = LocalContext.current
    var mode by remember { mutableStateOf(SchoolCalendar.mode) }
    val cs = MaterialTheme.colorScheme
    val sr = LocalConfiguration.current.locales[0].language == "sr"
    val dayFmt = rememberDateFormat(if (sr) "EEE d. MMM" else "EEE d MMM")
    val shortFmt = rememberDateFormat(if (sr) "d. MMM" else "d MMM")

    // 1 · The countdown (or, when a timetable is fixed, which one)
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (mode == SchoolCalendar.Mode.AUTO) {
            val next = remember { SchoolCalendar.periods(count = 2).getOrNull(1) }
            if (next != null) {
                val days = ChronoUnit.DAYS.between(AppClock.today(), next.start).toInt().coerceAtLeast(0)
                Text(
                    stringResource(if (next.summer) R.string.tt_summer_in else R.string.tt_winter_in),
                    style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                )
                Text(
                    pluralStringResource(R.plurals.tt_days, days, days),
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (next.summer) cs.tertiary else cs.primary,
                )
                Text(
                    stringResource(R.string.tt_from_until, dayFmt.format(next.start), shortFmt.format(next.end)),
                    style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                )
            }
        } else {
            val summer = mode == SchoolCalendar.Mode.BREAK
            Text(stringResource(R.string.tt_fixed), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
            Text(
                stringResource(if (summer) R.string.mode_break else R.string.mode_school),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (summer) cs.tertiary else cs.primary,
            )
            Text(stringResource(R.string.tt_fixed_desc), style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }

    // 2 · Automatic / Winter / Summer as three big buttons
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Triple(SchoolCalendar.Mode.AUTO, R.string.mode_auto, Icons.Rounded.AutoFixHigh),
                Triple(SchoolCalendar.Mode.SCHOOL, R.string.mode_school, Icons.Rounded.AcUnit),
                Triple(SchoolCalendar.Mode.BREAK, R.string.mode_break, Icons.Rounded.WbSunny),
            ).forEach { (m, label, icon) ->
                val (bg, fg) = when (m) {
                    SchoolCalendar.Mode.AUTO -> cs.surfaceContainerHighest to cs.onSurface
                    SchoolCalendar.Mode.SCHOOL -> cs.primaryContainer to cs.onPrimaryContainer
                    SchoolCalendar.Mode.BREAK -> cs.tertiaryContainer to cs.onTertiaryContainer
                }
                ModeButton(label, icon, bg, fg, selected = mode == m, modifier = Modifier.weight(1f)) {
                    mode = m
                    vm.setWeekdayMode(ctx, m)
                }
            }
        }
        Text(
            stringResource(R.string.school_calendar_source),
            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
    }

    // 3 · All periods, folded
    var open by rememberSaveable { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 180f else 0f, label = "periodsTurn")
    Column {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { open = !open }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.CalendarMonth, null, tint = cs.onSurfaceVariant)
            Spacer(Modifier.width(16.dp))
            Text(stringResource(R.string.tt_all_periods), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.ExpandMore, null, Modifier.graphicsLayer { rotationZ = turn }, tint = cs.onSurfaceVariant)
        }
        AnimatedVisibility(open) {
            Column(Modifier.padding(top = 12.dp)) { PeriodTimeline() }
        }
    }
}

@Composable
private fun ModeButton(
    label: Int, icon: ImageVector, bg: Color, fg: Color, selected: Boolean,
    modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(if (selected) 28.dp else 20.dp),
        color = bg,
        contentColor = fg,
        border = if (selected) BorderStroke(3.dp, MaterialTheme.colorScheme.secondary) else null,
        modifier = modifier,
    ) {
        Column(Modifier.padding(vertical = 14.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, Modifier.size(26.dp))
            Spacer(Modifier.size(4.dp))
            Text(
                stringResource(label),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else null,
                maxLines = 1,
            )
        }
    }
}
