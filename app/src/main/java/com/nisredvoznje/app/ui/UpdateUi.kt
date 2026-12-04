package com.nisredvoznje.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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

/** "Version X is available": what's new, Update / Later. */
@Composable
fun UpdateOffer() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { Updater.checkOnOpen(context) }
    val release = Updater.offer.collectAsStateWithLifecycle().value ?: return
    var progress by remember(release) { mutableStateOf<Float?>(null) }
    var message by remember(release) { mutableStateOf<Int?>(null) }
    // The installer said no (after the download): show it here
    val failed by Updater.installFailed.collectAsState()
    LaunchedEffect(failed) { if (failed) message = R.string.update_failed }
    val notes = Updater.notes(release, LocalConfiguration.current.locales[0].language == "sr")
    AlertDialog(
        onDismissRequest = { if (progress == null) Updater.offer.value = null },
        title = { Text(stringResource(R.string.update_title, release.version)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (notes.isNotEmpty()) Text(notes)
                progress?.let { p -> LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth()) }
                message?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.primary) }
            }
        },
        confirmButton = {
            Button(
                enabled = progress == null,
                onClick = {
                    if (!Updater.mayInstall(context)) {
                        message = R.string.update_allow
                        Updater.askPermission(context)
                    } else scope.launch {
                        message = null
                        progress = 0f
                        try {
                            Updater.install(context, Updater.download(context, release) { progress = it }, release.version)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            message = R.string.update_failed
                        }
                        progress = null
                    }
                },
            ) { Text(stringResource(R.string.update_now)) }
        },
        dismissButton = {
            TextButton(enabled = progress == null, onClick = { Updater.offer.value = null }) {
                Text(stringResource(R.string.update_later))
            }
        },
    )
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
