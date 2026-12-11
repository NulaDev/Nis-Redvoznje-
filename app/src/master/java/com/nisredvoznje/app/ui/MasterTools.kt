package com.nisredvoznje.app.ui

import androidx.compose.ui.graphics.luminance
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.nisredvoznje.app.BuildConfig
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.AppClock
import com.nisredvoznje.app.data.CrashLog
import com.nisredvoznje.app.data.FakeLocation
import com.nisredvoznje.app.data.FrameMeter
import com.nisredvoznje.app.data.Http
import com.nisredvoznje.app.data.LINES_CACHE_FILE
import com.nisredvoznje.app.update.Release
import com.nisredvoznje.app.update.Updater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

const val HAS_MASTER_TOOLS = true

/** The GitHub token saved for approving releases (also used to read GitHub with the owner's own limit). */
fun githubToken(context: android.content.Context): String? = ApprovalKey.read(context)

/** Last download counts that came through, so a failed check still shows numbers (with their age). */
private object DownloadsCache {
    private const val FILE = "downloads_cache"
    fun save(context: android.content.Context, list: List<Pair<String, Int>>) {
        context.getSharedPreferences(FILE, android.content.Context.MODE_PRIVATE).edit()
            .putString("list", list.joinToString(";") { "${it.first}=${it.second}" })
            .putLong("at", System.currentTimeMillis()).apply()
    }
    fun read(context: android.content.Context): Pair<List<Pair<String, Int>>, Long>? {
        val p = context.getSharedPreferences(FILE, android.content.Context.MODE_PRIVATE)
        val raw = p.getString("list", null) ?: return null
        val list = raw.split(';').mapNotNull { e -> e.split('=').takeIf { it.size == 2 }?.let { it[0] to (it[1].toIntOrNull() ?: 0) } }
        return list to p.getLong("at", 0)
    }
}

@Composable
private fun Small(text: String) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

/** "5 min ago" / "pre 5 min" in the app's own language (the system one gave Cyrillic "Пре 3 сата"). */
private fun ago(context: android.content.Context, millis: Long): String {
    if (millis <= 0) return "—"
    val min = ((System.currentTimeMillis() - millis) / 60_000).coerceAtLeast(0)
    return when {
        min < 1 -> context.getString(R.string.mt_ago_now)
        min < 60 -> context.getString(R.string.mt_ago_min, min)
        min < 48 * 60 -> context.getString(R.string.mt_ago_h, min / 60)
        else -> context.getString(R.string.mt_ago_d, min / (24 * 60))
    }
}

/** Screen route → the name people see in the app ("settings/{page}" → "Settings ›"). */
private fun screenName(context: android.content.Context, route: String): String {
    val base = route.substringBefore('?').substringBefore('/')
    val sub = route.substringBefore('?').contains('/')
    val name = when (base) {
        "lines" -> context.getString(R.string.tab_lines)
        "favorites" -> context.getString(R.string.tab_favorites)
        "nearby" -> context.getString(R.string.tab_nearby)
        "settings" -> context.getString(R.string.tab_settings)
        else -> return route.substringBefore('?').replace(Regex("\\{[^}]*\\}"), "…")
    }
    return if (sub) "$name ›" else name
}

/** One tool on the Beta tools tab: its tile (icon, name, state) and what opens when you tap it. */
private class BetaTool(
    val id: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: Int,
    val status: String,
    /** Purple: this one wants your attention (a problem, or a test setting still on). */
    val warn: Boolean,
    val content: @Composable ColumnScope.() -> Unit,
)

/**
 * Beta: the testing tools as a grid of tiles (Settings → Advanced → Beta tools).
 * Each tile shows its state; tap one and it opens in a sheet from the bottom.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MasterTools() {
    val context = LocalContext.current
    var opened by rememberSaveable { mutableStateOf("") }
    // States are read again whenever a sheet closes (the open sheet shows its own live state)
    val fmt = rememberDateFormat("EEE, d. MMM")
    val pretending = remember(opened) { AppClock.offsetDays != 0L }
    val dateStatus = remember(opened) {
        if (AppClock.offsetDays == 0L) context.getString(R.string.mt_real_date)
        else context.getString(R.string.mt_pretending_short, fmt.format(AppClock.today()))
    }
    val fake = remember(opened) { FakeLocation.point }
    val placeStatus = fake?.let { context.getString(R.string.mt_fake_on, "%.4f, %.4f".format(it.first, it.second)) }
        ?: context.getString(R.string.mt_fake_off)
    val debugStatus = remember(opened) {
        context.getString(R.string.mt_debug_summary, ago(context, File(context.filesDir, LINES_CACHE_FILE).lastModified()))
    }
    val crashed = remember(opened) { CrashLog.read(context) != null }
    val logStatus = context.getString(if (crashed) R.string.mt_crash_found else R.string.mt_send_log_desc)

    // Is jgpnis.rs still readable? (also checked every 6 hours in the background)
    var site by remember { mutableStateOf(com.nisredvoznje.app.data.SourceHealth.last(context)) }
    val siteStatus = site?.let { s ->
        if (s.ok) stringResource(R.string.mt_site_ok, s.lines, ago(context, s.at)) else stringResource(R.string.mt_site_problem, s.problem ?: "?", ago(context, s.at))
    } ?: stringResource(R.string.mt_site_never)

    // Public app downloads, asked from GitHub once when the tab opens; the last good numbers stay if it fails
    val cached = remember { DownloadsCache.read(context) }
    var downloads by remember { mutableStateOf(cached?.first) }
    var downloadsError by remember { mutableStateOf<String?>(null) }
    var downloadsFresh by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        try {
            val d = Updater.publicDownloads()
            downloads = d
            downloadsFresh = true
            DownloadsCache.save(context, d)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            downloadsError = e.message ?: e.javaClass.simpleName
        }
    }
    val downloadsStatus = run {
        val d = downloads
        val counts = d?.let { stringResource(R.string.mt_downloads_summary, it.sumOf { p -> p.second }, it.firstOrNull()?.first ?: "—", it.firstOrNull()?.second ?: 0) }
        when {
            d != null && downloadsFresh -> counts!!
            d != null && downloadsError != null -> stringResource(R.string.mt_downloads_old, counts!!, ago(context, cached?.second ?: 0))
            downloadsError != null -> stringResource(R.string.mt_downloads_failed_why, downloadsError!!)
            d != null -> counts!! // shown at once from last time while GitHub answers
            else -> stringResource(R.string.mt_downloads_loading)
        }
    }
    val smoothStatus = remember(opened) { smoothSummary(context) }
    val stuttering = remember(opened) {
        val all = FrameMeter.byScreen.values
        val frames = all.sumOf { it.frames.get() }
        frames >= 60 && all.sumOf { it.janky.get() } * 100f / frames > 5f
    }

    val tools = listOf(
        BetaTool("smooth", Icons.Rounded.Speed, R.string.mt_smooth, smoothStatus, stuttering) { Smoothness() },
        BetaTool("site", Icons.Rounded.Public, R.string.mt_site, siteStatus, site?.ok == false) { SiteCheck(onDone = { site = it }) },
        BetaTool("date", Icons.Rounded.Event, R.string.mt_pretend_date, dateStatus, pretending) { PretendDate() },
        BetaTool("place", Icons.Rounded.EditLocationAlt, R.string.mt_fake_location, placeStatus, fake != null) { FakePosition() },
        BetaTool("downloads", Icons.Rounded.Download, R.string.mt_downloads, downloadsStatus, false) { Downloads(downloads.orEmpty()) },
        BetaTool("log", Icons.Rounded.BugReport, R.string.mt_send_log, logStatus, crashed) { SendLog() },
        BetaTool("releases", Icons.Rounded.NewReleases, R.string.mt_history, stringResource(R.string.mt_history_summary), false) { ReleaseHistory() },
        BetaTool("debug", Icons.Rounded.Storage, R.string.mt_debug, debugStatus, false) { DebugInfo() },
    )

    // Grouped tiles, like the rest of Settings; a crash shows as a card on top until you close it
    val prefs = remember { com.nisredvoznje.app.data.PinStore.prefs(context) }
    val crashKey = remember(opened) { CrashLog.read(context)?.hashCode() ?: 0 }
    var hiddenCrash by remember { mutableStateOf(prefs.getInt("beta_crash_hidden", 0)) }
    val byId = tools.associateBy { it.id }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (crashed && crashKey != hiddenCrash) CrashCard(
            onSend = { opened = "log" },
            onClose = { hiddenCrash = crashKey; prefs.edit().putInt("beta_crash_hidden", crashKey).apply() },
        )
        listOf(
            R.string.mt_group_health to listOf("smooth", "site", "debug", "log"),
            R.string.mt_group_testing to listOf("date", "place"),
            R.string.mt_group_releases to listOf("downloads", "releases"),
        ).forEach { (group, ids) ->
            Text(
                stringResource(group),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                ids.mapNotNull { byId[it] }.let { list ->
                    list.forEachIndexed { i, t -> ToolRow(t, first = i == 0, last = i == list.lastIndex) { opened = t.id } }
                }
            }
        }
    }

    tools.firstOrNull { it.id == opened }?.let { t ->
        ModalBottomSheet(onDismissRequest = { opened = "" }) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(t.icon, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(t.title), style = MaterialTheme.typography.titleLarge)
                }
                t.content(this)
            }
        }
    }
}

@Composable
private fun ToolRow(t: BetaTool, first: Boolean, last: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val big = 24.dp
    val small = 6.dp
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(
            topStart = if (first) big else small, topEnd = if (first) big else small,
            bottomStart = if (last) big else small, bottomEnd = if (last) big else small,
        ),
        color = cs.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            // Tinted when it wants your attention (a problem, or a test setting still on)
            Icon(t.icon, null, tint = if (t.warn) cs.tertiary else cs.onSurfaceVariant, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(20.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(t.title), style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                Text(
                    t.status,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (t.warn) cs.tertiary else cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
            Icon(androidx.compose.material.icons.Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
        }
    }
}

/** The app crashed last time: a card on top with one button to send the log. */
@Composable
private fun CrashCard(onSend: () -> Unit, onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(24.dp), color = cs.errorContainer, contentColor = cs.onErrorContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.BugReport, null, Modifier.size(26.dp))
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f).padding(top = 8.dp)) {
                    Text(stringResource(R.string.mt_crash_title), style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    Text(stringResource(R.string.mt_crash_send_desc), style = MaterialTheme.typography.bodyMedium)
                }
                androidx.compose.material3.IconButton(onClick = onClose) {
                    Icon(androidx.compose.material.icons.Icons.Rounded.Close, stringResource(R.string.close))
                }
            }
            androidx.compose.material3.Button(
                onClick = onSend,
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = cs.onError),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp, end = 12.dp).heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.mt_send_log)) }
        }
    }
}

/** Top of Advanced (Master): a reminder card while a pretend date or a fake location is on, with one button to stop both. */
@Composable
fun TestModeBanner() {
    val context = LocalContext.current
    val fmt = rememberDateFormat("EEE, d. MMM")
    var offset by remember { mutableLongStateOf(AppClock.offsetDays) }
    var point by remember { mutableStateOf(FakeLocation.point) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { offset = AppClock.offsetDays; point = FakeLocation.point }
    if (offset == 0L && point == null) return
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(stringResource(R.string.mt_active), style = MaterialTheme.typography.titleSmall)
                if (offset != 0L) Text(
                    stringResource(R.string.mt_pretending_short, fmt.format(AppClock.today())),
                    style = MaterialTheme.typography.bodySmall,
                )
                point?.let {
                    Text(stringResource(R.string.mt_fake_on, "%.4f, %.4f".format(it.first, it.second)), style = MaterialTheme.typography.bodySmall)
                }
            }
            Button(onClick = {
                val restart = AppClock.offsetDays != 0L
                FakeLocation.set(context, null); point = null
                if (restart) { AppClock.pretend(context, null); offset = 0; restartApp(context) }
            }) { Text(stringResource(R.string.mt_all_off)) }
        }
    }
}

/** Check jgpnis.rs now: the lines page and one city line must still be readable. */
@Composable
private fun SiteCheck(onDone: (com.nisredvoznje.app.data.SourceHealth.Status) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    Small(stringResource(R.string.mt_site_desc))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FilledTonalButton(enabled = !busy, onClick = {
            busy = true
            note = null
            scope.launch {
                val s = com.nisredvoznje.app.data.SourceHealth.check(context)
                if (s == null) note = context.getString(R.string.mt_site_network) else onDone(s)
                busy = false
            }
        }) { Text(stringResource(R.string.mt_check)) }
        if (busy) CircularProgressIndicator(Modifier.size(24.dp))
        note?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }
}

/** Downloads of the public APK per version, newest first, with a bar to compare. */
@Composable
private fun Downloads(list: List<Pair<String, Int>>) {
    Small(stringResource(R.string.mt_downloads_desc))
    val most = (list.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    list.take(20).forEach { (version, n) ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(version, Modifier.width(72.dp), style = MaterialTheme.typography.titleSmall)
            Box(Modifier.weight(1f).height(10.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                Box(
                    Modifier.fillMaxHeight().fillMaxWidth(n.toFloat() / most)
                        .clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.primary),
                )
            }
            Text(n.toString(), Modifier.width(56.dp), style = MaterialTheme.typography.titleSmall, textAlign = androidx.compose.ui.text.style.TextAlign.End)
        }
    }
    if (list.isNotEmpty()) InfoRow(stringResource(R.string.mt_downloads_total), list.sumOf { it.second }.toString())
}

/** All screens together: how many frames stuttered. */
private fun smoothSummary(context: android.content.Context): String {
    val all = FrameMeter.byScreen.values
    val frames = all.sumOf { it.frames.get() }
    if (frames < 60) return context.getString(R.string.mt_smooth_none)
    val janky = all.sumOf { it.janky.get() }
    return context.getString(R.string.mt_smooth_summary, janky * 100f / frames, frames)
}

/** Stutter per screen, worst first; updates every second while open. */
@Composable
private fun Smoothness() {
    val context = LocalContext.current
    var rows by remember { mutableStateOf(emptyList<Pair<String, FrameMeter.Counts>>()) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick) {
        while (true) {
            rows = FrameMeter.byScreen.entries
                .filter { it.value.frames.get() >= 30 }
                // "settings/{page}" → "settings/…", so the list and its pages don't look like the same screen
                .map { (route, c) -> screenName(context, route) to c }
                .sortedByDescending { it.second.jankPercent }
            kotlinx.coroutines.delay(1_000)
        }
    }
    Small(stringResource(R.string.mt_smooth_desc))
    if (rows.isEmpty()) Small(stringResource(R.string.mt_smooth_none))
    rows.forEach { (name, c) ->
        val p = c.jankPercent
        // Fixed green / amber / red, readable in light and dark (theme colours can be red, e.g. Christmas)
        val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
        val color = when {
            p < 1f -> if (dark) androidx.compose.ui.graphics.Color(0xFF81C784) else androidx.compose.ui.graphics.Color(0xFF2E7D32)
            p < 5f -> if (dark) androidx.compose.ui.graphics.Color(0xFFFFCC80) else androidx.compose.ui.graphics.Color(0xFFB26A00)
            else -> MaterialTheme.colorScheme.error
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(R.string.mt_smooth_row, p, c.frames.get(), c.worstMs),
                style = MaterialTheme.typography.bodySmall,
                color = color,
            )
        }
        // What made the worst frame slow, so Claude knows where to look
        if (c.worstMs > 0 && c.worstPart.isNotEmpty()) Text(
            stringResource(
                R.string.mt_smooth_cause,
                stringResource(
                    when (c.worstPart) {
                        "build" -> R.string.mt_part_build; "layout" -> R.string.mt_part_layout; "draw" -> R.string.mt_part_draw
                        "gpu" -> R.string.mt_part_gpu; "input" -> R.string.mt_part_input; else -> R.string.mt_part_busy
                    },
                ),
            ) + if (c.worstOnOpen) stringResource(R.string.mt_part_on_open) else "",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
        )
    }
    OutlinedButton(onClick = { FrameMeter.reset(); rows = emptyList(); tick++ }) { Text(stringResource(R.string.reset)) }
}

/** When data was saved, is jgpnis.rs answering, cache size, last update check. */
@Composable
private fun DebugInfo() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var site by remember { mutableStateOf<String?>(null) }
    val files = remember { context.filesDir.listFiles { f -> f.name.endsWith(".json") }.orEmpty() }
    InfoRow(stringResource(R.string.mt_timetable_saved), ago(context, File(context.filesDir, LINES_CACHE_FILE).lastModified()))
    InfoRow(stringResource(R.string.mt_news_saved), ago(context, File(context.filesDir, "news.json").lastModified()))
    InfoRow(stringResource(R.string.mt_update_check), ago(context, Updater.lastCheck(context)))
    InfoRow(
        stringResource(R.string.mt_cache),
        "${files.size} · " + android.text.format.Formatter.formatShortFileSize(context, files.sumOf { it.length() }),
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("jgpnis.rs", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(site ?: "", style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = {
            site = "…"
            scope.launch {
                site = withContext(Dispatchers.IO) {
                    val start = System.currentTimeMillis()
                    runCatching {
                        Http.client.newCall(Request.Builder().url("https://www.jgpnis.rs/").head().build()).execute()
                            .use { "${it.code} · ${System.currentTimeMillis() - start} ms" }
                    }.getOrElse { it.javaClass.simpleName }
                }
            }
        }) { Text(stringResource(R.string.mt_check)) }
    }
}

/** Pretend the date is another day: winter/summer switch, holidays, weekends. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PretendDate() {
    val context = LocalContext.current
    var offset by remember { mutableLongStateOf(AppClock.offsetDays) }
    var picking by remember { mutableStateOf(false) }
    val fmt = rememberDateFormat("EEEE, d. MMM yyyy")
    Small(if (offset == 0L) stringResource(R.string.mt_real_date) else stringResource(R.string.mt_pretending, fmt.format(AppClock.today())))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = { picking = true }) { Text(stringResource(R.string.mt_pick_date)) }
        if (offset != 0L) OutlinedButton(onClick = { AppClock.pretend(context, null); offset = 0; restartApp(context) }) {
            Text(stringResource(R.string.mt_back_to_today))
        }
    }
    // Only weekday mode to test? No date needed: Settings → Timetable → Winter / Summer
    Small(stringResource(R.string.mt_force_mode_desc))
    if (picking) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = AppClock.today().atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    picking = false
                    state.selectedDateMillis?.let { ms ->
                        AppClock.pretend(context, Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate())
                        offset = AppClock.offsetDays
                        restartApp(context) // everything reads the new date from the start
                    }
                }) { Text(stringResource(R.string.mt_use)) }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state) }
    }
}

/** Stand anywhere: type a position or use the centre. */
@Composable
private fun FakePosition() {
    val context = LocalContext.current
    var point by remember { mutableStateOf(FakeLocation.point) }
    var text by remember { mutableStateOf(point?.let { "${it.first}, ${it.second}" } ?: "") }
    Small(point?.let { stringResource(R.string.mt_fake_on, "%.5f, %.5f".format(it.first, it.second)) } ?: stringResource(R.string.mt_fake_off))
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        singleLine = true,
        label = { Text(stringResource(R.string.mt_fake_hint)) },
        isError = text.isNotBlank() && FakeLocation.parse(text) == null,
        modifier = Modifier.fillMaxWidth(),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(
            enabled = FakeLocation.parse(text) != null,
            onClick = { FakeLocation.set(context, FakeLocation.parse(text)); point = FakeLocation.point },
        ) { Text(stringResource(R.string.mt_use)) }
        OutlinedButton(onClick = {
            text = "43.32096, 21.89564" // Trg kralja Milana
            FakeLocation.set(context, FakeLocation.parse(text)); point = FakeLocation.point
        }) { Text(stringResource(R.string.mt_centre)) }
        if (point != null) TextButton(onClick = { FakeLocation.set(context, null); point = null }) { Text(stringResource(R.string.mt_off)) }
    }
}

/** The report text: version, phone, test settings, last crash and recent warnings. */
private suspend fun buildReport(crash: String?, forGithub: Boolean): String {
    val log = withContext(Dispatchers.IO) { CrashLog.recentLog() }
    return buildString {
        append("Version ${BuildConfig.VERSION_NAME} (Beta) · Android ${Build.VERSION.RELEASE} · ${Build.MANUFACTURER} ${Build.MODEL}\n")
        if (AppClock.offsetDays != 0L) append("Pretend date: ${AppClock.today()}\n")
        FakeLocation.point?.let { append("Fake location: ${it.first}, ${it.second}\n") }
        if (forGithub) append("\n**What happened?**\n\n\n")
        crash?.let { append(if (forGithub) "**Last crash**\n```\n${it.take(2500)}\n```\n" else "\nLast crash:\n${it.take(6000)}\n") }
        if (log.isNotBlank()) append(if (forGithub) "**Recent warnings**\n```\n${log.takeLast(2500)}\n```\n" else "\nRecent warnings:\n${log.takeLast(6000)}\n")
    }
}

/** A plain black-on-white QR (low error correction, so a long log still fits; at most ~2.8 KB of text). */
@Composable
private fun LogQr(text: String) {
    val matrix = remember(text) {
        var t = text
        while (t.toByteArray().size > 2800) t = t.dropLast(100)
        runCatching {
            com.google.zxing.qrcode.QRCodeWriter().encode(
                t, com.google.zxing.BarcodeFormat.QR_CODE, 0, 0,
                mapOf(
                    com.google.zxing.EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.L,
                    com.google.zxing.EncodeHintType.MARGIN to 4,
                    com.google.zxing.EncodeHintType.CHARACTER_SET to "UTF-8",
                ),
            )
        }.getOrNull()
    }
    if (matrix == null) return
    androidx.compose.foundation.Canvas(
        Modifier.fillMaxWidth().aspectRatio(1f).background(androidx.compose.ui.graphics.Color.White),
    ) {
        val n = matrix.width
        val m = size.minDimension / n
        for (y in 0 until n) for (x in 0 until n) if (matrix[x, y]) {
            drawRect(
                androidx.compose.ui.graphics.Color.Black,
                topLeft = androidx.compose.ui.geometry.Offset(x * m, y * m),
                size = androidx.compose.ui.geometry.Size(m + 0.5f, m + 0.5f),
            )
        }
    }
}

/** Send the report: copy it (paste it to Claude), show it as a QR code, or open a GitHub issue. */
@Composable
private fun SendLog() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val crash = remember { CrashLog.read(context) }
    var qr by remember { mutableStateOf<String?>(null) }
    Small(if (crash != null) stringResource(R.string.mt_crash_found) else stringResource(R.string.mt_send_log_desc))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = {
            scope.launch {
                val text = buildReport(crash, forGithub = false)
                val cm = context.getSystemService(android.content.ClipboardManager::class.java)
                cm?.setPrimaryClip(android.content.ClipData.newPlainText("Nis Redvoznje log", text))
                // Android 13+ shows its own "copied" note; a second one would only cover it
                if (Build.VERSION.SDK_INT < 33) android.widget.Toast.makeText(context, R.string.mt_log_copied, android.widget.Toast.LENGTH_SHORT).show()
            }
        }) { Text(stringResource(R.string.mt_copy_log)) }
        FilledTonalButton(onClick = {
            if (qr != null) qr = null else scope.launch { qr = buildReport(crash, forGithub = false) }
        }) { Text(stringResource(if (qr == null) R.string.mt_show_qr else R.string.mt_hide_qr)) }
    }
    qr?.let { text ->
        Small(stringResource(R.string.mt_qr_hint))
        LogQr(text)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = {
            scope.launch {
                val body = buildReport(crash, forGithub = true)
                val url = Uri.parse("https://github.com/NulaDev/Nis-Redvoznje-/issues/new").buildUpon()
                    .appendQueryParameter("title", "Beta ${BuildConfig.VERSION_NAME}: ")
                    .appendQueryParameter("body", body)
                    .build()
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
        }) { Text(stringResource(R.string.mt_report)) }
        if (crash != null) TextButton(onClick = { CrashLog.clear(context) }) { Text(stringResource(R.string.mt_clear_crash)) }
    }
}

/** Recent versions: which is public, which wait; approve one, or take the public one back. */
@Composable
private fun ReleaseHistory() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var releases by remember { mutableStateOf<List<Release>?>(null) }
    var public by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var ask by remember { mutableStateOf<Pair<Release, Boolean>?>(null) } // release, true = approve / false = undo
    suspend fun load() {
        try {
            public = Updater.latestPublic()?.version
            releases = Updater.releases()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message = context.getString(R.string.update_check_failed)
        }
    }
    LaunchedEffect(Unit) { load() }
    Small(stringResource(R.string.mt_history_desc))
    val hasToken = ApprovalKey.read(context) != null
    releases?.take(8)?.forEach { r ->
        val isPublic = r.version == public
        val waiting = r.prerelease && public != null && Updater.compare(r.version, public!!) > 0
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(r.version, Modifier.width(72.dp), style = MaterialTheme.typography.titleSmall)
            val (label, bg, fg) = when {
                isPublic -> Triple(R.string.mt_public, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                waiting -> Triple(R.string.approve_waiting, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                else -> Triple(R.string.mt_older, MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                stringResource(label),
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                modifier = Modifier.clip(MaterialTheme.shapes.small).background(bg).padding(horizontal = 8.dp, vertical = 2.dp),
            )
            Spacer(Modifier.weight(1f))
            if (hasToken && waiting) TextButton(onClick = { ask = r to true }) { Text(stringResource(R.string.approve_yes)) }
            if (hasToken && isPublic) TextButton(onClick = { ask = r to false }) {
                Text(stringResource(R.string.mt_undo), color = MaterialTheme.colorScheme.error)
            }
        }
    }
    if (releases == null && message == null) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (!hasToken) Small(stringResource(R.string.mt_needs_token))
    message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }

    ask?.let { (r, approve) ->
        AlertDialog(
            onDismissRequest = { ask = null },
            title = { Text(stringResource(if (approve) R.string.approve_button else R.string.mt_undo_title, r.version)) },
            text = { Text(stringResource(if (approve) R.string.approve_confirm else R.string.mt_undo_confirm)) },
            confirmButton = {
                Button(onClick = {
                    ask = null
                    scope.launch {
                        val code = ApprovalKey.read(context)?.let {
                            runCatching { startApproval(it, r.tag, if (approve) "approve.yml" else "undo.yml") }.getOrDefault(0)
                        } ?: 401
                        message = if (code in 200..299) context.getString(R.string.approve_started)
                        else context.getString(R.string.approve_failed, code)
                        kotlinx.coroutines.delay(25_000)
                        load()
                    }
                }) { Text(stringResource(if (approve) R.string.approve_yes else R.string.mt_undo)) }
            },
            dismissButton = { TextButton(onClick = { ask = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
