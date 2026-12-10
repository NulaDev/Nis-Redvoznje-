package com.nisredvoznje.app.ui

import androidx.annotation.StringRes
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.unit.IntOffset
import com.nisredvoznje.app.R

/**
 * How screens change (Settings → Appearance → Screen transition).
 * [CLASSIC] is the app's original look; the rest are Material motion patterns to try out.
 * Screens with a live map always just fade (the map can't move smoothly with the screen).
 */
enum class TransitionStyle(val key: String, @StringRes val title: Int, @StringRes val desc: Int) {
    CLASSIC("classic", R.string.tr_classic, R.string.tr_classic_desc),
    FADE_THROUGH("fade", R.string.tr_fade, R.string.tr_fade_desc),
    AXIS_X("axis_x", R.string.tr_axis_x, R.string.tr_axis_x_desc),
    AXIS_Y("axis_y", R.string.tr_axis_y, R.string.tr_axis_y_desc),
    AXIS_Z("axis_z", R.string.tr_axis_z, R.string.tr_axis_z_desc),
    PUSH("push", R.string.tr_push, R.string.tr_push_desc),
    SPRING("spring", R.string.tr_spring, R.string.tr_spring_desc);

    companion object {
        fun of(key: String?): TransitionStyle = entries.firstOrNull { it.key == key } ?: CLASSIC
    }
}

// Material motion timings: the old screen leaves quickly, the new one settles in.
private const val OUT = 90
private const val IN = 210
private const val TOTAL = 300
private val fadeOutQuick = tween<Float>(OUT, easing = FastOutLinearInEasing)
private val fadeInLate = tween<Float>(IN, delayMillis = OUT, easing = LinearOutSlowInEasing)
private val moveF = tween<Float>(TOTAL, easing = FastOutSlowInEasing)
private val moveI = tween<IntOffset>(TOTAL, easing = FastOutSlowInEasing)
private val pushI = tween<IntOffset>(350, easing = FastOutSlowInEasing)
private val pushF = tween<Float>(350, easing = FastOutSlowInEasing)
/** A little overshoot: the new screen lands with a soft bounce. */
private val springI = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold)
private val springF = spring<Float>(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)

/** The screen coming in. [dir] = 1 going forward (deeper / tab to the right), -1 going back. */
fun TransitionStyle.enter(dir: Int): EnterTransition = when (this) {
    TransitionStyle.CLASSIC -> EnterTransition.None // handled by the original code in NisRedvoznjeApp
    TransitionStyle.FADE_THROUGH -> fadeIn(fadeInLate) + scaleIn(tween(IN, OUT, LinearOutSlowInEasing), initialScale = 0.92f)
    TransitionStyle.AXIS_X -> slideInHorizontally(moveI) { w -> w / 10 * dir } + fadeIn(fadeInLate)
    TransitionStyle.AXIS_Y -> slideInVertically(moveI) { h -> h / 14 * dir } + fadeIn(fadeInLate)
    TransitionStyle.AXIS_Z -> scaleIn(moveF, initialScale = if (dir > 0) 0.8f else 1.1f) + fadeIn(fadeInLate)
    TransitionStyle.PUSH -> slideInHorizontally(pushI) { w -> if (dir > 0) w else -w / 3 }
    TransitionStyle.SPRING ->
        if (dir > 0) slideInHorizontally(springI) { w -> w }
        else slideInHorizontally(springI) { w -> -w / 4 } + scaleIn(springF, initialScale = 0.94f)
}

/** The screen going away. */
fun TransitionStyle.exit(dir: Int): ExitTransition = when (this) {
    TransitionStyle.CLASSIC -> ExitTransition.None
    TransitionStyle.FADE_THROUGH -> fadeOut(fadeOutQuick)
    TransitionStyle.AXIS_X -> slideOutHorizontally(moveI) { w -> -w / 10 * dir } + fadeOut(fadeOutQuick)
    TransitionStyle.AXIS_Y -> slideOutVertically(moveI) { h -> -h / 14 * dir } + fadeOut(fadeOutQuick)
    TransitionStyle.AXIS_Z -> scaleOut(moveF, targetScale = if (dir > 0) 1.1f else 0.8f) + fadeOut(fadeOutQuick)
    TransitionStyle.PUSH ->
        if (dir > 0) slideOutHorizontally(pushI) { w -> -w / 3 } + fadeOut(pushF, targetAlpha = 0.6f)
        else slideOutHorizontally(pushI) { w -> w }
    TransitionStyle.SPRING ->
        if (dir > 0) slideOutHorizontally(moveI) { w -> -w / 4 } + scaleOut(moveF, targetScale = 0.94f) + fadeOut(moveF, targetAlpha = 0.6f)
        else slideOutHorizontally(moveI) { w -> w }
}
