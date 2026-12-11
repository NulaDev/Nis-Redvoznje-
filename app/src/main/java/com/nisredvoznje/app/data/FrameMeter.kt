package com.nisredvoznje.app.data

import android.app.Activity
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.Window
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Master: counts how smooth each screen is. Android reports how long every drawn frame took;
 * a frame that took more than twice its time slot (e.g. > 16.7 ms on a 120 Hz screen) is "janky":
 * that is the stutter you see. Counted per screen, on a background thread, never sent anywhere.
 */
object FrameMeter {
    class Counts {
        val frames = AtomicLong()
        val janky = AtomicLong()
        @Volatile var worstMs = 0L
        /** What took longest in the worst frame: "build", "layout", "draw", "gpu", "busy", "input". */
        @Volatile var worstPart = ""
        /** The worst frame came right after the screen opened (half a second). */
        @Volatile var worstOnOpen = false
        val jankPercent: Float get() = frames.get().let { if (it == 0L) 0f else janky.get() * 100f / it }
    }

    /** Which screen is showing (the navigation route). */
    @Volatile var screen: String = ""
        set(value) { if (value != field) openedAt = System.nanoTime(); field = value }

    /** When the current screen opened (frames in the next half second count as "opening"). */
    @Volatile private var openedAt = 0L

    val byScreen = ConcurrentHashMap<String, Counts>()

    private var thread: HandlerThread? = null
    private var listener: Window.OnFrameMetricsAvailableListener? = null

    fun start(activity: Activity) {
        if (listener != null) return
        val t = HandlerThread("frame-meter").also { it.start() }
        val hz = (if (Build.VERSION.SDK_INT >= 30) activity.display?.refreshRate else null)
            ?: @Suppress("DEPRECATION") activity.windowManager.defaultDisplay.refreshRate
        val slotNs = (1_000_000_000.0 / hz.coerceIn(30f, 240f)).toLong()
        val l = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            if (metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) return@OnFrameMetricsAvailableListener
            val total = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
            // Newer Android tells the real time slot of each frame (screens can change speed)
            val slot = if (Build.VERSION.SDK_INT >= 31) metrics.getMetric(FrameMetrics.DEADLINE).takeIf { it > 0 } ?: slotNs else slotNs
            val c = byScreen.getOrPut(screen.ifBlank { "?" }) { Counts() }
            c.frames.incrementAndGet()
            if (total > slot * 2) {
                c.janky.incrementAndGet()
                val ms = total / 1_000_000
                if (ms > c.worstMs) {
                    c.worstMs = ms
                    // The biggest part of that frame: building the screen (Compose runs in the animation step),
                    // measuring, drawing, the GPU, or the main thread being busy with something else first
                    val parts = listOf(
                        "busy" to metrics.getMetric(FrameMetrics.UNKNOWN_DELAY_DURATION),
                        "input" to metrics.getMetric(FrameMetrics.INPUT_HANDLING_DURATION),
                        "build" to metrics.getMetric(FrameMetrics.ANIMATION_DURATION),
                        "layout" to metrics.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION),
                        "draw" to metrics.getMetric(FrameMetrics.DRAW_DURATION),
                        "gpu" to metrics.getMetric(FrameMetrics.SYNC_DURATION) + metrics.getMetric(FrameMetrics.COMMAND_ISSUE_DURATION) +
                            metrics.getMetric(FrameMetrics.SWAP_BUFFERS_DURATION),
                    )
                    c.worstPart = parts.maxBy { it.second }.first
                    c.worstOnOpen = System.nanoTime() - openedAt < 500_000_000L
                }
            }
        }
        activity.window.addOnFrameMetricsAvailableListener(l, Handler(t.looper))
        thread = t
        listener = l
    }

    fun stop(activity: Activity) {
        listener?.let { runCatching { activity.window.removeOnFrameMetricsAvailableListener(it) } }
        thread?.quitSafely()
        listener = null
        thread = null
    }

    fun reset() = byScreen.clear()
}
