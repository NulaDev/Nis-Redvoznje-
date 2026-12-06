package com.nisredvoznje.app.data

import android.content.Context
import java.io.File

/** Keeps the last crash in a small file, so Master can send it to GitHub (Settings → Advanced → Testing). */
object CrashLog {
    private const val NAME = "last_crash.txt"

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            runCatching {
                File(app.filesDir, OFFERED).delete() // a new crash: offer to report it again
                File(app.filesDir, NAME).writeText("${java.time.LocalDateTime.now()} on ${thread.name}\n${e.stackTraceToString()}".take(20_000))
            }
            previous?.uncaughtException(thread, e)
        }
    }

    fun read(context: Context): String? = File(context.filesDir, NAME).takeIf { it.exists() }?.readText()

    fun clear(context: Context) {
        File(context.filesDir, NAME).delete()
        File(context.filesDir, OFFERED).delete()
    }

    /** The public app's popup was shown and put off: don't show it again, keep the crash for Report a problem. */
    private const val OFFERED = "last_crash_offered"
    fun offered(context: Context) = File(context.filesDir, OFFERED).exists()
    fun markOffered(context: Context) { runCatching { File(context.filesDir, OFFERED).writeText("1") } }

    /** This app's recent warnings and errors from the system log (no permission needed for our own lines). */
    fun recentLog(lines: Int = 200): String = runCatching {
        val pid = android.os.Process.myPid()
        val p = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-t", lines.toString(), "--pid=$pid", "*:W"))
        p.inputStream.bufferedReader().readText()
    }.getOrDefault("")
}
