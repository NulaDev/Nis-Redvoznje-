package com.nisredvoznje.app.ui

import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.background
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.DataSaver
import com.nisredvoznje.app.data.OfflineMap
import com.nisredvoznje.app.reminder.Reminders

/** Title + small text on the left, something (a switch, a button) on the right. */
@Composable
private fun ToolRow(title: String, sub: String, end: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        end()
    }
}

/**
 * A row that folds open: title, a short status under it, and an arrow that turns when open
 * ([open] null = no arrow, just a tap). [hideValueWhenOpen]: the opened part shows its own live status.
 */
@Composable
fun FoldRow(
    title: String,
    value: String,
    open: Boolean?,
    hideValueWhenOpen: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (!(hideValueWhenOpen && open == true)) Text(
                value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (open != null) {
            val turn by animateFloatAsState(if (open) 180f else 0f, label = "foldArrow")
            Icon(Icons.Rounded.ExpandMore, null, Modifier.graphicsLayer { rotationZ = turn }, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Is Android letting walk alerts and reminders arrive on time? Read again when coming back from Android's settings. */
@Composable
private fun rememberBatteryState(): Pair<Boolean, Boolean> {
    val context = LocalContext.current
    var free by remember { mutableStateOf(isUnrestricted(context)) }
    var exact by remember { mutableStateOf(Reminders.canRemindExactly(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        free = isUnrestricted(context)
        exact = Reminders.canRemindExactly(context)
    }
    return free to exact
}

/**
 * Fix: battery → the app's own page in Android's settings (Battery → Unrestricted is there); exact alarms → their
 * own switch. No "ignore battery optimisation" popup: that needs a permission Google Play doesn't allow for this app.
 */
private fun openBatteryFix(context: Context, free: Boolean) {
    val pkg = Uri.parse("package:" + context.packageName)
    val intent = if (!free) Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)
    else Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg)
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
}

/** Top of Advanced: a colored card with a Fix button, shown only while Android may delay the app. */
@Composable
fun BatteryAlertCard() {
    val context = LocalContext.current
    val (free, exact) = rememberBatteryState()
    if (free && exact) return
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(stringResource(R.string.battery_alert), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.battery_check_limited), style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = { openBatteryFix(context, free) }) { Text(stringResource(R.string.fix)) }
        }
    }
}

/** In the Battery section: a quiet ✓ row while everything is fine (the problem itself shows at the top). */
@Composable
fun BatteryCheckRow() {
    val (free, exact) = rememberBatteryState()
    if (!(free && exact)) return
    ToolRow(stringResource(R.string.battery_check), stringResource(R.string.battery_check_ok)) {
        Text("✓", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
}

private fun isUnrestricted(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}

/**
 * Map and data, top card: does the map work without internet? A big ✓ (or what is missing),
 * its size, and the one button that fits (Download / Delete), with progress while it downloads.
 */
@Composable
fun OfflineMapHero(onDeleted: () -> Unit = {}) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { OfflineMap.refresh(context) }
    val progress by OfflineMap.progress.collectAsStateWithLifecycle()
    val bytes by OfflineMap.bytes.collectAsStateWithLifecycle()
    val failed by OfflineMap.failed.collectAsStateWithLifecycle()
    val size = android.text.format.Formatter.formatShortFileSize(context, bytes)
    val p = progress
    val cs = MaterialTheme.colorScheme
    val ready = p != null && p >= 1f && !failed
    val loading = p != null && p < 1f && !failed
    Surface(shape = RoundedCornerShape(28.dp), color = cs.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            when {
                loading -> CircularProgressIndicator(progress = { p ?: 0f }, modifier = Modifier.size(40.dp))
                else -> Icon(
                    when {
                        ready -> Icons.Rounded.CheckCircle
                        failed -> Icons.Rounded.ErrorOutline
                        else -> Icons.Rounded.CloudOff
                    },
                    null,
                    tint = when { ready -> cs.primary; failed -> cs.error; else -> cs.onSurfaceVariant },
                    modifier = Modifier.size(40.dp),
                )
            }
            Text(
                stringResource(
                    when {
                        ready -> R.string.offline_hero_ready
                        loading -> R.string.offline_map
                        failed -> R.string.offline_hero_failed
                        else -> R.string.offline_hero_none
                    },
                ),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Text(
                when {
                    ready -> stringResource(R.string.offline_map_ready, size)
                    loading -> stringResource(R.string.offline_map_downloading, ((p ?: 0f) * 100).toInt())
                    failed -> stringResource(R.string.offline_map_failed)
                    else -> stringResource(R.string.offline_hero_none_desc)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            if (loading) LinearProgressIndicator(progress = { p ?: 0f }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            Spacer(Modifier.height(4.dp))
            when {
                ready -> OutlinedButton(onClick = {
                    // Deleted on purpose: don't download it again by itself
                    com.nisredvoznje.app.data.OfflineMapAuto.set(context, com.nisredvoznje.app.data.OfflineMapAuto.OFF)
                    OfflineMap.delete(context)
                    onDeleted()
                }) { Text(stringResource(R.string.delete)) }
                !loading -> Button(onClick = { OfflineMap.download(context) }) { Text(stringResource(R.string.download)) }
            }
        }
    }
}

/** When the map downloads by itself: Manual / Wi-Fi / Data in one switch, what it means under it. */
@Composable
fun OfflineMapWhen(mode: String, onMode: (String) -> Unit) {
    val keys = listOf(
        com.nisredvoznje.app.data.OfflineMapAuto.OFF,
        com.nisredvoznje.app.data.OfflineMapAuto.WIFI,
        com.nisredvoznje.app.data.OfflineMapAuto.ANY,
    )
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PillToggle(
            options = listOf(R.string.when_short_off, R.string.when_short_wifi, R.string.when_short_any).map { stringResource(it) },
            selected = keys.indexOf(mode).coerceAtLeast(0),
            onSelect = { i ->
                com.nisredvoznje.app.data.OfflineMapAuto.set(context, keys[i])
                onMode(keys[i])
            },
            icons = PillIcons.mapDownload,
            pill = MaterialTheme.colorScheme.secondary,
            onPill = MaterialTheme.colorScheme.onSecondary,
        )
        Text(
            stringResource(
                when (mode) {
                    com.nisredvoznje.app.data.OfflineMapAuto.WIFI -> R.string.when_wifi_desc
                    com.nisredvoznje.app.data.OfflineMapAuto.ANY -> R.string.when_any_desc
                    else -> R.string.when_off_desc
                },
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Data saver on mobile data: use the saved timetable and news instead of downloading. */
@Composable
fun DataSaverRow() {
    val context = LocalContext.current
    var saver by remember { mutableStateOf(DataSaver.enabled(context)) }
    ToolRow(stringResource(R.string.data_saver), stringResource(R.string.data_saver_desc)) {
        Switch(checked = saver, onCheckedChange = { saver = it; DataSaver.setEnabled(context, it) })
    }
}

/**
 * Your data: the copies of your settings saved before each update (tap one to go back to it), and start over.
 * Option B: a note on top, the last 3 copies as joined rows, Reset at the bottom.
 */
@Composable
fun YourDataTools() {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val copies = remember { com.nisredvoznje.app.data.AutoBackup.list(context) }
    var picked by remember { mutableStateOf<com.nisredvoznje.app.data.AutoBackup.Copy?>(null) }
    var failed by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    val bold = androidx.compose.ui.text.font.FontWeight.Bold

    // "Saved by itself"
    Surface(shape = RoundedCornerShape(24.dp), color = cs.primaryContainer, contentColor = cs.onPrimaryContainer) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape).background(cs.primary), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.VerifiedUser, null, Modifier.size(22.dp), tint = cs.onPrimary)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.restore_auto_title), style = MaterialTheme.typography.titleSmall, fontWeight = bold)
                Text(stringResource(R.string.restore_auto_desc), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }

    // One part: the title, the copies and the note under them (each top-level piece here becomes its own box)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.restore_settings),
            style = MaterialTheme.typography.labelLarge, color = cs.primary,
            modifier = Modifier.padding(start = 4.dp),
        )
        if (copies.isEmpty()) {
            Text(
                stringResource(R.string.restore_none),
                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        } else Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            copies.forEachIndexed { i, copy ->
                val big = 24.dp
                val small = 6.dp
                val shape = when {
                    copies.size == 1 -> RoundedCornerShape(big)
                    i == 0 -> RoundedCornerShape(big, big, small, small)
                    i == copies.lastIndex -> RoundedCornerShape(small, small, big, big)
                    else -> RoundedCornerShape(small)
                }
                Surface(onClick = { picked = copy }, shape = shape, color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape).background(cs.surfaceContainerHighest),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.History, null, Modifier.size(22.dp)) }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.restore_before, copy.version), style = MaterialTheme.typography.titleSmall, fontWeight = bold)
                            val whenText = backupTime(copy.at)
                            Text(
                                if (i == 0) stringResource(R.string.restore_newest, whenText) else whenText,
                                style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
                    }
                }
            }
        }
        if (copies.isNotEmpty()) Text(
            stringResource(R.string.restore_keep_note, com.nisredvoznje.app.data.AutoBackup.KEEP),
            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        if (failed) Text(stringResource(R.string.restore_failed), style = MaterialTheme.typography.bodyMedium, color = cs.error)
    }
    ToolRow(stringResource(R.string.reset_app), stringResource(R.string.reset_app_desc)) {
        OutlinedButton(
            onClick = { confirmReset = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) { Text(stringResource(R.string.reset)) }
    }

    picked?.let { copy ->
        AlertDialog(
            onDismissRequest = { picked = null },
            icon = { Icon(Icons.Rounded.History, null) },
            title = { Text(stringResource(R.string.restore_confirm_title, copy.version)) },
            text = { Text(stringResource(R.string.restore_confirm_text, backupTime(copy.at))) },
            confirmButton = {
                Button(onClick = {
                    picked = null
                    if (com.nisredvoznje.app.data.AutoBackup.restore(context, copy)) restartApp(context) else failed = true
                }) { Text(stringResource(R.string.restore)) }
            },
            dismissButton = { TextButton(onClick = { picked = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text(stringResource(R.string.reset_app)) },
        text = { Text(stringResource(R.string.reset_confirm)) },
        confirmButton = {
            Button(
                onClick = { (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).clearApplicationUserData() },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(R.string.reset)) }
        },
        dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

/** "Today, 16:40" / "Yesterday, 16:40" / "9 Dec, 16:40" (real clock: when the copy was really made). */
@Composable
private fun backupTime(at: Long): String {
    val zone = java.time.ZoneId.systemDefault()
    val t = java.time.Instant.ofEpochMilli(at).atZone(zone)
    val time = t.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
    val today = java.time.LocalDate.now(zone)
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    return when (t.toLocalDate()) {
        today -> stringResource(R.string.restore_today, time)
        today.minusDays(1) -> stringResource(R.string.restore_yesterday, time)
        else -> t.format(java.time.format.DateTimeFormatter.ofPattern("d MMM", locale)) + ", " + time
    }
}

/** Opens the app again from the start, so restored settings are read fresh. */
fun restartApp(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    context.startActivity(intent)
    Runtime.getRuntime().exit(0)
}
