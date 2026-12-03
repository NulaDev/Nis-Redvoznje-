package com.nisredvoznje.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.TimeUtils
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val ROW = 52.dp
/** Rows seen at once (odd: the middle one is the chosen one). */
private const val ROWS = 5
/** Times each wheel repeats, so 23 goes on to 00 both ways. */
private const val LOOPS = 400

/** Window with two scrolling wheels: hours on the left, minutes on the right. [initial] = minutes since midnight. */
@Composable
fun TimeWheelDialog(initial: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    var hour by rememberSaveable { mutableIntStateOf(initial / 60 % 24) }
    var minute by rememberSaveable { mutableIntStateOf(initial % 60) }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onPick(hour * 60 + minute) }) { Text(stringResource(R.string.trip_ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        text = {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                // The chosen row
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth().height(ROW),
                ) {}
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Wheel(24, hour, stringResource(R.string.wheel_hours), Modifier.weight(1f)) { hour = it }
                    Text(
                        ":",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Wheel(60, minute, stringResource(R.string.wheel_minutes), Modifier.weight(1f)) { minute = it }
                }
            }
        },
    )
}

@Composable
private fun Wheel(count: Int, value: Int, label: String, modifier: Modifier, onValue: (Int) -> Unit) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = count * (LOOPS / 2) + value)
    val rowPx = with(LocalDensity.current) { ROW.toPx() }
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val report by rememberUpdatedState(onValue)
    /** How far the wheel has turned, in rows (the middle row is this one, rounded). */
    fun position() = state.firstVisibleItemIndex + state.firstVisibleItemScrollOffset / rowPx

    LaunchedEffect(state) {
        snapshotFlow { position().roundToInt() }.distinctUntilChanged().drop(1).collect {
            report(it % count)
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) // a small tick per row
        }
    }
    LazyColumn(
        state = state,
        flingBehavior = rememberSnapFlingBehavior(state),
        contentPadding = PaddingValues(vertical = ROW * (ROWS / 2)),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .height(ROW * ROWS)
            // Screen readers: one adjustable value instead of thousands of rows
            .clearAndSetSemantics {
                contentDescription = label
                stateDescription = TimeUtils.two(value)
                progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), 0f..(count - 1).toFloat(), count - 2)
                setProgress { target ->
                    val to = target.roundToInt().coerceIn(0, count - 1)
                    scope.launch { state.scrollToItem(count * (LOOPS / 2) + to) }
                    true
                }
            },
    ) {
        items(count * LOOPS) { i ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(ROW)
                    // Rows shrink, fade and tilt away from the middle, like a turning wheel
                    .graphicsLayer {
                        val d = i - position()
                        val far = (abs(d) / (ROWS / 2 + 0.5f)).coerceIn(0f, 1f)
                        alpha = 1f - 0.8f * far
                        scaleX = 1f - 0.35f * far
                        scaleY = 1f - 0.35f * far
                        rotationX = (-d * 22f).coerceIn(-70f, 70f)
                        cameraDistance = 12f * density
                    }
                    .clickable(remember { MutableInteractionSource() }, indication = null) {
                        scope.launch { state.animateScrollToItem(i) }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    TimeUtils.two(i % count),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
