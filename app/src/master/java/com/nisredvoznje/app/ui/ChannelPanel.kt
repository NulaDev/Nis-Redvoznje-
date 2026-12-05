package com.nisredvoznje.app.ui

import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.nisredvoznje.app.BuildConfig
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.Http
import com.nisredvoznje.app.update.Release
import com.nisredvoznje.app.update.Updater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

const val HAS_CHANNEL_PANEL = true

/** Starts a release job on GitHub (approve.yml or undo.yml); the job does the work. Returns the HTTP code. */
internal suspend fun startApproval(token: String, tag: String, workflow: String = "approve.yml"): Int = withContext(Dispatchers.IO) {
    val body = """{"ref":"main","inputs":{"tag":"$tag"}}""".toRequestBody("application/json".toMediaType())
    val request = Request.Builder()
        .url(Updater.REPO_API + "/actions/workflows/$workflow/dispatches")
        .header("Accept", "application/vnd.github+json")
        .header("Authorization", "Bearer $token")
        .post(body)
        .build()
    Http.client.newCall(request).execute().use { it.code }
}

/** Master: approve the version you're running, so the public app offers it to everyone. */
@Composable
fun ChannelPanel(checkButton: @Composable () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hasToken by remember { mutableStateOf(ApprovalKey.read(context) != null) }
    var input by remember { mutableStateOf("") }
    var public by remember { mutableStateOf<Release?>(null) }
    var newest by remember { mutableStateOf<Release?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val mine = BuildConfig.VERSION_NAME

    suspend fun reload() {
        try {
            public = Updater.latestPublic()
            newest = Updater.newest()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message = context.getString(R.string.update_check_failed)
        }
    }
    LaunchedEffect(Unit) { reload() }

    // One card with all three versions
    val waiting = newest?.let { n -> n.prerelease && n.version != public?.version } == true
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        VersionRow(stringResource(R.string.approve_row_mine), mine)
        VersionRow(stringResource(R.string.approve_row_public), public?.version ?: "…")
        VersionRow(stringResource(R.string.approve_row_newest), newest?.version ?: "…", waiting)
    }

    // Share the public app with friends: a direct download link of the public version
    public?.version?.let { v ->
        val link = "https://github.com/NulaDev/Nis-Redvoznje-/releases/download/v$v/NisRedvoznje-$v.apk"
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = {
                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("Nis Redvoznje", link))
                    android.widget.Toast.makeText(context, R.string.share_link_copied, android.widget.Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.ContentCopy, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.share_link_copy), maxLines = 1)
            }
            OutlinedButton(onClick = {
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(android.content.Intent.EXTRA_TEXT, context.getString(R.string.share_link_text, v, link))
                context.startActivity(android.content.Intent.createChooser(send, null))
            }) {
                Icon(Icons.Rounded.Share, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.share_link_share), maxLines = 1)
            }
        }
    }

    if (!hasToken) {
        Text(stringResource(R.string.approve_token_help), style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            label = { Text(stringResource(R.string.approve_token)) },
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            enabled = input.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                runCatching { ApprovalKey.save(context, input) }
                input = ""
                hasToken = ApprovalKey.read(context) != null
            },
        ) { Text(stringResource(R.string.save)) }
    } else {
        // Only the version installed here (the one you tried), and only if it's newer than the public one
        val p = public
        val n = newest
        val can = p != null && n != null && n.version == mine && n.prerelease && Updater.compare(mine, p.version) > 0
        Button(
            enabled = can && !busy,
            modifier = Modifier.fillMaxWidth(),
            onClick = { confirm = true },
        ) { Text(stringResource(R.string.approve_button, mine)) }
        if (p != null && n != null && !can) Text(
            stringResource(if (p.version == mine) R.string.approve_done_already else R.string.approve_not_now),
            style = MaterialTheme.typography.bodySmall,
        )
    }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    message?.let { Text(it) }
    checkButton()
    if (hasToken) TextButton(
        onClick = { ApprovalKey.clear(context); hasToken = false },
        modifier = Modifier.fillMaxWidth(),
    ) { Text(stringResource(R.string.approve_remove_token), color = MaterialTheme.colorScheme.onSurfaceVariant) }

    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.approve_button, mine)) },
        text = { Text(stringResource(R.string.approve_confirm)) },
        confirmButton = {
            Button(onClick = {
                confirm = false
                scope.launch {
                    busy = true
                    message = null
                    try {
                        val code = ApprovalKey.read(context)?.let { startApproval(it, "v$mine") } ?: 401
                        if (code in 200..299) {
                            message = context.getString(R.string.approve_started)
                            // The job takes a little while to start and finish
                            for (i in 0 until 18) {
                                delay(5_000)
                                if (runCatching { Updater.latestPublic() }.getOrNull()?.version == mine) {
                                    message = context.getString(R.string.approve_done, mine)
                                    break
                                }
                            }
                            reload()
                        } else message = context.getString(R.string.approve_failed, code)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        message = context.getString(R.string.update_check_failed)
                    }
                    busy = false
                }
            }) { Text(stringResource(R.string.approve_yes)) }
        },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

/** "Label ........ 3.28.0", with a small "waiting" tag when that version still needs approval. */
@Composable
private fun VersionRow(label: String, value: String, waiting: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (waiting) Text(
            stringResource(R.string.approve_waiting),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.padding(end = 8.dp).clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.tertiaryContainer).padding(horizontal = 8.dp, vertical = 2.dp),
        )
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}
