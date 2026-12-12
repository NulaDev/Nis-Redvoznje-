package com.nisredvoznje.app.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.AppClock
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/*
 * More little surprises (4.21.0). None of them ever changes or hides a bus time.
 *  - Nišville (jazz festival, [NISVILLE_FROM]–[NISVILLE_TO] August): music notes float up over the app.
 *  - Search "burek" on Lines: a bakery card.  Search "stefan": who made the app.
 *  - 01:00–03:59: a "get home safe" moon card on top of Lines and My stops.
 *  - Shake the phone on My stops: the list wobbles and says shaking won't help.
 *  - Pull to refresh Lines 10 times in a minute: "Polako, polako!".
 *  - The app's birthday ([BIRTHDAY_MONTH]/[BIRTHDAY_DAY]): confetti, once that day.
 *  - Tap the version number (About this app) 7 times: a little bus game.
 * 4.22.0:
 *  - Friday the 13th: line 13 wears a ghost.  Search "tvrđava": a walk tip.  Search "42" (no such line): the answer.
 *  - Long-press the title of a main screen: headlights (the title glows amber) and a beep.
 *  - 100th time you open the app: a one-time card.  First open in December: a winter card.
 *  - Tap the Colors icon (Settings → Look) 10 times: a rainbow bus.  At 00:00 a bus drives across.
 */

const val NISVILLE_FROM = 8
const val NISVILLE_TO = 18
const val BIRTHDAY_MONTH = 12
const val BIRTHDAY_DAY = 2

object Eggs {
    fun isNisville(): Boolean = AppClock.today().let { it.monthValue == 8 && it.dayOfMonth in NISVILLE_FROM..NISVILLE_TO }
    fun isNightOwl(): Boolean = AppClock.now().hour in 1..3
    fun isBirthday(): Boolean = AppClock.today().let { it.monthValue == BIRTHDAY_MONTH && it.dayOfMonth == BIRTHDAY_DAY }

    /** Pull-to-refresh on Lines: true on the 10th pull within a minute. */
    private val pulls = ArrayDeque<Long>()
    fun pulled(): Boolean {
        val now = System.currentTimeMillis()
        pulls.addLast(now)
        while (pulls.isNotEmpty() && now - pulls.first() > 60_000) pulls.removeFirst()
        if (pulls.size >= 10) { pulls.clear(); return true }
        return false
    }

    fun isFriday13(): Boolean = AppClock.today().let { it.dayOfMonth == 13 && it.dayOfWeek == java.time.DayOfWeek.FRIDAY }

    /** Long-press on a main screen's title: the time the headlights went on (the title glows for a second). */
    var lightsAt by mutableLongStateOf(0L)
    fun headlights(context: Context) { lightsAt = System.currentTimeMillis(); honk(context) }

    /** Taps on the Colors icon: the 10th within a few seconds sends a rainbow bus. */
    private var colorTaps = 0
    private var lastColorTap = 0L
    fun colorsTap() {
        val now = System.currentTimeMillis()
        colorTaps = if (now - lastColorTap > 2500) 1 else colorTaps + 1
        lastColorTap = now
        if (colorTaps >= 10) { colorTaps = 0; SecretBus.drive(rainbow = true) }
    }

    /** One-time cards on Lines: the 100th app open, and the first open each December. */
    var show100 by mutableStateOf(false)
    var showWinter by mutableStateOf(false)
    private var counted = false
    fun countOpen(context: Context) {
        if (counted) return
        counted = true
        val prefs = context.getSharedPreferences("eggs", Context.MODE_PRIVATE)
        val opens = prefs.getInt("opens", 0) + 1
        prefs.edit().putInt("opens", opens).apply()
        if (opens >= 100 && !prefs.getBoolean("open100_shown", false)) {
            show100 = true
            prefs.edit().putBoolean("open100_shown", true).apply()
        }
        val today = AppClock.today()
        if (today.monthValue == 12 && prefs.getInt("winter_year", 0) != today.year) {
            showWinter = true
            prefs.edit().putInt("winter_year", today.year).apply()
        }
    }

    /** Taps on the version number: the 7th within a few seconds opens the bus game. */
    var gameOpen by mutableStateOf(false)
    private var taps = 0
    private var lastTap = 0L
    fun versionTap() {
        val now = System.currentTimeMillis()
        taps = if (now - lastTap > 2500) 1 else taps + 1
        lastTap = now
        if (taps >= 7) { taps = 0; gameOpen = true }
    }
}

/** A small card in a list: big emoji on the left, a line of text. Tap to hide it (if [onClose] is given). */
@Composable
fun EggCard(emoji: String, text: String, onClose: (() -> Unit)? = null) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        modifier = Modifier.fillMaxWidth().then(if (onClose != null) Modifier.clickable(onClick = onClose) else Modifier),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 30.sp)
            Spacer(Modifier.width(14.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
        }
    }
}

/** Calls [onShake] when the phone is shaken hard (at most once a second). */
@Composable
fun ShakeListener(enabled: Boolean, onShake: () -> Unit) {
    if (!enabled) return
    val context = LocalContext.current
    val latest by rememberUpdatedState(onShake)
    DisposableEffect(Unit) {
        val sm = context.getSystemService(SensorManager::class.java)
        val acc = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        var last = 0L
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val g = sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]) / SensorManager.GRAVITY_EARTH
                val now = System.currentTimeMillis()
                if (g > 2.6f && now - last > 1000) { last = now; latest() }
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (acc != null) sm?.registerListener(listener, acc, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm?.unregisterListener(listener) }
    }
}

/** A short wobble (degrees) after each shake: feed it to graphicsLayer(rotationZ = …). */
@Composable
fun rememberWobble(trigger: Long): Float {
    var angle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(trigger) {
        if (trigger == 0L) return@LaunchedEffect
        val start = withFrameNanos { it }
        while (true) {
            val t = (withFrameNanos { it } - start) / 1e9f
            if (t > 0.7f) break
            angle = sin(t * 40f) * 2.2f * (1f - t / 0.7f)
        }
        angle = 0f
    }
    return angle
}

fun eggToast(context: Context, text: String) {
    android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_SHORT).show()
}

// ---------- Over the whole app ----------

/** Nišville: a few music notes drift up and fade. */
@Composable
fun NisvilleNotes() {
    val tint = MaterialTheme.colorScheme.tertiary
    val notes = remember { List(7) { Triple(Random.nextFloat(), Random.nextFloat(), if (it % 2 == 0) "♪" else "♫") } }
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) time = (withFrameNanos { it } - start) / 1e9f
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        notes.forEachIndexed { i, (x, phase, glyph) ->
            val p = ((time / 14f) + phase) % 1f // one trip up every 14 s
            val alpha = (if (p < 0.15f) p / 0.15f else 1f - p) * 0.35f
            Text(
                glyph,
                color = tint.copy(alpha = alpha.coerceIn(0f, 1f)),
                fontSize = (18 + (i % 3) * 6).sp,
                modifier = Modifier.padding(
                    start = maxWidth * (0.05f + x * 0.85f) + (sin(time * 1.3f + i) * 10).dp,
                    top = maxHeight * (1f - p),
                ),
            )
        }
    }
}

/** The app's birthday: confetti falls once that day (remembered, so it doesn't repeat on every start). */
@Composable
fun BirthdayConfetti() {
    val context = LocalContext.current
    val today = remember { AppClock.today().toString() }
    val prefs = remember { context.getSharedPreferences("eggs", Context.MODE_PRIVATE) }
    var show by remember { mutableStateOf(prefs.getString("birthday", "") != today) }
    if (!show) return
    LaunchedEffect(Unit) {
        prefs.edit().putString("birthday", today).apply()
        eggToast(context, context.getString(R.string.egg_birthday))
    }
    val colors = listOf(Color(0xFFE5484D), Color(0xFFF2B33D), Color(0xFF4CAF7A), Color(0xFF5B9BE6), Color(0xFFB57EDC))
    val bits = remember { List(70) { floatArrayOf(Random.nextFloat(), Random.nextFloat() * 0.6f, 0.6f + Random.nextFloat() * 0.8f, Random.nextFloat() * 6.28f) } }
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (time < 4.5f) time = (withFrameNanos { it } - start) / 1e9f
        show = false
    }
    Canvas(Modifier.fillMaxSize()) {
        bits.forEachIndexed { i, b ->
            val y = (time * b[2] - b[1]) * size.height * 0.45f
            if (y < -20f || y > size.height) return@forEachIndexed
            val x = b[0] * size.width + sin(time * 3f + b[3]) * 18.dp.toPx()
            drawRoundRect(
                colors[i % colors.size],
                topLeft = Offset(x, y),
                size = Size(6.dp.toPx(), (10 + 4 * sin(time * 8f + b[3])).dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx()),
            )
        }
    }
}

// ---------- The bus game (7 taps on the version) ----------

/**
 * Drive the bus along a road with 4 stops. Hold "Brake" to slow down; a stop you pass slowly (under the
 * stop sign) picks up its passengers. Pass too fast and they wave you off. 45 seconds, best score saved.
 */
@Composable
fun BusGameDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("eggs", Context.MODE_PRIVATE) }
    var best by remember { mutableIntStateOf(prefs.getInt("bus_game_best", 0)) }
    var round by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var timeLeft by remember { mutableFloatStateOf(45f) }
    var x by remember { mutableFloatStateOf(0f) } // 0..1 along the road
    var speed by remember { mutableFloatStateOf(0.12f) }
    var braking by remember { mutableStateOf(false) }
    val stops = remember(round) { mutableListOf(0.2f, 0.42f, 0.64f, 0.86f) }
    val waiting = remember(round) { IntArray(4) { 1 + Random.nextInt(5) } }
    var lastMsg by remember { mutableStateOf("") }
    var msgAt by remember { mutableLongStateOf(0L) }
    val over = timeLeft <= 0f
    val cs = MaterialTheme.colorScheme

    LaunchedEffect(round) {
        var prev = withFrameNanos { it }
        while (timeLeft > 0f) {
            val now = withFrameNanos { it }
            val dt = ((now - prev) / 1e9f).coerceAtMost(0.05f)
            prev = now
            timeLeft -= dt
            speed = if (braking) (speed - 0.25f * dt).coerceAtLeast(0.015f) else (speed + 0.08f * dt).coerceAtMost(0.22f)
            val before = x
            x += speed * dt
            stops.forEachIndexed { i, s ->
                if (before < s && x >= s && waiting[i] > 0) {
                    if (speed < 0.05f) {
                        score += waiting[i]
                        lastMsg = context.getString(R.string.egg_game_picked, waiting[i])
                    } else lastMsg = context.getString(R.string.egg_game_missed)
                    msgAt = System.currentTimeMillis()
                    waiting[i] = 0
                }
            }
            if (x >= 1f) { // next lap: fresh passengers
                x = 0f
                for (i in waiting.indices) waiting[i] = 1 + Random.nextInt(5)
            }
        }
        if (score > best) { best = score; prefs.edit().putInt("bus_game_best", score).apply() }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(
            shape = RoundedCornerShape(32.dp),
            colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHigh),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.egg_game_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.egg_game_help), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.egg_game_score, score), style = MaterialTheme.typography.titleMedium)
                    Text("⏱ ${timeLeft.coerceAtLeast(0f).toInt()} s", style = MaterialTheme.typography.titleMedium)
                }
                // The road
                Canvas(Modifier.fillMaxWidth().height(110.dp).background(cs.surfaceContainer, RoundedCornerShape(20.dp))) {
                    val roadY = size.height * 0.68f
                    drawLine(cs.outline, Offset(0f, roadY), Offset(size.width, roadY), 4.dp.toPx())
                    stops.forEachIndexed { i, s ->
                        val sx = s * size.width
                        drawLine(cs.tertiary, Offset(sx, roadY), Offset(sx, roadY - 46.dp.toPx()), 3.dp.toPx())
                        drawRoundRect(cs.tertiary, Offset(sx - 9.dp.toPx(), roadY - 58.dp.toPx()), Size(18.dp.toPx(), 14.dp.toPx()), CornerRadius(4.dp.toPx()))
                        repeat(waiting[i]) { k ->
                            drawCircle(cs.secondary, 4.dp.toPx(), Offset(sx + (10 + k * 9).dp.toPx(), roadY - 10.dp.toPx()))
                        }
                    }
                    val bw = 46.dp.toPx(); val bh = 22.dp.toPx()
                    val bx = x * size.width - bw / 2
                    drawRoundRect(cs.primary, Offset(bx, roadY - bh - 6.dp.toPx()), Size(bw, bh), CornerRadius(6.dp.toPx()))
                    repeat(3) { k ->
                        drawRoundRect(cs.onPrimary, Offset(bx + (5 + k * 13).dp.toPx(), roadY - bh - 2.dp.toPx()), Size(9.dp.toPx(), 7.dp.toPx()), CornerRadius(2.dp.toPx()))
                    }
                    drawCircle(cs.onSurface, 4.dp.toPx(), Offset(bx + 10.dp.toPx(), roadY - 5.dp.toPx()))
                    drawCircle(cs.onSurface, 4.dp.toPx(), Offset(bx + bw - 10.dp.toPx(), roadY - 5.dp.toPx()))
                }
                val showMsg = System.currentTimeMillis() - msgAt < 1500 && !over
                Text(
                    when {
                        over -> stringResource(R.string.egg_game_over, score, best)
                        showMsg -> lastMsg
                        else -> " "
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!over) {
                    // Hold to brake
                    Box(
                        Modifier.fillMaxWidth().height(64.dp)
                            .background(if (braking) cs.error else cs.primary, RoundedCornerShape(32.dp))
                            .pointerHold { braking = it },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.egg_game_brake), color = if (braking) cs.onError else cs.onPrimary, style = MaterialTheme.typography.titleMedium)
                    }
                } else {
                    Button(
                        onClick = { score = 0; timeLeft = 45f; x = 0f; speed = 0.12f; round++ },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.egg_game_again)) }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.close)) }
            }
        }
    }
}

/** true while a finger is down on this element, false when it lifts. */
private fun Modifier.pointerHold(onHold: (Boolean) -> Unit): Modifier = this.then(
    Modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val e = awaitPointerEvent()
                onHold(e.changes.any { it.pressed })
            }
        }
    },
)

