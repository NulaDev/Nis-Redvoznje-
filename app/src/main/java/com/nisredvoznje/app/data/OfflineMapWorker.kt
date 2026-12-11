package com.nisredvoznje.app.data

import android.content.Context
import androidx.core.content.edit
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

/**
 * Downloads the offline map of Niš by itself (asked in the first-time setup, changed in Settings → Advanced):
 * "wifi" = only on Wi-Fi (or another network that isn't counted), "any" = also on mobile data, "off" = never.
 * Android runs it when the network rule is met; if the rule stops being met (Wi-Fi lost), the download
 * pauses and carries on later from where it stopped.
 */
class OfflineMapWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        if (OfflineMapAuto.mode(ctx) == OfflineMapAuto.OFF) return Result.success()
        // Already on the phone?
        withContext(Dispatchers.Main) { OfflineMap.refresh(ctx) }
        if (withTimeoutOrNull(10_000) { OfflineMap.progress.first { it != null } } == 1f) return Result.success()
        return try {
            withContext(Dispatchers.Main) { OfflineMap.download(ctx) } // MapLibre wants the main thread
            val ok = withTimeoutOrNull(TimeUnit.MINUTES.toMillis(40)) {
                combine(OfflineMap.progress, OfflineMap.failed) { p, f -> p to f }.first { (p, f) -> f || (p != null && p >= 1f) }
            }
            if (ok != null && !ok.second) Result.success() else { withContext(Dispatchers.Main) { OfflineMap.pause(ctx) }; Result.retry() }
        } catch (e: kotlinx.coroutines.CancellationException) {
            // Android stopped us (Wi-Fi gone): stop downloading over mobile data; Android starts us again later
            withContext(kotlinx.coroutines.NonCancellable + Dispatchers.Main) { OfflineMap.pause(ctx) }
            throw e
        }
    }
}

object OfflineMapAuto {
    const val OFF = "off"
    const val WIFI = "wifi"
    const val ANY = "any"
    private const val WORK = "offline_map_auto"

    private fun prefs(context: Context) = context.getSharedPreferences("offline_map", Context.MODE_PRIVATE)

    fun mode(context: Context): String = prefs(context).getString("auto", OFF) ?: OFF

    /** Saves the choice and starts (or stops) the automatic download. */
    fun set(context: Context, mode: String) {
        prefs(context).edit { putString("auto", mode) }
        schedule(context)
    }

    /** At app start too: picks up an unfinished download. */
    fun schedule(context: Context) {
        val wm = WorkManager.getInstance(context)
        val mode = mode(context)
        if (mode == OFF) { wm.cancelUniqueWork(WORK); return }
        // "Data" uses mobile data too, unless Data saver is on: then it waits for Wi-Fi like the rest of the app
        val onData = mode == ANY && !DataSaver.enabled(context)
        val rule = if (onData) "any" else "wifi"
        val request = OneTimeWorkRequestBuilder<OfflineMapWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(if (onData) NetworkType.CONNECTED else NetworkType.UNMETERED)
                    .setRequiresStorageNotLow(true)
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()
        // REPLACE when the rule changed (Wi-Fi ↔ any), otherwise leave a waiting one alone
        val changed = prefs(context).getString("scheduled", null) != rule
        wm.enqueueUniqueWork(WORK, if (changed) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, request)
        prefs(context).edit { putString("scheduled", rule) }
    }
}
