package com.nisredvoznje.app.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.content.edit
import com.nisredvoznje.app.BuildConfig
import com.nisredvoznje.app.MainActivity
import com.nisredvoznje.app.R
import java.io.File

/**
 * Installs an update with Android's PackageInstaller. On Android 12+ the app asks to update itself without
 * the extra "Update this app?" question. Android allows that once this app installed the version you have:
 * the first update done this way may still ask, the ones after it don't.
 */
object SelfInstaller {
    private const val ACTION = "com.nisredvoznje.app.INSTALL_RESULT"
    private const val PREFS = "updates"
    private const val KEY_INSTALLING = "installing_version"

    /** Starts the install; the result comes to [InstallResultReceiver]. */
    fun install(context: Context, apk: File, version: String) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("update.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit(commit = true) { putString(KEY_INSTALLING, version) }
            val result = PendingIntent.getBroadcast(
                context, id,
                Intent(context, InstallResultReceiver::class.java).setAction(ACTION),
                // Mutable: Android adds the result to it
                PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0),
            )
            session.commit(result.intentSender)
        }
    }

    /** After the app replaced itself: a quiet "Updated to …" note (Android closes the app while updating). */
    internal fun onReplaced(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val version = prefs.getString(KEY_INSTALLING, null) ?: return
        prefs.edit { remove(KEY_INSTALLING) }
        if (version != BuildConfig.VERSION_NAME) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        // Its sound and vibration as chosen in Settings (no sound: a quiet notice, as before)
        val sounds = com.nisredvoznje.app.reminder.AppSounds
        val channel = sounds.channel(
            context, CHANNEL_DONE, context.getString(R.string.update_done_channel),
            if (sounds.sound(context, com.nisredvoznje.app.reminder.AppSounds.Kind.UPDATED) == com.nisredvoznje.app.reminder.AppSounds.Sound.NONE) NotificationManager.IMPORTANCE_LOW else NotificationManager.IMPORTANCE_DEFAULT,
            com.nisredvoznje.app.reminder.AppSounds.Kind.UPDATED,
        )
        val open = PendingIntent.getActivity(
            context, 7102, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification_bus)
            .setContentTitle(context.getString(R.string.update_done, version))
            .setContentText(context.getString(R.string.update_done_text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(7102, n) }
    }

    internal fun onResult(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            // Android still wants a yes (first time, or an older Android): show its question
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)?.let { confirm ->
                    runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit // the app is replaced and closed by Android
            else -> {
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { remove(KEY_INSTALLING) }
                Updater.installFailed.value = true
                Updater.progress.value = null
            }
        }
    }

    private const val CHANNEL_DONE = "app_updated"
}

/** Gets the installer's answer, and the "app was replaced" signal. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) SelfInstaller.onReplaced(context)
        else SelfInstaller.onResult(context, intent)
    }
}
