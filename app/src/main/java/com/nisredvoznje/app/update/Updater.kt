package com.nisredvoznje.app.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.edit
import com.nisredvoznje.app.BuildConfig
import com.nisredvoznje.app.data.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okhttp3.Request
import java.io.File

@Serializable
data class ReleaseAsset(
    val name: String,
    @SerialName("browser_download_url") val url: String,
    val size: Long = 0,
    /** How many times GitHub served this file. */
    @SerialName("download_count") val downloads: Int = 0,
)

@Serializable
data class Release(
    @SerialName("tag_name") val tag: String,
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<ReleaseAsset> = emptyList(),
) {
    val version: String get() = tag.removePrefix("v")
}

/**
 * Updates from GitHub releases. The public app only sees the approved ("latest") release;
 * Master also sees the ones waiting for approval (pre-releases).
 */
object Updater {
    const val REPO_API = "https://api.github.com/repos/NulaDev/Nis-Redvoznje-"
    val isMaster: Boolean get() = BuildConfig.FLAVOR == "master"

    private const val KEY_AUTO = "auto"
    internal const val KEY_LAST = "last_check"
    private const val DAY_MS = 24L * 60 * 60 * 1000
    private const val HOUR_MS = 60L * 60 * 1000

    private val json = Json { ignoreUnknownKeys = true }

    /** A newer version to offer in the window (null = none, or "Later"). */
    val offer = MutableStateFlow<Release?>(null)

    private fun prefs(context: Context) = context.getSharedPreferences("updates", Context.MODE_PRIVATE)

    fun autoCheck(context: Context) = prefs(context).getBoolean(KEY_AUTO, true)
    fun setAutoCheck(context: Context, on: Boolean) = prefs(context).edit { putBoolean(KEY_AUTO, on) }

    /** On opening the app: at most once a day (Master: once an hour). Quiet when offline. */
    suspend fun checkOnOpen(context: Context) {
        if (!autoCheck(context)) return
        val now = System.currentTimeMillis()
        val since = now - prefs(context).getLong(KEY_LAST, 0)
        if (since in 0 until (if (isMaster) HOUR_MS else DAY_MS)) return
        runCatching { check() }.onSuccess {
            prefs(context).edit { putLong(KEY_LAST, now) }
            if (it != null) offer.value = it
        }
    }

    /** The newer version for this app, or null when up to date. Throws when GitHub can't be reached. */
    suspend fun check(): Release? {
        if (BuildConfig.FLAVOR == "preview") return null // a preview is replaced by building the branch again
        val r = if (isMaster) newest() else latestPublic()
        return r?.takeIf { compare(it.version, BuildConfig.VERSION_NAME) > 0 && assetFor(it) != null }
    }

    /** What everyone gets now. */
    suspend fun latestPublic(): Release? = get("$REPO_API/releases/latest")?.let { json.decodeFromString(Release.serializer(), it) }

    /** The newest version, approved or not. */
    suspend fun newest(): Release? = get("$REPO_API/releases?per_page=20")
        ?.let { json.decodeFromString(ListSerializer(Release.serializer()), it) }
        ?.filter { !it.draft && VERSION.matches(it.version) }
        ?.maxWithOrNull { a, b -> compare(a.version, b.version) }

    /**
     * Master: how often the public app's APK of each version was downloaded from GitHub (all versions),
     * newest version first. Counts files served, not people.
     */
    suspend fun publicDownloads(): List<Pair<String, Int>> {
        val out = mutableListOf<Pair<String, Int>>()
        for (page in 1..5) {
            val list = get("$REPO_API/releases?per_page=100&page=$page")
                ?.let { json.decodeFromString(ListSerializer(Release.serializer()), it) } ?: break
            list.filter { !it.draft && VERSION.matches(it.version) }.forEach { r ->
                r.assets.firstOrNull { it.name == "NisRedvoznje-${r.version}.apk" }?.let { out += r.version to it.downloads }
            }
            if (list.size < 100) break
        }
        return out.sortedWith { a, b -> compare(b.first, a.first) }
    }

    /** Recent releases, newest version first (Master's release history). */
    suspend fun releases(): List<Release> = get("$REPO_API/releases?per_page=15")
        ?.let { json.decodeFromString(ListSerializer(Release.serializer()), it) }
        ?.filter { !it.draft && VERSION.matches(it.version) }
        ?.sortedWith { a, b -> compare(b.version, a.version) }
        .orEmpty()

    /** When the app last asked GitHub for a new version (0 = never). */
    fun lastCheck(context: Context): Long = prefs(context).getLong(KEY_LAST, 0)

    /**
     * Beta: the saved GitHub token, so GitHub's limit is the owner's own 5000 an hour instead of
     * 60 an hour shared by everyone on the same mobile network. Null in the public app.
     */
    @Volatile var tokenProvider: (() -> String?)? = null

    private suspend fun get(url: String): String? = withContext(Dispatchers.IO) {
        fun call(token: String?): okhttp3.Response {
            val b = Request.Builder().url(url).header("Accept", "application/vnd.github+json")
            if (token != null) b.header("Authorization", "Bearer $token")
            return Http.client.newCall(b.build()).execute()
        }
        val token = runCatching { tokenProvider?.invoke() }.getOrNull()
        var r = call(token)
        // A token that stopped working must not stop updates: ask again without it
        if (token != null && r.code == 401) { r.close(); r = call(null) }
        r.use {
            if (it.code == 404) return@use null
            if (!it.isSuccessful) {
                val limit = it.code == 403 || it.code == 429
                error(if (limit && it.header("x-ratelimit-remaining") == "0") "GitHub limit reached, try again later" else "HTTP ${it.code}")
            }
            it.body?.string()
        }
    }

    private val VERSION = Regex("""\d+\.\d+\.\d+""")

    internal fun compare(a: String, b: String): Int {
        val x = a.split('.').map { it.toIntOrNull() ?: 0 }
        val y = b.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val c = (x.getOrElse(i) { 0 }).compareTo(y.getOrElse(i) { 0 })
            if (c != 0) return c
        }
        return 0
    }

    /** Size of the APK this phone would download for [r] (0 = unknown). */
    fun downloadSize(r: Release): Long = assetFor(r)?.size ?: 0L

    private fun assetFor(r: Release): ReleaseAsset? {
        // Only 64-bit phones get APKs now: an old 32-bit phone isn't offered an update it can't install
        if ("arm64-v8a" !in Build.SUPPORTED_ABIS) return null
        val name = "NisRedvoznje-" + (if (isMaster) "Master-" else "") + r.version + ".apk"
        return r.assets.firstOrNull { it.name == name }
    }

    /** "What's new" in the app's language from the release text. */
    fun notes(r: Release, serbian: Boolean): String {
        val want = if (serbian) "## Šta je novo" else "## What's new"
        return r.body.orEmpty().replace("\r", "").substringAfter(want, "").substringBefore("\n## ").trim()
            .lines().joinToString("\n") { it.replaceFirst(Regex("^- "), "• ") }
    }

    /** Downloads the update and checks it's this app, newer, and signed with the same key. */
    suspend fun download(context: Context, r: Release, onVerify: () -> Unit = {}, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val asset = checkNotNull(assetFor(r))
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val file = File(dir, asset.name)
        // Downloaded before: full bar, then the check (the card shows every step, no jump to "installing")
        if (file.exists() && file.length() == asset.size) {
            onProgress(1f)
            withContext(Dispatchers.Main) { onVerify() }
            if (trusted(context, file)) return@withContext file
        }
        dir.listFiles()?.forEach { it.delete() }
        val part = File(dir, asset.name + ".part")
        Http.client.newCall(Request.Builder().url(asset.url).build()).execute().use { resp ->
            check(resp.isSuccessful) { "HTTP ${resp.code}" }
            val body = checkNotNull(resp.body)
            val total = asset.size.coerceAtLeast(1)
            body.byteStream().use { input ->
                part.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        ensureActive() // Cancel
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        onProgress((done.toFloat() / total).coerceAtMost(1f))
                    }
                }
            }
        }
        check(part.length() == asset.size) { "Incomplete download" }
        withContext(Dispatchers.Main) { onVerify() }
        check(trusted(context, part)) { "Not signed with this app's key" }
        check(part.renameTo(file))
        file
    }

    private fun trusted(context: Context, apk: File): Boolean = runCatching {
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        val flag = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val theirs = pm.getPackageArchiveInfo(apk.path, flag) ?: return false
        val mine = pm.getPackageInfo(context.packageName, flag)
        @Suppress("DEPRECATION")
        fun signers(p: android.content.pm.PackageInfo): Set<String> =
            (if (Build.VERSION.SDK_INT >= 28) p.signingInfo?.apkContentsSigners else p.signatures)
                .orEmpty().map { it.toCharsString() }.toSet()
        @Suppress("DEPRECATION")
        theirs.packageName == context.packageName && theirs.versionCode > mine.versionCode &&
            signers(theirs).isNotEmpty() && signers(theirs) == signers(mine)
    }.getOrDefault(false)

    /** May this app ask Android to install updates? (the person allows it once) */
    fun mayInstall(context: Context) = context.packageManager.canRequestPackageInstalls()

    fun askPermission(context: Context) = context.startActivity(
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + context.packageName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )

    /** The one-tap install failed (shown in the update window). */
    val installFailed = MutableStateFlow(false)

    /** While updating: 0..1 = downloading, [VERIFYING] = checking the file, [INSTALLING] = handed to Android. Null = not updating. */
    val progress = MutableStateFlow<Float?>(null)
    const val INSTALLING = 2f
    const val VERIFYING = 3f
    /** Shortest time the bar takes to fill, and how long Check and Install each stay on screen. */
    private const val SHOW_DOWNLOAD_MS = 2500L
    private const val SHOW_STEP_MS = 1200L

    /** What went wrong last time (shown red in the update card, with "Try again"); null = nothing. */
    val error = MutableStateFlow<Int?>(null)

    // The download runs here, not on a screen: it goes on when you leave the screen, and Cancel stops it
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main)
    private var job: kotlinx.coroutines.Job? = null

    /** Start updating to [r] (from the card's Update / Try again button). */
    fun start(context: Context, r: Release) {
        if (job?.isActive == true) return
        error.value = null
        job = scope.launch { update(context.applicationContext, r)?.let { error.value = it } }
    }

    /** Stop the download (Cancel). Checking and installing can't be stopped. */
    fun cancel() {
        if (progress.value.let { it != null && it <= 1f }) job?.cancel()
    }

    /**
     * Downloads and installs [r], keeping [progress] up to date for the update bar and Settings.
     * Returns a message to show, or null when it went to Android's installer.
     */
    suspend fun update(context: Context, r: Release): Int? {
        if (progress.value != null) return null // already going
        if (!mayInstall(context)) {
            askPermission(context)
            return com.nisredvoznje.app.R.string.update_allow
        }
        progress.value = 0f
        return try {
            // The bar never runs faster than SHOW_DOWNLOAD_MS from empty to full (on fast Wi-Fi the real download
            // takes under a second), so you can see it fill; on slow internet it simply follows the download.
            val started = android.os.SystemClock.elapsedRealtime()
            // Real progress in thousandths: written by the download thread, read by the bar
            val real = java.util.concurrent.atomic.AtomicInteger(0)
            fun paced() = minOf(real.get() / 1000f, (android.os.SystemClock.elapsedRealtime() - started) / SHOW_DOWNLOAD_MS.toFloat())
            val pacer = scope.launch {
                while (true) {
                    progress.value = paced()
                    kotlinx.coroutines.delay(32)
                }
            }
            val apk = try {
                val file = download(context, r, onVerify = {}) { f -> real.set((f * 1000).toInt()) }
                real.set(1000)
                // Let the bar finish filling, then each step stays on screen long enough to see
                while (paced() < 1f) kotlinx.coroutines.delay(32)
                file
            } finally {
                pacer.cancel() // also on Cancel or an error, so it can't bring the bar back
            }
            progress.value = 1f
            kotlinx.coroutines.delay(250)
            progress.value = VERIFYING
            kotlinx.coroutines.delay(SHOW_STEP_MS)
            progress.value = INSTALLING
            // Downloaded: its sound (Settings → Sound and vibration), heard before Android closes the app to update
            val ms = com.nisredvoznje.app.reminder.AppSounds.playIfOn(context, com.nisredvoznje.app.reminder.AppSounds.Kind.DOWNLOADED)
            kotlinx.coroutines.delay(maxOf(ms, SHOW_STEP_MS))
            // A copy of the settings, so they can be brought back if the new version messes them up
            com.nisredvoznje.app.data.AutoBackup.save(context, r.version)
            install(context, apk, r.version)
            null
        } catch (e: kotlinx.coroutines.CancellationException) {
            progress.value = null
            runCatching { File(context.cacheDir, "updates").listFiles()?.filter { it.name.endsWith(".part") }?.forEach { it.delete() } }
            throw e
        } catch (e: Exception) {
            progress.value = null
            com.nisredvoznje.app.R.string.update_failed
        }
    }

    /** One tap: Android's PackageInstaller (no extra question once this app installed itself); else the old way. */
    fun install(context: Context, apk: File, version: String) {
        installFailed.value = false
        if (runCatching { SelfInstaller.install(context, apk, version) }.isSuccess) return
        installWithQuestion(context, apk)
        // The old way: Android's own screen takes over from here
        progress.value = null
    }

    private fun installWithQuestion(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".updates", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
