package com.nisredvoznje.app.data

import android.location.Location

/**
 * Are you riding (bus, car…) or on foot? Judged by speed over a few seconds:
 * one jumpy GPS reading doesn't switch it, and neither does a red light or a bus stop.
 * Speed alone can't tell a bus from a car or a bike.
 */
class RideDetector {
    var riding = false
        private set

    private var lastFix = NONE
    private var fastSince = NONE
    private var veryFast = 0
    private var walkSince = NONE
    /** Last time you clearly moved at vehicle speed. */
    private var lastFast = NONE

    /** A new speed ([mps]) at [t] (milliseconds, any steady clock). Returns [riding]. */
    fun onSpeed(t: Long, mps: Double): Boolean {
        // After a long pause (app closed, no GPS) start over; walking readings before it don't count
        if (lastFix != NONE && t - lastFix > GAP_MS) {
            fastSince = NONE
            walkSince = NONE
            veryFast = 0
        }
        tick(t)
        lastFix = t
        when {
            mps >= FAST_MPS -> {
                walkSince = NONE
                if (fastSince == NONE) fastSince = t
                veryFast = if (mps >= VERY_FAST_MPS) veryFast + 1 else 0
                if (riding || t - fastSince >= FAST_MS || veryFast >= 3) {
                    riding = true
                    lastFast = t
                }
            }
            mps in WALK_MIN_MPS..WALK_MAX_MPS -> {
                fastSince = NONE
                veryFast = 0
                if (walkSince == NONE) walkSince = t
                if (riding && t - walkSince >= WALK_MS) riding = false
            }
            else -> {
                // Standing still (stop, red light) or in between (bus slowing down): no change
                fastSince = NONE
                veryFast = 0
                walkSince = NONE
            }
        }
        return riding
    }

    /** Time passes without new positions (standing still): after a while you're not riding any more. */
    fun tick(t: Long): Boolean {
        if (riding && lastFast != NONE && t - lastFast > STILL_MS) riding = false
        return riding
    }

    private var prev: Location? = null

    /** The same from a position of the phone; uses its measured speed, or the distance from the last one. */
    fun onLocation(loc: Location): Boolean {
        val t = loc.elapsedRealtimeNanos / 1_000_000
        val before = prev
        if (before == null || t - before.elapsedRealtimeNanos / 1_000_000 >= 4_000) prev = loc
        if (loc.hasSpeed()) return onSpeed(t, loc.speed.toDouble())
        if (before == null) return riding
        // Rough positions (Wi-Fi, cell towers) jump around: no speed from those
        if (!loc.hasAccuracy() || loc.accuracy > 30f || !before.hasAccuracy() || before.accuracy > 30f) return riding
        val seconds = t / 1000.0 - before.elapsedRealtimeNanos / 1e9
        if (seconds !in 4.0..20.0) return riding
        return onSpeed(t, WalkGeometry.metres(before.latitude, before.longitude, loc.latitude, loc.longitude) / seconds)
    }

    companion object {
        /** One for the whole app: opening another map or stop doesn't forget that you're riding. */
        val shared = RideDetector()

        private const val NONE = Long.MIN_VALUE
        /** 18 km/h for 8 s … */
        private const val FAST_MPS = 5.0
        private const val FAST_MS = 8_000L
        /** … or 3 readings in a row of 25 km/h. */
        private const val VERY_FAST_MPS = 7.0
        /** Walking: 2–9 km/h for 25 s (a bus in a jam is rarely that steady). */
        private const val WALK_MIN_MPS = 0.6
        private const val WALK_MAX_MPS = 2.5
        private const val WALK_MS = 25_000L
        /** Not at vehicle speed for this long: no longer riding. */
        private const val STILL_MS = 150_000L
        private const val GAP_MS = 20_000L
    }
}
