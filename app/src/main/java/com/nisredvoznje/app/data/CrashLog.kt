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
                File(app.filesDir, NAME).writeText(
                    "${java.time.LocalDateTime.now()} on ${thread.name} · ${com.nisredvoznje.app.BuildConfig.VERSION_NAME}\n${e.stackTraceToString()}".take(20_000),
                )
            }
            previous?.uncaughtException(thread, e)
        }
        recordSystemExits(app)
    }

    /**
     * Crashes the handler above can't catch: inside native code (the map engine, MapLibre) and "not responding"
     * (ANR). Android remembers why the app last stopped; at the next start the newest such stop we haven't seen
     * yet is saved as the last crash, with what Android tells about it (for a native crash: the readable names
     * from its report, so the place in the map engine shows).
     */
    private fun recordSystemExits(app: Context) {
        if (android.os.Build.VERSION.SDK_INT < 30) return
        runCatching {
            val am = app.getSystemService(android.app.ActivityManager::class.java) ?: return
            val prefs = app.getSharedPreferences("crash_log", Context.MODE_PRIVATE)
            val seen = prefs.getLong("exit_seen", 0L)
            val exits = am.getHistoricalProcessExitReasons(app.packageName, 0, 10)
            if (exits.isEmpty()) return
            prefs.edit().putLong("exit_seen", maxOf(seen, exits.maxOf { it.timestamp })).apply()
            if (seen == 0L) return // first run with this: don't report old ones
            val exit = exits.filter {
                it.timestamp > seen && (it.reason == android.app.ApplicationExitInfo.REASON_CRASH_NATIVE ||
                    it.reason == android.app.ApplicationExitInfo.REASON_ANR)
            }.maxByOrNull { it.timestamp } ?: return
            val native = exit.reason == android.app.ApplicationExitInfo.REASON_CRASH_NATIVE
            val trace = runCatching {
                exit.traceInputStream?.use { input ->
                    val bytes = input.readBytes()
                    if (native) readableParts(bytes) else String(bytes).take(12_000)
                }
            }.getOrNull().orEmpty()
            val time = java.time.Instant.ofEpochMilli(exit.timestamp).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()
            val kind = if (native) "Native crash (map engine or a system library)" else "App not responding (ANR)"
            File(app.filesDir, NAME).writeText(
                "$time · $kind · ${com.nisredvoznje.app.BuildConfig.VERSION_NAME}\n${exit.description.orEmpty()}\n$trace".take(20_000),
            )
            File(app.filesDir, OFFERED).delete()
        }
    }

    /** A native crash report is binary; keep its readable pieces (library and function names, the signal). */
    private fun readableParts(bytes: ByteArray): String {
        val out = StringBuilder()
        val run = StringBuilder()
        for (b in bytes) {
            val c = b.toInt() and 0xFF
            if (c in 32..126) run.append(c.toChar())
            else {
                if (run.length >= 6) out.append(run).append('\n')
                run.setLength(0)
            }
            if (out.length > 12_000) break
        }
        return out.toString()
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
