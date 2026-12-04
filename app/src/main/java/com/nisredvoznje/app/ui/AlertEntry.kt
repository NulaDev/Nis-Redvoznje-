package com.nisredvoznje.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.NotificationAdd
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.TripPlanner
import com.nisredvoznje.app.reminder.WalkAlerts
import com.nisredvoznje.app.ui.screens.dayName
import java.time.LocalDateTime

/** Opens a walk alert for the stop at (lat, lon): its own one, or a new one. */
val LocalOpenAlert = staticCompositionLocalOf<((Double, Double) -> Unit)?> { null }

/** Bell on a stop: tap to set when to start walking. Filled when the stop has an alert that's on. */
@Composable
fun AlertBell(lat: Double, lon: Double, tint: Color = MaterialTheme.colorScheme.primary) {
    val open = LocalOpenAlert.current ?: return
    val ctx = LocalContext.current
    val version by WalkAlerts.version.collectAsStateWithLifecycle()
    val has = remember(version, lat, lon) {
        WalkAlerts.all(ctx).any { it.on && TripPlanner.metres(it.lat, it.lon, lat, lon) <= 8.0 }
    }
    IconButton(onClick = { open(lat, lon) }) {
        Icon(
            if (has) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationAdd,
            stringResource(if (has) R.string.alert_edit else R.string.alert_add),
            tint = tint,
        )
    }
}

/** Top of My stops: walk alerts in one tap, with the next one. */
@Composable
fun AlertsCard(onOpen: () -> Unit) {
    val ctx = LocalContext.current
    val version by WalkAlerts.version.collectAsStateWithLifecycle()
    val now by rememberNowMinutes()
    val next = remember(version, now) {
        WalkAlerts.all(ctx).mapNotNull { a -> a.next(LocalDateTime.now())?.let { a to it.first } }.minByOrNull { it.second }
    }
    Card(
        onClick = onOpen,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Rounded.DirectionsWalk, null, Modifier.size(28.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.alerts_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    if (next == null) stringResource(R.string.alert_card_hint)
                    else next.first.stop + "\n" + stringResource(
                        R.string.alert_next,
                        dayName(next.second.dayOfWeek.value),
                        com.nisredvoznje.app.data.TimeUtils.format(next.second.hour * 60 + next.second.minute),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Icon(Icons.Rounded.ChevronRight, null)
        }
    }
}

/** Layout C: walk alerts as a small chip ("Sat 13:11", or "Walk alerts" when none is set). */
@Composable
fun AlertsChip(onOpen: () -> Unit) {
    val ctx = LocalContext.current
    val version by WalkAlerts.version.collectAsStateWithLifecycle()
    val now by rememberNowMinutes()
    val next = remember(version, now) {
        WalkAlerts.all(ctx).mapNotNull { a -> a.next(LocalDateTime.now())?.let { a to it.first } }.minByOrNull { it.second }
    }
    androidx.compose.material3.AssistChip(
        onClick = onOpen,
        label = {
            Text(
                if (next == null) stringResource(R.string.alerts_title)
                else dayName(next.second.dayOfWeek.value) + " " +
                    com.nisredvoznje.app.data.TimeUtils.format(next.second.hour * 60 + next.second.minute),
            )
        },
        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.DirectionsWalk, null, Modifier.size(18.dp)) },
        shape = RoundedCornerShape(50),
    )
}
