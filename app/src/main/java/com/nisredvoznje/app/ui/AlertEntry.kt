package com.nisredvoznje.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.rounded.Close
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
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
 * Top of My stops (G2 + H1): one card per walk alert, soonest first, the next card peeking from the right;
 * the last card is "+ New alert" (starts by picking the stop). Dots under the cards. Tap a card: all alerts.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlertsCard(onOpen: () -> Unit) {
    val ctx = LocalContext.current
    val openRoute = LocalOpenRoute.current
    val version by WalkAlerts.version.collectAsStateWithLifecycle()
    val now by rememberNowMinutes()
    val upcoming = remember(version, now) {
        WalkAlerts.all(ctx).mapNotNull { a -> a.next(LocalDateTime.now())?.let { a to it.first } }.sortedBy { it.second }
    }
    // Hold a card: it wiggles with a red ✕ (tap ✕ to delete, tap the card to stop); "Undo" for a few seconds after
    var deletingId by remember { mutableStateOf<Int?>(null) }
    var undo by remember { mutableStateOf<com.nisredvoznje.app.reminder.WalkAlert?>(null) }
    LaunchedEffect(undo) { if (undo != null) { kotlinx.coroutines.delay(5000); undo = null } }
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    // Light mode: just the next alert (or the hint), no swiping
    val light = remember { com.nisredvoznje.app.data.LightMode.isOn(ctx) }
    val pages = if (light) 1 else upcoming.size + 1 + (if (upcoming.isEmpty()) 1 else 0)
    val pager = rememberPagerState { pages }
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HorizontalPager(
            state = pager,
            pageSize = PageSize.Fill,
            contentPadding = PaddingValues(end = if (light) 0.dp else 56.dp),
            userScrollEnabled = !light,
            pageSpacing = 10.dp,
            verticalAlignment = Alignment.Top,
            // No intrinsic height here (a pager can't be asked for it: that crashed in 3.61.0); every card has the same minimum height
            modifier = Modifier.fillMaxWidth(),
        ) { i ->
            when {
                // No alert yet: a short hint, then the + card
                upcoming.isEmpty() && i == 0 -> AlertPage(onOpen = onOpen) {
                    Text(stringResource(R.string.alerts_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.alert_card_hint), style = MaterialTheme.typography.bodyMedium)
                }
                i < upcoming.size -> {
                    val (a, at) = upcoming[i]
                    AlertPage(
                        onOpen = { if (deletingId != null) deletingId = null else onOpen() },
                        onLongPress = {
                            haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            deletingId = a.id
                        },
                        deleting = deletingId == a.id,
                        onDelete = {
                            deletingId = null
                            undo = a
                            WalkAlerts.delete(ctx, a.id)
                        },
                    ) {
                        Text(
                            stringResource(if (i == 0) R.string.alert_card_leave_label else R.string.alert_card_after),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            com.nisredvoznje.app.data.TimeUtils.format(at.hour * 60 + at.minute),
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            dayName(at.dayOfWeek.value) + " · " + a.stop,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                }
                else -> NewAlertPage { openRoute?.invoke("alerts?pick=1") ?: onOpen() }
            }
        }
        // Just deleted: "Undo" in place of the dots for a few seconds
        val gone = undo
        if (gone != null) Surface(
            shape = RoundedCornerShape(16.dp),
            color = cs.inverseSurface,
            contentColor = cs.inverseOnSurface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.alert_deleted), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { WalkAlerts.restore(ctx, gone); undo = null }) {
                    Text(stringResource(R.string.undo), color = cs.inversePrimary, fontWeight = FontWeight.Bold)
                }
            }
        } else
        // Dots: which card you're on (the wide one); none in light mode
        if (!light) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            repeat(pages) { i ->
                val on = pager.currentPage == i
                val w by androidx.compose.animation.core.animateDpAsState(if (on) 20.dp else 7.dp, label = "dot")
                Box(
                    Modifier.padding(horizontal = 3.dp).height(7.dp).width(w)
                        .clip(RoundedCornerShape(50))
                        .background(if (on) cs.primary else cs.outlineVariant),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlertPage(
    onOpen: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    deleting: Boolean = false,
    onDelete: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    // A small wiggle while it can be deleted
    val wiggle = if (deleting) {
        val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "wiggle")
        t.animateFloat(
            -1.2f, 1.2f,
            androidx.compose.animation.core.infiniteRepeatable(
                androidx.compose.animation.core.tween(120), androidx.compose.animation.core.RepeatMode.Reverse,
            ),
            label = "wiggleAngle",
        )
    } else null
    Box(Modifier.fillMaxWidth().padding(top = 8.dp, end = 8.dp)) {
        Card(
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = cs.primaryContainer, contentColor = cs.onPrimaryContainer),
            modifier = Modifier.fillMaxWidth().heightIn(min = pageMinHeight())
                .graphicsLayer { rotationZ = wiggle?.value ?: 0f }
                .clip(RoundedCornerShape(28.dp))
                .combinedClickable(onClick = onOpen, onLongClick = onLongPress),
        ) {
            Box(Modifier.fillMaxWidth().heightIn(min = pageMinHeight())) {
                Icon(
                    Icons.AutoMirrored.Rounded.DirectionsWalk, null,
                    Modifier.align(Alignment.BottomEnd).padding(14.dp).size(44.dp),
                    tint = cs.onPrimaryContainer.copy(alpha = 0.45f),
                )
                Column(Modifier.padding(start = 20.dp, end = 56.dp, top = 16.dp, bottom = 16.dp), content = content)
            }
        }
        // Red ✕ on the corner: delete
        androidx.compose.animation.AnimatedVisibility(
            deleting,
            enter = androidx.compose.animation.scaleIn() + androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.scaleOut() + androidx.compose.animation.fadeOut(),
            modifier = Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-8).dp),
        ) {
            FilledIconButton(
                onClick = onDelete,
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = cs.error, contentColor = cs.onError),
                modifier = Modifier.size(36.dp),
            ) { Icon(Icons.Rounded.Close, stringResource(R.string.alert_delete), Modifier.size(20.dp)) }
        }
    }
}

@Composable
private fun NewAlertPage(onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        color = androidx.compose.ui.graphics.Color.Transparent,
        border = androidx.compose.foundation.BorderStroke(2.dp, cs.outline),
        modifier = Modifier.padding(top = 8.dp, end = 8.dp).fillMaxWidth().heightIn(min = pageMinHeight()),
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = pageMinHeight()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(cs.primaryContainer),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Add, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(26.dp)) }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.alert_card_new_full), style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold, color = cs.primary)
        }
    }
}

/** Same height for every card in the row (grows with the phone's text size). */
@Composable
private fun pageMinHeight(): androidx.compose.ui.unit.Dp =
    140.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 2f)
