package com.nisredvoznje.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.PinStore
import com.nisredvoznje.app.data.SchoolCalendar
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Dates in the app's language ("ponedeljak, 18. januar" / "Monday, 18 January"), Latin script for Serbian. */
@Composable
fun rememberDateFormat(pattern: String): DateTimeFormatter {
    val config = LocalConfiguration.current
    return remember(config, pattern) {
        val l = config.locales[0]
        val locale = if (l.language == "sr") Locale.forLanguageTag("sr-Latn-RS") else l
        DateTimeFormatter.ofPattern(pattern, locale)
    }
}

/** "ponedeljak, 18. januar" / "Monday, 18 January" */
@Composable
fun longDate(date: LocalDate): String {
    val sr = LocalConfiguration.current.locales[0].language == "sr"
    return rememberDateFormat(if (sr) "EEEE, d. MMMM" else "EEEE, d MMMM").format(date)
}

/**
 * Small pop-up, once, in the week before the weekday timetable switches
 * (school days → school holiday or back). Not shown when the mode is set by hand in Settings.
 */
@Composable
fun ScheduleChangeNotice() {
    val context = LocalContext.current
    val sp = remember { PinStore.prefs(context) }
    val change = remember { SchoolCalendar.nextChange() }
    val (date, toBreak) = change ?: return
    if (SchoolCalendar.mode != SchoolCalendar.Mode.AUTO) return
    val days = ChronoUnit.DAYS.between(com.nisredvoznje.app.data.AppClock.today(), date)
    if (days !in 1..7) return
    val key = "notice_seen"
    var show by remember { mutableStateOf(sp.getString(key, null) != date.toString()) }
    if (!show) return
    val dismiss = {
        sp.edit().putString(key, date.toString()).apply()
        show = false
    }
    AlertDialog(
        onDismissRequest = dismiss,
        icon = { Icon(Icons.Rounded.CalendarMonth, null) },
        title = { Text(stringResource(if (toBreak) R.string.notice_break_title else R.string.notice_school_title)) },
        text = {
            Text(
                stringResource(
                    if (toBreak) R.string.notice_break_text else R.string.notice_school_text,
                    longDate(date),
                ),
            )
        },
        confirmButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.ok)) } },
    )
}

/** "15. – 19. feb 2027", "18. jan – 14. feb 2027", "31. dec 2026 – 17. jan 2027" (no dot at the end). */
@Composable
fun dateRange(start: java.time.LocalDate, end: java.time.LocalDate): String {
    val sr = LocalConfiguration.current.locales[0].language == "sr"
    val full = rememberDateFormat(if (sr) "d. MMM yyyy" else "d MMM yyyy")
    val dayMonth = rememberDateFormat(if (sr) "d. MMM" else "d MMM")
    val day = rememberDateFormat(if (sr) "d." else "d")
    return when {
        start == end -> full.format(end)
        start.year != end.year -> full.format(start) + " – " + full.format(end)
        start.month != end.month -> dayMonth.format(start) + " – " + full.format(end)
        else -> day.format(start) + " – " + full.format(end)
    }
}

/** Winter / summer periods down a line on the left (like What's new), today's period first and bold. */
@Composable
fun PeriodTimeline() {
    val cal = com.nisredvoznje.app.data.SchoolCalendar
    val periods = remember { cal.periods() }
    val line = MaterialTheme.colorScheme.outlineVariant
    val until = rememberDateFormat(if (LocalConfiguration.current.locales[0].language == "sr") "d. MMM" else "d MMM")
    Column(
        androidx.compose.ui.Modifier.fillMaxWidth().drawBehind {
            drawLine(line, Offset(1.dp.toPx(), 0f), Offset(1.dp.toPx(), size.height), strokeWidth = 2.dp.toPx())
        }.padding(start = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        periods.forEachIndexed { i, p ->
            val estimated = cal.isEstimated(p.start)
            Row(verticalAlignment = Alignment.CenterVertically) {
                PeriodTag(p.summer)
                Spacer(androidx.compose.ui.Modifier.width(10.dp))
                Text(
                    (if (i == 0) stringResource(R.string.period_now, until.format(p.end)) else dateRange(p.start, p.end)) +
                        if (estimated) " " + stringResource(R.string.estimated_dates) else "",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (i == 0) FontWeight.Bold else null,
                    color = if (estimated) MaterialTheme.colorScheme.onSurfaceVariant else androidx.compose.ui.graphics.Color.Unspecified,
                )
            }
        }
    }
}

@Composable
private fun PeriodTag(summer: Boolean) {
    val cs = MaterialTheme.colorScheme
    Text(
        stringResource(if (summer) R.string.mode_break else R.string.mode_school),
        style = MaterialTheme.typography.labelSmall,
        color = if (summer) cs.onTertiaryContainer else cs.onPrimaryContainer,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = androidx.compose.ui.Modifier.widthIn(min = 64.dp).clip(MaterialTheme.shapes.small)
            .background(if (summer) cs.tertiaryContainer else cs.primaryContainer)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}
