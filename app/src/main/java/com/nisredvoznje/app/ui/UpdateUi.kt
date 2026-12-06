package com.nisredvoznje.app.ui

import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.Close
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nisredvoznje.app.R
import com.nisredvoznje.app.update.Updater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * "Version X is available" as a small bar inside the app (at the top of the tab screens), not a big window:
 * a small Update button, × for later, what's new on a tap, and the download progress in the bar.
 */
@Composable
fun UpdateBar(modifier: Modifier = Modifier, fromTop: Boolean = false) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Updater.checkOnOpen(context) }
    val release = Updater.offer.collectAsStateWithLifecycle().value
    val progress by Updater.progress.collectAsStateWithLifecycle()
    val error by Updater.error.collectAsStateWithLifecycle()
    androidx.compose.animation.AnimatedVisibility(
        visible = release != null || progress != null || error != null,
        // Opens up in place above the search bar, pushing the screen down
        enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
        exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut(),
        modifier = modifier,
    ) {
        UpdateCard(
            release,
            onHide = { Updater.offer.value = null; Updater.error.value = null },
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
        )
    }
}

/**
 * The update card (option U1), the same at the top of Lines and in Settings → Updates:
 * found → [Update] (and ✕); downloading → a thick bar, big %, MB and time left, [Cancel];
 * checking / installing → no button, the steps 1 Download · 2 Check · 3 Install; failed → red, [Try again].
 * In Settings with nothing new: "You have the newest version" / "Check for updates".
 */
@Composable
fun UpdateCard(
    release: com.nisredvoznje.app.update.Release?,
    modifier: Modifier = Modifier,
    onHide: (() -> Unit)? = null,
    /** Settings only: when nothing is offered, check (null = the card isn't shown then). */
    onCheck: (() -> Unit)? = null,
    checking: Boolean = false,
    upToDate: Boolean = false,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val progress by Updater.progress.collectAsStateWithLifecycle()
    val error by Updater.error.collectAsStateWithLifecycle()
    // The installer said no (after the download)
    val failed by Updater.installFailed.collectAsState()
    LaunchedEffect(failed) { if (failed) { Updater.error.value = R.string.update_failed; Updater.installFailed.value = false } }
    var showNotes by remember(release) { mutableStateOf(false) }
    val p = progress
    val err = error
    val bold = androidx.compose.ui.text.font.FontWeight.Bold
    val (bg, fg) = when {
        err != null && p == null -> cs.errorContainer to cs.onErrorContainer
        release != null || p != null -> cs.primaryContainer to cs.onPrimaryContainer
        else -> cs.surfaceContainerHigh to cs.onSurface
    }
    Surface(shape = RoundedCornerShape(24.dp), color = bg, contentColor = fg, modifier = modifier) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)) {
            when {
                // ④ Failed
                err != null && p == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ErrorOutline, null, Modifier.size(26.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.update_failed_title), style = MaterialTheme.typography.titleSmall, fontWeight = bold)
                        Text(stringResource(err), style = MaterialTheme.typography.bodySmall, maxLines = 2)
                    }
                    if (release != null) Button(
                        onClick = { Updater.start(context, release) },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = cs.onError),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) { Text(stringResource(R.string.update_try_again), fontWeight = bold) }
                    if (onHide != null) IconButton(onClick = onHide) { Icon(Icons.Rounded.Close, stringResource(R.string.update_later)) }
                }
                // ② ③ Downloading, checking, installing
                p != null -> {
                    val installing = p == Updater.INSTALLING
                    val verifying = p == Updater.VERIFYING
                    val downloading = !installing && !verifying
                    val version = release?.version.orEmpty()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(
                                when { installing -> R.string.update_installing_v; verifying -> R.string.update_verifying_v; else -> R.string.update_downloading_v },
                                version,
                            ),
                            style = MaterialTheme.typography.titleSmall, fontWeight = bold, modifier = Modifier.weight(1f),
                        )
                        if (downloading) {
                            Text("${(p * 100).toInt()}%", style = MaterialTheme.typography.titleLarge, fontWeight = bold)
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = { Updater.cancel() },
                                contentPadding = PaddingValues(horizontal = 14.dp),
                                border = androidx.compose.foundation.BorderStroke(1.5.dp, fg),
                            ) { Text(stringResource(R.string.update_cancel), color = fg, fontWeight = bold) }
                        }
                    }
                    // Thick bar: fills while downloading; full and gently pulsing while checking / installing
                    val shown by androidx.compose.animation.core.animateFloatAsState(
                        if (downloading) p.coerceIn(0f, 1f) else 1f, androidx.compose.animation.core.tween(350), label = "updateBar",
                    )
                    val pulse by androidx.compose.animation.core.rememberInfiniteTransition(label = "updatePulse").animateFloat(
                        0.45f, 1f,
                        androidx.compose.animation.core.infiniteRepeatable(
                            androidx.compose.animation.core.tween(700), androidx.compose.animation.core.RepeatMode.Reverse,
                        ),
                        label = "updatePulseA",
                    )
                    Box(
                        Modifier.padding(top = 10.dp, bottom = 6.dp, end = 8.dp).fillMaxWidth().height(12.dp)
                            .clip(RoundedCornerShape(50)).background(cs.surface),
                    ) {
                        Box(
                            Modifier.fillMaxHeight().fillMaxWidth(shown).clip(RoundedCornerShape(50))
                                .graphicsLayer { alpha = if (downloading) 1f else pulse }
                                .background(cs.primary),
                        )
                    }
                    if (downloading) {
                        val size = release?.let { Updater.downloadSize(it) } ?: 0L
                        val left = rememberSecondsLeft(p)?.let {
                            if (it < 60) stringResource(R.string.update_secs_left, it.coerceAtLeast(1)) else stringResource(R.string.update_mins_left, (it + 59) / 60)
                        }
                        val of = if (size > 0) stringResource(
                            R.string.update_size_of,
                            android.text.format.Formatter.formatShortFileSize(context, (size * p).toLong()),
                            android.text.format.Formatter.formatShortFileSize(context, size),
                        ) else null
                        listOfNotNull(of, left).joinToString(" · ").takeIf { it.isNotEmpty() }?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    // The three steps
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val step = when { installing -> 3; verifying -> 2; else -> 1 }
                        listOf(R.string.update_step_download, R.string.update_step_check, R.string.update_step_install).forEachIndexed { i, label ->
                            val n = i + 1
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (n == step) cs.primary else cs.surface,
                                contentColor = if (n == step) cs.onPrimary else if (n < step) cs.tertiary else cs.onSurfaceVariant,
                            ) {
                                Text(
                                    (if (n < step) "✓ " else "$n ") + stringResource(label),
                                    style = MaterialTheme.typography.labelMedium, fontWeight = if (n == step) bold else null,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
                // ① Found
                release != null -> {
                    val notes = Updater.notes(release, LocalConfiguration.current.locales[0].language == "sr")
                    val size = Updater.downloadSize(release)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SystemUpdate, null, Modifier.size(26.dp), tint = cs.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(
                            Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
                                .clickable(enabled = notes.isNotEmpty()) { showNotes = !showNotes }.padding(vertical = 4.dp),
                        ) {
                            Text(stringResource(R.string.update_title, release.version), style = MaterialTheme.typography.titleSmall, fontWeight = bold)
                            Text(
                                listOfNotNull(
                                    if (size > 0) android.text.format.Formatter.formatShortFileSize(context, size) else null,
                                    if (notes.isNotEmpty()) stringResource(if (showNotes) R.string.update_hide_notes else R.string.update_show_notes) else null,
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Button(onClick = { Updater.start(context, release) }, contentPadding = PaddingValues(horizontal = 16.dp)) {
                            Text(stringResource(R.string.update_now), fontWeight = bold)
                        }
                        if (onHide != null) IconButton(onClick = onHide) { Icon(Icons.Rounded.Close, stringResource(R.string.update_later)) }
                        else Spacer(Modifier.width(8.dp))
                    }
                    androidx.compose.animation.AnimatedVisibility(showNotes && notes.isNotEmpty()) {
                        Text(
                            notes,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState()).padding(top = 8.dp, end = 12.dp),
                        )
                    }
                }
                // ⑤ Settings: nothing new
                onCheck != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (upToDate) Icons.Rounded.CheckCircle else Icons.Rounded.SystemUpdate, null, Modifier.size(26.dp),
                        tint = if (upToDate) cs.tertiary else cs.primary,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        stringResource(when { checking -> R.string.update_checking; upToDate -> R.string.update_newest; else -> R.string.update_check_title }),
                        style = MaterialTheme.typography.titleSmall, fontWeight = bold, modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(onClick = onCheck, enabled = !checking, contentPadding = PaddingValues(horizontal = 14.dp)) {
                        Text(stringResource(if (upToDate) R.string.update_check_again else R.string.update_check), fontWeight = bold)
                    }
                    Spacer(Modifier.width(8.dp))
                }
            }
        }
    }
}

/** About how many seconds the download still needs, from its speed so far (null until there's enough to go on). */
@Composable
private fun rememberSecondsLeft(p: Float): Int? {
    val startTime = remember { android.os.SystemClock.elapsedRealtime() }
    val startP = remember { p.coerceIn(0f, 1f) }
    if (p == Updater.INSTALLING) return null
    val elapsed = android.os.SystemClock.elapsedRealtime() - startTime
    val done = p.coerceIn(0f, 1f) - startP
    return if (elapsed > 1500 && done > 0.03f) ((elapsed / 1000f) * (1f - p) / done).toInt() else null
}

/** Settings: automatic check on/off and "Check for updates". */
@Composable
fun UpdateSettings() {
    UpdateAutoSwitch()
    UpdateCheckPill()
}

/** "Check automatically" on/off. */
@Composable
fun UpdateAutoSwitch() {
    val context = LocalContext.current
    var auto by remember { mutableStateOf(Updater.autoCheck(context)) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.update_auto), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(R.string.update_auto_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = auto, onCheckedChange = { auto = it; Updater.setAutoCheck(context, it) })
    }
}

/** Settings → Updates: the same card as the bar on Lines (U1); [showInstalled] adds the installed version under it. */
@Composable
fun UpdateCheckPill(showInstalled: Boolean = true) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val offer by Updater.offer.collectAsStateWithLifecycle()
    // null = not checked yet, true = this is the newest version
    var upToDate by remember { mutableStateOf(false) }
    suspend fun runCheck(quiet: Boolean) {
        busy = true
        try {
            val found = Updater.check()
            if (found != null) Updater.offer.value = found
            upToDate = found == null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!quiet) Updater.error.value = R.string.update_check_failed
        }
        busy = false
    }
    LaunchedEffect(Unit) { if (Updater.offer.value == null && Updater.progress.value == null) runCheck(quiet = true) }
    UpdateCard(
        offer,
        modifier = Modifier.fillMaxWidth(),
        onCheck = { scope.launch { Updater.error.value = null; runCheck(quiet = false) } },
        checking = busy,
        upToDate = upToDate,
    )
    val installed = com.nisredvoznje.app.BuildConfig.VERSION_NAME
    if (showInstalled) Text(
        when {
            offer != null -> stringResource(R.string.update_installed_new, installed, offer!!.version)
            upToDate -> stringResource(R.string.update_installed_latest, installed)
            else -> stringResource(R.string.update_installed, installed)
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth(),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}
