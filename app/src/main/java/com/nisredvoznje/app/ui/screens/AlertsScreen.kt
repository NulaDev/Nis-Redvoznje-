package com.nisredvoznje.app.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.*
import com.nisredvoznje.app.reminder.Reminders
import com.nisredvoznje.app.reminder.PickedBus
import com.nisredvoznje.app.reminder.WalkAlert
import com.nisredvoznje.app.reminder.WalkAlerts
import com.nisredvoznje.app.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.ceil

@Composable
internal fun dayName(day: Int): String {
    val l = LocalConfiguration.current.locales[0]
    // Serbian in this app is always in Latin script
    val locale = if (l.language == "sr") Locale.forLanguageTag("sr-Latn") else l
    return DayOfWeek.of(day).getDisplayName(TextStyle.SHORT, locale).replaceFirstChar { it.uppercase() }
}

/** Walk alerts: the list, and adding / changing one. [newAt] = start with a new one for the stop there. */
@Composable
fun AlertsScreen(vm: MainViewModel, newAt: Pair<Double, Double>?, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val version by WalkAlerts.version.collectAsStateWithLifecycle()
    val alerts = remember(version) { WalkAlerts.all(ctx).sortedBy { it.arriveBy } }
    var editing by remember { mutableStateOf<WalkAlert?>(null) }
    var picking by remember { mutableStateOf(false) }
    var startedNew by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    // Opened from a stop's bell (straight into the editor): closing it goes back there, not to this list
    val direct = newAt != null
    var backAfterAsk by remember { mutableStateOf(false) }
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (!ok) Toast.makeText(ctx, R.string.alert_need_notifications, Toast.LENGTH_LONG).show()
        if (backAfterAsk) { backAfterAsk = false; onBack() }
    }
    fun closeEditor() {
        editing = null
        if (direct) onBack()
    }
    fun new(c: StopChoice) {
        editing = WalkAlert(
            WalkAlerts.newId(ctx), c.name, c.lat, c.lon, setOf(1, 2, 3, 4, 5),
            // The first bus you can still catch: at the stop after a 15 min walk from now
            arriveBy = java.time.LocalTime.now().let { it.hour * 60 + it.minute } + 15, walkMinutes = 15,
        )
    }
    LaunchedEffect(Unit) {
        if (!startedNew && newAt != null) {
            startedNew = true
            // The stop's own alert if it has one, otherwise a new one
            val mine = WalkAlerts.all(ctx).firstOrNull { TripPlanner.metres(it.lat, it.lon, newAt.first, newAt.second) <= 8.0 }
            if (mine != null) editing = mine
            else vm.allStops.minByOrNull { TripPlanner.metres(it.lat, it.lon, newAt.first, newAt.second) }?.let { new(it) }
        }
    }
    Scaffold(
        topBar = {
            AppTopBar(title = stringResource(R.string.alerts_title), onBack = onBack)
        },
        // Big + always at the bottom center
        floatingActionButton = { AddButton { picking = true } },
        floatingActionButtonPosition = FabPosition.Center,
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 136.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (alerts.any { it.on } && !WalkAlerts.mayNotify(ctx)) item {
                Text(stringResource(R.string.alert_need_notifications), color = MaterialTheme.colorScheme.error)
            }
            if (Build.VERSION.SDK_INT >= 31 && alerts.any { it.on } && !Reminders.canRemindExactly(ctx)) item {
                // Without this Android may deliver alerts late
                OutlinedButton(
                    onClick = {
                        runCatching {
                            ctx.startActivity(
                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + ctx.packageName)),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.alert_allow_exact)) }
            }
            if (alerts.isEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(top = 32.dp, bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyState(Icons.AutoMirrored.Rounded.DirectionsWalk, stringResource(R.string.alerts_empty))
                }
            }
            items(alerts, key = { it.id }) { a ->
                val expired = a.lastDay != null && a.next(LocalDateTime.now()) == null && a.on
                val nextDay = a.copy(on = true).next(LocalDateTime.now())?.second ?: LocalDate.now()
                Card(
                    onClick = { editing = a },
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(a.stop, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                stringResource(
                                    R.string.alert_summary,
                                    TimeUtils.format((a.arriveOn(nextDay) - a.walkMinutes + 1440) % 1440),
                                    TimeUtils.format((a.arriveOn(nextDay) + 1440) % 1440),
                                ),
                            )
                            Text(
                                a.days.sorted().map { dayName(it) }.joinToString(", ") +
                                    if (expired) " · " + stringResource(R.string.alert_expired) else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = a.on, onCheckedChange = { on ->
                            WalkAlerts.save(ctx, a.switched(on, LocalDate.now()))
                        })
                    }
                }
            }
            item {
                Text(
                    stringResource(R.string.alerts_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
    if (picking) StopPick(vm.allStops, onPick = { picking = false; new(it) }, onDismiss = { picking = false })
    editing?.let { start ->
        AlertEditor(
            vm, start,
            exists = alerts.any { it.id == start.id },
            onSave = {
                WalkAlerts.save(ctx, it)
                if (Build.VERSION.SDK_INT >= 33 && !WalkAlerts.mayNotify(ctx)) {
                    editing = null
                    backAfterAsk = direct // go back once Android's question is answered
                    notif.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else closeEditor()
            },
            onDelete = { WalkAlerts.delete(ctx, start.id); closeEditor() },
            onDismiss = { closeEditor() },
        )
    }
}

@Composable
private fun AddButton(onClick: () -> Unit) {
    LargeFloatingActionButton(
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) { Icon(Icons.Rounded.Add, stringResource(R.string.alert_add), Modifier.size(44.dp)) }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AlertEditor(
    vm: MainViewModel,
    start: WalkAlert,
    exists: Boolean,
    onSave: (WalkAlert) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val linesState by vm.lines.collectAsStateWithLifecycle()
    var a by remember(start.id) { mutableStateOf(start) }
    // Buses you tapped yourself while editing; the other day types follow your choice
    var touched by remember(start.id) { mutableStateOf(emptySet<DayType>()) }
    var measuring by remember { mutableStateOf(false) }
    val stop = FavoriteStop(a.stop, a.lat, a.lon)
    val lines = remember(stop.key, linesState) { vm.alertLines(stop) }

    fun measure() {
        scope.launch {
            measuring = true
            val here = Locator.current(ctx)
            if (here == null) Toast.makeText(ctx, R.string.trip_no_location, Toast.LENGTH_SHORT).show()
            else {
                val r = withContext(Dispatchers.IO) { WalkingRouter(Http.client).route(here.latitude, here.longitude, a.lat, a.lon) }
                a = a.copy(walkMinutes = ceil(r.seconds / 60.0).toInt().coerceIn(1, 90))
            }
            measuring = false
        }
    }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) measure()
    }

    val types = remember(a.days, a.lastDay) { dayTypesOf(a) }
    fun lineKey(b: StopBus) = "${b.lineId}|${b.dirIndex}"
    fun busesFor(x: WalkAlert, date: LocalDate) =
        vm.alertDayBuses(x, date).filter { x.lines.isEmpty() || lineKey(it) in x.lines }

    /** A bus for every day type in the alert: keeps good picks, else the same line nearest to [like]. */
    fun filled(x: WalkAlert, like: PickedBus? = null, keep: Set<DayType> = emptySet()): WalkAlert {
        val out = mutableMapOf<DayType, PickedBus>()
        dayTypesOf(x).forEach { (t, date) ->
            val list = busesFor(x, date)
            val cur = x.buses[t]
            // No timetable for that day (yet): keep what was picked
            if (list.isEmpty()) { cur?.let { out[t] = it }; return@forEach }
            if (cur != null && (t in keep || like == null) && list.any { lineKey(it) == cur.line && it.minutes == cur.minutes }) {
                out[t] = cur; return@forEach
            }
            val target = like ?: cur
            val best = if (target != null) {
                list.filter { lineKey(it) == target.line }.ifEmpty { list }.minByOrNull { kotlin.math.abs(it.minutes - target.minutes) }
            } else {
                // First time: the first bus once you're at the stop
                list.firstOrNull { it.minutes >= x.arriveBy } ?: list.lastOrNull()
            }
            if (best != null) out[t] = PickedBus(best.minutes, lineKey(best))
        }
        return x.copy(buses = out)
    }
    // Only with the timetable loaded: before that every day looks empty
    LaunchedEffect(a.days, a.lastDay, a.lines, linesState) { if (linesState is UiState.Ready) a = filled(a) }
    // The day's buses, worked out again only when something they depend on changes (not on every slider move)
    val dayBuses = remember(types, a.lines, linesState, a.stop) { types.associate { (t, d) -> t to busesFor(a, d) } }

    // Full screen; only back closes it. The back gesture shrinks it to show the list behind.
    var backProgress by remember { mutableFloatStateOf(0f) }
    androidx.activity.compose.PredictiveBackHandler { events ->
        try {
            events.collect { backProgress = it.progress }
            onDismiss()
        } catch (e: kotlinx.coroutines.CancellationException) {
            backProgress = 0f
            throw e
        }
    }
    Scaffold(
        topBar = {
            AppTopBar(title = stringResource(if (exists) R.string.alert_edit else R.string.alert_add), onBack = onDismiss)
        },
        // Taps on empty parts must not reach the list and its + button underneath
        modifier = Modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope { while (true) awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Final).changes.forEach { it.consume() } }
        }.graphicsLayer {
            val scale = 1f - 0.1f * backProgress
            scaleX = scale
            scaleY = scale
            shape = RoundedCornerShape((32 * backProgress).dp)
            clip = backProgress > 0f
        },
    ) { inner ->
        Column(
            Modifier.padding(inner).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(a.stop, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            sideSubtitle(remember(stop.key) { vm.choiceOf(stop) })?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

            BusPicker(
                types = types,
                buses = dayBuses,
                picked = a.buses,
                loading = linesState !is UiState.Ready,
                onPick = { t, b ->
                    val p = PickedBus(b.minutes, lineKey(b))
                    val keep = touched + t
                    touched = keep
                    a = filled(a.copy(buses = a.buses + (t to p)), like = p, keep = keep)
                },
            )

            Text(stringResource(R.string.alert_days), style = MaterialTheme.typography.titleSmall)
            // All seven days in one row
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                (1..7).forEach { d ->
                    val on = d in a.days
                    Surface(
                        onClick = { a = a.copy(days = if (on) a.days - d else a.days + d) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                        contentColor = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        border = if (on) null else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.weight(1f).height(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(dayName(d), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = a.lastDay == null,
                    onClick = { a = a.copy(lastDay = null) },
                    label = { Text(stringResource(R.string.alert_every_week)) },
                )
                FilterChip(
                    selected = a.lastDay != null,
                    onClick = { a = a.copy(lastDay = LocalDate.now().plusDays(6).toEpochDay()) },
                    label = { Text(stringResource(R.string.alert_this_week)) },
                )
            }

            Text(stringResource(R.string.alert_walk, a.walkMinutes), style = MaterialTheme.typography.titleSmall)
            Slider(
                value = a.walkMinutes.toFloat(),
                onValueChange = { a = a.copy(walkMinutes = it.toInt().coerceIn(1, 90)) },
                valueRange = 1f..90f,
            )
            OutlinedButton(
                enabled = !measuring,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val p = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                    if (p.any { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }) measure()
                    else askLocation.launch(p)
                },
            ) { Text(stringResource(if (measuring) R.string.trip_locating else R.string.alert_measure)) }

            // Adapts to where you are: needs location "all the time", asked step by step
            var allowed by remember { mutableStateOf(WalkAlerts.mayLocate(ctx)) }
            androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
                allowed = WalkAlerts.mayLocate(ctx)
                onPauseOrDispose { }
            }
            val askAlways = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = WalkAlerts.mayLocate(ctx) }
            fun always() {
                if (Build.VERSION.SDK_INT >= 29 && !WalkAlerts.mayLocate(ctx)) askAlways.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                else allowed = WalkAlerts.mayLocate(ctx)
            }
            val askFirst = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
                if (r.values.any { it }) always()
            }
            fun allow() {
                val p = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                if (p.any { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }) always() else askFirst.launch(p)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.alert_adapt), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.alert_adapt_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = a.adaptive, onCheckedChange = { a = a.copy(adaptive = it) })
            }
            if (a.adaptive && !allowed) OutlinedButton(onClick = ::allow, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.alert_adapt_allow))
            }

            if (lines.isNotEmpty()) {
                Text(stringResource(R.string.alert_lines), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = a.lines.isEmpty(),
                        onClick = { a = a.copy(lines = emptySet()) },
                        label = { Text(stringResource(R.string.alert_any_line)) },
                    )
                    lines.forEach { l ->
                        val key = "${l.lineId}|${l.dirIndex}"
                        FilterChip(
                            selected = key in a.lines,
                            onClick = { a = a.copy(lines = if (key in a.lines) a.lines - key else a.lines + key) },
                            label = { Text("${l.badge} ${l.towards}") },
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.alert_bus_switch, WalkAlerts.BUS_BEFORE), Modifier.weight(1f))
                Switch(checked = a.busAlert, onCheckedChange = { a = a.copy(busAlert = it) })
            }

            // What will happen next time
            val next = remember(a) { a.copy(on = true).next(LocalDateTime.now()) }
            if (next != null) {
                val bus = remember(a, linesState) { vm.alertBus(a, next.second) }
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(
                            stringResource(
                                R.string.alert_next,
                                dayName(next.first.dayOfWeek.value),
                                TimeUtils.format(next.first.hour * 60 + next.first.minute),
                            ),
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            if (bus != null) stringResource(R.string.alert_bus_text, bus.badge, bus.towards, TimeUtils.format(bus.minutes))
                            else stringResource(R.string.alert_no_bus),
                        )
                    }
                }
            }
            Button(
                enabled = a.days.isNotEmpty() && next != null,
                onClick = {
                    // Kept for days with no bus picked (a public holiday on a weekday)
                    val main = a.buses[DayType.WEEKDAY] ?: a.buses.values.firstOrNull()
                    onSave(a.copy(on = true, arriveBy = main?.let { it.minutes - WalkAlert.EARLY } ?: a.arriveBy))
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.save)) }
            if (exists) TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Delete, null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.alert_delete))
            }
        }
    }
}

/** The timetables an alert's days use, with the next such day (not a holiday) to read buses from. */
private fun dayTypesOf(a: WalkAlert): List<Pair<DayType, LocalDate>> {
    val today = LocalDate.now()
    return listOf(DayType.WEEKDAY, DayType.SATURDAY, DayType.SUNDAY).mapNotNull { t ->
        val dows = when (t) {
            DayType.WEEKDAY -> (1..5).toSet()
            DayType.SATURDAY -> setOf(6)
            DayType.SUNDAY -> setOf(7)
        } intersect a.days
        if (dows.isEmpty()) return@mapNotNull null
        val day = (0..21L).map { today.plusDays(it) }
            .firstOrNull { it.dayOfWeek.value in dows && !Holidays.isHoliday(it) } ?: return@mapNotNull null
        t to day
    }
}

/** "Pick your bus": weekday / Saturday / Sunday, then the day's buses as chips to scroll through. */
@Composable
private fun BusPicker(
    types: List<Pair<DayType, LocalDate>>,
    buses: Map<DayType, List<StopBus>>,
    picked: Map<DayType, PickedBus>,
    loading: Boolean,
    onPick: (DayType, StopBus) -> Unit,
) {
    var shown by remember { mutableStateOf<DayType?>(null) }
    val type = types.firstOrNull { it.first == shown } ?: types.firstOrNull() ?: return
    val list = buses[type.first].orEmpty()
    val mine = picked[type.first]
    fun isMine(b: StopBus) = mine != null && b.minutes == mine.minutes && "${b.lineId}|${b.dirIndex}" == mine.line

    Text(stringResource(R.string.alert_pick_bus), style = MaterialTheme.typography.titleSmall)
    if (types.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        types.forEach { (t, _) ->
            FilterChip(
                selected = t == type.first,
                onClick = { shown = t },
                label = {
                    Text(stringResource(when (t) {
                        DayType.WEEKDAY -> R.string.day_weekday
                        DayType.SATURDAY -> R.string.day_saturday
                        DayType.SUNDAY -> R.string.day_sunday
                    }))
                },
            )
        }
    }
    when {
        list.isEmpty() && loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
        list.isEmpty() -> Text(
            stringResource(R.string.alert_no_buses_day),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        else -> {
            val state = androidx.compose.foundation.lazy.rememberLazyListState()
            // Start with your bus in view
            LaunchedEffect(type.first, list.size) {
                val i = list.indexOfFirst { isMine(it) }
                if (i >= 0) state.scrollToItem(maxOf(0, i - 1))
            }
            androidx.compose.foundation.lazy.LazyRow(
                state = state,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(list, key = { "${it.lineId}|${it.dirIndex}|${it.minutes}" }) { b ->
                    val on = isMine(b)
                    Surface(
                        onClick = { onPick(type.first, b) },
                        shape = RoundedCornerShape(20.dp),
                        color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    ) {
                        Column(
                            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                TimeUtils.format(b.minutes % 1440),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(b.badge, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            list.firstOrNull { isMine(it) }?.let { b ->
                Text(
                    "${b.badge} ${b.towards}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StopPick(stops: List<StopChoice>, onPick: (StopChoice) -> Unit, onDismiss: () -> Unit) {
    var q by remember { mutableStateOf("") }
    val key = q.searchKey()
    val shown = remember(key, stops) { stops.filter { key in it.name.searchKey() } }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        SearchBarField(
            query = q,
            onQueryChange = { q = it },
            placeholder = stringResource(R.string.search_stops),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 32.dp),
            modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
        ) {
            items(shown, key = { it.key }) { c ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onPick(c) }.padding(12.dp)) {
                    Text(c.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        listOfNotNull(sideSubtitle(c), c.lines).joinToString("\n"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
