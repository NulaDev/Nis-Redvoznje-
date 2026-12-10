package com.nisredvoznje.app.ui.screens

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.ui.draw.alpha
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.nisredvoznje.app.reminder.Reminders
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.outlined.PushPin as OutlinedPushPin
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.searchKey
import com.nisredvoznje.app.data.BusLine
import com.nisredvoznje.app.data.DayType
import com.nisredvoznje.app.ui.routeEnds
import com.nisredvoznje.app.data.LineGroup
import com.nisredvoznje.app.data.Direction
import com.nisredvoznje.app.data.Stop
import com.nisredvoznje.app.data.TimeUtils
import com.nisredvoznje.app.ui.EmptyState
import com.nisredvoznje.app.ui.LineNumberBadge
import com.nisredvoznje.app.ui.LoadingBox
import com.nisredvoznje.app.ui.MainViewModel
import com.nisredvoznje.app.ui.OriginBanner
import com.nisredvoznje.app.ui.UiState
import com.nisredvoznje.app.ui.rememberNowMinutes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LineDetailScreen(
    vm: MainViewModel,
    lineId: String,
    onBack: () -> Unit,
    onOpenMap: (Int) -> Unit,
    /** Opened from a stop: start in this direction (-1 = first) … */
    startDir: Int = -1,
    /** … and show times at this stop, [atOffset] minutes after the first station. */
    atStop: String = "",
    atOffset: Int = -1,
) {
    LaunchedEffect(lineId) { vm.openLine(lineId) }
    val state by vm.line.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val ready = (state as? UiState.Ready)?.takeIf { it.data.id == lineId }
    val line = ready?.data
    val isFav = lineId in favorites
    val newsState by vm.news.collectAsStateWithLifecycle()
    val allLines by vm.lines.collectAsStateWithLifecycle()
    val openRoute = com.nisredvoznje.app.ui.LocalOpenRoute.current
    val lineNews = remember(newsState, allLines, line?.number) {
        val news = (newsState as? UiState.Ready)?.data.orEmpty()
        val numbers = (allLines as? UiState.Ready)?.data.orEmpty().map { it.number }.toSet()
        line?.number?.let { com.nisredvoznje.app.data.LineNews.forLine(news, it, numbers + it) }
    }

    var dirIndex by rememberSaveable(lineId) { mutableIntStateOf(startDir.coerceAtLeast(0)) }
    // Times at the stop you came from (on by default when opened from a stop)
    var showAtStop by rememberSaveable(lineId) { mutableStateOf(true) }
    // Departure reminder: minutes since midnight of the tapped time
    var reminderFor by rememberSaveable { mutableStateOf<Int?>(null) }
    var pendingReminder by remember { mutableStateOf<(() -> Unit)?>(null) }
    val context = LocalContext.current
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) pendingReminder?.invoke()
        else Toast.makeText(context, R.string.notifications_needed, Toast.LENGTH_LONG).show()
        pendingReminder = null
    }
    var day by rememberSaveable(lineId) { mutableStateOf(DayType.today()) }
    // Weekdays: school days (full) or school break (reduced) — today's by default
    val todaySchoolFree = remember { com.nisredvoznje.app.data.SchoolCalendar.isSchoolFree() }
    var schoolFree by rememberSaveable(lineId) { mutableStateOf(todaySchoolFree) }
    val now by rememberNowMinutes()

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    scrolledContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                ),
                title = {
                    LineNumberBadge(
                        line?.number ?: lineId,
                        height = 56.dp,
                        corner = 18.dp,
                        textStyle = MaterialTheme.typography.headlineMedium,
                        suburban = line?.group == LineGroup.SUBURBAN,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
                    }
                },
                actions = {
                    IconToggleButton(checked = isFav, onCheckedChange = { vm.toggleFavorite(lineId) }) {
                        Icon(
                            if (isFav) Icons.Rounded.PushPin else Icons.Outlined.OutlinedPushPin,
                            stringResource(if (isFav) R.string.remove_favorite else R.string.add_favorite),
                            tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
            )
        },
    ) { inner ->
        if (line == null) {
            LoadingBox(Modifier.padding(inner))
            return@Scaffold
        }
        val directions = line.directions
        val safeIndex = if (directions.isEmpty()) 0 else dirIndex.coerceIn(0, directions.lastIndex)
        val dir = directions.getOrNull(safeIndex)
        // Opened from a stop, same direction: shift the times to when the bus reaches that stop
        val atStopHere = atStop.isNotBlank() && atOffset >= 0 && safeIndex == startDir
        val rawDeps = dir?.departures(day, schoolFree).orEmpty()
        val deps = if (atStopHere && showAtStop && atOffset > 0) {
            remember(line, safeIndex, rawDeps) { vm.depsAtStop(line, safeIndex, atStop, atOffset, rawDeps) }
        } else rawDeps
        // "Today" only when it's also today's weekday mode (school / break)
        val isToday = day == DayType.today() && (day != DayType.WEEKDAY || schoolFree == todaySchoolFree)
        // Just after midnight the night buses ("24:15") still running are YESTERDAY's (Friday's on Saturday 00:20),
        // so the next bus is worked out from yesterday's night times, not tonight's.
        val nightDeps = remember<List<String>?>(line, safeIndex, isToday, now < 300, atStopHere, showAtStop) {
            if (!isToday || now >= 300 || dir == null) return@remember null
            val y = com.nisredvoznje.app.data.AppClock.today().minusDays(1)
            val raw = dir.departures(DayType.today(y), com.nisredvoznje.app.data.SchoolCalendar.isSchoolFree(y))
            val shifted = if (atStopHere && showAtStop && atOffset > 0) vm.depsAtStop(line, safeIndex, atStop, atOffset, raw) else raw
            shifted.filter { (TimeUtils.toMinutes(it) ?: 0) >= 1440 }
        }
        val nowDeps = if (nightDeps == null) deps else deps.filter { (TimeUtils.toMinutes(it) ?: 0) < 1440 } + nightDeps

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { ready?.let { OriginBanner(it.origin, it.error) } }
            // A fresh jgpnis.rs news post about this line (detour, extra buses…): tap to read it
            lineNews?.let { n -> item(key = "line-news") { LineNewsCard(n.title) { openRoute?.invoke("newsItem/${android.net.Uri.encode(n.id)}") } } }
            item {
                DirectionHeader(
                    line = line,
                    dir = dir,
                    info = remember(line, safeIndex) { vm.describeDirection(line, safeIndex) },
                    canSwap = directions.size > 1,
                    swapCount = dirIndex,
                    onSwap = { dirIndex = (dirIndex + 1) % directions.size.coerceAtLeast(1) },
                )
            }
            // Map right under the line name, easy to reach
            item { MapCard(onOpenMap = { onOpenMap(safeIndex) }) }
            if (atStopHere) {
                item {
                    // Times at your stop (≈, from the city's data) or the official times at the first station
                    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.FilterChip(
                            selected = showAtStop,
                            onClick = { showAtStop = true },
                            label = { Text(stringResource(R.string.times_at_stop, atStop), maxLines = 1) },
                        )
                        androidx.compose.material3.FilterChip(
                            selected = !showAtStop,
                            onClick = { showAtStop = false },
                            label = { Text(stringResource(R.string.times_at_start), maxLines = 1) },
                        )
                    }
                }
            }
            if (dir == null) {
                item {
                    EmptyState(Icons.Rounded.CloudOff, stringResource(R.string.timetable_unavailable))
                }
                // Some lines may only have a PDF or image timetable on the website.
                line.url?.let { url ->
                    item {
                        val uriHandler = LocalUriHandler.current
                        FilledTonalButton(onClick = { uriHandler.openUri(url) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.open_timetable_site))
                        }
                    }
                }
                return@LazyColumn
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DaySelector(day) { day = it }
                    // Weekdays have two timetables: with school and during school breaks
                    if (day == DayType.WEEKDAY && dir.hasTwoWeekdayModes) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            androidx.compose.material3.FilterChip(
                                selected = !schoolFree,
                                onClick = { schoolFree = false },
                                label = { Text(stringResource(R.string.mode_school), maxLines = 1) },
                            )
                            androidx.compose.material3.FilterChip(
                                selected = schoolFree,
                                onClick = { schoolFree = true },
                                label = { Text(stringResource(R.string.mode_break), maxLines = 1) },
                            )
                        }
                        val note = buildList {
                            add(stringResource(if (todaySchoolFree) R.string.mode_today_break else R.string.mode_today_school))
                            // The other mode comes from the city's data (jgpnis.rs shows one at a time)
                            if (dir.altFromCity && dir.weekdayFor(schoolFree) != dir.weekday) add(stringResource(R.string.mode_from_city))
                        }.joinToString(" · ")
                        Text(
                            note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }
                    if (DayType.isHolidayToday()) {
                        Text(
                            stringResource(R.string.holiday_today),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }
                }
            }
            // When showing times at your stop: say it's the estimated arrival there
            val estimatedAt = if (atStopHere && showAtStop && atOffset > 0) atStop else null
            if (isToday) item { NextDepartureCard(nowDeps, now, atStop = estimatedAt, offset = atOffset) }
            item {
                TimetableCard(
                    deps = deps,
                    onPickTime = { reminderFor = it },
                    pastBefore = if (isToday) now else null,
                    highlightHour = if (isToday) (if (now < 300 && nowDeps.any { (TimeUtils.toMinutes(it) ?: 0) >= 1440 + now }) now / 60 + 24 else now / 60) else null,
                    nextDeparture = if (isToday) TimeUtils.next(nowDeps, now) else null,
                    estimatedAt = estimatedAt,
                    hideNight = settings.hideNight,
                    hidePast = !settings.showMissed,
                )
            }
            if (dir.notes.isNotEmpty()) item { NotesCard(dir.notes) }
            item { IntervalSection(TimeUtils.interval(deps, now)) }
        }

        val pick = reminderFor
        if (pick != null && dir != null) {
            val mark = deps.firstOrNull { TimeUtils.toMinutes(it) == pick }?.let(TimeUtils::marker).orEmpty()
            val markNote = if (mark.isEmpty()) null else dir.notes.firstOrNull { n ->
                val stars = n.trimStart().takeWhile { it == '*' }
                stars == mark
            }
            ReminderDialog(
                title = stringResource(R.string.remind_question, line.number, TimeUtils.format(pick)),
                note = markNote,
                showLive = isToday && pick > now && pick - now <= 180,
                onLive = {
                    reminderFor = null
                    val start = {
                        Reminders.liveCountdown(context, line.id, line.number, dir.name, pick)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        pendingReminder = start
                        notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        start()
                    }
                },
                onDismiss = { reminderFor = null },
                onChoose = { before ->
                    reminderFor = null
                    val schedule = {
                        val at = Reminders.schedule(context, line.id, line.number, dir.name, pick, day, before, schoolFree.takeIf { dir.hasTwoWeekdayModes })
                        val msg = if (at == null) context.getString(R.string.reminder_too_late)
                        else at.minusMinutes(before.toLong()).let { r -> context.getString(R.string.reminder_set, TimeUtils.format(r.hour * 60 + r.minute)) }
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        if (at != null && !Reminders.canRemindExactly(context)) {
                            Toast.makeText(context, R.string.reminder_inexact, Toast.LENGTH_LONG).show()
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        pendingReminder = schedule
                        notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        schedule()
                    }
                },
            )
        }
    }
}

@Composable
private fun DirectionHeader(
    line: BusLine,
    dir: Direction?,
    info: com.nisredvoznje.app.data.DirectionInfo?,
    canSwap: Boolean,
    swapCount: Int,
    onSwap: () -> Unit,
) {
    val rotation by animateFloatAsState(swapCount * 180f, label = "swapRotation")
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                // No "Smer A" heading — first and last station say the direction
                // First station big (green dot), last station under it (red dot)
                val (from, to) = routeEnds(dir?.name?.ifBlank { null } ?: line.name)
                if (info != null && from.isNotBlank() && from.searchKey() == to.searchKey()) {
                    // Loop (34A / 34B: Aerodrom → Aerodrom both ways): say which loop and which way round
                    Text(info.badge, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "$from · ${info.text}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else com.nisredvoznje.app.ui.RouteEnds(from, to)
            }
            if (canSwap) {
                FilledTonalIconButton(
                    onClick = onSwap,
                    modifier = Modifier.size(56.dp),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Icon(
                        Icons.Rounded.SwapHoriz,
                        stringResource(R.string.swap_direction),
                        modifier = Modifier.graphicsLayer { rotationZ = rotation },
                    )
                }
            }
        }
    }
}

@Composable
private fun DaySelector(selected: DayType, onSelect: (DayType) -> Unit) {
    val labels = mapOf(
        DayType.WEEKDAY to R.string.day_weekday,
        DayType.SATURDAY to R.string.day_saturday,
        DayType.SUNDAY to R.string.day_sunday,
    )
    com.nisredvoznje.app.ui.PillToggle(
        options = DayType.entries.map { stringResource(labels.getValue(it)) },
        selected = DayType.entries.indexOf(selected).coerceAtLeast(0),
        onSelect = { onSelect(DayType.entries[it]) },
        pill = MaterialTheme.colorScheme.tertiary,
        onPill = MaterialTheme.colorScheme.onTertiary,
    )
}

@Composable
private fun NextDepartureCard(deps: List<String>, now: Int, atStop: String? = null, offset: Int = 0) {
    val next = TimeUtils.next(deps, now)
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (atStop != null) stringResource(R.string.estimated_arrival_at, atStop)
                    else stringResource(R.string.next_departure),
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    if (next == null) stringResource(R.string.no_more_today)
                    else (if (atStop != null) "≈ " else "") + TimeUtils.format(next),
                    style = if (next != null) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                if (atStop != null && next != null) {
                    // When that bus leaves the first station (the official time)
                    Text(
                        stringResource(R.string.leaves_first_stop_at, TimeUtils.format(next - offset)),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (next != null) {
                val wait = TimeUtils.waitMinutes(next, now)
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                    Text(
                        if (wait <= 0) stringResource(R.string.departing_now) else stringResource(R.string.in_time, com.nisredvoznje.app.ui.durationText(wait)),
                        color = MaterialTheme.colorScheme.onPrimary,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimetableCard(
    deps: List<String>,
    onPickTime: (Int) -> Unit,
    highlightHour: Int?,
    nextDeparture: Int?,
    /** Times before this (minutes since midnight) are greyed out; null = none. */
    pastBefore: Int? = null,
    /** Stop name when the times are estimated arrivals there (not departures from the first stop). */
    estimatedAt: String? = null,
    /** Settings → Timetable: leave out buses after midnight (00:00–03:59, "24:xx"). */
    hideNight: Boolean = false,
    /** Settings → Timetable: leave out the buses that already left (instead of greying them out). */
    hidePast: Boolean = false,
) {
    val isNight = { m: Int -> m >= 1440 || m < 240 }
    val nightHidden = if (hideNight) deps.mapNotNull { TimeUtils.toMinutes(it) }.distinct().count(isNight) else 0
    val rows = TimeUtils.byHour(deps)
        .map { (hour, minutes) ->
            hour to minutes.filter { (m, _) ->
                val t = hour * 60 + m
                !(hideNight && isNight(t)) && !(hidePast && pastBefore != null && t < pastBefore)
            }
        }
        .filter { it.second.isNotEmpty() }
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        if (rows.isEmpty()) {
            Text(
                stringResource(R.string.no_departures),
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge,
            )
            return@Card
        }
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (estimatedAt != null) {
                Text(
                    stringResource(R.string.estimated_times_at, estimatedAt),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 6.dp, top = 4.dp),
                )
            }
            Text(
                stringResource(R.string.tap_time_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp, bottom = 2.dp),
            )
            rows.forEachIndexed { i, (hour, minutes) ->
                val current = hour == highlightHour
                val bg by animateColorAsState(
                    when {
                        current -> MaterialTheme.colorScheme.primaryContainer
                        i % 2 == 0 -> MaterialTheme.colorScheme.surfaceContainerHighest
                        else -> Color.Transparent
                    },
                    label = "hourRow",
                )
                val fg = if (current) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(bg)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        TimeUtils.two(hour % 24),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = fg,
                        modifier = Modifier.width(56.dp),
                    )
                    FlowRow(
                        modifier = Modifier.weight(1f).padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        minutes.forEach { (m, mark) ->
                            // Same box for every time so they all line up; the next one is only highlighted.
                            val isNext = nextDeparture == hour * 60 + m
                            val isPast = pastBefore != null && hour * 60 + m < pastBefore
                            Box(
                                modifier = Modifier
                                    .alpha(if (isPast) 0.38f else 1f)
                                    .clip(CircleShape)
                                    .background(if (isNext) MaterialTheme.colorScheme.primary else Color.Transparent)
                                    .clickable { onPickTime(hour * 60 + m) }
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    TimeUtils.two(m) + mark,
                                    color = if (isNext) MaterialTheme.colorScheme.onPrimary else fg,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (isNext) FontWeight.Bold else null,
                                )
                            }
                        }
                    }
                }
            }
            if (nightHidden > 0) {
                Text(
                    androidx.compose.ui.res.pluralStringResource(R.plurals.tt_night_hidden, nightHidden, nightHidden),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp, top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun IntervalSection(interval: Int?) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.interval_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (interval != null) {
                    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer) {
                        Text(
                            stringResource(R.string.interval_minutes, interval),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                        )
                    }
                    Text(
                        stringResource(R.string.interval_body, interval),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        stringResource(R.string.interval_unknown),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Opens the map (route, stops and your location). */
@Composable
private fun MapCard(onOpenMap: () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        ListItem(
            headlineContent = { Text(stringResource(R.string.map), fontWeight = FontWeight.SemiBold) },
            supportingContent = { Text(stringResource(R.string.map_subtitle)) },
            leadingContent = { Icon(Icons.Rounded.Map, null, tint = MaterialTheme.colorScheme.primary) },
            trailingContent = { Icon(Icons.Rounded.ChevronRight, null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clip(MaterialTheme.shapes.extraLarge).clickable(onClick = onOpenMap),
        )
    }
}

@Composable
private fun NotesCard(notes: List<String>) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.notes_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            notes.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
private fun ReminderDialog(
    title: String,
    note: String?,
    showLive: Boolean,
    onLive: () -> Unit,
    onDismiss: () -> Unit,
    onChoose: (Int) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.NotificationsActive, null) },
        title = { Text(stringResource(R.string.remind_me)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                if (note != null) {
                    // What the * / ** next to this time means
                    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(
                            note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
                if (showLive) {
                    Button(onClick = onLive, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Timer, null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.live_countdown))
                    }
                }
                // Second choice: a single alert some minutes before
                Text(
                    stringResource(R.string.remind_or),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                listOf(5, 10, 15, 20).chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { min ->
                            FilledTonalButton(onClick = { onChoose(min) }, modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.remind_before, min))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}


/** "News about this line" card at the top of a line (tap: the post). */
@Composable
private fun LineNewsCard(title: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    androidx.compose.material3.Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        color = cs.tertiaryContainer,
        contentColor = cs.onTertiaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.line_news_label), style = MaterialTheme.typography.labelLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                Text(title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null)
        }
    }
}
