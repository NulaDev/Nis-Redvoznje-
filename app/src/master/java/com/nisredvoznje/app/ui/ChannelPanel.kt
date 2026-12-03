package com.nisredvoznje.app.ui

import androidx.compose.foundation.layout.*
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

/** Starts the "approve" job on GitHub; the job itself makes the release public. Returns the HTTP code. */
private suspend fun startApproval(token: String, tag: String): Int = withContext(Dispatchers.IO) {
    val body = """{"ref":"main","inputs":{"tag":"$tag"}}""".toRequestBody("application/json".toMediaType())
    val request = Request.Builder()
        .url(Updater.REPO_API + "/actions/workflows/approve.yml/dispatches")
        .header("Accept", "application/vnd.github+json")
        .header("Authorization", "Bearer $token")
        .post(body)
        .build()
    Http.client.newCall(request).execute().use { it.code }
}

/** Master: approve the version you're running, so the public app offers it to everyone. */
@Composable
fun ChannelPanel() {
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

    Text(stringResource(R.string.approve_public, public?.version ?: "…"))
    Text(stringResource(R.string.approve_mine, mine))
    Text(stringResource(R.string.approve_newest, newest?.version ?: "…"))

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
        TextButton(onClick = { ApprovalKey.clear(context); hasToken = false }) { Text(stringResource(R.string.approve_remove_token)) }
    }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    message?.let { Text(it) }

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
