package com.nisredvoznje.app.ui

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
import com.nisredvoznje.app.BuildConfig
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.AppClock
import com.nisredvoznje.app.data.CrashLog
import com.nisredvoznje.app.data.FakeLocation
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

@Composable
private fun Label(text: String) = Text(text, style = MaterialTheme.typography.titleSmall)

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

private fun ago(millis: Long): String =
    if (millis <= 0) "—" else DateUtils.getRelativeTimeSpanString(millis, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()

/** Master: tools for testing the app. Shown in Settings → Advanced. */
@Composable
fun MasterTools() {
    DebugInfo()
    HorizontalDivider()
    PretendDate()
    HorizontalDivider()
    FakePosition()
    HorizontalDivider()
    Label(stringResource(R.string.mt_force_mode))
    Small(stringResource(R.string.mt_force_mode_desc))
    HorizontalDivider()
    SendLog()
    HorizontalDivider()
    ReleaseHistory()
}

/** When data was saved, is jgpnis.rs answering, cache size, last update check. */
@Composable
private fun DebugInfo() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var site by remember { mutableStateOf<String?>(null) }
    Label(stringResource(R.string.mt_debug))
    val files = remember { context.filesDir.listFiles { f -> f.name.endsWith(".json") }.orEmpty() }
    InfoRow(stringResource(R.string.mt_timetable_saved), ago(File(context.filesDir, LINES_CACHE_FILE).lastModified()))
    InfoRow(stringResource(R.string.mt_news_saved), ago(File(context.filesDir, "news.json").lastModified()))
    InfoRow(stringResource(R.string.mt_update_check), ago(Updater.lastCheck(context)))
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
    Label(stringResource(R.string.mt_pretend_date))
    Small(if (offset == 0L) stringResource(R.string.mt_real_date) else stringResource(R.string.mt_pretending, fmt.format(AppClock.today())))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = { picking = true }) { Text(stringResource(R.string.mt_pick_date)) }
        if (offset != 0L) OutlinedButton(onClick = { AppClock.pretend(context, null); offset = 0; restartApp(context) }) {
            Text(stringResource(R.string.mt_back_to_today))
        }
    }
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
    Label(stringResource(R.string.mt_fake_location))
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

/** One tap: a GitHub issue with the version, phone, test settings, last crash and recent warnings. */
@Composable
private fun SendLog() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val crash = remember { CrashLog.read(context) }
    Label(stringResource(R.string.mt_send_log))
    Small(if (crash != null) stringResource(R.string.mt_crash_found) else stringResource(R.string.mt_send_log_desc))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = {
            scope.launch {
                val log = withContext(Dispatchers.IO) { CrashLog.recentLog() }
                val body = buildString {
                    append("Version ${BuildConfig.VERSION_NAME} (Master) · Android ${Build.VERSION.RELEASE} · ${Build.MANUFACTURER} ${Build.MODEL}\n")
                    if (AppClock.offsetDays != 0L) append("Pretend date: ${AppClock.today()}\n")
                    FakeLocation.point?.let { append("Fake location: ${it.first}, ${it.second}\n") }
                    append("\n**What happened?**\n\n\n")
                    crash?.let { append("**Last crash**\n```\n${it.take(2500)}\n```\n") }
                    if (log.isNotBlank()) append("**Recent warnings**\n```\n${log.takeLast(2500)}\n```\n")
                }
                val url = Uri.parse("https://github.com/acicstefan-svg/Nis-Redvoznje-/issues/new").buildUpon()
                    .appendQueryParameter("title", "Master ${BuildConfig.VERSION_NAME}: ")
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
    Label(stringResource(R.string.mt_history))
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
