package com.nisredvoznje.app.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/** Height the floating tab pill covers at the bottom of tab screens (0 on screens without it). */
val LocalBottomBarSpace = androidx.compose.runtime.compositionLocalOf { 0.dp }

/** Animations on (Settings → Appearance). Off: screens and buttons change without moving. */
val LocalAnimations = staticCompositionLocalOf { true }

/** A top-bar button whose icon shrinks a little while pressed and springs back. */
@Composable
fun BouncyIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val on = LocalAnimations.current
    val scale by animateFloatAsState(
        if (pressed && on) 0.8f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    IconButton(onClick = onClick, modifier = modifier, interactionSource = source) {
        Box(Modifier.graphicsLayer { scaleX = scale; scaleY = scale }) { content() }
    }
}

/** A bottom-bar icon that pops when its tab becomes the selected one. */
@Composable
fun PopIcon(selected: Boolean, content: @Composable () -> Unit) {
    val on = LocalAnimations.current
    var target by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(selected) {
        if (selected && on) {
            target = 1.25f
            kotlinx.coroutines.delay(120)
        }
        target = 1f
    }
    val scale by animateFloatAsState(
        target,
        if (on) spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow) else spring(),
        label = "pop",
    )
    Box(Modifier.graphicsLayer { scaleX = scale; scaleY = scale }) { content() }
}
