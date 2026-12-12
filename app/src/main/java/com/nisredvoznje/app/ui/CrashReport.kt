package com.nisredvoznje.app.ui

import android.content.ClipData
import android.content.Intent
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
import kotlinx.coroutines.launch

/**
 * Public app: if it closed because of an error last time, ask once whether to send a report.
 * Nothing is sent without a tap: "Send report" saves the report and opens the share menu (any app);
 * "Copy" puts it on the clipboard (to send any other way). Either way the saved crash is then forgotten.
 * (Master has its own "Send log" in Settings → Advanced → Testing.)
 */
@Composable
fun CrashReportOffer() {
    if (HAS_MASTER_TOOLS) return
    val context = LocalContext.current
    var crash by remember { mutableStateOf(CrashLog.read(context)?.takeIf { !CrashLog.offered(context) }) }
    // Outside the popup, so sharing goes on after the popup closes
    val scope = androidx.compose.runtime.rememberCoroutineScope()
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
                // Saves the report and opens an email to the developer (or the share menu if there's no email app)
                scope.launch { shareProblemReport(context, c) }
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

/** The report as plain text: version, phone, the last crash (if any) and the app's recent warnings. */
private suspend fun buildProblemReport(context: android.content.Context, crash: String?): String {
    val log = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { CrashLog.recentLog() }
    return buildString {
        append("Nis Redvoznje ${BuildConfig.VERSION_NAME} · Android ${Build.VERSION.RELEASE} · ${Build.MANUFACTURER} ${Build.MODEL}\n")
        append(java.time.LocalDateTime.now().withNano(0).toString().replace('T', ' ')).append("\n\n")
        append("What happened?\n\n\n")
        crash?.let { append("--- Last crash ---\n${it.take(6000)}\n\n") }
        if (log.isNotBlank()) append("--- Recent warnings ---\n${log.takeLast(6000)}\n")
    }
}

/**
 * Saves the report as a .txt file: in the app (for sharing) and a copy in Downloads (Android 10+),
 * then opens Android's share menu (email, Viber, WhatsApp, Drive …) with the file and its text.
 * No account needed; nothing is sent until the person picks an app and sends it there.
 */
/** Where bug reports go (the developer's email). */
const val DEV_EMAIL = "nis.dev.studio@gmail.com"

/**
 * Saves the report and sends it: [byEmail] opens an email app with the developer's address, subject, text and the
 * report file already filled in (if there's no email app, the share menu opens instead); otherwise the share menu
 * (Viber, WhatsApp …), still with the address ready in case an email app is picked.
 */
suspend fun shareProblemReport(context: android.content.Context, crash: String? = CrashLog.read(context), byEmail: Boolean = true) {
    val text = buildProblemReport(context, crash)
    val name = "NisRedvoznje-report-${BuildConfig.VERSION_NAME}-" +
        java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")) + ".txt"
    val saved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        // In the app's own folder: what the share menu hands to the other app
        val dir = java.io.File(context.cacheDir, "reports").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() } // only the newest one is kept
        val file = java.io.File(dir, name).apply { writeText(text) }
        // A copy in Downloads, so it can be found later in Files (older Android: only the shared copy)
        val inDownloads = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && runCatching {
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
            }
            val r = context.contentResolver
            val uri = r.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)!!
            r.openOutputStream(uri)!!.use { it.write(text.toByteArray()) }
        }.isSuccess
        file to inDownloads
    }
    val (file, inDownloads) = saved
    if (inDownloads) android.widget.Toast.makeText(context, R.string.report_saved, android.widget.Toast.LENGTH_SHORT).show()
    val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".updates", file)
    val send = Intent(Intent.ACTION_SEND).setType("text/plain")
        .putExtra(Intent.EXTRA_EMAIL, arrayOf(DEV_EMAIL))
        .putExtra(Intent.EXTRA_SUBJECT, (if (crash != null) "Crash in " else "Problem in ") + "Nis Redvoznje " + BuildConfig.VERSION_NAME)
        .putExtra(Intent.EXTRA_TEXT, text)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(name, uri)
    // Email: straight into the phone's email app (Gmail, Outlook, Samsung Email …) with the address, subject, report text
    // and the file filled in, so people only tap Send. Several email apps and none set as default: a list of only those.
    val opened = (byEmail && openInEmailApp(context, send)) || runCatching {
        context.startActivity(Intent.createChooser(send, context.getString(R.string.report_title)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
    if (opened && crash != null) CrashLog.clear(context)
}


/** Opens [send] in the default email app (or a list of only email apps). False if the phone has no email app. */
private fun openInEmailApp(context: android.content.Context, send: Intent): Boolean = runCatching {
    val pm = context.packageManager
    val mailto = Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:"))
    @Suppress("DEPRECATION")
    val apps = pm.queryIntentActivities(mailto, 0).map { it.activityInfo.packageName }.distinct()
    if (apps.isEmpty()) return false
    @Suppress("DEPRECATION")
    val default = pm.resolveActivity(mailto, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
        ?.activityInfo?.packageName?.takeIf { it in apps }
    val pkg = default ?: apps.singleOrNull()
    if (pkg != null) {
        context.startActivity(Intent(send).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } else {
        val targets = apps.map { Intent(send).setPackage(it) }
        val chooser = Intent.createChooser(targets.first(), context.getString(R.string.report_title))
            .putExtra(Intent.EXTRA_INITIAL_INTENTS, targets.drop(1).toTypedArray())
        context.startActivity(chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
    true
}.getOrDefault(false)
