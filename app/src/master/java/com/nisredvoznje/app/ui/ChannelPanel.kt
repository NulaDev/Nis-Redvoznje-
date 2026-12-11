package com.nisredvoznje.app.ui

import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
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

/**
 * Master: where each version is, as a path: built on GitHub → on this phone (you test it) → everyone.
 * When the version you tested is newer than the public one, the step to everyone turns purple with one
 * button to make it public. Sharing the app lives in Settings → About now.
 */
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
    var removeToken by remember { mutableStateOf(false) }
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

    val p = public
    val n = newest
    // The version tested here can go to everyone: it's the newest, still waiting, and newer than the public one
    val can = p != null && n != null && n.version == mine && n.prerelease && Updater.compare(mine, p.version) > 0
    // Something newer than the public one exists at all (purple step)
    val waiting = p != null && n != null && Updater.compare(n.version, p.version) > 0
    val cs = MaterialTheme.colorScheme

    // The path: GitHub → this phone → everyone
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        PathStep(Icons.Rounded.CloudDone, stringResource(R.string.path_github), n?.version ?: "…", Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
        PathStep(Icons.Rounded.PhoneAndroid, stringResource(R.string.path_phone), mine, Modifier.weight(1f), current = true)
        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = if (waiting) cs.tertiary else cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
        PathStep(Icons.Rounded.Groups, stringResource(R.string.path_public), p?.version ?: "…", Modifier.weight(1f), waiting = waiting)
    }

    // One line saying where things stand
    val status = when {
        message != null -> message
        p == null || n == null -> null
        !waiting -> context.getString(R.string.path_all_same, p.version)
        !can -> context.getString(R.string.path_update_first, n.version)
        else -> null
    }
    status?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant) }
    // The update ring (download / check again) comes right under the path
    checkButton()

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
    } else if (can) {
        // Only when there is something to approve (no grey button the rest of the time)
        Button(
            enabled = !busy,
            onClick = { confirm = true },
            colors = ButtonDefaults.buttonColors(containerColor = cs.tertiaryContainer, contentColor = cs.onTertiaryContainer),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Icon(Icons.Rounded.RocketLaunch, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.approve_make_public, mine), style = MaterialTheme.typography.titleSmall)
        }
    }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (hasToken) Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Key, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.path_token_saved), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        TextButton(onClick = { removeToken = true }) { Text(stringResource(R.string.approve_remove_token)) }
    }

    if (removeToken) AlertDialog(
        onDismissRequest = { removeToken = false },
        title = { Text(stringResource(R.string.approve_remove_token)) },
        text = { Text(stringResource(R.string.path_token_remove_text)) },
        confirmButton = {
            TextButton(onClick = { ApprovalKey.clear(context); hasToken = false; removeToken = false }) {
                Text(stringResource(R.string.approve_remove_token), color = cs.error)
            }
        },
        dismissButton = { TextButton(onClick = { removeToken = false }) { Text(stringResource(R.string.cancel)) } },
    )

    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.approve_make_public, mine)) },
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
                                    message = null // the path itself now shows everyone on it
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

/** One step of the path: icon, where, which version. [current] = this phone; [waiting] = the step waiting on you. */
@Composable
private fun PathStep(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    version: String,
    modifier: Modifier = Modifier,
    current: Boolean = false,
    waiting: Boolean = false,
) {
    val cs = MaterialTheme.colorScheme
    val bg = if (waiting) cs.tertiaryContainer else cs.surfaceContainerHigh
    val fg = if (waiting) cs.onTertiaryContainer else cs.onSurface
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.clip(shape).background(bg)
            .then(if (current) Modifier.border(2.dp, cs.primary, shape) else Modifier)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = if (waiting) cs.onTertiaryContainer else cs.primary, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.8f), maxLines = 1)
        Text(version, style = MaterialTheme.typography.titleSmall, color = fg, maxLines = 1)
    }
}
