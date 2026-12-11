@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset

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

/**
 * Text whose changed characters roll like a counter ("14 min" → "13 min": only the 4 rolls to a 3).
 * Counting down, the new digit comes from above; counting up, from below. Animations off: plain text.
 */
@Composable
fun RollingText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
) {
    if (!LocalAnimations.current) {
        Text(text, modifier, color = color, style = style, fontWeight = fontWeight, maxLines = 1)
        return
    }
    // Which way to roll: compare the first number in the old and the new text
    val prev = remember { arrayOf(text) }
    val down = remember(text) {
        val a = prev[0].takeWhile { it.isDigit() }.toIntOrNull()
        val b = text.takeWhile { it.isDigit() }.toIntOrNull()
        prev[0] = text
        a == null || b == null || b <= a
    }
    // Another length ("10 min" → "9 min", "1 min" → "Sada"): the whole text rolls.
    // Same length: each character rolls on its own, so only the digits that changed move.
    AnimatedContent(
        targetState = text,
        contentKey = { it.length },
        transitionSpec = { rollSpec(down) },
        modifier = modifier,
        label = "roll",
    ) { t ->
        Row {
            t.forEachIndexed { i, c ->
                AnimatedContent(targetState = c, transitionSpec = { rollSpec(down) }, label = "roll$i") { ch ->
                    Text(ch.toString(), color = color, style = style, fontWeight = fontWeight, maxLines = 1)
                }
            }
        }
    }
}

private fun rollSpec(down: Boolean): ContentTransform {
    val dir = if (down) -1 else 1
    val move = tween<IntOffset>(300, easing = FastOutSlowInEasing)
    val fade = tween<Float>(220)
    return ContentTransform(
        slideInVertically(move) { h -> dir * h } + fadeIn(fade),
        slideOutVertically(move) { h -> -dir * h } + fadeOut(fade),
        sizeTransform = SizeTransform(clip = true),
    )
}

/** A soft light that sweeps across loading placeholders (a still grey when animations are off). */
@Composable
fun Modifier.shimmer(): Modifier {
    val base = MaterialTheme.colorScheme.surfaceContainerHighest
    val light = MaterialTheme.colorScheme.surfaceContainerLow
    if (!LocalAnimations.current) return this.drawBehind { drawRect(base) }
    val t by rememberInfiniteTransition(label = "shimmer").animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing)),
        label = "shimmerX",
    )
    return this.drawBehind {
        val w = size.width.coerceAtLeast(1f)
        drawRect(
            Brush.linearGradient(
                listOf(base, light, base),
                start = Offset(w * t - w / 2, 0f),
                end = Offset(w * t + w / 2, size.height),
            ),
        )
    }
}

/** Grey rows shaped like bus rows, shown while times load (instead of a spinner). */
@Composable
fun SkeletonRows(count: Int = 6, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(count) { i ->
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).shimmer())
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Box(Modifier.fillMaxWidth(if (i % 2 == 0) 0.7f else 0.55f).height(16.dp).clip(RoundedCornerShape(8.dp)).shimmer())
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth(0.35f).height(12.dp).clip(RoundedCornerShape(6.dp)).shimmer())
                }
                Spacer(Modifier.width(14.dp))
                Box(Modifier.width(56.dp).height(24.dp).clip(RoundedCornerShape(8.dp)).shimmer())
            }
        }
    }
}

/** Shared-element scope around all screens (null = off: animations off, or the public app for now). */
@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
val LocalSharedScope = androidx.compose.runtime.compositionLocalOf<androidx.compose.animation.SharedTransitionScope?> { null }

/** The screen's own enter/exit animation, so shared elements know when they come and go. */
val LocalNavScope = androidx.compose.runtime.compositionLocalOf<androidx.compose.animation.AnimatedVisibilityScope?> { null }

/**
 * Beta tools test: the top bar staying put between Lines and My stops. Its first try crashed at start,
 * so it is only in memory: after a crash the app opens normally again, with the crash saved for Send log.
 */
object TopBarTest { var on by androidx.compose.runtime.mutableStateOf(false) }

/** Lines and My stops only: their screen animation, for the top bar that stays put between them. */
val LocalTabScope = androidx.compose.runtime.compositionLocalOf<androidx.compose.animation.AnimatedVisibilityScope?> { null }

/**
 * The line number badge flies from the row in Linije into the title of the line screen (and back).
 * Does nothing where there is no shared scope (Settings preview, widgets, animations off).
 */
@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedLineBadge(lineId: String): Modifier {
    if (!com.nisredvoznje.app.update.Updater.isMaster) return this // the badge flight is still Beta-only
    val shared = LocalSharedScope.current ?: return this
    val screen = LocalNavScope.current ?: return this
    return with(shared) {
        this@sharedLineBadge.sharedBounds(
            rememberSharedContentState("lineBadge-$lineId"),
            screen,
            resizeMode = androidx.compose.animation.SharedTransitionScope.ResizeMode.RemeasureToBounds,
        )
    }
}

/**
 * Lines ↔ My stops: the top bar's title and 🔔 ⚙ stay where they are while the list slides under them
 * (the title only fades to the new name). Does nothing where there is no shared scope (animations off).
 */
@OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedTopBar(part: String, fade: Boolean = false): Modifier {
    if (!TopBarTest.on) return this // Beta test only, switched on in Beta tools until the app closes
    val shared = LocalSharedScope.current ?: return this
    val screen = LocalTabScope.current ?: return this
    return with(shared) {
        if (fade) this@sharedTopBar.sharedBounds(rememberSharedContentState("topBar-$part"), screen)
        else this@sharedTopBar.sharedElement(rememberSharedContentState("topBar-$part"), screen)
    }
}

/** The phone's "Remove animations" (Accessibility / Developer options) is on: the app doesn't move either. */
val LocalSystemAnimOff = staticCompositionLocalOf { false }

/** Android's animator speed is 0 ("Remove animations"). */
fun systemAnimationsOff(context: android.content.Context): Boolean = runCatching {
    android.provider.Settings.Global.getFloat(
        context.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
    ) == 0f
}.getOrDefault(false)
