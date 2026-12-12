package com.nisredvoznje.app.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.Month
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** The Christmas look (Settings → Look → Božić) is on: decorations show. */
val LocalChristmas = compositionLocalOf { false }

private val berry = Color(0xFFE5484D)
private val gold = Color(0xFFE8B84A)
private val pine = Color(0xFF2E8B57)
private val ice = Color(0xFF7FB8E8)
private val snow = Color(0xFFF7F4EE)

/** Shaking the phone (Christmas look): the snow turns into a blizzard for 3 s, like a snow globe. */
private object Blizzard { var until by mutableLongStateOf(0L) }

/**
 * Snow over the screens (under the tab bar), the shake-for-a-blizzard surprise, and on Christmas Eve and Day
 * (24–25 Dec, and 6–7 Jan for the Orthodox Christmas) a little bus with a tree on its roof that drives across
 * the screen once a day. Draws nothing unless the Christmas look is on; no movement with animations off.
 */
@Composable
fun ChristmasOverlay(animate: Boolean, bottomSpace: androidx.compose.ui.unit.Dp) {
    if (!LocalChristmas.current || !animate) return
    val context = LocalContext.current
    // Battery saver on: keep the decorations still (no snow, shake or bus)
    var saver by remember { mutableStateOf(false) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        saver = context.getSystemService(android.os.PowerManager::class.java)?.isPowerSaveMode == true
        onPauseOrDispose { }
    }
    if (saver) return
    ShakeListener(context)
    // Own drawing layer: the snow redraws alone, not the screens under it
    Snowfall(Modifier.fillMaxSize().graphicsLayer())
    HolidayBus(context, bottomSpace)
}

private class Flake(var x: Float, var y: Float, val r: Float, val speed: Float, val sway: Float, val phase: Float)

/** Light snowfall: small soft flakes drifting down; a blizzard after a shake. */
@Composable
private fun Snowfall(modifier: Modifier) {
    val flakes = remember { List(70) { Flake(Random.nextFloat(), Random.nextFloat(), 1.2f + Random.nextFloat() * 2.4f, 0.025f + Random.nextFloat() * 0.04f, 0.01f + Random.nextFloat() * 0.02f, Random.nextFloat() * 6.28f) } }
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) withFrameNanos { t ->
            // At most 30 pictures a second: snow looks the same and costs half the battery
            if (last != 0L && t - last < 33_000_000L) return@withFrameNanos
            val dt = if (last == 0L) 0f else ((t - last) / 1e9f).coerceAtMost(0.07f)
            last = t
            val storm = System.currentTimeMillis() < Blizzard.until
            flakes.forEach { f ->
                f.y += f.speed * dt * (if (storm) 4.5f else 1f)
                if (storm) f.x += 0.12f * dt
                if (f.y > 1.03f) { f.y = -0.03f; f.x = Random.nextFloat() }
                if (f.x > 1.02f) f.x -= 1.04f
            }
            frame = t
        }
    }
    val light = androidx.compose.material3.MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val flakeColor = if (light) Color(0xFF8FA6BC).copy(alpha = 0.55f) else snow.copy(alpha = 0.55f)
    Canvas(modifier) {
        val storm = System.currentTimeMillis() < Blizzard.until
        val sec = frame / 1e9f
        val count = if (storm) flakes.size else flakes.size / 2 // light snow normally, all flakes in a blizzard
        for (i in 0 until count) {
            val f = flakes[i]
            val x = (f.x + sin(sec * 0.8f + f.phase) * f.sway) * size.width
            drawCircle(flakeColor, radius = f.r * density, center = Offset(x, f.y * size.height))
        }
    }
}

/** Listens for a shake while the Christmas look is on. */
@Composable
private fun ShakeListener(context: Context) {
    // Only while the app is on screen (resumed): no sensor in the background
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        val sm = context.getSystemService(SensorManager::class.java)
        val acc = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        var lastShake = 0L
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val g = kotlin.math.sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]) / SensorManager.GRAVITY_EARTH
                val now = System.currentTimeMillis()
                if (g > 2.6f && now - lastShake > 800) { lastShake = now; Blizzard.until = now + 3000 }
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
        }
        if (acc != null) sm.registerListener(listener, acc, SensorManager.SENSOR_DELAY_UI)
        onPauseOrDispose { sm?.unregisterListener(listener) }
    }
}

/** Christmas Eve and Day, Catholic and Orthodox (the app's own date, so Beta's pretend date works). */
private fun isHolidayToday(): Boolean {
    val d = com.nisredvoznje.app.data.AppClock.today()
    return (d.month == Month.DECEMBER && d.dayOfMonth in 24..25) || (d.month == Month.JANUARY && d.dayOfMonth in 6..7)
}

/** The holiday bus: once a day on those days it drives across the screen, just above the tab bar. */
@Composable
private fun HolidayBus(context: Context, bottomSpace: androidx.compose.ui.unit.Dp) {
    val prefs = remember { context.getSharedPreferences("christmas", Context.MODE_PRIVATE) }
    val today = remember { com.nisredvoznje.app.data.AppClock.today().toEpochDay() }
    var show by remember { mutableStateOf(isHolidayToday() && prefs.getLong("bus_day", -1) != today) }
    if (!show) return
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        prefs.edit().putLong("bus_day", today).apply()
        kotlinx.coroutines.delay(1200)
        progress.animateTo(1f, tween(7000, easing = LinearEasing))
        show = false
    }
    val bounce = rememberInfiniteTransition(label = "busBounce")
    val bob by bounce.animateFloat(0f, 1f, infiniteRepeatable(tween(260), RepeatMode.Reverse), label = "bob")
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = 96.dp
        val x = (maxWidth + w) * progress.value - w
        Canvas(
            Modifier.offset(x = x, y = maxHeight - bottomSpace - 60.dp - (bob * 2).dp).size(w, 56.dp).graphicsLayer(),
        ) { drawHolidayBus() }
    }
}

/** A tiny red bus with windows, wheels, a tree with a star on its roof, and fairy lights along its side. */
private fun DrawScope.drawHolidayBus() {
    val u = size.width / 96f
    // Tree on the roof
    val tree = Path().apply {
        moveTo(48 * u, 2 * u); lineTo(60 * u, 20 * u); lineTo(36 * u, 20 * u); close()
        moveTo(48 * u, 8 * u); lineTo(63 * u, 26 * u); lineTo(33 * u, 26 * u); close()
    }
    drawPath(tree, pine)
    drawCircle(gold, 2.6f * u, Offset(48 * u, 3 * u))
    drawRect(Color(0xFF6D4C41), Offset(46 * u, 26 * u), Size(4 * u, 3 * u))
    // Body
    drawRoundRect(berry, Offset(4 * u, 28 * u), Size(88 * u, 20 * u), CornerRadius(6 * u))
    for (i in 0 until 5) drawRoundRect(Color(0xFFDDEEFF), Offset((10 + i * 15) * u, 31 * u), Size(11 * u, 7 * u), CornerRadius(2 * u))
    drawRoundRect(Color(0xFFDDEEFF), Offset(84 * u, 31 * u), Size(6 * u, 9 * u), CornerRadius(2 * u)) // windscreen
    // Fairy lights
    val bulbs = listOf(gold, pine, ice, gold, pine, ice, gold)
    bulbs.forEachIndexed { i, c -> drawCircle(c, 1.6f * u, Offset((12 + i * 12) * u, 43 * u)) }
    // Wheels
    listOf(22f, 72f).forEach { wx ->
        drawCircle(Color(0xFF263238), 6 * u, Offset(wx * u, 49 * u))
        drawCircle(Color(0xFFB0BEC5), 2.4f * u, Offset(wx * u, 49 * u))
    }
}

/** A string of small blinking lights hanging under the top bar (Lines and My stops). */
@Composable
fun ChristmasLights(animate: Boolean) {
    // Orthodox Easter (Good Friday – Easter Monday), any theme: painted eggs on the string instead
    val easter = remember { isEasterToday() }
    if (easter && !LocalChristmas.current) {
        val swing = if (animate) {
            rememberInfiniteTransition(label = "eggs").animateFloat(0f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "swing").value
        } else 0.5f
        val wire = androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant
        Canvas(Modifier.fillMaxWidth().height(18.dp).graphicsLayer()) { drawEasterEggs(wire, swing) }
        return
    }
    if (!LocalChristmas.current) return
    val blink = if (animate) {
        val t = rememberInfiniteTransition(label = "lights")
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "blink").value
    } else 1f
    val wire = androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.fillMaxWidth().height(14.dp).graphicsLayer()) { // own layer: blinking doesn't redraw the bar
        val n = 15
        val sag = 5.dp.toPx()
        val path = Path()
        fun yAt(x: Float): Float { val seg = size.width / 3; val p = (x % seg) / seg; return 2.dp.toPx() + sin(p * PI.toFloat()) * sag }
        path.moveTo(0f, yAt(0f))
        var x = 0f
        while (x <= size.width) { path.lineTo(x, yAt(x)); x += 4f }
        drawPath(path, wire, style = Stroke(1.dp.toPx()))
        val colors = listOf(berry, gold, pine, ice)
        for (i in 0 until n) {
            val bx = (i + 0.5f) * size.width / n
            val on = if (i % 2 == 0) blink else 1f - blink
            val c = colors[i % colors.size]
            drawCircle(c.copy(alpha = 0.35f + 0.65f * on), 3.dp.toPx(), Offset(bx, yAt(bx) + 4.dp.toPx()))
        }
    }
}

/** Snow resting on the top edge of the tab bar (drawn just over its edge). */
fun Modifier.snowCap(on: Boolean): Modifier = if (!on) this else drawWithContent {
    drawContent()
    val h = size.height
    val r = h * 0.09f
    var x = h * 0.55f
    var i = 0
    while (x < size.width - h * 0.55f) {
        val rr = r * (0.75f + 0.35f * ((i * 37) % 7) / 7f)
        // A soft shadow under each lump, so the snow also shows on a light tab bar
        drawCircle(Color(0x33000000), rr, Offset(x, rr * 0.35f + 1.5f * density))
        drawCircle(snow, rr, Offset(x, rr * 0.35f))
        x += rr * 1.5f
        i++
    }
}

/** A tiny tree with a star at the top-right of the selected tab. */
fun Modifier.tabTree(on: Boolean): Modifier = if (!on) this else drawWithContent {
    drawContent()
    val s = 12.dp.toPx()
    val cx = size.width - s * 0.9f
    val top = 2.dp.toPx()
    val tree = Path().apply {
        moveTo(cx, top); lineTo(cx + s * 0.45f, top + s * 0.6f); lineTo(cx - s * 0.45f, top + s * 0.6f); close()
        moveTo(cx, top + s * 0.25f); lineTo(cx + s * 0.55f, top + s * 0.95f); lineTo(cx - s * 0.55f, top + s * 0.95f); close()
    }
    drawPath(tree, pine)
    drawCircle(gold, s * 0.12f, Offset(cx, top))
}

/** A Santa hat that pops onto a line number while you press its row. */
fun Modifier.santaHat(pressed: Boolean): Modifier = composed {
    val christmas = LocalChristmas.current
    val k by animateFloatAsState(if (christmas && pressed) 1f else 0f, label = "hat")
    if (k == 0f) this else this.drawWithContent {
        drawContent()
        val s = 22.dp.toPx() * k
        val ox = -s * 0.2f
        val oy = -s * 0.35f
        rotate(-18f, pivot = Offset(ox + s / 2, oy + s / 2)) {
            val hat = Path().apply {
                moveTo(ox + s * 0.1f, oy + s * 0.78f)
                quadraticBezierTo(ox + s * 0.45f, oy - s * 0.05f, ox + s * 0.95f, oy + s * 0.2f)
                lineTo(ox + s * 0.9f, oy + s * 0.78f)
                close()
            }
            drawPath(hat, berry)
            drawRoundRect(snow, Offset(ox, oy + s * 0.68f), Size(s, s * 0.24f), CornerRadius(s * 0.12f))
            drawCircle(snow, s * 0.13f, Offset(ox + s * 0.97f, oy + s * 0.2f))
        }
    }
}
