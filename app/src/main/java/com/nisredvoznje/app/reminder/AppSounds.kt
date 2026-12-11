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
 * Each kind of notice has its own sound (the app's, the phone's, or none) and vibration (a pattern, the phone's,
 * or none), chosen per kind in Settings → Sound and vibration.
 */
object AppSounds {
    /** Which sound a kind of notice makes. */
    enum class Sound(val key: String) { APP("app"), PHONE("phone"), NONE("none") }

    /** How a kind of notice vibrates: one of the app's patterns, the phone's own vibration, or none. */
    enum class Buzz(val key: String, val pattern: LongArray?) {
        TWO_SHORT("two", longArrayOf(0, 180, 120, 180)),
        THREE_SHORT("three", longArrayOf(0, 120, 80, 120, 80, 120)),
        ONE_LONG("long", longArrayOf(0, 400)),
        ONE_TINY("tiny", longArrayOf(0, 40)),
        PHONE("phone", null),
        NONE("none", null),
    }

    /** What a notification is about: its app sound and its usual vibration. */
    enum class Kind(val key: String, val raw: Int, val buzz: Buzz) {
        /** Time to walk to the stop (and the early heads-up): two soft rising notes. */
        WALK("walk", R.raw.sound_walk, Buzz.TWO_SHORT),
        /** The bus is almost here: three quick notes. */
        BUS("bus", R.raw.sound_bus, Buzz.THREE_SHORT),
        /** Departure reminder: one clear chime. */
        REMINDER("reminder", R.raw.sound_reminder, Buzz.ONE_LONG),
        /** News, updates, timetable changes, source problems: a quiet tick. */
        INFO("info", R.raw.sound_tick, Buzz.ONE_TINY),
        /** An update finished downloading (played in the app, just before it installs): two sparkly notes up. */
        DOWNLOADED("downloaded", R.raw.sound_downloaded, Buzz.ONE_TINY),
        /** The app updated itself ("Updated to …" notice): a small happy jingle. */
        UPDATED("updated", R.raw.sound_updated, Buzz.TWO_SHORT),
    }

    private fun prefs(c: Context) = c.getSharedPreferences("sounds", Context.MODE_PRIVATE)

    /** The sound for [kind]. Without a choice yet: from the old switches (4.1–4.2), else the app's sound. */
    fun sound(c: Context, kind: Kind): Sound {
        val p = prefs(c)
        p.getString("sound_${kind.key}", null)?.let { k -> Sound.entries.firstOrNull { it.key == k }?.let { return it } }
        return when {
            !p.getBoolean("app", true) -> Sound.PHONE
            kind == Kind.INFO && !p.getBoolean("tick", true) -> Sound.NONE
            else -> Sound.APP
        }
    }
    fun setSound(c: Context, kind: Kind, v: Sound) = prefs(c).edit().putString("sound_${kind.key}", v.key).apply()

    /** The vibration for [kind]. Without a choice yet: the old switch (4.1–4.2), else the kind's own pattern. */
    fun buzz(c: Context, kind: Kind): Buzz {
        val p = prefs(c)
        p.getString("buzz_${kind.key}", null)?.let { k -> Buzz.entries.firstOrNull { it.key == k }?.let { return it } }
        return if (!p.getBoolean("vib", true)) Buzz.PHONE else kind.buzz
    }
    fun setBuzz(c: Context, kind: Kind, v: Buzz) = prefs(c).edit().putString("buzz_${kind.key}", v.key).apply()

    fun uri(c: Context, raw: Int): Uri = Uri.parse("android.resource://${c.packageName}/$raw")

    private val attrs: AudioAttributes get() = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    /**
     * Makes (if needed) the channel for [kind] under [base] with the current choices and returns its id.
     * Android fixes a channel's sound and vibration once made, so each choice has its own id
     * "<base>~<kind>~s<sound>b<buzz>"; phone's sound + phone's vibration keeps the old plain <base> channel.
     * [strongPattern]: Accessibility → strong vibration, which wins over the choice.
     */
    fun channel(
        c: Context, base: String, name: String, importance: Int, kind: Kind, strongPattern: LongArray? = null,
    ): String {
        val nm = c.getSystemService(NotificationManager::class.java)
        val sound = sound(c, kind)
        val buzz = buzz(c, kind)
        val id = if (sound == Sound.PHONE && buzz == Buzz.PHONE && strongPattern == null) base
            else "$base~${kind.key}~s${sound.key}b${buzz.key}" + (if (strongPattern != null) "s" else "")
        val ch = NotificationChannel(id, name, importance)
        when (sound) {
            Sound.APP -> ch.setSound(uri(c, kind.raw), attrs)
            Sound.NONE -> ch.setSound(null, null)
            Sound.PHONE -> Unit
        }
        val pattern = strongPattern ?: buzz.pattern
        when {
            pattern != null -> { ch.enableVibration(true); ch.vibrationPattern = pattern }
            buzz == Buzz.NONE -> ch.enableVibration(false)
        }
        runCatching { nm.createNotificationChannel(ch) }
        // Tidy up: other variants of this kind (and the old plain channel) are not used any more
        runCatching {
            nm.notificationChannels.map { it.id }
                .filter { it != id && (it.startsWith("$base~${kind.key}~") || (id != base && it == base) || (id == base && it.startsWith("$base~"))) }
                .forEach { nm.deleteNotificationChannel(it) }
        }
        return id
    }

    /**
     * In the app: plays [kind]'s sound if it is set to the app's sound and it isn't quiet hours.
     * Returns how long to wait for it (ms), 0 if nothing plays.
     */
    fun playIfOn(c: Context, kind: Kind): Long {
        if (sound(c, kind) != Sound.APP) return 0
        if (runCatching { com.nisredvoznje.app.data.QuietHours.now(c) }.getOrDefault(false)) return 0
        play(c, uri(c, kind.raw))
        return 700
    }

    /** The ▶ button in Settings: [kind]'s chosen sound and vibration, once. */
    fun preview(c: Context, kind: Kind) {
        when (sound(c, kind)) {
            Sound.APP -> play(c, uri(c, kind.raw))
            Sound.PHONE -> android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)?.let { play(c, it) }
            Sound.NONE -> Unit
        }
        buzz(c, kind).pattern?.let { pattern ->
            runCatching {
                val v = if (Build.VERSION.SDK_INT >= 31) c.getSystemService(android.os.VibratorManager::class.java).defaultVibrator
                else @Suppress("DEPRECATION") c.getSystemService(android.os.Vibrator::class.java)
                v.vibrate(android.os.VibrationEffect.createWaveform(pattern, -1))
            }
        }
    }

    private fun play(c: Context, uri: Uri) {
        runCatching {
            val p = android.media.MediaPlayer()
            p.setAudioAttributes(attrs)
            p.setDataSource(c, uri)
            p.setOnCompletionListener { it.release() }
            p.setOnPreparedListener { it.start() }
            p.prepareAsync()
        }
    }
}
