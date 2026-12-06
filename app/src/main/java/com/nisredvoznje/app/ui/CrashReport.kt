package com.nisredvoznje.app.ui

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nisredvoznje.app.BuildConfig
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.CrashLog

/**
 * Public app: if it closed because of an error last time, ask once whether to send a report.
 * Nothing is sent without a tap: "Send report" opens a ready GitHub report the person can read first;
 * "Copy" puts it on the clipboard (to send any other way). Either way the saved crash is then forgotten.
 * (Master has its own "Send log" in Settings → Advanced → Testing.)
 */
@Composable
fun CrashReportOffer() {
    if (HAS_MASTER_TOOLS) return
    val context = LocalContext.current
    var crash by remember { mutableStateOf(CrashLog.read(context)?.takeIf { !CrashLog.offered(context) }) }
    val c = crash ?: return
    fun done() { CrashLog.clear(context); crash = null }
    // "Not now": the popup doesn't come back, but the crash stays for Settings → Advanced → Report a problem
    fun later() { CrashLog.markOffered(context); crash = null }
    val report = remember(c) {
        "Version ${BuildConfig.VERSION_NAME} · Android ${Build.VERSION.RELEASE} · ${Build.MANUFACTURER} ${Build.MODEL}\n\n" +
            "**What were you doing?**\n\n\n**Crash**\n```\n${c.take(2500)}\n```\n"
    }
    AlertDialog(
        onDismissRequest = { later() },
        title = { Text(stringResource(R.string.crash_title)) },
        text = { Text(stringResource(R.string.crash_text)) },
        confirmButton = {
            Button(onClick = {
                val url = Uri.parse("https://github.com/NulaDev/Nis-Redvoznje-/issues/new").buildUpon()
                    .appendQueryParameter("title", "Crash in ${BuildConfig.VERSION_NAME}")
                    .appendQueryParameter("body", report)
                    .build()
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                done()
            }) { Text(stringResource(R.string.crash_send)) }
        },
        dismissButton = {
            androidx.compose.foundation.layout.Row {
                TextButton(onClick = {
                    val cm = context.getSystemService(android.content.ClipboardManager::class.java)
                    cm?.setPrimaryClip(ClipData.newPlainText("Nis Redvoznje crash", report))
                    done()
                }) { Text(stringResource(R.string.crash_copy)) }
                TextButton(onClick = { later() }) { Text(stringResource(R.string.crash_not_now)) }
            }
        },
    )
}

/**
 * Public app, Settings → Advanced → Report a problem: opens a ready GitHub bug report with the version,
 * phone model, the last crash (if any) and the app's recent warnings. Nothing is sent until the person
 * submits it on GitHub, where they can read and change it first. The saved crash is then forgotten.
 */
suspend fun sendProblemReport(context: android.content.Context) {
    val crash = CrashLog.read(context)
    val log = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { CrashLog.recentLog() }
    val body = buildString {
        append("Version ${BuildConfig.VERSION_NAME} · Android ${Build.VERSION.RELEASE} · ${Build.MANUFACTURER} ${Build.MODEL}\n\n")
        append("**What happened?**\n\n\n")
        crash?.let { append("**Last crash**\n```\n${it.take(2500)}\n```\n") }
        if (log.isNotBlank()) append("**Recent warnings**\n```\n${log.takeLast(2000)}\n```\n")
    }
    val url = Uri.parse("https://github.com/NulaDev/Nis-Redvoznje-/issues/new").buildUpon()
        .appendQueryParameter("title", (if (crash != null) "Crash in " else "Problem in ") + BuildConfig.VERSION_NAME + ": ")
        .appendQueryParameter("labels", "bug")
        .appendQueryParameter("body", body)
        .build()
    val opened = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    if (opened && crash != null) CrashLog.clear(context)
}
