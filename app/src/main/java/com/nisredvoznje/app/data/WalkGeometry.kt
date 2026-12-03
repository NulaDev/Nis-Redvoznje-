package com.nisredvoznje.app.data

import kotlin.math.cos
import kotlin.math.sqrt

/** Following a walking path as you walk it. Points are [lon, lat]. */
object WalkGeometry {
    /** The path is only drawn for the last stretch: further than this, a map line isn't much help. */
    const val MAX_SHOWN_M = 500.0
    /** This close to the stop you're there: the path disappears. */
    const val ARRIVED_M = 15.0
    /** Further than this from the path (took another street): a new path is found from where you are. */
    const val OFF_PATH_M = 25.0

    /** [remaining] path from you to the stop, its length, and how far you are from the path. */
    class Progress(val remaining: List<List<Double>>, val meters: Double, val offPath: Double)

    fun progress(points: List<List<Double>>, lat: Double, lon: Double): Progress {
        if (points.size < 2) return Progress(points, 0.0, 0.0)
        // Flat local projection in metres around you (fine for a few km)
        val kx = 111_320.0 * cos(Math.toRadians(lat))
        val ky = 110_540.0
        fun x(p: List<Double>) = (p[0] - lon) * kx
        fun y(p: List<Double>) = (p[1] - lat) * ky
        var best = Double.MAX_VALUE
        var bestSeg = 0
        var bestT = 0.0
        for (i in 0 until points.size - 1) {
            val ax = x(points[i]); val ay = y(points[i])
            val bx = x(points[i + 1]); val by = y(points[i + 1])
            val dx = bx - ax; val dy = by - ay
            val len2 = dx * dx + dy * dy
            val t = if (len2 == 0.0) 0.0 else (-(ax * dx + ay * dy) / len2).coerceIn(0.0, 1.0)
            val px = ax + t * dx; val py = ay + t * dy
            val d = sqrt(px * px + py * py) // you are at (0, 0)
            if (d < best) { best = d; bestSeg = i; bestT = t }
        }
        val a = points[bestSeg]; val b = points[bestSeg + 1]
        val proj = listOf(a[0] + (b[0] - a[0]) * bestT, a[1] + (b[1] - a[1]) * bestT)
        // From you, onto the path, then the rest of it (the part behind you is gone)
        val rest = listOf(listOf(lon, lat), proj) + points.drop(bestSeg + 1)
        var meters = 0.0
        for (i in 1 until rest.size) {
            val dx = (rest[i][0] - rest[i - 1][0]) * kx
            val dy = (rest[i][1] - rest[i - 1][1]) * ky
            meters += sqrt(dx * dx + dy * dy)
        }
        return Progress(rest, meters, best)
    }

    fun metres(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dx = (lon2 - lon1) * 111_320.0 * cos(Math.toRadians(lat1))
        val dy = (lat2 - lat1) * 110_540.0
        return sqrt(dx * dx + dy * dy)
    }
}
