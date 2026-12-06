package com.nisredvoznje.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Add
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

/**
 * Top of My stops (option E3): the next time to leave home, big, with the stop and day under it;
 * chips below: all alerts, or a new one (it starts by picking the stop).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlertsCard(onOpen: () -> Unit) {
    val ctx = LocalContext.current
    val openRoute = LocalOpenRoute.current
    val version by WalkAlerts.version.collectAsStateWithLifecycle()
    val now by rememberNowMinutes()
    val all = remember(version) { WalkAlerts.all(ctx) }
    val next = remember(version, now) {
        all.mapNotNull { a -> a.next(LocalDateTime.now())?.let { a to it.first } }.minByOrNull { it.second }
    }
    val cs = MaterialTheme.colorScheme
    Card(
        onClick = onOpen,
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = cs.primaryContainer, contentColor = cs.onPrimaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    if (next != null) {
                        Text(stringResource(R.string.alert_card_leave_label), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            com.nisredvoznje.app.data.TimeUtils.format(next.second.hour * 60 + next.second.minute),
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            dayName(next.second.dayOfWeek.value) + " · " + next.first.stop,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    } else {
                        Text(stringResource(R.string.alerts_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.alert_card_hint), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Icon(
                    Icons.AutoMirrored.Rounded.DirectionsWalk, null,
                    Modifier.size(48.dp),
                    tint = cs.onPrimaryContainer.copy(alpha = 0.55f),
                )
            }
            FlowRow(
                Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val chipColors = AssistChipDefaults.assistChipColors(
                    containerColor = cs.surface, labelColor = cs.onSurface, leadingIconContentColor = cs.primary,
                )
                if (all.isNotEmpty()) AssistChip(
                    onClick = onOpen,
                    label = { Text(stringResource(R.string.alert_card_all, all.size)) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.List, null, Modifier.size(18.dp)) },
                    shape = RoundedCornerShape(50), colors = chipColors, border = null,
                )
                AssistChip(
                    onClick = { openRoute?.invoke("alerts?pick=1") ?: onOpen() },
                    label = { Text(stringResource(R.string.alert_card_new)) },
                    leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)) },
                    shape = RoundedCornerShape(50), colors = chipColors, border = null,
                )
            }
        }
    }
}
