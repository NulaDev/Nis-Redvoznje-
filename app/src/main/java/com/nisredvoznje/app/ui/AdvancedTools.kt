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
import com.nisredvoznje.app.data.Backup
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

private fun openBatteryFix(context: Context, free: Boolean) {
    val intent = if (!free) Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + context.packageName))
    else Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + context.packageName))
    runCatching { context.startActivity(intent) }
        .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } }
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

/** Data: data saver switch and the offline map. */
@Composable
fun DataSaverAndOfflineMap() {
    val context = LocalContext.current
    var saver by remember { mutableStateOf(DataSaver.enabled(context)) }
    ToolRow(stringResource(R.string.data_saver), stringResource(R.string.data_saver_desc)) {
        Switch(checked = saver, onCheckedChange = { saver = it; DataSaver.setEnabled(context, it) })
    }

    // Offline map: status + one button, then "When to download" with three plain choices (one tile)
    LaunchedEffect(Unit) { OfflineMap.refresh(context) }
    var autoMode by remember { mutableStateOf(com.nisredvoznje.app.data.OfflineMapAuto.mode(context)) }
    val progress by OfflineMap.progress.collectAsStateWithLifecycle()
    val bytes by OfflineMap.bytes.collectAsStateWithLifecycle()
    val failed by OfflineMap.failed.collectAsStateWithLifecycle()
    val size = android.text.format.Formatter.formatShortFileSize(context, bytes)
    val p = progress
    val cs = MaterialTheme.colorScheme
    Column {
        ToolRow(
            stringResource(R.string.offline_map),
            when {
                failed -> stringResource(R.string.offline_map_failed)
                p == null -> stringResource(R.string.offline_map_desc)
                p >= 1f -> stringResource(R.string.offline_map_ready, size)
                else -> stringResource(R.string.offline_map_downloading, (p * 100).toInt())
            },
        ) {
            when {
                p == null || failed -> FilledTonalButton(onClick = { OfflineMap.download(context) }) { Text(stringResource(R.string.download)) }
                p >= 1f -> OutlinedButton(onClick = {
                    // Deleted on purpose: don't download it again by itself
                    com.nisredvoznje.app.data.OfflineMapAuto.set(context, com.nisredvoznje.app.data.OfflineMapAuto.OFF)
                    autoMode = com.nisredvoznje.app.data.OfflineMapAuto.OFF
                    OfflineMap.delete(context)
                }) { Text(stringResource(R.string.delete)) }
                else -> CircularProgressIndicator(progress = { p }, modifier = Modifier.size(28.dp))
            }
        }
        if (p != null && p < 1f && !failed) {
            LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
        }
        Text(stringResource(R.string.when_title), style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
        listOf(
            Triple(com.nisredvoznje.app.data.OfflineMapAuto.OFF, R.string.map_dl_off, R.string.when_off_desc),
            Triple(com.nisredvoznje.app.data.OfflineMapAuto.WIFI, R.string.map_dl_wifi, R.string.when_wifi_desc),
            Triple(com.nisredvoznje.app.data.OfflineMapAuto.ANY, R.string.map_dl_any, R.string.when_any_desc),
        ).forEach { (key, title, desc) ->
            val on = key == autoMode
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(if (on) cs.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent)
                    .selectable(selected = on, role = androidx.compose.ui.semantics.Role.RadioButton) {
                        autoMode = key
                        com.nisredvoznje.app.data.OfflineMapAuto.set(context, key)
                    }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = on, onClick = null)
                Column(Modifier.padding(start = 12.dp)) {
                    Text(stringResource(title), style = MaterialTheme.typography.bodyLarge,
                        color = if (on) cs.onSecondaryContainer else cs.onSurface)
                    Text(stringResource(desc), style = MaterialTheme.typography.bodySmall,
                        color = if (on) cs.onSecondaryContainer else cs.onSurfaceVariant)
                }
            }
        }
    }
}

/** Your data: backup to a file, restore from one, and start over. */
@Composable
fun YourDataTools() {
    val context = LocalContext.current
    var message by remember { mutableStateOf<Int?>(null) }
    var confirmReset by remember { mutableStateOf(false) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) message = if (runCatching { Backup.write(context, uri) }.isSuccess) R.string.backup_saved else R.string.backup_failed
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (runCatching { Backup.restore(context, uri) }.getOrDefault(false)) restartApp(context)
        else message = R.string.backup_not_valid
    }
    ToolRow(stringResource(R.string.backup), stringResource(R.string.backup_desc)) {
        FilledTonalButton(onClick = { save.launch("NisRedvoznje-backup-${java.time.LocalDate.now()}.json") }) { Text(stringResource(R.string.save)) }
    }
    ToolRow(stringResource(R.string.restore), stringResource(R.string.restore_desc)) {
        OutlinedButton(onClick = { open.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }) {
            Text(stringResource(R.string.restore_open))
        }
    }
    message?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }
    ToolRow(stringResource(R.string.reset_app), stringResource(R.string.reset_app_desc)) {
        OutlinedButton(
            onClick = { confirmReset = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) { Text(stringResource(R.string.reset)) }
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

/** Opens the app again from the start, so restored settings are read fresh. */
fun restartApp(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    context.startActivity(intent)
    Runtime.getRuntime().exit(0)
}
