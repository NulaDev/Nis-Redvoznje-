package com.nisredvoznje.app.ui

import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import androidx.compose.ui.unit.sp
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
    /** Settings: small bottom corners, so it joins the "Update settings" row under it. */
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(24.dp),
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
    Surface(shape = shape, color = bg, contentColor = fg, modifier = modifier) {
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
                        // The tap area keeps some room around the text, so bold letters (like V) aren't cut at its edge
                        Spacer(Modifier.width(6.dp))
                        Column(
                            Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
                                .clickable(enabled = notes.isNotEmpty()) { showNotes = !showNotes }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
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

/**
 * Top of Settings (option A): two joined rows.
 * Row 1: nothing new → round check icon, "Up to date" + "Version 4.8.2 · checked just now" and a round ↻ button;
 *        an update found / downloading / failed → the full UpdateCard (same as on Lines).
 * Row 2: "Update settings" → the Updates page.
 */
@Composable
fun UpdateSettingsRows(onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var upToDate by remember { mutableStateOf(false) }
    val offer by Updater.offer.collectAsStateWithLifecycle()
    val progress by Updater.progress.collectAsStateWithLifecycle()
    val error by Updater.error.collectAsStateWithLifecycle()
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
    val installed = com.nisredvoznje.app.BuildConfig.VERSION_NAME
    val big = 24.dp
    val small = 6.dp
    val bold = androidx.compose.ui.text.font.FontWeight.Bold
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        val active = offer != null || progress != null || error != null
        androidx.compose.animation.AnimatedContent(active, label = "updateRow") { isActive ->
            if (isActive) {
                // Something is happening: the full card (Update / progress / Try again)
                UpdateCard(
                    offer,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(big, big, small, small),
                    onHide = { Updater.offer.value = null; Updater.error.value = null },
                )
            } else Surface(
                shape = RoundedCornerShape(big, big, small, small),
                color = cs.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape)
                            .background(if (upToDate) cs.primary else cs.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (upToDate) Icons.Rounded.Check else Icons.Rounded.SystemUpdate, null,
                            Modifier.size(22.dp),
                            tint = if (upToDate) cs.onPrimary else cs.onSecondaryContainer,
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(when { busy -> R.string.update_checking; upToDate -> R.string.update_up_to_date; else -> R.string.update_check_title }),
                            style = MaterialTheme.typography.titleMedium, fontWeight = bold,
                        )
                        Text(
                            if (upToDate && !busy) stringResource(R.string.update_status_checked, installed)
                            else stringResource(R.string.update_installed, installed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    if (busy) Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    } else FilledTonalIconButton(
                        onClick = { scope.launch { Updater.error.value = null; runCheck(quiet = false) } },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Refresh,
                            stringResource(if (upToDate) R.string.update_check_again else R.string.update_check),
                        )
                    }
                }
            }
        }
        // Row 2: the only way into the Updates page (auto update; in Beta also the release tools)
        Surface(
            onClick = onOpenSettings,
            shape = RoundedCornerShape(small, small, big, big),
            color = cs.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape).background(cs.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Tune, null, Modifier.size(22.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.update_more), style = MaterialTheme.typography.titleMedium, fontWeight = bold)
                    Text(stringResource(R.string.update_more_desc), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                }
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight, null,
                    tint = cs.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Settings → Updates page (option C): a big progress ring. Up to date → full ring and [Check again];
 * found → empty ring, "New 4.9.0" and a big [Download]; downloading → the ring fills, big % in the middle, [Cancel];
 * checking / installing → full ring, gently pulsing; failed → red ring, [Try again].
 * The small card (UpdateCard) stays on the Settings list and on Lines.
 */
@Composable
fun UpdateRingCard(
    release: com.nisredvoznje.app.update.Release?,
    onCheck: () -> Unit,
    checking: Boolean,
    upToDate: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val progress by Updater.progress.collectAsStateWithLifecycle()
    val error by Updater.error.collectAsStateWithLifecycle()
    val failed by Updater.installFailed.collectAsState()
    LaunchedEffect(failed) { if (failed) { Updater.error.value = R.string.update_failed; Updater.installFailed.value = false } }
    var showNotes by remember(release) { mutableStateOf(false) }
    val p = progress
    val err = error
    val bold = androidx.compose.ui.text.font.FontWeight.Bold
    val heavy = androidx.compose.ui.text.font.FontWeight.ExtraBold
    val installing = p == Updater.INSTALLING
    val verifying = p == Updater.VERIFYING
    val downloading = p != null && !installing && !verifying
    val failedNow = err != null && p == null

    // How full the ring is, and its colour
    val target = when {
        failedNow -> 1f
        downloading -> p!!.coerceIn(0f, 1f)
        p != null -> 1f
        release != null -> 0f
        upToDate -> 1f
        else -> 0f
    }
    val fill by androidx.compose.animation.core.animateFloatAsState(
        target, androidx.compose.animation.core.tween(400), label = "ringFill",
    )
    val pulse by androidx.compose.animation.core.rememberInfiniteTransition(label = "ringPulse").animateFloat(
        0.4f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(700), androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "ringPulseA",
    )
    val spin by androidx.compose.animation.core.rememberInfiniteTransition(label = "ringSpin").animateFloat(
        0f, 360f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1100, easing = androidx.compose.animation.core.LinearEasing)),
        label = "ringSpinA",
    )
    val ringColor = when {
        failedNow -> cs.error
        upToDate && release == null && p == null -> cs.tertiary
        else -> cs.primary
    }
    val track = cs.surfaceContainerHighest
    val busyPulse = installing || verifying

    Surface(shape = RoundedCornerShape(32.dp), color = cs.surfaceContainerHigh, modifier = modifier) {
        Column(
            Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize().padding(9.dp)) {
                    val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 18.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    )
                    drawArc(track, 0f, 360f, false, style = stroke)
                    if (checking && p == null && release == null) {
                        // Asking GitHub: a short arc going round
                        drawArc(ringColor, spin - 90f, 70f, false, style = stroke)
                    } else if (fill > 0f) {
                        drawArc(
                            ringColor.copy(alpha = if (busyPulse) pulse else 1f),
                            -90f, 360f * fill, false, style = stroke,
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val version = release?.version.orEmpty()
                    when {
                        failedNow -> {
                            Icon(Icons.Rounded.ErrorOutline, null, Modifier.size(44.dp), tint = cs.error)
                            Text(stringResource(R.string.update_failed_title), style = MaterialTheme.typography.titleSmall, fontWeight = bold,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.widthIn(max = 140.dp))
                        }
                        downloading -> {
                            Text("${(p!! * 100).toInt()}%", fontSize = 48.sp, fontWeight = heavy, color = cs.primary)
                            Text(version, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                        }
                        p != null -> Text(
                            stringResource(if (installing) R.string.update_installing_v else R.string.update_verifying_v, version),
                            style = MaterialTheme.typography.titleMedium, fontWeight = bold,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.widthIn(max = 140.dp),
                        )
                        release != null -> {
                            Text(stringResource(R.string.update_ring_new), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                            Text(version, fontSize = 38.sp, fontWeight = heavy)
                        }
                        checking -> Text(stringResource(R.string.update_checking), style = MaterialTheme.typography.titleMedium, fontWeight = bold)
                        else -> {
                            if (upToDate) Icon(Icons.Rounded.CheckCircle, null, Modifier.size(30.dp), tint = cs.tertiary)
                            Text(com.nisredvoznje.app.BuildConfig.VERSION_NAME, fontSize = 38.sp, fontWeight = heavy)
                        }
                    }
                }
            }

            // One line under the ring
            val line: String? = when {
                failedNow -> stringResource(err!!)
                downloading -> {
                    val size = release?.let { Updater.downloadSize(it) } ?: 0L
                    val left = rememberSecondsLeft(p!!)?.let {
                        if (it < 60) stringResource(R.string.update_secs_left, it.coerceAtLeast(1)) else stringResource(R.string.update_mins_left, (it + 59) / 60)
                    }
                    val of = if (size > 0) stringResource(
                        R.string.update_size_of,
                        android.text.format.Formatter.formatShortFileSize(context, (size * p).toLong()),
                        android.text.format.Formatter.formatShortFileSize(context, size),
                    ) else null
                    listOfNotNull(of, left).joinToString(" · ").takeIf { it.isNotEmpty() }
                }
                p != null -> null
                release != null -> Updater.downloadSize(release).takeIf { it > 0 }?.let { android.text.format.Formatter.formatShortFileSize(context, it) }
                upToDate -> stringResource(R.string.update_newest)
                else -> null
            }
            line?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }

            val big = Modifier.fillMaxWidth().heightIn(min = 60.dp)
            when {
                failedNow -> Button(
                    onClick = { if (release != null) Updater.start(context, release) else { Updater.error.value = null; onCheck() } },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = cs.onError),
                    modifier = big,
                ) { Text(stringResource(R.string.update_try_again), style = MaterialTheme.typography.titleMedium, fontWeight = bold) }
                downloading -> OutlinedButton(onClick = { Updater.cancel() }, modifier = big) {
                    Text(stringResource(R.string.update_cancel), style = MaterialTheme.typography.titleMedium, fontWeight = bold)
                }
                p != null -> Unit // checking / installing: nothing to tap
                release != null -> {
                    Button(onClick = { Updater.start(context, release) }, modifier = big) {
                        Icon(Icons.Rounded.SystemUpdate, null, Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.update_ring_download), style = MaterialTheme.typography.titleMedium, fontWeight = bold)
                    }
                    val notes = Updater.notes(release, LocalConfiguration.current.locales[0].language == "sr")
                    if (notes.isNotEmpty()) {
                        TextButton(onClick = { showNotes = !showNotes }) {
                            Text(stringResource(if (showNotes) R.string.update_hide_notes else R.string.update_show_notes))
                        }
                        androidx.compose.animation.AnimatedVisibility(showNotes) {
                            Text(
                                notes,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                            )
                        }
                    }
                }
                else -> OutlinedButton(onClick = onCheck, enabled = !checking, modifier = big) {
                    Text(
                        stringResource(if (upToDate) R.string.update_check_again else R.string.update_check),
                        style = MaterialTheme.typography.titleMedium, fontWeight = bold,
                    )
                }
            }
        }
    }
}

/** Settings → Updates page: checks on open and shows the ring card. */
@Composable
fun UpdateRingPill() {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val offer by Updater.offer.collectAsStateWithLifecycle()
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
    UpdateRingCard(
        offer,
        onCheck = { scope.launch { Updater.error.value = null; runCheck(quiet = false) } },
        checking = busy,
        upToDate = upToDate,
        modifier = Modifier.fillMaxWidth(),
    )
}
