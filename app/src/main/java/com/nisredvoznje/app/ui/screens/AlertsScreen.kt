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
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (!ok) Toast.makeText(ctx, R.string.alert_need_notifications, Toast.LENGTH_LONG).show()
    }
    fun new(c: StopChoice) {
        editing = WalkAlert(
            WalkAlerts.newId(ctx), c.name, c.lat, c.lon, setOf(1, 2, 3, 4, 5),
            arriveBy = 13 * 60 + 15, walkMinutes = 15,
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
        // Big + at the bottom center; with no alerts yet it's in the middle, under the text
        floatingActionButton = { if (alerts.isNotEmpty()) AddButton { picking = true } },
        floatingActionButtonPosition = FabPosition.Center,
    ) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = if (alerts.isEmpty()) 24.dp else 136.dp),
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
                    AddButton { picking = true }
                }
            }
            items(alerts, key = { it.id }) { a ->
                val expired = a.lastDay != null && a.next(LocalDateTime.now()) == null && a.on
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
                                    TimeUtils.format((a.arriveBy - a.walkMinutes + 1440) % 1440),
                                    TimeUtils.format(a.arriveBy),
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
                editing = null
                if (Build.VERSION.SDK_INT >= 33 && !WalkAlerts.mayNotify(ctx)) notif.launch(Manifest.permission.POST_NOTIFICATIONS)
            },
            onDelete = { WalkAlerts.delete(ctx, start.id); editing = null },
            onDismiss = { editing = null },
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
    var pickTime by remember { mutableStateOf(false) }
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

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(a.stop, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            sideSubtitle(remember(stop.key) { vm.choiceOf(stop) })?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

            FilledTonalButton(onClick = { pickTime = true }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.alert_arrive, TimeUtils.format(a.arriveBy)))
            }

            Text(stringResource(R.string.alert_days), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..7).forEach { d ->
                    FilterChip(
                        selected = d in a.days,
                        onClick = { a = a.copy(days = if (d in a.days) a.days - d else a.days + d) },
                        label = { Text(dayName(d)) },
                    )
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
                onClick = { onSave(a.copy(on = true)) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.save)) }
            if (exists) TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Delete, null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.alert_delete))
            }
        }
    }
    if (pickTime) {
        TimeWheelDialog(
            initial = a.arriveBy,
            onPick = {
                a = a.copy(arriveBy = it)
                pickTime = false
            },
            onDismiss = { pickTime = false },
        )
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
