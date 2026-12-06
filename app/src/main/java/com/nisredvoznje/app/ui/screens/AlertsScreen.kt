package com.nisredvoznje.app.ui.screens

import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Place
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.animation.animateContentSize
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import kotlin.math.roundToInt
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.DirectionsBus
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
import sh.calvin.reorderable.ReorderableItem
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ExpandMore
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
import com.nisredvoznje.app.ui.PillToggle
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
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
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
fun AlertsScreen(vm: MainViewModel, newAt: Pair<Double, Double>?, onBack: () -> Unit, pickFirst: Boolean = false) {
    val ctx = LocalContext.current
    val version by WalkAlerts.version.collectAsStateWithLifecycle()
    // In your order (hold a card or its ⋮⋮ handle and drag; saved when you let go); alerts that are off go last
    val stored = remember(version) { WalkAlerts.all(ctx) }
    var dragIds by remember { mutableStateOf<List<Int>?>(null) }
    val ordered = dragIds?.let { ids -> stored.sortedBy { a -> ids.indexOf(a.id).let { if (it < 0) Int.MAX_VALUE else it } } } ?: stored
    val alerts = ordered.filter { it.on } + ordered.filter { !it.on }
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    var editing by remember { mutableStateOf<WalkAlert?>(null) }
    // "+ New" on the My stops card: start with picking the stop
    var picking by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(pickFirst) }
    var showNote by remember { mutableStateOf(false) }
    // Moving a card: only among alerts that are on (or among the ones that are off)
    val reorder = sh.calvin.reorderable.rememberReorderableLazyListState(listState) { from, to ->
        val fromId = (from.key as? String)?.removePrefix("alert-")?.toIntOrNull() ?: return@rememberReorderableLazyListState
        val toId = (to.key as? String)?.removePrefix("alert-")?.toIntOrNull() ?: return@rememberReorderableLazyListState
        val byId = alerts.associateBy { it.id }
        if (byId[fromId]?.on != byId[toId]?.on) return@rememberReorderableLazyListState
        val ids = alerts.map { it.id }.toMutableList()
        val fi = ids.indexOf(fromId)
        val ti = ids.indexOf(toId)
        if (fi < 0 || ti < 0) return@rememberReorderableLazyListState
        ids.add(ti, ids.removeAt(fi))
        dragIds = ids
        haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.SegmentFrequentTick)
    }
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
    // Ticks every minute: the countdown on the Next alert card
    val nowMin by com.nisredvoznje.app.ui.rememberNowMinutes()
    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(R.string.alerts_title),
                onBack = onBack,
                actions = {
                    IconButton(onClick = { showNote = true }) {
                        Icon(Icons.Outlined.Info, stringResource(R.string.alerts_note_cd))
                    }
                },
            )
        },
        // A normal + in the corner
        floatingActionButton = {
            FloatingActionButton(
                onClick = { picking = true },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) { Icon(Icons.Rounded.Add, stringResource(R.string.alert_add_cd)) }
        },
    ) { inner ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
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
            // Next alert: the soonest one that's on (your order doesn't matter here)
            val next = alerts.filter { it.on }.mapNotNull { a -> a.next(LocalDateTime.now())?.let { a to it } }.minByOrNull { it.second.first }
            if (next != null) item(key = "next") {
                val (a, n) = next
                NextAlertCard(a, n.first, n.second, nowMin, onClick = { editing = a })
            }
            if (alerts.isNotEmpty()) item(key = "all-head") {
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 10.dp), verticalAlignment = Alignment.Bottom) {
                    Text(stringResource(R.string.alerts_all), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f))
                    if (alerts.size > 1) Text(stringResource(R.string.alerts_drag_hint), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(alerts, key = { "alert-" + it.id }) { a ->
                ReorderableItem(reorder, key = "alert-" + a.id, enabled = alerts.size > 1) { isDragging ->
                    val lift by androidx.compose.animation.core.animateDpAsState(if (isDragging) 10.dp else 0.dp, label = "alertLift")
                    val grow by androidx.compose.animation.core.animateFloatAsState(if (isDragging) 1.03f else 1f, label = "alertGrow")
                    val handle = Modifier.draggableHandle(
                        onDragStarted = { haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) },
                        onDragStopped = {
                            dragIds?.let { WalkAlerts.setOrder(ctx, it) }
                            dragIds = null
                        },
                    )
                    val holdToMove = Modifier.longPressDraggableHandle(
                        onDragStarted = { haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) },
                        onDragStopped = {
                            dragIds?.let { WalkAlerts.setOrder(ctx, it) }
                            dragIds = null
                        },
                    )
                    AlertRow(
                        a,
                        modifier = Modifier.graphicsLayer {
                            shadowElevation = lift.toPx(); shape = RoundedCornerShape(22.dp); clip = false
                            scaleX = grow; scaleY = grow
                        }.then(if (alerts.size > 1) holdToMove else Modifier),
                        handle = if (alerts.size > 1) handle else null,
                        onClick = { editing = a },
                        onSwitch = { on -> WalkAlerts.save(ctx, a.switched(on, LocalDate.now())) },
                    )
                }
            }
        }
    }
    if (showNote) AlertDialog(
        onDismissRequest = { showNote = false },
        icon = { Icon(Icons.Outlined.Info, null) },
        text = { Text(stringResource(R.string.alerts_note)) },
        confirmButton = { TextButton(onClick = { showNote = false }) { Text(stringResource(R.string.ok)) } },
    )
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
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
    // Alerts repeat every week (the old "next 7 days only" choice is gone)
    var a by remember(start.id) { mutableStateOf(start.copy(lastDay = null)) }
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
    // What will happen next time (bottom bar)
    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(if (exists) R.string.alert_edit else R.string.alert_add),
                onBack = onDismiss,
                actions = {
                    if (exists) IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.Delete, stringResource(R.string.alert_delete), tint = MaterialTheme.colorScheme.error)
                    }
                },
            )
        },
        // Taps on empty parts must not reach the list and its + button underneath
        // Taps on empty parts are caught here (not by the list behind); drags still scroll
        modifier = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }.graphicsLayer {
            val scale = 1f - 0.1f * backProgress
            scaleX = scale
            scaleY = scale
            shape = RoundedCornerShape((32 * backProgress).dp)
            clip = backProgress > 0f
        },
    ) { inner ->
        Box(Modifier.padding(inner).fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // The stop, big, in a colored card
            Surface(shape = RoundedCornerShape(32.dp), color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
                Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(52.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.DirectionsBus, null, Modifier.size(28.dp)) }
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(a.stop, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 2)
                        sideSubtitle(remember(stop.key) { vm.choiceOf(stop) })?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f))
                        }
                    }
                }
            }

            // 1 · Which days (on top: the buses below follow them)
            Section {
                SectionHeader(Icons.Rounded.CalendarMonth, stringResource(R.string.alert_which_days), MaterialTheme.colorScheme.tertiaryContainer,
                    MaterialTheme.colorScheme.onTertiaryContainer)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    (1..7).forEach { d ->
                        val on = d in a.days
                        val fill by androidx.compose.animation.animateColorAsState(
                            if (on) MaterialTheme.colorScheme.tertiary else Color.Transparent, label = "dayFill",
                        )
                        val ink by androidx.compose.animation.animateColorAsState(
                            if (on) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurface, label = "dayInk",
                        )
                        val edge by androidx.compose.animation.animateColorAsState(
                            if (on) Color.Transparent else MaterialTheme.colorScheme.outlineVariant, label = "dayEdge",
                        )
                        // A quick bounce: bigger when turned on, smaller when turned off
                        val pop = remember { androidx.compose.animation.core.Animatable(1f) }
                        var seen by remember { mutableStateOf(on) }
                        LaunchedEffect(on) {
                            if (seen == on) return@LaunchedEffect // first time: no bounce
                            seen = on
                            pop.animateTo(if (on) 1.12f else 0.9f, androidx.compose.animation.core.tween(90))
                            pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 600f))
                        }
                        Surface(
                            onClick = { a = a.copy(days = if (on) a.days - d else a.days + d) },
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = fill,
                            contentColor = ink,
                            border = androidx.compose.foundation.BorderStroke(1.dp, edge),
                            modifier = Modifier.weight(1f).aspectRatio(1f).graphicsLayer { scaleX = pop.value; scaleY = pop.value },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(dayName(d).take(1), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 2 · Your bus
            Section {
                val shownType = remember { mutableStateOf<DayType?>(null) }
                val type = types.firstOrNull { it.first == shownType.value } ?: types.firstOrNull()
                val mine = type?.let { a.buses[it.first] }
                val mineBus = type?.let { t -> dayBuses[t.first].orEmpty().firstOrNull { mine != null && it.minutes == mine.minutes && lineKey(it) == mine.line } }
                SectionHeader(Icons.Rounded.DirectionsBus, stringResource(R.string.alert_pick_bus), MaterialTheme.colorScheme.primaryContainer,
                    MaterialTheme.colorScheme.onPrimaryContainer)
                // Your bus at a glance: its line badge, the time, where it goes (and the lines you limited it to)
                val chosen = lines.filter { "${it.lineId}|${it.dirIndex}" in a.lines }
                androidx.compose.animation.AnimatedVisibility(mineBus != null, enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.expandVertically(),
                    exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.shrinkVertically()) {
                if (mineBus != null) Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        com.nisredvoznje.app.ui.LineNumberBadge(mineBus.badge, height = 48.dp, corner = 16.dp,
                            textStyle = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            androidx.compose.animation.AnimatedContent(mineBus.minutes, label = "mineTime") { m ->
                                Text(TimeUtils.format(m % 1440), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                            }
                            Text(mineBus.towards, style = MaterialTheme.typography.bodyMedium, maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                        if (chosen.isNotEmpty()) Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer) {
                            Text(stringResource(R.string.alert_only_badges, chosen.joinToString(", ") { it.badge }),
                                style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                }
                }
                if (types.size > 1) PillToggle(
                    pill = MaterialTheme.colorScheme.primary, onPill = MaterialTheme.colorScheme.onPrimary,
                    options = types.map { (t, _) ->
                        stringResource(when (t) {
                            DayType.WEEKDAY -> R.string.day_weekday
                            DayType.SATURDAY -> R.string.day_saturday
                            DayType.SUNDAY -> R.string.day_sunday
                        })
                    },
                    selected = types.indexOfFirst { it.first == type?.first }.coerceAtLeast(0),
                    onSelect = { shownType.value = types[it].first },
                )
                // Which timetable these times are from (they differ: weekday Zimski / Letnji, Saturday, Sunday)
                if (type != null) Text(
                    stringResource(R.string.alert_times_for, stringResource(when (type.first) {
                        DayType.WEEKDAY -> R.string.day_weekday
                        DayType.SATURDAY -> R.string.day_saturday
                        DayType.SUNDAY -> R.string.day_sunday
                    }), dayName(type.second.dayOfWeek.value) + " " + type.second.dayOfMonth + "."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (type != null) BusGrid(
                    list = dayBuses[type.first].orEmpty(),
                    mine = mine,
                    loading = linesState !is UiState.Ready,
                    dayKey = type.first,
                    onPick = { b ->
                        val p = PickedBus(b.minutes, lineKey(b))
                        val keep = touched + type.first
                        touched = keep
                        a = filled(a.copy(buses = a.buses + (type.first to p)), like = p, keep = keep)
                    },
                )
            }

            // 3 · The walk to the stop
            Section {
                SectionHeader(Icons.AutoMirrored.Rounded.DirectionsWalk, stringResource(R.string.alert_way_title), MaterialTheme.colorScheme.secondaryContainer,
                    MaterialTheme.colorScheme.onSecondaryContainer)
                // The walk, big in the middle, with − and + on the sides
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(
                        onClick = { a = a.copy(walkMinutes = (a.walkMinutes - 1).coerceAtLeast(1)) },
                        modifier = Modifier.size(56.dp),
                    ) { Icon(Icons.Rounded.Remove, stringResource(R.string.less), Modifier.size(28.dp)) }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        androidx.compose.animation.AnimatedContent(a.walkMinutes, label = "walkMin") { m ->
                            Text(m.toString(), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.ExtraBold)
                        }
                        Text(stringResource(R.string.alert_min_walk), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FilledTonalIconButton(
                        onClick = { a = a.copy(walkMinutes = (a.walkMinutes + 1).coerceAtMost(90)) },
                        modifier = Modifier.size(56.dp),
                    ) { Icon(Icons.Rounded.Add, stringResource(R.string.more), Modifier.size(28.dp)) }
                }
                FilledTonalButton(
                    enabled = !measuring,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    onClick = {
                        val p = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                        if (p.any { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }) measure()
                        else askLocation.launch(p)
                    },
                ) {
                    Icon(Icons.Rounded.MyLocation, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (measuring) R.string.trip_locating else R.string.alert_measure_short))
                }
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
                var adaptInfo by remember { mutableStateOf(false) }
                HorizontalDivider(Modifier.padding(vertical = 2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.alert_adapt), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(R.string.alert_adapt_short), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { adaptInfo = true }) {
                        Icon(Icons.Outlined.Info, stringResource(R.string.alert_adapt_info), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = a.adaptive, onCheckedChange = { a = a.copy(adaptive = it) })
                }
                if (adaptInfo) AlertDialog(
                    onDismissRequest = { adaptInfo = false },
                    icon = { Icon(Icons.Rounded.MyLocation, null) },
                    title = { Text(stringResource(R.string.alert_adapt)) },
                    text = { Text(stringResource(R.string.alert_adapt_desc)) },
                    confirmButton = { TextButton(onClick = { adaptInfo = false }) { Text(stringResource(R.string.ok)) } },
                )
                if (a.adaptive && !allowed) OutlinedButton(onClick = ::allow, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.alert_adapt_allow))
                }
            }

            // Rarely used choices, folded away (open by themselves when one is in use)
            var more by remember(start.id) { mutableStateOf(start.lines.isNotEmpty() || start.heads > 0) }
            val turn by androidx.compose.animation.core.animateFloatAsState(if (more) 180f else 0f, label = "moreTurn")
            Surface(
                onClick = { more = !more },
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Tune, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.alert_more_options), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.alert_more_options_desc), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Rounded.ExpandMore, null, Modifier.graphicsLayer { rotationZ = turn })
                }
            }
            var customOpen by remember { mutableStateOf(false) }
            androidx.compose.animation.AnimatedVisibility(more, enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.expandVertically(),
                exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.shrinkVertically()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Only these lines (none picked = any bus at the stop)
            if (lines.size > 1) Section {
                SectionHeader(Icons.Rounded.DirectionsBus, stringResource(R.string.alert_only_lines_title), MaterialTheme.colorScheme.tertiaryContainer,
                    MaterialTheme.colorScheme.onTertiaryContainer)
                Text(stringResource(R.string.alert_only_lines_desc), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    lines.forEach { l ->
                        val key = "${l.lineId}|${l.dirIndex}"
                        FilterChip(
                            selected = key in a.lines,
                            onClick = { a = a.copy(lines = if (key in a.lines) a.lines - key else a.lines + key) },
                            label = { Text("${l.badge} ${l.towards}", maxLines = 1) },
                            shape = RoundedCornerShape(14.dp),
                        )
                    }
                }
            }
            // Remind me before it's time to go: Off / 5 / 10 / 15 / 20 / your own (1–60)
                Section {
                    SectionHeader(Icons.Rounded.NotificationsNone, stringResource(R.string.alert_heads_section), MaterialTheme.colorScheme.errorContainer,
                        MaterialTheme.colorScheme.onErrorContainer)
                    Text(
                        if (a.heads == 0) stringResource(R.string.alert_heads_off) else stringResource(R.string.alert_heads_desc, a.heads),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val presets = listOf(0, 5, 10, 15, 20)
                    val custom = a.heads !in presets
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                    ) {
                        presets.forEachIndexed { i, m ->
                            BouncyToggle(
                                checked = a.heads == m,
                                onCheckedChange = { a = a.copy(heads = m) },
                                shapes = if (i == 0) ButtonGroupDefaults.connectedLeadingButtonShapes() else ButtonGroupDefaults.connectedMiddleButtonShapes(),
                                modifier = Modifier.weight(1f),
                            ) { Text(if (m == 0) stringResource(R.string.off_short) else m.toString(), maxLines = 1) }
                        }
                        BouncyToggle(
                            checked = custom,
                            onCheckedChange = { customOpen = true },
                            shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                            modifier = Modifier.weight(1.2f),
                        ) {
                            if (custom) Text(a.heads.toString(), maxLines = 1)
                            else Icon(Icons.Rounded.Edit, stringResource(R.string.alert_heads_custom), Modifier.size(18.dp))
                        }
                    }
                    Text(stringResource(R.string.alert_heads_unit), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth(),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
            }
            if (customOpen) {
                var v by remember { mutableIntStateOf(a.heads.coerceIn(1, 60)) }
                AlertDialog(
                    onDismissRequest = { customOpen = false },
                    title = { Text(stringResource(R.string.alert_heads_custom)) },
                    text = {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            WheelPicker(
                                range = 1..60,
                                value = v,
                                onValue = { v = it },
                                label = { stringResource(R.string.min_short, it) },
                                modifier = Modifier.width(160.dp),
                                rows = 5,
                            )
                        }
                    },
                    confirmButton = { Button(onClick = { a = a.copy(heads = v); customOpen = false }) { Text(stringResource(R.string.ok)) } },
                    dismissButton = { TextButton(onClick = { customOpen = false }) { Text(stringResource(R.string.cancel)) } },
                )
            }
        }
        // Save: a big floating pill at the bottom, like the tab bar
        val saveScale = remember { androidx.compose.animation.core.Animatable(1f) }
        Button(
            enabled = a.days.isNotEmpty(),
            onClick = {
                scope.launch {
                    saveScale.animateTo(0.92f, androidx.compose.animation.core.tween(70))
                    saveScale.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.4f, stiffness = 700f))
                    // Kept for days with no bus picked (a public holiday on a weekday)
                    val main = a.buses[DayType.WEEKDAY] ?: a.buses.values.firstOrNull()
                    onSave(a.copy(on = true, arriveBy = main?.let { it.minutes - WalkAlert.EARLY } ?: a.arriveBy))
                }
            },
            shape = RoundedCornerShape(50),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp, pressedElevation = 2.dp),
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp).fillMaxWidth().heightIn(min = 64.dp)
                .graphicsLayer { scaleX = saveScale.value; scaleY = saveScale.value },
        ) {
            Icon(Icons.Rounded.Check, null)
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.save), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        }
    }
}

/** An expressive toggle button (its corners morph when pressed) that also bounces when tapped. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BouncyToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    shapes: ToggleButtonShapes,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val pop = remember { androidx.compose.animation.core.Animatable(1f) }
    val scope = rememberCoroutineScope()
    ToggleButton(
        checked = checked,
        onCheckedChange = {
            onCheckedChange(it)
            scope.launch {
                pop.animateTo(1.08f, androidx.compose.animation.core.tween(80))
                pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.4f, stiffness = 600f))
            }
        },
        shapes = shapes,
        contentPadding = PaddingValues(horizontal = 4.dp),
        modifier = modifier.heightIn(min = 48.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value },
        content = content,
    )
}

/**
 * A wheel picker like a clock: drag up or down, it snaps to a number and goes round (after the last comes the first).
 * The middle row is the chosen one, on a colored band; a little tick (haptic) on every step.
 */
@Composable
private fun WheelPicker(
    range: IntRange,
    value: Int,
    onValue: (Int) -> Unit,
    label: @Composable (Int) -> String,
    modifier: Modifier = Modifier,
    rows: Int = 3,
) {
    val count = range.last - range.first + 1
    val loops = 400 // far enough both ways that it never ends
    val rowH = 44.dp
    val half = rows / 2
    fun indexFor(v: Int) = loops / 2 * count + (v - range.first)
    val state = androidx.compose.foundation.lazy.rememberLazyListState(indexFor(value) - half)
    val fling = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(state)
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val rowPx = with(androidx.compose.ui.platform.LocalDensity.current) { rowH.toPx() }
    // The row in the middle right now
    val center by remember {
        derivedStateOf { state.firstVisibleItemIndex + (if (state.firstVisibleItemScrollOffset > rowPx / 2) 1 else 0) + half }
    }
    LaunchedEffect(center) {
        val v = range.first + center.mod(count)
        if (v != value) {
            haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
            onValue(v)
        }
    }
    // Set from outside (e.g. "Measure from my location"): turn the wheel there
    LaunchedEffect(value) {
        val now = range.first + center.mod(count)
        if (now != value && !state.isScrollInProgress) {
            val diff = ((value - now) % count + count) % count
            val step = if (diff <= count / 2) diff else diff - count
            state.animateScrollToItem(center + step - half)
        }
    }
    Box(modifier.height(rowH * rows), contentAlignment = Alignment.Center) {
        // The band behind the chosen row
        Box(Modifier.fillMaxWidth().height(rowH).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.secondaryContainer))
        androidx.compose.foundation.lazy.LazyColumn(
            state = state,
            flingBehavior = fling,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize(),
        ) {
            items(loops * count) { i ->
                val dist = kotlin.math.abs(i - center)
                val v = range.first + i.mod(count)
                Box(Modifier.height(rowH).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        label(v),
                        style = if (dist == 0) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                        fontWeight = if (dist == 0) FontWeight.Bold else null,
                        color = if (dist == 0) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (dist == 1) 0.6f else 0.3f),
                        modifier = Modifier.graphicsLayer {
                            val sc = if (dist == 0) 1f else 0.9f
                            scaleX = sc
                            scaleY = sc
                        },
                    )
                }
            }
        }
    }
}

/** A white rounded card for one part of the editor. */
@Composable
private fun Section(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth().animateContentSize(androidx.compose.animation.core.spring(dampingRatio = 0.9f, stiffness = 300f)),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = modifier)

/** A part's title with its icon in a small colored circle. */
@Composable
private fun SectionHeader(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, bg: Color, fg: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape).background(bg), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        SectionTitle(title)
    }
}

/**
 * Pick your bus: a row of hours (only those with buses, a dot on yours), then that hour's buses.
 * Opens on the hour of your bus; the row scrolls so it is in view.
 */
@Composable
private fun BusGrid(list: List<StopBus>, mine: PickedBus?, loading: Boolean, dayKey: Any? = null, onPick: (StopBus) -> Unit) {
    fun isMine(b: StopBus) = mine != null && b.minutes == mine.minutes && "${b.lineId}|${b.dirIndex}" == mine.line
    when {
        list.isEmpty() && loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
        list.isEmpty() -> Text(stringResource(R.string.alert_no_buses_day), color = MaterialTheme.colorScheme.onSurfaceVariant)
        else -> {
            val byHour = remember(list) { list.groupBy { (it.minutes % 1440) / 60 }.toSortedMap() }
            val hours = byHour.keys.toList()
            val mineHour = list.firstOrNull { isMine(it) }?.let { (it.minutes % 1440) / 60 }
            // Stays on the same hour when the list changes (e.g. ticking a line), unless that hour has no buses left
            var hour by remember(dayKey) { mutableIntStateOf(mineHour ?: hours.first()) }
            if (hour !in byHour) hour = mineHour ?: hours.minByOrNull { kotlin.math.abs(it - hour) } ?: hours.first()
            val strip = androidx.compose.foundation.lazy.rememberLazyListState()
            LaunchedEffect(hour, hours) { strip.animateScrollToItem(maxOf(0, hours.indexOf(hour) - 2)) }
            androidx.compose.foundation.lazy.LazyRow(
                state = strip,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(hours, key = { it }) { h ->
                    val on = h == hour
                    val edge by androidx.compose.animation.animateColorAsState(
                        if (on) MaterialTheme.colorScheme.secondary else Color.Transparent, label = "hourEdge",
                    )
                    Surface(
                        onClick = { hour = h },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = androidx.compose.foundation.BorderStroke(2.dp, edge),
                    ) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("%02d".format(h), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            // A dot on the hour of your bus (the same height everywhere, so the chips line up)
                            Text(if (h == mineHour) "●" else " ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
            // That hour's buses, sliding in when you change the hour
            androidx.compose.animation.AnimatedContent(
                targetState = hour,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    val t = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(320, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                    ((androidx.compose.animation.slideInHorizontally(t) { it / 5 * dir } + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(260, 60))) togetherWith
                        (androidx.compose.animation.slideOutHorizontally(t) { -it / 5 * dir } + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160))))
                        .using(androidx.compose.animation.SizeTransform(clip = false) { _, _ -> androidx.compose.animation.core.tween(320, easing = androidx.compose.animation.core.FastOutSlowInEasing) })
                },
                label = "hourBuses",
            ) { h ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    byHour[h].orEmpty().chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { b ->
                                val on = isMine(b)
                                val bg by androidx.compose.animation.animateColorAsState(
                                    if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh, label = "busBg",
                                )
                                val ink by androidx.compose.animation.animateColorAsState(
                                    if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface, label = "busInk",
                                )
                                Surface(
                                    onClick = { onPick(b) },
                                    shape = RoundedCornerShape(22.dp),
                                    color = bg,
                                    contentColor = ink,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Column(Modifier.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(TimeUtils.format(b.minutes % 1440), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                        Text(b.badge + if (on) " ✓" else "", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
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


/** "Next alert" on top of the list: when to leave (live), the walk and the bus, the stop. Tap: edit it. */
@Composable
private fun NextAlertCard(a: WalkAlert, leave: LocalDateTime, day: LocalDate, nowMin: Int, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val today = LocalDate.now()
    val dayLabel = when (leave.toLocalDate()) {
        today -> stringResource(R.string.next_alert_today)
        today.plusDays(1) -> stringResource(R.string.next_alert_tomorrow)
        else -> dayNameFull(leave.dayOfWeek.value)
    }.uppercase()
    // Worked out again every minute
    val left = remember(nowMin, leave) { java.time.Duration.between(LocalDateTime.now(), leave).toMinutes().toInt() }
    val bus = a.busOn(day)
    val busMin = bus?.minutes ?: a.arriveBy
    val walkAt = TimeUtils.format(((leave.hour * 60 + leave.minute) % 1440))
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        color = cs.primary,
        contentColor = cs.onPrimary,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 22.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.next_alert_label, dayLabel), style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold, color = cs.onPrimary.copy(alpha = 0.8f))
            Text(
                if (left <= 0) stringResource(R.string.next_leave_now)
                else stringResource(R.string.next_leave_in, com.nisredvoznje.app.ui.durationText(left)),
                style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold,
            )
            Text(
                buildAnnotatedString {
                    append(stringResource(R.string.next_alert_walk_start, walkAt))
                    if (bus != null) {
                        append(stringResource(R.string.next_alert_bus_pre))
                        withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append(com.nisredvoznje.app.reminder.lineBadge(bus.line)) }
                        append(stringResource(R.string.next_alert_bus_post, TimeUtils.format(busMin % 1440)))
                    } else append(stringResource(R.string.next_alert_at_stop, TimeUtils.format(busMin % 1440)))
                },
                style = MaterialTheme.typography.bodyLarge,
            )
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Place, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(a.stop, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
    }
}

/** One alert in "All alerts": ⋮⋮, the walk time big with its days, the bus and stop under it, the switch. */
@Composable
private fun AlertRow(
    a: WalkAlert,
    modifier: Modifier,
    handle: Modifier?,
    onClick: () -> Unit,
    onSwitch: (Boolean) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val nextDay = a.copy(on = true).next(LocalDateTime.now())?.second ?: LocalDate.now()
    val bus = a.busOn(nextDay)
    val leaveMin = (a.arriveOn(nextDay) - a.walkMinutes + 1440) % 1440
    val busMin = (bus?.minutes ?: a.arriveBy) % 1440
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHigh),
        modifier = modifier.fillMaxWidth(),
    ) {
        // Off: greyed out
        Row(
            Modifier.padding(start = 4.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)
                .graphicsLayer { alpha = if (a.on) 1f else 0.45f },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (handle != null) Icon(
                Icons.Rounded.DragIndicator, stringResource(R.string.drag_to_reorder),
                tint = cs.onSurfaceVariant,
                modifier = handle.padding(horizontal = 8.dp, vertical = 12.dp).size(24.dp),
            ) else Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(TimeUtils.format(leaveMin), fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 32.sp)
                    Spacer(Modifier.width(10.dp))
                    Text(daysText(a.days), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                        color = cs.primary, modifier = Modifier.padding(bottom = 4.dp), maxLines = 1)
                }
                Text(
                    buildAnnotatedString {
                        if (bus != null) {
                            append(stringResource(R.string.alert_row_bus))
                            withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = cs.primary)) {
                                append(com.nisredvoznje.app.reminder.lineBadge(bus.line))
                            }
                            append(" ")
                        }
                        append(TimeUtils.format(busMin))
                        append(" · ")
                        append(a.stop)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(checked = a.on, onCheckedChange = onSwitch)
        }
    }
}

/** "Every day", "Weekdays", runs of 3+ days as "Wed – Sun", the rest "Sat, Sun". */
@Composable
private fun daysText(days: Set<Int>): String {
    val d = days.sorted()
    if (d.size == 7) return stringResource(R.string.days_every)
    if (d == listOf(1, 2, 3, 4, 5)) return stringResource(R.string.days_weekdays)
    val name = (1..7).associateWith { dayName(it) }
    val runs = mutableListOf<MutableList<Int>>()
    d.forEach { x -> if (runs.isNotEmpty() && runs.last().last() == x - 1) runs.last().add(x) else runs.add(mutableListOf(x)) }
    return runs.joinToString(", ") { r ->
        if (r.size >= 3) name.getValue(r.first()) + " – " + name.getValue(r.last()) else r.joinToString(", ") { name.getValue(it) }
    }
}

/** Full weekday name, Latin script in Serbian ("Subota"). */
@Composable
internal fun dayNameFull(day: Int): String {
    val l = LocalConfiguration.current.locales[0]
    val locale = if (l.language == "sr") Locale.forLanguageTag("sr-Latn") else l
    return DayOfWeek.of(day).getDisplayName(TextStyle.FULL, locale)
}
