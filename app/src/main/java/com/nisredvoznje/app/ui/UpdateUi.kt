package com.nisredvoznje.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
 * "Version X is available" as a small bar inside the app (above the bottom tabs), not a big window:
 * a small Update button, × for later, what's new on a tap, and the download progress in the bar.
 */
@Composable
fun UpdateBar(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { Updater.checkOnOpen(context) }
    val release = Updater.offer.collectAsStateWithLifecycle().value
    androidx.compose.animation.AnimatedVisibility(
        visible = release != null,
        enter = androidx.compose.animation.slideInVertically { it } + androidx.compose.animation.fadeIn(),
        exit = androidx.compose.animation.slideOutVertically { it } + androidx.compose.animation.fadeOut(),
        modifier = modifier,
    ) {
        val r = release ?: return@AnimatedVisibility
        var progress by remember(r) { mutableStateOf<Float?>(null) }
        var message by remember(r) { mutableStateOf<Int?>(null) }
        var showNotes by remember(r) { mutableStateOf(false) }
        // The installer said no (after the download): show it here
        val failed by Updater.installFailed.collectAsState()
        LaunchedEffect(failed) { if (failed) { message = R.string.update_failed; progress = null } }
        val notes = Updater.notes(r, LocalConfiguration.current.locales[0].language == "sr")
        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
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
                        modifier = Modifier.height(34.dp),
                        onClick = {
                            if (!Updater.mayInstall(context)) {
                                message = R.string.update_allow
                                Updater.askPermission(context)
                            } else scope.launch {
                                message = null
                                progress = 0f
                                try {
                                    Updater.install(context, Updater.download(context, r) { progress = it }, r.version)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    message = R.string.update_failed
                                    progress = null
                                }
                            }
                        },
                    ) { Text(stringResource(R.string.update_now), style = MaterialTheme.typography.labelLarge) }
                    IconButton(enabled = progress == null, onClick = { Updater.offer.value = null }) {
                        Icon(androidx.compose.material.icons.Icons.Rounded.Close, stringResource(R.string.update_later))
                    }
                }
                progress?.let { p ->
                    LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth().padding(end = 12.dp, bottom = 6.dp))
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var auto by remember { mutableStateOf(Updater.autoCheck(context)) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<Int?>(null) }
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
    OutlinedButton(
        enabled = !busy,
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            scope.launch {
                busy = true
                message = null
                try {
                    val r = Updater.check()
                    if (r != null) Updater.offer.value = r else message = R.string.update_none
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    message = R.string.update_check_failed
                }
                busy = false
            }
        },
    ) { Text(stringResource(R.string.update_check)) }
    message?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium) }
}
