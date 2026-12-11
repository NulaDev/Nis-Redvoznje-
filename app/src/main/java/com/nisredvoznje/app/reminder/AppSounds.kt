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
 * Each kind of notice has its own sound and vibration. A profile (Normal, Important only, Vibration only, Silent)
 * decides how they behave, and a switch per kind can turn one off (Settings → Sound and vibration).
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

    /** The sound profile picked with the pill in Settings: how every kind of notice behaves. */
    enum class Profile(val key: String) { NORMAL("normal"), IMPORTANT("important"), VIBRATE("vibrate"), SILENT("silent") }

    /** Kinds that still ring in "Important only": the ones about catching a bus. */
    private val important = setOf(Kind.WALK, Kind.BUS, Kind.REMINDER)

    fun profile(c: Context): Profile =
        prefs(c).getString("profile", null)?.let { k -> Profile.entries.firstOrNull { it.key == k } } ?: Profile.NORMAL
    fun setProfile(c: Context, v: Profile) = prefs(c).edit().putString("profile", v.key).apply()

    /** The switch per kind in Settings (off = no sound and no vibration for it, whatever the profile). */
    fun enabled(c: Context, kind: Kind): Boolean = prefs(c).getBoolean("on_${kind.key}", true)
    fun setEnabled(c: Context, kind: Kind, on: Boolean) = prefs(c).edit().putBoolean("on_${kind.key}", on).apply()

    /** The sound [kind] makes now: from its switch and the profile. */
    fun sound(c: Context, kind: Kind): Sound = when {
        !enabled(c, kind) -> Sound.NONE
        else -> when (profile(c)) {
            Profile.NORMAL -> Sound.APP
            Profile.IMPORTANT -> if (kind in important) Sound.APP else Sound.NONE
            Profile.VIBRATE, Profile.SILENT -> Sound.NONE
        }
    }

    /** The vibration [kind] makes now: from its switch and the profile. */
    fun buzz(c: Context, kind: Kind): Buzz = when {
        !enabled(c, kind) -> Buzz.NONE
        else -> when (profile(c)) {
            Profile.NORMAL, Profile.VIBRATE -> kind.buzz
            Profile.IMPORTANT -> if (kind in important) kind.buzz else Buzz.NONE
            Profile.SILENT -> Buzz.NONE
        }
    }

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
        val strong = strongPattern != null && buzz != Buzz.NONE
        val id = if (sound == Sound.PHONE && buzz == Buzz.PHONE && !strong) base
            else "$base~${kind.key}~s${sound.key}b${buzz.key}" + (if (strong) "s" else "")
        val ch = NotificationChannel(id, name, importance)
        when (sound) {
            Sound.APP -> ch.setSound(uri(c, kind.raw), attrs)
            Sound.NONE -> ch.setSound(null, null)
            Sound.PHONE -> Unit
        }
        val pattern = if (buzz == Buzz.NONE) null else strongPattern ?: buzz.pattern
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

    /** The ▶ button in Settings: [kind]'s sound and its vibration once, whatever the profile (to hear what it is). */
    fun preview(c: Context, kind: Kind) {
        play(c, uri(c, kind.raw))
        kind.buzz.pattern?.let { pattern ->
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
