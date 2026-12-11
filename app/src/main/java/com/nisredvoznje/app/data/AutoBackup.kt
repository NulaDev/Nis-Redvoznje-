package com.nisredvoznje.app.data

import android.content.Context
import androidx.core.content.edit
import com.nisredvoznje.app.BuildConfig
import java.io.File

/**
 * A copy of your settings is saved by itself before every update (Settings → Your data → Restore settings),
 * so if an update messes something up you can go back. Only the last [KEEP] are kept, a few KB each,
 * in the app's own storage (gone when the app is uninstalled).
 *
 * Made in two places: just before the app hands the new version to Android ([save] from Updater),
 * and on the first start of a new version ([onAppStart]), for updates that came another way.
 */
object AutoBackup {
    const val KEEP = 3

    /** One saved copy: made before updating to [version], at [at] (real clock, ms). */
    class Copy(val file: File, val version: String, val at: Long)

    private fun dir(context: Context) = File(context.filesDir, "settings_backups").apply { mkdirs() }

    /** Newest first. File name: "<time>_<version>.json". */
    fun list(context: Context): List<Copy> =
        (dir(context).listFiles { f -> f.name.endsWith(".json") } ?: emptyArray())
            .mapNotNull { f ->
                val name = f.name.removeSuffix(".json")
                val at = name.substringBefore('_').toLongOrNull() ?: return@mapNotNull null
                Copy(f, name.substringAfter('_', ""), at)
            }
            .sortedByDescending { it.at }

    /** Saves a copy made before updating to [beforeVersion] (once per version), then keeps only the newest [KEEP]. */
    fun save(context: Context, beforeVersion: String) {
        runCatching {
            if (list(context).firstOrNull()?.version == beforeVersion) return
            val at = System.currentTimeMillis()
            val tmp = File(dir(context), "$at.tmp")
            tmp.writeText(Backup.toJson(context))
            tmp.renameTo(File(dir(context), "${at}_$beforeVersion.json"))
            list(context).drop(KEEP).forEach { it.file.delete() }
        }
    }

    /** Puts the settings of [copy] back. False if the copy can't be read. The app must restart after it. */
    fun restore(context: Context, copy: Copy): Boolean =
        runCatching { Backup.restoreText(context, copy.file.readText()) }.getOrDefault(false)

    /**
     * First thing when the app starts: if this is a new version (and not a fresh install), save a copy of the
     * settings as they were, before the new version's code has changed anything.
     */
    fun onAppStart(context: Context) {
        runCatching {
            val sp = context.getSharedPreferences("settings_backup_state", Context.MODE_PRIVATE)
            val now = BuildConfig.VERSION_CODE
            if (sp.getInt("code", -1) == now) return
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            val freshInstall = info.firstInstallTime == info.lastUpdateTime
            if (!freshInstall) save(context, BuildConfig.VERSION_NAME)
            sp.edit { putInt("code", now) }
        }
    }
}
