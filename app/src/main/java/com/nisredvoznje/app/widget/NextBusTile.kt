package com.nisredvoznje.app.widget

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.nisredvoznje.app.MainActivity
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.AppClock
import com.nisredvoznje.app.data.StopArrivals
import com.nisredvoznje.app.data.TimeUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Quick settings tile (the phone's pull-down menu): your first favorite stop and its next buses,
 * "34A 6 min · 3 12 min". Worked out from the timetable each time the menu opens. Tap: My stops.
 */
class NextBusTile : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        job?.cancel()
        job = scope.launch {
            val text = withContext(Dispatchers.Default) { runCatching { nextBuses() }.getOrNull() }
            val stop = text?.first
            tile.state = if (stop != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.icon = Icon.createWithResource(this@NextBusTile, R.drawable.ic_notification_bus)
            tile.label = stop ?: getString(R.string.tile_label)
            val sub = when {
                stop == null -> getString(R.string.tile_no_stop)
                text.second.isEmpty() -> getString(R.string.tile_no_buses)
                else -> text.second
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = sub
            tile.contentDescription = "${tile.label}: $sub"
            tile.updateTile()
        }
    }

    /** (stop name, "34A 6 min · 3 12 min"), or null without a favorite stop. */
    private fun nextBuses(): Pair<String, String>? {
        AppClock.load(this)
        val stop = StopArrivals.favorites(this).firstOrNull() ?: return null
        val now = TimeUtils.nowMinutes()
        val buses = StopArrivals(this).arrivals(stop, now = now, perDirection = 1)
            .sortedBy { it.minutes }
            .distinctBy { it.badge }
            .take(2)
            .joinToString(" · ") { a ->
                val wait = TimeUtils.waitMinutes(a.minutes, now).coerceAtLeast(0)
                if (wait == 0) "${a.badge} ${getString(R.string.tile_now)}" else "${a.badge} ${getString(R.string.tile_min, wait)}"
            }
        return StopArrivals.nice(stop.name) to buses
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(EXTRA_ROUTE, "favorites")
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 7, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    override fun onStopListening() {
        job?.cancel()
        super.onStopListening()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
