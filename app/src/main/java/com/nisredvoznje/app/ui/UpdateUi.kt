package com.nisredvoznje.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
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
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { Updater.checkOnOpen(context) }
    val release = Updater.offer.collectAsStateWithLifecycle().value
    androidx.compose.animation.AnimatedVisibility(
        visible = release != null,
        // Opens up in place above the search bar, pushing the screen down
        enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
        exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut(),
        modifier = modifier,
    ) {
        val r = release ?: return@AnimatedVisibility
        val progress by Updater.progress.collectAsStateWithLifecycle()
        var message by remember(r) { mutableStateOf<Int?>(null) }
        var showNotes by remember(r) { mutableStateOf(false) }
        // The installer said no (after the download): show it here
        val failed by Updater.installFailed.collectAsState()
        LaunchedEffect(failed) { if (failed) message = R.string.update_failed }
        val notes = Updater.notes(r, LocalConfiguration.current.locales[0].language == "sr")
        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            // A colored border, so it stands out from the cards in the list
            border = androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
        ) {
            Column(Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.SystemUpdate,
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 12.dp).size(26.dp),
                    )
                    Column(
                        Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
                            .clickable(enabled = notes.isNotEmpty()) { showNotes = !showNotes }.padding(vertical = 6.dp),
                    ) {
                        Text(
                            stringResource(R.string.update_title, r.version),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        )
                        val sub = when {
                            progress == Updater.INSTALLING -> stringResource(R.string.update_installing)
                            progress != null -> stringResource(R.string.update_downloading, ((progress ?: 0f) * 100).toInt())
                            message != null -> stringResource(message!!)
                            notes.isNotEmpty() -> stringResource(if (showNotes) R.string.update_hide_notes else R.string.update_show_notes)
                            else -> null
                        }
                        sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 2) }
                    }
                    FilledTonalButton(
                        enabled = progress == null,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier.heightIn(min = 34.dp),
                        onClick = { scope.launch { message = Updater.update(context, r) } },
                    ) { Text(stringResource(R.string.update_now), style = MaterialTheme.typography.labelLarge) }
                    IconButton(enabled = progress == null, onClick = { Updater.offer.value = null }) {
                        Icon(androidx.compose.material.icons.Icons.Rounded.Close, stringResource(R.string.update_later))
                    }
                }
                progress?.let { p ->
                    if (p == Updater.INSTALLING) LinearProgressIndicator(Modifier.fillMaxWidth().padding(end = 12.dp, bottom = 6.dp))
                    else LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth().padding(end = 12.dp, bottom = 6.dp))
                }
                androidx.compose.animation.AnimatedVisibility(showNotes && notes.isNotEmpty()) {
                    Text(
                        notes,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState()).padding(end = 12.dp, bottom = 8.dp),
                    )
                }
            }
        }
    }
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

/** The "Check for updates" pill; [showInstalled] adds the version line under it (Master shows versions elsewhere). */
@Composable
fun UpdateCheckPill(showInstalled: Boolean = true) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<Int?>(null) }
    // One pill: "Check for updates" → "Update to X" → it fills up while downloading, then "Installing…"
    val offer by Updater.offer.collectAsStateWithLifecycle()
    val progress by Updater.progress.collectAsStateWithLifecycle()
    // null = not checked yet, true = this is the newest version, false = a new version is offered
    var upToDate by remember { mutableStateOf<Boolean?>(null) }
    suspend fun runCheck(quiet: Boolean) {
        busy = true
        try {
            val found = Updater.check()
            if (found != null) Updater.offer.value = found
            upToDate = found == null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!quiet) message = R.string.update_check_failed
        }
        busy = false
    }
    // Check once when the page opens, so the pill's color tells right away
    LaunchedEffect(Unit) { if (Updater.offer.value == null && Updater.progress.value == null) runCheck(quiet = true) }
    val shown by androidx.compose.animation.core.animateFloatAsState(
        (progress ?: 0f).coerceAtMost(1f), label = "updateFill",
    )
    val cs = MaterialTheme.colorScheme
    val hasUpdate = offer != null && progress == null
    val newest = offer == null && upToDate == true && progress == null && !busy
    // Update ready: strong primary color. Newest version: calm tertiary color. Otherwise: plain.
    val bg by androidx.compose.animation.animateColorAsState(
        when { hasUpdate -> cs.primary; newest -> cs.tertiaryContainer; else -> cs.surfaceContainerHigh }, label = "updateBg",
    )
    val fg by androidx.compose.animation.animateColorAsState(
        when { progress != null -> cs.onPrimaryContainer; hasUpdate -> cs.onPrimary; newest -> cs.onTertiaryContainer; else -> cs.primary },
        label = "updateFg",
    )
    val edge by androidx.compose.animation.animateColorAsState(
        when { hasUpdate -> cs.primary; newest -> cs.tertiary; else -> cs.outline }, label = "updateEdge",
    )
    val shape = androidx.compose.foundation.shape.CircleShape
    Box(
        // Exact height, so the download fill inside can use all of it: 48 dp, more only for bigger text
        Modifier.fillMaxWidth().height(
            48.dp + (with(androidx.compose.ui.platform.LocalDensity.current) { MaterialTheme.typography.labelLarge.lineHeight.toDp() } - 20.dp)
                .coerceAtLeast(0.dp),
        ).clip(shape)
            .background(bg)
            .border(1.dp, edge, shape)
            .clickable(enabled = !busy && progress == null) {
                scope.launch {
                    message = null
                    val r = offer
                    if (r != null) {
                        message = Updater.update(context, r)
                        return@launch
                    }
                    runCheck(quiet = false)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // The filled part: how much is downloaded (all of it while installing)
        if (progress != null) Box(
            Modifier.align(Alignment.CenterStart).fillMaxHeight()
                .fillMaxWidth(if (progress == Updater.INSTALLING) 1f else shown)
                .background(cs.primaryContainer),
        )
        Text(
            when {
                progress == Updater.INSTALLING -> stringResource(R.string.update_installing)
                progress != null -> stringResource(R.string.update_downloading, ((progress ?: 0f) * 100).toInt())
                busy -> stringResource(R.string.update_checking)
                offer != null -> stringResource(R.string.update_to, offer!!.version)
                else -> stringResource(R.string.update_check)
            },
            style = MaterialTheme.typography.labelLarge,
            color = fg,
        )
    }
    // Under the pill: which version is installed, and the new one if there is one
    val installed = com.nisredvoznje.app.BuildConfig.VERSION_NAME
    if (showInstalled) Text(
        when {
            offer != null -> stringResource(R.string.update_installed_new, installed, offer!!.version)
            newest -> stringResource(R.string.update_installed_latest, installed)
            else -> stringResource(R.string.update_installed, installed)
        },
        style = MaterialTheme.typography.bodySmall,
        color = cs.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth(),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
    message?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium) }
}
