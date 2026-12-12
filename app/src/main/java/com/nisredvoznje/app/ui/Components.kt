package com.nisredvoznje.app.ui

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.BoxWithConstraints
import kotlinx.coroutines.launch
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.BusLine
import com.nisredvoznje.app.data.DataOrigin
import com.nisredvoznje.app.data.LineGroup
import com.nisredvoznje.app.data.TimeUtils
import kotlinx.coroutines.delay
import java.time.LocalDate

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingBox(modifier: Modifier = Modifier) {
    // Rows shaped like the list that is coming (lines, buses, news), instead of a spinner in the middle:
    // the screen looks ready at once and the real rows simply fill in
    // Only when it really takes a while: a quick load shows the list straight away, without a flash of grey rows
    var slow by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(400); slow = true }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        androidx.compose.animation.AnimatedVisibility(slow, enter = androidx.compose.animation.fadeIn()) {
            SkeletonRows(count = 8)
        }
    }
}

@Composable
fun LineNumberBadge(
    number: String,
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
    corner: Dp = 18.dp,
    suburban: Boolean = false,
    /** Your own color for this line (pinned lines); white text on it. */
    customColor: Color? = null,
    textStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleLarge,
) {
    // Filled, strong colors: city lines in the main color, suburban in the third color
    val container = customColor
        ?: if (suburban) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    val content = if (customColor != null) Color.White
        else if (suburban) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onPrimary
    Box(
        modifier
            .height(height)
            .widthIn(min = height)
            .clip(RoundedCornerShape(corner))
            .background(container)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            // Easter egg: on Friday the 13th, line 13 wears a ghost
            if (number == "13" && remember { Eggs.isFriday13() }) "13👻".also { Hunt.found("friday13") } else number,
            style = textStyle,
            fontWeight = FontWeight.Black,
            color = content,
            maxLines = 1,
        )
    }
}

/**
 * Line row. Corners "morph" rounder on press using the expressive motion scheme.
 * Tap opens the timetable, long-press pins/unpins the line.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)
@Composable
fun LineCard(
    line: BusLine,
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    /** Replaces the chevron, e.g. with a drag handle. */
    trailing: (@Composable () -> Unit)? = null,
    /** Small line under the name, e.g. "next in 6 min". */
    subtitle: androidx.compose.ui.text.AnnotatedString? = null,
    badgeColor: Color? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val cardCorner by animateDpAsState(
        if (pressed) 40.dp else 24.dp,
        MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "cardCorner",
    )
    val badgeCorner by animateDpAsState(
        if (pressed) 28.dp else 16.dp,
        MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "badgeCorner",
    )
    val shape = RoundedCornerShape(cardCorner)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .combinedClickable(
                interactionSource = interaction,
                indication = ripple(),
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = if (isFavorite) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            LineNumberBadge(
                line.number,
                modifier = Modifier.sharedLineBadge(line.id).santaHat(pressed), // Christmas look: a hat while pressed
                corner = badgeCorner,
                suburban = line.group == LineGroup.SUBURBAN,
                customColor = badgeColor,
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    line.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (isFavorite) {
                Icon(
                    Icons.Rounded.PushPin,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp).size(20.dp),
                )
            }
            if (trailing != null) {
                trailing()
            } else {
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun OriginBanner(origin: DataOrigin, error: String?, modifier: Modifier = Modifier, savedAt: Long? = null) {
    val message = when {
        origin == DataOrigin.BUNDLED -> R.string.origin_bundled
        origin == DataOrigin.CACHE && error != null -> R.string.origin_cache
        else -> return
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CloudOff, contentDescription = null)
            Spacer(Modifier.width(12.dp))
            Column {
                // Offline with saved data: say how old it is ("Data from: 5. Dec")
                val fmt = rememberDateFormat("d. MMM")
                val text = if (message == R.string.origin_cache && savedAt != null && savedAt > 0) {
                    stringResource(
                        R.string.origin_cache_from,
                        fmt.format(java.time.Instant.ofEpochMilli(savedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate()),
                    )
                } else stringResource(message)
                Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                if (error != null) {
                    Text(
                        stringResource(R.string.error_reason, error),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(96.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(44.dp))
            }
        }
        Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    }
}

/** Current time in minutes since midnight, refreshed every 30 s. */
@Composable
fun rememberNowMinutes(): State<Int> {
    val state = remember { mutableIntStateOf(TimeUtils.nowMinutes()) }
    LaunchedEffect(Unit) {
        while (true) {
            // wake up right when the minute changes, so "za 3 min" turns into "za 2 min" on time
            delay(60_000 - System.currentTimeMillis() % 60_000 + 50)
            state.intValue = TimeUtils.nowMinutes()
        }
    }
    return state
}

@Composable
fun formatNewsDate(iso: String): String {
    val months = stringArrayResource(R.array.months)
    val date = runCatching { LocalDate.parse(iso.take(10)) }.getOrNull()
    return if (date == null) iso
    else stringResource(R.string.date_format, date.dayOfMonth, months[date.monthValue - 1], date.year)
}


/** Opens the news list (the 📰 button in the top bar on the main screens). */
val LocalOpenNews = androidx.compose.runtime.staticCompositionLocalOf<(() -> Unit)?> { null }

/** Opens the trip planner (button in the top bar on the main screens). */
val LocalOpenPlanner = androidx.compose.runtime.staticCompositionLocalOf<(() -> Unit)?> { null }

/**
 * Compact top bar used on every main screen: big bold title, actions, and ⚙ Settings on the right.
 * (Replaces the tall collapsing bar that left empty space above the list.)
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(
    title: String,
    onOpenSettings: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    // See-through: the screen's background shows, so it changes color together with the theme
    // (the bar's own color fade made it trail behind when switching light / dark / looks).
    androidx.compose.foundation.layout.Column {
    androidx.compose.material3.TopAppBar(
        colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            scrolledContainerColor = androidx.compose.ui.graphics.Color.Transparent,
        ),
        title = {
            // Shrinks until it fits next to the buttons
            var size by remember(title) { mutableIntStateOf(28) }
            // Easter egg: long-press the title of a main screen → headlights (glows amber for a second) + beep
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val lightsOn = Eggs.lightsAt
            var glowing by remember { androidx.compose.runtime.mutableStateOf(false) }
            LaunchedEffect(lightsOn) {
                // Only a fresh long-press (not an old one when another screen's bar appears)
                if (lightsOn == 0L || System.currentTimeMillis() - lightsOn > 1000) return@LaunchedEffect
                glowing = true; kotlinx.coroutines.delay(1200); glowing = false
            }
            val titleColor by androidx.compose.animation.animateColorAsState(
                if (glowing) Color(0xFFFFC94D) else MaterialTheme.colorScheme.onSurface, label = "headlights",
            )
            // Holidays: 🎆 on 1–2 January, 🌿 on Armistice Day (main screens only)
            val holiday = if (onOpenSettings != null) remember { HolidayEggs.titleEmoji() } else null
            if (holiday != null) LaunchedEffect(holiday.first) { Hunt.found(holiday.first) }
            Text(
                if (holiday != null) "$title ${holiday.second}" else title,
                color = titleColor,
                modifier = if (onOpenSettings == null) Modifier else Modifier.pointerInput(Unit) {
                    detectTapGestures(onLongPress = { Eggs.headlights(ctx) })
                },
                style = MaterialTheme.typography.headlineMedium,
                fontSize = androidx.compose.ui.unit.TextUnit(size.toFloat(), androidx.compose.ui.unit.TextUnitType.Sp),
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (it.hasVisualOverflow && size > 16) size -= 2 },
            )
        },
        navigationIcon = {
            if (onBack != null) {
                BouncyIconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
                }
            }
        },
        actions = {
            actions()
            // (The trip planner is the "Put" button in the Lines search bar and a tile on My stops, not an icon here)
            // Main screens: 🔔 with a number (update, jgpnis.rs news, what's new); news lives inside it
            if (onOpenSettings != null) BellButton()
            if (onOpenSettings != null) {
                BouncyIconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, stringResource(R.string.tab_settings))
                }
            }
        },
    )
    // Christmas look: a string of blinking lights under the bar of the main screens
    if (onOpenSettings != null) ChristmasLights(LocalAnimations.current)
    // Statehood Day: a thin red-blue-white ribbon under the bar
    if (onOpenSettings != null && remember { HolidayEggs.isStatehood() }) StatehoodRibbon()
    }
}

/** First and last station of a direction name like "BRZI BROD - NAS. R. JOVIĆ". */
fun routeEnds(name: String): Pair<String, String> {
    val parts = name.split(Regex("""\s+[-–]\s+""")).map { it.trim() }.filter { it.isNotEmpty() }
    val nice = { s: String -> com.nisredvoznje.app.data.StopArrivals.nice(s) }
    return nice(parts.firstOrNull().orEmpty()) to nice(parts.lastOrNull().orEmpty())
}

/**
 * Route ends, the same in lists and on the map: bluish green = first station, vermillion = last station.
 * A color-blind safe pair (Okabe–Ito): people who can't tell green from red still see two different colors,
 * and the shapes differ too (start: filled dot; end: ring).
 */
fun routeStartArgb(dark: Boolean): Int = if (dark) 0xFF4CD6AE.toInt() else 0xFF009E73.toInt()
fun routeEndArgb(dark: Boolean): Int = if (dark) 0xFFFF9452.toInt() else 0xFFD55E00.toInt()

@Composable
fun routeStartColor(): androidx.compose.ui.graphics.Color =
    androidx.compose.ui.graphics.Color(routeStartArgb(MaterialTheme.colorScheme.surface.luminance() < 0.5f))

@Composable
fun routeEndColor(): androidx.compose.ui.graphics.Color =
    androidx.compose.ui.graphics.Color(routeEndArgb(MaterialTheme.colorScheme.surface.luminance() < 0.5f))

/**
 * First station big and bold with a filled green dot, a short dotted line, then the last station
 * with a red ring — same colors and shapes as the route ends on the map.
 */
@Composable
fun RouteEnds(from: String, to: String, modifier: Modifier = Modifier) {
    val start = routeStartColor()
    val end = routeEndColor()
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(14.dp).background(start, CircleShape))
            Spacer(Modifier.width(10.dp))
            Text(
                from,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
        // dotted connector
        Column(Modifier.padding(start = 6.dp, top = 2.dp, bottom = 2.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(2) { Box(Modifier.size(3.dp).background(MaterialTheme.colorScheme.onSurfaceVariant, CircleShape)) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(14.dp).border(3.5.dp, end, CircleShape)) // a ring: not the same shape as the start
            Spacer(Modifier.width(10.dp))
            Text(
                to,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
    }
}

/** Where a bus goes; "from …" (when two buses with the same number end there) small under it, so nothing is cut off. */
@Composable
fun BusTowards(text: String, modifier: Modifier = Modifier, style: androidx.compose.ui.text.TextStyle, color: Color = Color.Unspecified) {
    val mark = com.nisredvoznje.app.data.StopArrivals.FROM_MARK
    Column(modifier) {
        Text(text.substringBefore(mark), style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (mark in text) Text(
            text.substringAfter(mark),
            style = MaterialTheme.typography.labelSmall,
            color = if (color == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else color.copy(alpha = 0.7f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** "45 min", "1 h", "2 h 10 min": minutes over an hour are shown as hours and minutes. */
fun durationText(context: android.content.Context, minutes: Int): String = when {
    minutes < 60 -> context.getString(com.nisredvoznje.app.R.string.min_short, minutes)
    minutes % 60 == 0 -> context.getString(com.nisredvoznje.app.R.string.hours_short, minutes / 60)
    else -> context.getString(com.nisredvoznje.app.R.string.hours_minutes, minutes / 60, minutes % 60)
}

@Composable
fun durationText(minutes: Int): String {
    androidx.compose.ui.platform.LocalConfiguration.current // read again when the language changes
    return durationText(androidx.compose.ui.platform.LocalContext.current, minutes)
}

/**
 * Choices in a round track, like the sound profiles: the chosen one grows into a coloured pill with its icon and
 * name (with a little bounce); the others show only their icon, or their name when they have no icon
 * (50% / 100%, minutes…). Tap a choice, or slide your finger along the track.
 */
@Composable
fun PillToggle(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    pill: Color = MaterialTheme.colorScheme.primary,
    onPill: Color = MaterialTheme.colorScheme.onPrimary,
    modifier: Modifier = Modifier,
    icons: List<ImageVector?>? = null,
    /** Shown instead of the full name while a choice without an icon isn't picked (e.g. "EN" for English). */
    short: List<String?>? = null,
) {
    val current by androidx.compose.runtime.rememberUpdatedState(selected)
    val pick by androidx.compose.runtime.rememberUpdatedState(onSelect)
    val density = androidx.compose.ui.platform.LocalDensity.current
    // 48 dp, taller when the phone's text size is bigger (the name never gets cut)
    val pillH = 48.dp + (with(density) { MaterialTheme.typography.titleSmall.lineHeight.toDp() } - 20.dp).coerceAtLeast(0.dp)
    val hasIcons = icons?.any { it != null } == true
    // How much wider the chosen one gets: room for its name next to the icon
    val growTo = if (hasIcons) (1f + 1.6f * (options.size / 3f).coerceIn(1f, 1.7f)) else 1.5f
    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(4.dp).height(pillH).fillMaxWidth()
                .pointerInput(options.size) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val i = (change.position.x / size.width * options.size).toInt().coerceIn(0, options.lastIndex)
                        if (i != current) pick(i)
                    }
                },
        ) {
            options.forEachIndexed { i, label ->
                val on = i == selected
                val icon = icons?.getOrNull(i)
                val grow by androidx.compose.animation.core.animateFloatAsState(
                    if (on) growTo else 1f,
                    androidx.compose.animation.core.spring(dampingRatio = 0.62f, stiffness = 420f),
                    label = "pillGrow",
                )
                val bg by androidx.compose.animation.animateColorAsState(if (on) pill else Color.Transparent, label = "pillBg")
                val fg by androidx.compose.animation.animateColorAsState(
                    if (on) onPill else MaterialTheme.colorScheme.onSurfaceVariant, label = "pillText",
                )
                Row(
                    Modifier.weight(grow).fillMaxHeight().clip(RoundedCornerShape(50)).background(bg)
                        // TalkBack: "Saturday, selected, 2 of 3"-style, not just a tap target
                        .selectable(selected = on, role = androidx.compose.ui.semantics.Role.Tab) { onSelect(i) }
                        // Many choices (screen transitions: 7): less side room, so every icon still fits
                        .padding(horizontal = if (options.size > 4) 2.dp else 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (icon != null) Icon(icon, if (on) null else label, Modifier.size(20.dp), tint = fg)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = on || icon == null,
                        enter = androidx.compose.animation.expandHorizontally() + androidx.compose.animation.fadeIn(),
                        exit = androidx.compose.animation.shrinkHorizontally() + androidx.compose.animation.fadeOut(),
                    ) {
                        // Long words get a little smaller instead of being cut
                        val style = MaterialTheme.typography.titleSmall.copy(fontWeight = if (on) FontWeight.Bold else null, color = fg)
                        androidx.compose.foundation.text.BasicText(
                            if (on) label else short?.getOrNull(i) ?: label, style = style, maxLines = 1,
                            modifier = Modifier.padding(start = if (icon != null) 6.dp else 0.dp),
                            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
                                minFontSize = 8.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp,
                            ),
                        )
                    }
                }
            }
        }
    }
}

/** Icons for the pills around the app (each list in the same order as its choices). */
object PillIcons {
    val theme: List<ImageVector?> get() = listOf(Icons.Rounded.BrightnessAuto, Icons.Rounded.LightMode, Icons.Rounded.DarkMode)
    /** Weekday, Saturday, Sunday / holiday. */
    val days: List<ImageVector?> get() = listOf(Icons.Rounded.Work, Icons.Rounded.Weekend, Icons.Rounded.WbSunny)
    /** Screen transitions, in TransitionStyle order. */
    val transitions: List<ImageVector?> get() = listOf(
        Icons.AutoMirrored.Rounded.ArrowForward, Icons.Rounded.Gradient, Icons.Rounded.Waves, Icons.Rounded.PhoneAndroid,
    )
    val cityOrSuburb: List<ImageVector?> get() = listOf(Icons.Rounded.LocationCity, Icons.Rounded.Park)
    val mapDownload: List<ImageVector?> get() = listOf(Icons.Rounded.CloudOff, Icons.Rounded.Wifi, Icons.Rounded.SignalCellularAlt)
    val changes: List<ImageVector?> get() = listOf(Icons.Rounded.Apps, Icons.Rounded.AutoAwesome, Icons.Rounded.Palette, Icons.Rounded.Build)
    /** Phone's language (icon), English and Srpski (names). */
    val language: List<ImageVector?> get() = listOf(Icons.Rounded.PhoneAndroid, null, null)
    fun group(g: com.nisredvoznje.app.data.LineGroup?): ImageVector = when (g) {
        null -> Icons.Rounded.Apps
        com.nisredvoznje.app.data.LineGroup.CITY -> Icons.Rounded.LocationCity
        com.nisredvoznje.app.data.LineGroup.SUBURBAN -> Icons.Rounded.Park
        com.nisredvoznje.app.data.LineGroup.OTHER -> Icons.Rounded.MoreHoriz
    }
}


/**
 * Does this phone use the 3-button navigation bar (or 2 buttons)? Then Android keeps a tappable strip at the
 * edge; with gesture navigation there's none. Changes by itself if the phone's setting changes.
 */
@Composable
fun usesButtonNav(): Boolean {
    val d = androidx.compose.ui.platform.LocalDensity.current
    val ld = androidx.compose.ui.platform.LocalLayoutDirection.current
    val t = androidx.compose.foundation.layout.WindowInsets.tappableElement
    return t.getBottom(d) > 0 || t.getLeft(d, ld) > 0 || t.getRight(d, ld) > 0
}

/**
 * The bottom of the little phones in Settings → Look: the gesture line, or ◁ ○ □ for 3-button phones,
 * like the person's own phone. [backLit] makes ◁ light up (the motion preview going back).
 */
@Composable
fun MiniNavHint(buttons: Boolean, color: Color, modifier: Modifier = Modifier, backLit: Boolean = false, lit: Color = color) {
    if (!buttons) {
        Box(modifier.padding(vertical = 3.dp).size(30.dp, 3.dp).clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.7f)))
        return
    }
    val glow by androidx.compose.animation.core.animateFloatAsState(if (backLit) 1f else 0f, label = "navBack")
    Row(
        modifier.fillMaxWidth().height(16.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.Canvas(Modifier.size(14.dp)) {
            val s = 1.4.dp.toPx()
            if (glow > 0f) drawCircle(lit.copy(alpha = 0.3f * glow), radius = size.minDimension / 2)
            val w = size.width; val h = size.height
            val p = androidx.compose.ui.graphics.Path().apply {
                moveTo(w * 0.32f, h * 0.5f); lineTo(w * 0.68f, h * 0.28f); lineTo(w * 0.68f, h * 0.72f); close()
            }
            drawPath(p, androidx.compose.ui.graphics.lerp(color, lit, glow), style = androidx.compose.ui.graphics.drawscope.Stroke(s))
        }
        androidx.compose.foundation.Canvas(Modifier.size(14.dp)) {
            drawCircle(color, radius = size.minDimension * 0.22f, style = androidx.compose.ui.graphics.drawscope.Stroke(1.4.dp.toPx()))
        }
        androidx.compose.foundation.Canvas(Modifier.size(14.dp)) {
            val a = size.minDimension * 0.42f
            drawRoundRect(
                color,
                topLeft = androidx.compose.ui.geometry.Offset((size.width - a) / 2, (size.height - a) / 2),
                size = androidx.compose.ui.geometry.Size(a, a),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.5.dp.toPx()),
                style = androidx.compose.ui.graphics.drawscope.Stroke(1.4.dp.toPx()),
            )
        }
    }
}
