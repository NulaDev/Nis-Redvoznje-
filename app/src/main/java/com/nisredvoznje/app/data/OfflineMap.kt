package com.nisredvoznje.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import org.maplibre.android.MapLibre
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition

/**
 * Offline map of Niš and the suburbs (light and dark style), so maps open without internet and use no data.
 * MapLibre keeps it in its own database and uses it on its own.
 */
object OfflineMap {
    private val STYLES = listOf(
        "https://tiles.openfreemap.org/styles/positron",
        "https://tiles.openfreemap.org/styles/dark",
    )
    private val BOUNDS = LatLngBounds.Builder()
        .include(LatLng(43.24, 21.76))
        .include(LatLng(43.42, 22.06))
        .build()
    private const val MIN_ZOOM = 10.0
    private const val MAX_ZOOM = 15.0

    /** null = not downloaded, 0..1 = downloading, 1 = ready. */
    val progress = MutableStateFlow<Float?>(null)
    /** Size on the phone in bytes, when known. */
    val bytes = MutableStateFlow(0L)
    val failed = MutableStateFlow(false)

    private fun manager(context: Context): OfflineManager {
        MapLibre.getInstance(context.applicationContext)
        return OfflineManager.getInstance(context.applicationContext)
    }

    /** Reads what is already downloaded (call when the settings page opens). */
    fun refresh(context: Context) {
        manager(context).listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
            override fun onList(offlineRegions: Array<OfflineRegion>?) {
                val regions = offlineRegions.orEmpty()
                if (regions.isEmpty()) { progress.value = null; bytes.value = 0; return }
                var done = 0
                var total = 0L
                var complete = true
                regions.forEach { r ->
                    r.getStatus(object : OfflineRegion.OfflineRegionStatusCallback {
                        override fun onStatus(status: OfflineRegionStatus?) {
                            if (status != null) {
                                total += status.completedResourceSize
                                if (!status.isComplete) complete = false
                            }
                            if (++done == regions.size) {
                                bytes.value = total
                                if (progress.value == null || progress.value == 1f) progress.value = if (complete) 1f else null
                            }
                        }
                        override fun onError(error: String?) { done++ }
                    })
                }
            }
            override fun onError(error: String) { failed.value = true }
        })
    }

    fun download(context: Context) {
        failed.value = false
        progress.value = 0f
        val parts = FloatArray(STYLES.size)
        // Already started before (stopped half way, or tapped twice): carry on with those, don't make new copies
        manager(context).listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
            override fun onList(offlineRegions: Array<OfflineRegion>?) {
                val have = offlineRegions.orEmpty()
                if (have.size >= STYLES.size) {
                    have.take(STYLES.size).forEachIndexed { i, r -> follow(context, r, i, parts) }
                    return
                }
                have.forEach { it.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                    override fun onDelete() {}
                    override fun onError(error: String) {}
                }) }
                val density = context.resources.displayMetrics.density
                STYLES.forEachIndexed { i, style ->
                    val def = OfflineTilePyramidRegionDefinition(style, BOUNDS, MIN_ZOOM, MAX_ZOOM, density)
                    manager(context).createOfflineRegion(def, "nis".toByteArray(), object : OfflineManager.CreateOfflineRegionCallback {
                        override fun onCreate(offlineRegion: OfflineRegion) = follow(context, offlineRegion, i, parts)
                        override fun onError(error: String) { failed.value = true; progress.value = null }
                    })
                }
            }
            override fun onError(error: String) { failed.value = true; progress.value = null }
        })
    }

    /** Downloads one region (light or dark) and reports how far all of them are. */
    private fun follow(context: Context, region: OfflineRegion, i: Int, parts: FloatArray) {
        region.setObserver(object : OfflineRegion.OfflineRegionObserver {
            override fun onStatusChanged(status: OfflineRegionStatus) {
                parts[i] = if (status.requiredResourceCount > 0)
                    status.completedResourceCount.toFloat() / status.requiredResourceCount else 0f
                if (status.isComplete) {
                    parts[i] = 1f
                    region.setDownloadState(OfflineRegion.STATE_INACTIVE)
                }
                progress.value = parts.average().toFloat()
                if (parts.all { it >= 1f }) refresh(context)
            }
            override fun onError(error: OfflineRegionError) { failed.value = true }
            override fun mapboxTileCountLimitExceeded(limit: Long) { failed.value = true }
        })
        region.setDownloadState(OfflineRegion.STATE_ACTIVE)
    }

    /** Stops a download half way (kept: it carries on from there next time). */
    fun pause(context: Context) {
        manager(context).listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
            override fun onList(offlineRegions: Array<OfflineRegion>?) {
                offlineRegions.orEmpty().forEach { it.setDownloadState(OfflineRegion.STATE_INACTIVE) }
                if (progress.value?.let { it < 1f } == true) progress.value = null
            }
            override fun onError(error: String) {}
        })
    }

    fun delete(context: Context) {
        manager(context).listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
            override fun onList(offlineRegions: Array<OfflineRegion>?) {
                offlineRegions.orEmpty().forEach { r ->
                    r.setDownloadState(OfflineRegion.STATE_INACTIVE)
                    r.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                        override fun onDelete() { progress.value = null; bytes.value = 0 }
                        override fun onError(error: String) { failed.value = true }
                    })
                }
            }
            override fun onError(error: String) { failed.value = true }
        })
    }
}
