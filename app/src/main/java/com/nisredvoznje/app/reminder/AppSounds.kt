package com.nisredvoznje.app.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import com.nisredvoznje.app.R

/**
 * The app's own notification sounds and vibration patterns (Settings → Sound and vibration).
 *
 * Android fixes a channel's sound and vibration once it is made, so each choice gets its own channel id:
 * "<base>~<kind>~<flags>". The plain <base> id is the old channel (phone's sound, phone's vibration), used when
 * both switches are off, so nothing changes for people who keep them off. Unused variants are deleted.
 */
object AppSounds {
    /** What a notification is about: its sound and its vibration. */
    enum class Kind(val key: String, val raw: Int?, val pattern: LongArray) {
        /** Time to walk to the stop (and the early heads-up): two soft rising notes, two buzzes. */
        WALK("walk", R.raw.sound_walk, longArrayOf(0, 180, 120, 180)),
        /** The bus is almost here: three quick notes, three buzzes. */
        BUS("bus", R.raw.sound_bus, longArrayOf(0, 120, 80, 120, 80, 120)),
        /** Departure reminder: one clear chime, one long buzz. */
        REMINDER("reminder", R.raw.sound_reminder, longArrayOf(0, 400)),
        /** News, updates, timetable changes, source problems: a quiet tick (or nothing), one tiny buzz. */
        INFO("info", R.raw.sound_tick, longArrayOf(0, 40)),
        /** An update finished downloading (played in the app, just before it installs): two sparkly notes up. */
        DOWNLOADED("downloaded", R.raw.sound_downloaded, longArrayOf(0, 60, 60, 60)),
        /** The app updated itself ("Updated to …" notice): a small happy jingle. */
        UPDATED("updated", R.raw.sound_updated, longArrayOf(0, 60, 60, 60, 60, 200)),
    }

    private fun prefs(c: Context) = c.getSharedPreferences("sounds", Context.MODE_PRIVATE)
    /** The app's own sounds (off = the phone's notification sound, as before). */
    fun appSounds(c: Context) = prefs(c).getBoolean("app", true)
    fun setAppSounds(c: Context, on: Boolean) = prefs(c).edit().putBoolean("app", on).apply()
    /** With app sounds: a quiet tick for news and updates (off = no sound for them). */
    fun infoTick(c: Context) = prefs(c).getBoolean("tick", true)
    fun setInfoTick(c: Context, on: Boolean) = prefs(c).edit().putBoolean("tick", on).apply()
    /** A different vibration for each kind (off = the phone's normal vibration). */
    fun patterns(c: Context) = prefs(c).getBoolean("vib", true)
    fun setPatterns(c: Context, on: Boolean) = prefs(c).edit().putBoolean("vib", on).apply()

    fun uri(c: Context, raw: Int): Uri = Uri.parse("android.resource://${c.packageName}/$raw")

    /**
     * Makes (if needed) the channel for [kind] under [base] with the current choices and returns its id.
     * [strongPattern]: Accessibility → strong vibration, which wins over the pattern.
     */
    fun channel(
        c: Context, base: String, name: String, importance: Int, kind: Kind, strongPattern: LongArray? = null,
    ): String {
        val nm = c.getSystemService(NotificationManager::class.java)
        val app = appSounds(c)
        val vib = patterns(c)
        val silentInfo = app && kind == Kind.INFO && !infoTick(c)
        val id = if (!app && !vib && strongPattern == null) base
            else "$base~${kind.key}~" + (if (app) (if (silentInfo) "q" else "a") else "p") + (if (vib) "v" else "") + (if (strongPattern != null) "s" else "")
        val ch = NotificationChannel(id, name, importance)
        if (app && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val raw = kind.raw
            if (silentInfo || raw == null) ch.setSound(null, null)
            else ch.setSound(
                uri(c, raw),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
        }
        when {
            strongPattern != null -> { ch.enableVibration(true); ch.vibrationPattern = strongPattern }
            vib -> { ch.enableVibration(true); ch.vibrationPattern = kind.pattern }
        }
        runCatching { nm.createNotificationChannel(ch) }
        // Tidy up: the other variants of this kind (and the old plain channel) are not used any more
        runCatching {
            nm.notificationChannels.map { it.id }
                .filter { it != id && (it.startsWith("$base~${kind.key}~") || (id != base && it == base) || (id == base && it.startsWith("$base~"))) }
                .forEach { nm.deleteNotificationChannel(it) }
        }
        return id
    }

    /**
     * In the app: plays [kind]'s sound if app sounds are on and it isn't quiet hours (or the phone's Do Not Disturb).
     * Returns how long it lasts (ms), 0 if nothing plays.
     */
    fun playIfOn(c: Context, kind: Kind): Long {
        if (!appSounds(c)) return 0
        if (runCatching { com.nisredvoznje.app.data.QuietHours.now(c) }.getOrDefault(false)) return 0
        preview(c, kind, buzz = false)
        return 700
    }

    /** Plays [kind]'s sound and buzzes its pattern once (the ▶ buttons in Settings). */
    fun preview(c: Context, kind: Kind, buzz: Boolean = true) {
        kind.raw?.let { raw ->
            runCatching {
                val p = android.media.MediaPlayer()
                p.setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                p.setDataSource(c, uri(c, raw))
                p.setOnCompletionListener { it.release() }
                p.setOnPreparedListener { it.start() }
                p.prepareAsync()
            }
        }
        if (buzz && patterns(c)) runCatching {
            val v = if (Build.VERSION.SDK_INT >= 31) c.getSystemService(android.os.VibratorManager::class.java).defaultVibrator
            else @Suppress("DEPRECATION") c.getSystemService(android.os.Vibrator::class.java)
            v.vibrate(android.os.VibrationEffect.createWaveform(kind.pattern, -1))
        }
    }
}
