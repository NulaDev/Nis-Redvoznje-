package com.nisredvoznje.app.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import android.os.CancellationSignal
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationRequestCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Your current position for "Nearby stops", with the plain Android location service
 * (no Google Play services needed — works on Huawei too).
 * Call only after location permission was granted.
 */
object Locator {

    @SuppressLint("MissingPermission")
    /** [fresh] = true asks the phone for a new position (the ⌖ button) instead of a recent one. */
    suspend fun current(context: Context, fresh: Boolean = false): Location? {
        FakeLocation.location()?.let { return it } // Master testing
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = lm.getProviders(true)
        val last = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        // A position from the last 2 minutes is good enough
        if (!fresh && last != null && System.currentTimeMillis() - last.time < 120_000) return last
        val provider = when {
            LocationManager.NETWORK_PROVIDER in providers -> LocationManager.NETWORK_PROVIDER
            LocationManager.GPS_PROVIDER in providers -> LocationManager.GPS_PROVIDER
            else -> return last
        }
        val fresh = withTimeoutOrNull(8_000) {
            suspendCancellableCoroutine<Location?> { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                LocationManagerCompat.getCurrentLocation(
                    lm, provider, signal, ContextCompat.getMainExecutor(context),
                ) { loc -> if (cont.isActive) cont.resume(loc) }
            }
        }
        return fresh ?: last
    }

    /**
     * Your position, live: a recent known one right away, then a new one every [intervalMs]
     * (or when you move a few metres). Stops when collection stops (leaving the map / the app).
     */
    @SuppressLint("MissingPermission")
    fun updates(context: Context, intervalMs: Long = 2_000, precise: Boolean = true): Flow<Location> = callbackFlow {
        // Master testing: the chosen spot, now and then, instead of the real position
        if (FakeLocation.point != null) {
            while (true) {
                FakeLocation.location()?.let { trySend(it) } ?: break
                kotlinx.coroutines.delay(intervalMs)
            }
            close()
            return@callbackFlow
        }
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) {
            close()
            return@callbackFlow
        }
        val providers = lm.getProviders(true)
        providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
            ?.takeIf { System.currentTimeMillis() - it.time < 120_000 }
            ?.let { trySend(it) }
        val listener = LocationListenerCompat { trySend(it) }
        val request = LocationRequestCompat.Builder(intervalMs)
            .setMinUpdateDistanceMeters(3f)
            .setQuality(if (precise) LocationRequestCompat.QUALITY_HIGH_ACCURACY else LocationRequestCompat.QUALITY_BALANCED_POWER_ACCURACY)
            .build()
        // "fused" (Android 12+) combines GPS + Wi-Fi; otherwise GPS for accuracy and network for a quick start
        val use = if ("fused" in providers) listOf("fused")
            else if (!precise && LocationManager.NETWORK_PROVIDER in providers) listOf(LocationManager.NETWORK_PROVIDER)
            else listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter { it in providers }
        use.forEach { p ->
            runCatching {
                LocationManagerCompat.requestLocationUpdates(lm, p, request, ContextCompat.getMainExecutor(context), listener)
            }
        }
        awaitClose { runCatching { LocationManagerCompat.removeUpdates(lm, listener) } }
    }
}
