package com.nisredvoznje.app.ui

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nisredvoznje.app.data.AppClock
import com.nisredvoznje.app.data.Holidays
import com.nisredvoznje.app.data.AppStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/*
 * Little surprises (all of them stay still or away in Light mode, with animations off, and in battery saver):
 *  - Orthodox Easter (Good Friday – Easter Monday): painted eggs hang under the top bar instead of nothing
 *    (any theme; at Christmas it's the fairy lights) → [EasterEggs], drawn by ChristmasLights.
 *  - 1 January, 00:00–00:59: fireworks over the screen, once when you open the app.
 *  - Catppuccin theme: a little cat peeks over the bottom menu now and then; tap it and it ducks away.
 *  - More in MoreEggs.kt (Nišville, burek, night owl, shake, refresh, birthday, credits, bus game).
 *  - Help and about: tap the bus icon of "About this app" 7 times → a bus drives across and honks.
 */

/** The secret bus: Help and about counts the taps, the overlay drives it. */
object SecretBus {
    var runs by mutableLongStateOf(0L)
        private set
    private var taps = 0
    private var lastTap = 0L

    /** One tap on the bus icon; the 7th within a few seconds sends the bus. */
    fun tap() {
        val now = System.currentTimeMillis()
        taps = if (now - lastTap > 2500) 1 else taps + 1
        lastTap = now
        if (taps >= 7) { taps = 0; rainbow = false; runs = now; Hunt.found("bus") }
    }

    /** true = the next run is the rainbow bus. */
    var rainbow by mutableStateOf(false)
        private set

    /** Send the bus now (midnight, or the rainbow bus). */
    fun drive(rainbow: Boolean = false) {
        this.rainbow = rainbow
        runs = System.currentTimeMillis()
    }
}

/** Good Friday to Easter Monday (Orthodox), by the app's own date. */
fun isEasterToday(): Boolean {
    val d = AppClock.today()
    val e = Holidays.orthodoxEaster(d.year)
    return !d.isBefore(e.minusDays(2)) && !d.isAfter(e.plusDays(1))
}

/** The first hour of the new year. */
private fun isNewYearHour(): Boolean {
    val n = AppClock.now()
    return n.monthValue == 1 && n.dayOfMonth == 1 && n.hour == 0
}

/** Everything here, over the screens and under the tab bar (next to the Christmas snow). */
@Composable
fun ThemeEggsOverlay(animate: Boolean, style: AppStyle, bottomSpace: Dp) {
    val context = LocalContext.current
    // The secret bus always drives (you asked for it), just without the bounce when animations are off
    BusRun(animate, bottomSpace)
    LaunchedEffect(Unit) {
        Hunt.init(context)
        Eggs.countOpen(context)
        if (isEasterToday()) Hunt.found("easter")
    }
    // Midnight: at 00:00 a bus drives across (checked at the start of every minute)
    LaunchedEffect(Unit) {
        while (true) {
            val now = AppClock.now()
            if (now.hour == 0 && now.minute == 0) { SecretBus.drive(); Hunt.found("midnight") }
            delay(60_000L - (now.second * 1000L + now.nano / 1_000_000L))
        }
    }
    // 7 taps on the version number (About this app): the bus game
    if (Eggs.gameOpen) BusGameDialog { Eggs.gameOpen = false }
    if (!animate) return
    var saver by remember { mutableStateOf(false) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        saver = context.getSystemService(android.os.PowerManager::class.java)?.isPowerSaveMode == true
        onPauseOrDispose { }
    }
    if (saver) return
    if (remember { isNewYearHour() }) { FoundEgg("fireworks"); Fireworks() }
    // Serbian New Year (14 January, first hour): fireworks once more
    if (remember { HolidayEggs.isSerbianNewYearHour() }) { FoundEgg("serbian_ny"); Fireworks() }
    if (remember { Eggs.isNisville() }) NisvilleNotes()
    if (remember { Eggs.isBirthday() }) BirthdayConfetti()
    if (style == AppStyle.CATPPUCCIN && bottomSpace > 0.dp) PeekingCat(bottomSpace)
}

// ---------- Easter eggs under the top bar ----------

private val eggColors = listOf(Color(0xFFE5484D), Color(0xFFF2B33D), Color(0xFF4CAF7A), Color(0xFF5B9BE6), Color(0xFFB57EDC))

/** Painted eggs on a string (called by ChristmasLights when it's Easter); [swing] 0..1 sways them gently. */
fun DrawScope.drawEasterEggs(wire: Color, swing: Float) {
    val n = 9
    val sag = 5.dp.toPx()
    fun yAt(x: Float): Float { val seg = size.width / 3; val p = (x % seg) / seg; return 2.dp.toPx() + sin(p * Math.PI.toFloat()) * sag }
    val path = Path()
    path.moveTo(0f, yAt(0f))
    var x = 0f
    while (x <= size.width) { path.lineTo(x, yAt(x)); x += 4f }
    drawPath(path, wire, style = Stroke(1.dp.toPx()))
    val w = 7.dp.toPx()
    val h = 9.dp.toPx()
    for (i in 0 until n) {
        val bx = (i + 0.5f) * size.width / n + (if (i % 2 == 0) swing - 0.5f else 0.5f - swing) * 1.5f.dp.toPx()
        val top = yAt(bx) + 1.dp.toPx()
        val c = eggColors[i % eggColors.size]
        drawOval(c, Offset(bx - w / 2, top), Size(w, h))
        // A white zigzag stripe across the middle
        val stripe = Path().apply {
            val y0 = top + h * 0.5f
            moveTo(bx - w / 2 + 1f, y0)
            var sx = bx - w / 2 + 1f
            var up = true
            while (sx < bx + w / 2 - 1f) { sx += w / 6; lineTo(sx, y0 + if (up) -1.2f.dp.toPx() else 0f); up = !up }
        }
        drawPath(stripe, Color.White.copy(alpha = 0.85f), style = Stroke(1.dp.toPx()))
    }
}

// ---------- New Year fireworks ----------

private class Spark(var x: Float, var y: Float, val vx: Float, val vy: Float, val color: Color)
private class Burst(val sparks: List<Spark>, val born: Long)

@Composable
private fun Fireworks() {
    var running by remember { mutableStateOf(true) }
    if (!running) return
    val bursts = remember { mutableListOf<Burst>() }
    var frame by remember { mutableLongStateOf(0L) }
    val colors = listOf(Color(0xFFFFD54F), Color(0xFFFF6E6E), Color(0xFF7FDBFF), Color(0xFFB39DDB), Color(0xFF81C784), Color.White)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()
        LaunchedEffect(Unit) {
            val start = withFrameNanos { it }
            var nextBurst = start
            while (true) {
                val t = withFrameNanos { it }
                if (t - start > 9_000_000_000L && bursts.isEmpty()) break
                if (t >= nextBurst && t - start < 7_500_000_000L) {
                    val cx = wPx * (0.15f + Random.nextFloat() * 0.7f)
                    val cy = hPx * (0.12f + Random.nextFloat() * 0.3f)
                    val c = colors.random()
                    val sparks = List(36) { k ->
                        val a = (k / 36f) * 2 * Math.PI.toFloat()
                        val speed = 2.2f + Random.nextFloat() * 1.6f
                        Spark(cx, cy, cos(a) * speed, sin(a) * speed, if (k % 5 == 0) Color.White else c)
                    }
                    bursts += Burst(sparks, t)
                    nextBurst = t + (550L + Random.nextLong(450)) * 1_000_000L
                }
                bursts.removeAll { t - it.born > 1_600_000_000L }
                bursts.forEach { b -> b.sparks.forEach { s -> s.x += s.vx; s.y += s.vy + (t - b.born) / 1.6e9f * 1.4f } }
                frame = t
            }
            running = false
        }
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            frame // redraw every frame
            bursts.forEach { b ->
                val age = (frame - b.born) / 1.6e9f
                val alpha = (1f - age).coerceIn(0f, 1f)
                b.sparks.forEach { s -> drawCircle(s.color.copy(alpha = alpha), 2.6f.dp.toPx() * (1f - age * 0.5f), Offset(s.x, s.y)) }
            }
        }
    }
}

// ---------- Catppuccin: the peeking cat ----------

/** Every so often a cat peeks over the top edge of the bottom menu; tap it and it ducks away. */
@Composable
private fun PeekingCat(bottomSpace: Dp) {
    val peek = remember { Animatable(0f) }
    var visible by remember { mutableStateOf(false) }
    var side by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        delay(8_000L + Random.nextLong(10_000))
        while (true) {
            side = Random.nextInt(3)
            visible = true
            peek.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 260f))
            delay(4_500)
            peek.animateTo(0f, tween(450))
            visible = false
            delay(45_000L + Random.nextLong(45_000))
        }
    }
    var blinking by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        while (visible) { delay(1_800L + Random.nextLong(1_500)); blinking = true; delay(140); blinking = false }
    }
    if (!visible && peek.value == 0f) return
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = 56.dp
        val h = 40.dp
        val x = when (side) { 0 -> 40.dp; 1 -> (maxWidth - w) / 2 + 70.dp; else -> maxWidth - w - 40.dp }
        // A box that ends at the menu's top edge: the cat rises out of it, so it looks like it's behind the menu
        Box(
            Modifier.offset(x = x, y = maxHeight - bottomSpace - h + 6.dp).size(w, h).clipToBounds(),
        ) {
            Canvas(
                Modifier.fillMaxSize()
                    .offset(y = h * (1f - peek.value))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { Hunt.found("cat"); scope.launch { peek.animateTo(0f, tween(180)); visible = false } },
            ) { drawCat(cs.onSurface, cs.surface, blinking) }
        }
    }
}

/** A round grey cat head with ears, eyes, nose, whiskers and two paws on the edge. */
private fun DrawScope.drawCat(line: Color, bg: Color, blinking: Boolean) {
    val u = size.width / 56f
    val fur = Color(0xFF7C7F93) // Catppuccin "overlay" grey
    val inner = Color(0xFFF5C2E7) // pink
    // Ears
    drawPath(Path().apply { moveTo(12 * u, 16 * u); lineTo(16 * u, 2 * u); lineTo(24 * u, 12 * u); close() }, fur)
    drawPath(Path().apply { moveTo(44 * u, 16 * u); lineTo(40 * u, 2 * u); lineTo(32 * u, 12 * u); close() }, fur)
    drawPath(Path().apply { moveTo(15 * u, 13 * u); lineTo(17 * u, 6 * u); lineTo(21 * u, 11 * u); close() }, inner)
    drawPath(Path().apply { moveTo(41 * u, 13 * u); lineTo(39 * u, 6 * u); lineTo(35 * u, 11 * u); close() }, inner)
    // Head
    drawOval(fur, Offset(10 * u, 8 * u), Size(36 * u, 30 * u))
    // Eyes (a slow blink now and then)
    if (blinking) {
        drawLine(line, Offset(19 * u, 21 * u), Offset(24 * u, 21 * u), 1.6f * u)
        drawLine(line, Offset(32 * u, 21 * u), Offset(37 * u, 21 * u), 1.6f * u)
    } else {
        drawOval(Color(0xFFA6E3A1), Offset(19 * u, 17 * u), Size(5 * u, 6 * u))
        drawOval(Color(0xFFA6E3A1), Offset(32 * u, 17 * u), Size(5 * u, 6 * u))
        drawOval(Color(0xFF11111B), Offset(20.8f * u, 18 * u), Size(1.6f * u, 4 * u))
        drawOval(Color(0xFF11111B), Offset(33.8f * u, 18 * u), Size(1.6f * u, 4 * u))
    }
    // Nose and whiskers
    drawPath(Path().apply { moveTo(26.5f * u, 26 * u); lineTo(29.5f * u, 26 * u); lineTo(28 * u, 28 * u); close() }, inner)
    listOf(-1f, 1f).forEach { sgn ->
        drawLine(line.copy(alpha = 0.6f), Offset(28 * u + sgn * 5 * u, 28 * u), Offset(28 * u + sgn * 16 * u, 26 * u), 0.8f * u)
        drawLine(line.copy(alpha = 0.6f), Offset(28 * u + sgn * 5 * u, 29.5f * u), Offset(28 * u + sgn * 16 * u, 30.5f * u), 0.8f * u)
    }
    // Paws over the edge
    drawOval(fur, Offset(13 * u, 33 * u), Size(10 * u, 7 * u))
    drawOval(fur, Offset(33 * u, 33 * u), Size(10 * u, 7 * u))
    drawLine(bg.copy(alpha = 0.5f), Offset(16 * u, 36 * u), Offset(16 * u, 39 * u), 0.8f * u)
    drawLine(bg.copy(alpha = 0.5f), Offset(19 * u, 36 * u), Offset(19 * u, 39 * u), 0.8f * u)
    drawLine(bg.copy(alpha = 0.5f), Offset(37 * u, 36 * u), Offset(37 * u, 39 * u), 0.8f * u)
    drawLine(bg.copy(alpha = 0.5f), Offset(40 * u, 36 * u), Offset(40 * u, 39 * u), 0.8f * u)
}

// ---------- The secret bus ----------

/** After 7 taps on the bus icon: a city bus drives across the screen, just above the tab bar, and honks twice. */
@Composable
private fun BusRun(animate: Boolean, bottomSpace: Dp) {
    val runs = SecretBus.runs
    if (runs == 0L) return
    val context = LocalContext.current
    val cs = androidx.compose.material3.MaterialTheme.colorScheme
    val progress = remember(runs) { Animatable(0f) }
    var done by remember(runs) { mutableStateOf(false) }
    LaunchedEffect(runs) {
        honk(context)
        progress.animateTo(1f, tween(if (animate) 3200 else 2400, easing = LinearEasing))
        done = true
    }
    if (done) return
    val bob = if (animate) rememberInfiniteTransition(label = "secretBob")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(220), RepeatMode.Reverse), label = "bob").value else 0f
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = 110.dp
        val x = (maxWidth + w) * progress.value - w
        Canvas(
            Modifier.offset(x = x, y = maxHeight - bottomSpace - 56.dp - (bob * 2).dp).size(w, 50.dp).graphicsLayer(),
        ) {
            // The rainbow bus: its colour runs through the rainbow while it drives
            val body = if (SecretBus.rainbow) Color.hsv((progress.value * 720f) % 360f, 0.7f, 0.95f) else cs.primary
            drawCityBus(body, if (SecretBus.rainbow) Color.White else cs.onPrimary)
        }
    }
}

/** Two short beeps, like a bus horn (quiet when the phone is on silent). */
internal fun honk(context: Context) {
    runCatching {
        val am = context.getSystemService(android.media.AudioManager::class.java)
        if (am?.ringerMode != android.media.AudioManager.RINGER_MODE_NORMAL) return
        val tone = android.media.ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION, 70)
        Thread {
            runCatching {
                tone.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 160); Thread.sleep(260)
                tone.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 260); Thread.sleep(400)
            }
            tone.release()
        }.start()
    }
}

/** A city bus in the theme's main colour: windows, a door, wheels and the route sign "34A". */
private fun DrawScope.drawCityBus(body: Color, light: Color) {
    val u = size.width / 110f
    drawRoundRect(body, Offset(4 * u, 6 * u), Size(102 * u, 34 * u), CornerRadius(8 * u))
    val glass = Color(0xFFDDEEFF)
    for (i in 0 until 5) drawRoundRect(glass, Offset((10 + i * 16) * u, 11 * u), Size(12 * u, 12 * u), CornerRadius(2 * u))
    drawRoundRect(glass, Offset(92 * u, 11 * u), Size(10 * u, 16 * u), CornerRadius(3 * u)) // windscreen
    drawRoundRect(light.copy(alpha = 0.9f), Offset(70 * u, 26 * u), Size(10 * u, 13 * u), CornerRadius(1.5f * u)) // door
    drawRoundRect(Color(0xFF263238), Offset(30 * u, 1 * u), Size(30 * u, 6 * u), CornerRadius(1.5f * u)) // route sign
    drawRect(Color(0xFFFFC107), Offset(33 * u, 2.5f * u), Size(24 * u, 3 * u))
    drawCircle(Color(0xFFFFE082), 2.2f * u, Offset(104 * u, 34 * u)) // headlight
    listOf(24f, 84f).forEach { wx ->
        drawCircle(Color(0xFF263238), 7 * u, Offset(wx * u, 41 * u))
        drawCircle(Color(0xFFB0BEC5), 2.8f * u, Offset(wx * u, 41 * u))
    }
}
