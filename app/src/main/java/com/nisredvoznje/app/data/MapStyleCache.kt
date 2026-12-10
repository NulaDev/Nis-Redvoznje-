package com.nisredvoznje.app.data

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.maps.Style
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Faster maps: the map style (and the tile list it points to) saved on the phone.
 *
 * Without it every map first asks openfreemap.org for the style, then for the tile list, and only then
 * starts drawing (two trips over the network, slow on mobile data). With it the map starts drawing at once,
 * from tiles already on the phone. The saved copy is refreshed in the background when the app starts,
 * so map updates still arrive.
 */
object MapStyleCache {
    const val LIGHT = "https://tiles.openfreemap.org/styles/positron"
    const val DARK = "https://tiles.openfreemap.org/styles/dark"

    /** Tiles kept on the phone after you've seen them (MapLibre's own cache; its default is 50 MB). */
    private const val AMBIENT_CACHE_BYTES = 150L * 1024 * 1024

    @Volatile private var light: String? = null
    @Volatile private var dark: String? = null

    private fun file(context: Context, isDark: Boolean) =
        File(context.filesDir, if (isDark) "map_style_dark.json" else "map_style_light.json")

    /** The style for a map: the saved copy when there is one, otherwise from the internet as before. */
    fun builder(context: Context, isDark: Boolean): Style.Builder {
        val json = (if (isDark) dark else light) ?: runCatching { file(context, isDark).readText() }.getOrNull()
            ?.also { if (isDark) dark = it else light = it }
        return if (json != null) Style.Builder().fromJson(json) else Style.Builder().fromUri(if (isDark) DARK else LIGHT)
    }

    /** At app start, in the background: read the saved copies, then fetch fresh ones. */
    fun warmUp(context: Context) {
        val app = context.applicationContext
        runCatching { light = file(app, false).readText() }
        runCatching { dark = file(app, true).readText() }
        runCatching {
            org.maplibre.android.offline.OfflineManager.getInstance(app)
                .setMaximumAmbientCacheSize(AMBIENT_CACHE_BYTES, null)
        }
        val client = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build()
        for (isDark in listOf(false, true)) {
            runCatching {
                val json = download(client, if (isDark) DARK else LIGHT) ?: return@runCatching
                val f = file(app, isDark)
                val tmp = File(f.path + ".tmp")
                tmp.writeText(json)
                tmp.renameTo(f)
                if (isDark) dark = json else light = json
            }
        }
    }

    /** The style with each source's tile list put inside it (no second trip to fetch it). */
    private fun download(client: OkHttpClient, url: String): String? {
        val style = JSONObject(get(client, url) ?: return null)
        val sources = style.optJSONObject("sources") ?: return style.toString()
        sources.keys().forEach { id ->
            val src = sources.optJSONObject(id) ?: return@forEach
            val tileJsonUrl = src.optString("url").takeIf { it.startsWith("http") } ?: return@forEach
            val tj = JSONObject(get(client, tileJsonUrl) ?: return null) // a source we can't fill: keep the style unsaved
            val tiles = tj.optJSONArray("tiles") ?: return null
            src.remove("url")
            src.put("tiles", JSONArray().apply { for (i in 0 until tiles.length()) put(tiles.getString(i)) })
            for (k in listOf("minzoom", "maxzoom", "bounds", "attribution", "scheme")) if (tj.has(k) && !src.has(k)) src.put(k, tj.get(k))
        }
        return style.toString()
    }

    private fun get(client: OkHttpClient, url: String): String? =
        client.newCall(Request.Builder().url(url).build()).execute().use { r -> if (r.isSuccessful) r.body?.string() else null }
}
