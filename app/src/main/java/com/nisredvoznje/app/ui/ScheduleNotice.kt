package com.nisredvoznje.app.ui

import androidx.compose.material.icons.Icons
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
    val days = ChronoUnit.DAYS.between(LocalDate.now(), date)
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
