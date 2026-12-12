package com.nisredvoznje.app.ui

import androidx.annotation.StringRes
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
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
enum class TransitionStyle(val key: String, @StringRes val title: Int, @StringRes val desc: Int, @StringRes val short: Int) {
    CLASSIC("classic", R.string.tr_classic, R.string.tr_classic_desc, R.string.tr_classic_short),
    FADE_THROUGH("fade", R.string.tr_fade, R.string.tr_fade_desc, R.string.tr_fade_short),
    AXIS_X("axis_x", R.string.tr_axis_x, R.string.tr_axis_x_desc, R.string.tr_axis_x_short),
    AXIS_Y("axis_y", R.string.tr_axis_y, R.string.tr_axis_y_desc, R.string.tr_axis_y_short),
    AXIS_Z("axis_z", R.string.tr_axis_z, R.string.tr_axis_z_desc, R.string.tr_axis_z_short),
    PUSH("push", R.string.tr_push, R.string.tr_push_desc, R.string.tr_push_short),
    SPRING("spring", R.string.tr_spring, R.string.tr_spring_desc, R.string.tr_spring_short),
    /** Like Google's apps: swiping back shrinks the screen in place, it only leaves when you let go. */
    ANDROID("android", R.string.tr_android, R.string.tr_android_desc, R.string.tr_android_short);

    companion object {
        fun of(key: String?): TransitionStyle = entries.firstOrNull { it.key == key } ?: SPRING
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
/**
 * A little overshoot: the new screen lands with a soft bounce. Slightly stiffer than "medium low"
 * so it settles sooner (both screens are drawn until it stops).
 */
private val springI = spring(dampingRatio = 0.78f, stiffness = 550f, visibilityThreshold = IntOffset.VisibilityThreshold)
/** The old screen moves on a plain curve, no bounce. */
private val springOutI = tween<IntOffset>(280, easing = FastOutSlowInEasing)

// Android style back: the time runs with your finger while you swipe back, and a normal swipe reaches about
// a quarter to a third of it. So the shrink (to 90%, plus a small nudge) happens in the first 30%; right after
// that the screen leaves, fast at the start, so it reacts the moment you let go (no waiting part).
private const val ANDROID_MS = 400
private const val ANDROID_HOLD = 0.3f
private val androidShrink = androidx.compose.animation.core.Easing { f -> (f / ANDROID_HOLD).coerceAtMost(1f) }
private val androidSlide = androidx.compose.animation.core.Easing { f ->
    if (f < ANDROID_HOLD) f / ANDROID_HOLD * 0.06f
    else { val t = (f - ANDROID_HOLD) / (1f - ANDROID_HOLD); 0.06f + (1f - (1f - t) * (1f - t)) * 0.94f }
}
private val androidFade = androidx.compose.animation.core.Easing { f -> if (f < 0.45f) 0f else (f - 0.45f) / 0.55f }

/** The screen coming in. [dir] = 1 going forward (deeper / tab to the right), -1 going back. */
fun TransitionStyle.enter(dir: Int): EnterTransition = when (this) {
    TransitionStyle.CLASSIC -> EnterTransition.None // handled by the original code in NisRedvoznjeApp
    TransitionStyle.FADE_THROUGH -> fadeIn(fadeInLate) + scaleIn(tween(IN, OUT, LinearOutSlowInEasing), initialScale = 0.92f)
    TransitionStyle.AXIS_X -> slideInHorizontally(moveI) { w -> w / 10 * dir } + fadeIn(fadeInLate)
    TransitionStyle.AXIS_Y -> slideInVertically(moveI) { h -> h / 14 * dir } + fadeIn(fadeInLate)
    TransitionStyle.AXIS_Z -> scaleIn(moveF, initialScale = if (dir > 0) 0.8f else 1.1f) + fadeIn(fadeInLate)
    TransitionStyle.PUSH -> slideInHorizontally(pushI) { w -> if (dir > 0) w else -w / 3 }
    // Only sliding, no fade or zoom: a fading/zooming screen is drawn into an extra layer every frame (stutter)
    TransitionStyle.SPRING -> slideInHorizontally(springI) { w -> if (dir > 0) w else -w / 4 }
    // Forward: a short slide with a fade. Back: the screen underneath just brightens while the top one shrinks
    TransitionStyle.ANDROID ->
        if (dir > 0) slideInHorizontally(moveI) { w -> w / 10 } + fadeIn(fadeInLate)
        else fadeIn(tween(ANDROID_MS), initialAlpha = 0.6f)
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
    TransitionStyle.SPRING -> slideOutHorizontally(springOutI) { w -> if (dir > 0) -w / 4 else w }
    TransitionStyle.ANDROID ->
        if (dir > 0) slideOutHorizontally(moveI) { w -> -w / 10 } + fadeOut(fadeOutQuick)
        else scaleOut(tween(ANDROID_MS, easing = androidShrink), targetScale = 0.9f) +
            slideOutHorizontally(tween(ANDROID_MS, easing = androidSlide)) { it } +
            fadeOut(tween(ANDROID_MS, easing = androidFade))
}

/**
 * Switching bottom tabs: both screens move together like a carousel (same speed, no gap),
 * so nothing of the old tab is left showing at the edge (it was visible with U blizini's map).
 * [dir] = 1 to a tab on the right, -1 to the left.
 */
fun TransitionStyle.tabEnter(dir: Int): EnterTransition = when (this) {
    TransitionStyle.ANDROID -> slideInHorizontally(moveI) { w -> w / 10 * dir } + fadeIn(fadeInLate)
    TransitionStyle.SPRING -> slideInHorizontally(springI) { w -> w * dir }
    TransitionStyle.PUSH -> slideInHorizontally(pushI) { w -> w * dir }
    else -> enter(dir)
}

fun TransitionStyle.tabExit(dir: Int): ExitTransition = when (this) {
    TransitionStyle.ANDROID -> slideOutHorizontally(moveI) { w -> -w / 10 * dir } + fadeOut(fadeOutQuick)
    TransitionStyle.SPRING -> slideOutHorizontally(springI) { w -> -w * dir }
    TransitionStyle.PUSH -> slideOutHorizontally(pushI) { w -> -w * dir }
    else -> exit(dir)
}


/**
 * For the little preview in Settings → Appearance: the same motion as between real screens.
 * Classic lives in NisRedvoznjeApp, so it's copied here (slide + fade).
 */
fun TransitionStyle.previewEnter(dir: Int): EnterTransition = when (this) {
    TransitionStyle.CLASSIC ->
        if (dir > 0) slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(300))
        else slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { -it / 4 } + fadeIn(tween(300), initialAlpha = 0.4f)
    else -> enter(dir)
}

fun TransitionStyle.previewExit(dir: Int): ExitTransition = when (this) {
    TransitionStyle.CLASSIC ->
        if (dir > 0) slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { -it / 4 } + fadeOut(tween(300), targetAlpha = 0.4f)
        else slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(300))
    else -> exit(dir)
}
