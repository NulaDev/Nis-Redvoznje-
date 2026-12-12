package com.nisredvoznje.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.LineGroup
import com.nisredvoznje.app.data.Locator
import com.nisredvoznje.app.data.SavedPlace
import com.nisredvoznje.app.data.SavedPlaces
import com.nisredvoznje.app.data.ThemeMode
import com.nisredvoznje.app.data.TripPlace
import kotlinx.coroutines.launch

/** Remembers whether the first start (welcome steps) was finished or skipped. */
object Welcome {
    private fun prefs(context: Context) = context.getSharedPreferences("welcome", Context.MODE_PRIVATE)

    /** Only on a new install, until it's finished or skipped. Updates never show it (Settings can open it again). */
    fun shouldShow(context: Context): Boolean {
        if (prefs(context).getBoolean("done", false)) return false
        val info = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull() ?: return false
        return info.firstInstallTime == info.lastUpdateTime
    }

    fun markDone(context: Context) = prefs(context).edit { putBoolean("done", true) }

    /**
     * New install: start in Serbian, whatever the phone's language (English is one tap away on the
     * first welcome step and in Settings). Done once, so a later choice of "System" is kept.
     */
    fun applyDefaultLanguage(context: Context) {
        val p = prefs(context)
        if (p.getBoolean("lang_default", false) || !shouldShow(context)) return
        p.edit { putBoolean("lang_default", true) }
        if (AppCompatDelegate.getApplicationLocales().isEmpty) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("sr"))
        }
    }
}

private const val STEPS = 6 // (Your places step removed in 3.99.0: mark a saved stop as Kuća / Posao instead)
/** The "faster maps" step (offline map download). */
private const val MAP_STEP = 4

/**
 * First start, 7 steps: language, location, notifications, your places, pinned lines, faster maps, look.
 * Every step after the first can be skipped; everything can be changed later in Settings.
 */
@Composable
fun WelcomeScreen(vm: MainViewModel, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    var mapChoice by rememberSaveable { mutableStateOf(com.nisredvoznje.app.data.OfflineMapAuto.WIFI) }
    fun finish() { Welcome.markDone(ctx); onDone() }
    fun next() { if (step < STEPS - 1) step++ else finish() }
    BackHandler { if (step > 0) step-- else finish() }

    // Location / notifications: Android's own question; the step moves on whatever the answer
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { next() }
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { next() }
    fun granted(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
    val locationOk = granted(Manifest.permission.ACCESS_FINE_LOCATION) || granted(Manifest.permission.ACCESS_COARSE_LOCATION)
    val notifyOk = Build.VERSION.SDK_INT < 33 || granted(Manifest.permission.POST_NOTIFICATIONS)

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp)) {
            // Top: Skip (not on the first step: the language comes first)
            Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                if (step in 1 until STEPS - 1) TextButton(onClick = ::finish) { Text(stringResource(R.string.welcome_skip), fontWeight = FontWeight.Bold) }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                when (step) {
                    0 -> LanguageStep()
                    1 -> InfoStep(
                        Icons.Rounded.Place, R.string.welcome_loc_title, R.string.welcome_loc_text,
                        listOf(
                            Icons.AutoMirrored.Rounded.DirectionsWalk to R.string.welcome_loc_1,
                            Icons.Rounded.Search to R.string.welcome_loc_2,
                            Icons.Rounded.Map to R.string.welcome_loc_3,
                        ),
                        done = locationOk,
                    )
                    2 -> NotifyStep(notifyOk)
                    3 -> PinStep(vm)
                    MAP_STEP -> MapStep(mapChoice) { mapChoice = it }
                    else -> LookStep(vm)
                }
                Spacer(Modifier.height(16.dp))
            }
            // Bottom: dots, the main button, the "not now" link
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center) {
                repeat(STEPS) { i ->
                    Box(
                        Modifier.padding(horizontal = 3.dp).height(8.dp).width(if (i == step) 22.dp else 8.dp)
                            .background(if (i == step) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape),
                    )
                }
            }
            val (main, onMain) = when {
                step == 1 && !locationOk -> stringResource(R.string.welcome_allow_location) to {
                    LocationNotice.ask(ctx) { askLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) }
                }
                step == 2 && !notifyOk -> stringResource(R.string.welcome_allow_notify) to {
                    if (Build.VERSION.SDK_INT >= 33) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                step == MAP_STEP -> stringResource(R.string.welcome_continue) to {
                    com.nisredvoznje.app.data.OfflineMapAuto.set(ctx, mapChoice)
                    next()
                }
                step == STEPS - 1 -> stringResource(R.string.welcome_start) to { finish() }
                else -> stringResource(R.string.welcome_continue) to { next() }
            }
            Button(onClick = onMain, modifier = Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = 56.dp)) {
                Text(main, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            val later = when {
                step == 1 && !locationOk -> R.string.welcome_not_now
                step == 2 && !notifyOk -> R.string.welcome_not_now
                step == 3 || step == 4 -> R.string.welcome_later
                else -> null
            }
            Box(Modifier.fillMaxWidth().height(52.dp), contentAlignment = Alignment.Center) {
                if (later != null) TextButton(onClick = ::next) { Text(stringResource(later), fontWeight = FontWeight.Bold) }
            }
        }
    }
}

/** Big icon, title and text at the top of a step. */
@Composable
private fun StepHead(icon: ImageVector, title: Int, text: Int, done: Boolean = false) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.size(84.dp).background(if (done) cs.tertiary else cs.primary, RoundedCornerShape(26.dp)),
        contentAlignment = Alignment.Center,
    ) { Icon(if (done) Icons.Rounded.Check else icon, null, Modifier.size(46.dp), tint = if (done) cs.onTertiary else cs.onPrimary) }
    Spacer(Modifier.height(22.dp))
    Text(stringResource(title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
    Spacer(Modifier.height(8.dp))
    Text(stringResource(text), style = MaterialTheme.typography.bodyLarge, color = cs.onSurfaceVariant)
}

@Composable
private fun Bullet(icon: ImageVector, text: Int) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).background(cs.secondaryContainer, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(22.dp), tint = cs.onSecondaryContainer)
        }
        Spacer(Modifier.width(14.dp))
        Text(stringResource(text), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun AllowedNote(text: Int) {
    Row(Modifier.padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.tertiary)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(text), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
    }
}

// ① Welcome + language: the next steps switch to it at once
@Composable
private fun LanguageStep() {
    StepHead(Icons.Rounded.DirectionsBus, R.string.welcome_title, R.string.welcome_text)
    Text(stringResource(R.string.language), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 26.dp, bottom = 4.dp))
    val serbian = LocalConfiguration.current.locales[0].language == "sr"
    ChoiceCard("SR", stringResource(R.string.lang_serbian), serbian) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("sr"))
    }
    ChoiceCard("EN", stringResource(R.string.lang_english), !serbian) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en"))
    }
}

@Composable
private fun ChoiceCard(tag: String, label: String, selected: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) cs.surfaceContainerLowest else cs.surfaceContainerHigh,
        border = if (selected) BorderStroke(2.dp, cs.primary) else null,
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tag, fontWeight = FontWeight.Black, color = cs.onSecondaryContainer,
                modifier = Modifier.background(cs.secondaryContainer, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 8.dp))
            Spacer(Modifier.width(14.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (selected) Icon(Icons.Rounded.Check, null, tint = cs.primary)
        }
    }
}

// ② Location: what it's used for (it stays on the phone)
@Composable
private fun InfoStep(icon: ImageVector, title: Int, text: Int, bullets: List<Pair<ImageVector, Int>>, done: Boolean) {
    StepHead(icon, title, text, done)
    bullets.forEach { (i, t) -> Bullet(i, t) }
    if (done) AllowedNote(R.string.welcome_allowed)
}

// ③ Notifications: a sample reminder, so it's clear what comes
@Composable
private fun NotifyStep(done: Boolean) {
    val cs = MaterialTheme.colorScheme
    StepHead(Icons.Rounded.Notifications, R.string.welcome_notify_title, R.string.welcome_notify_text, done)
    Surface(shape = RoundedCornerShape(20.dp), color = cs.surfaceContainerLowest, modifier = Modifier.fillMaxWidth().padding(top = 22.dp)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(28.dp).background(cs.primary, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.DirectionsBus, null, Modifier.size(18.dp), tint = cs.onPrimary)
                }
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            }
            Text(stringResource(R.string.welcome_notify_sample_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp))
            Text(stringResource(R.string.welcome_notify_sample_text), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
        }
    }
    Text(stringResource(R.string.welcome_notify_quiet), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant,
        modifier = Modifier.padding(top = 14.dp))
    if (done) AllowedNote(R.string.welcome_allowed)
}

// ④ Your places: Home, Work, School with the same place list as Plan a trip
@Composable
private fun PlacesStep(vm: MainViewModel) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    StepHead(Icons.Rounded.Home, R.string.welcome_places_title, R.string.welcome_places_text)
    val version by SavedPlaces.version.collectAsStateWithLifecycle()
    val saved = remember(version) { SavedPlaces.all(ctx) }
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    var onMap by rememberSaveable { mutableStateOf<String?>(null) }
    Spacer(Modifier.height(12.dp))
    listOf(
        Triple("home", Icons.Rounded.Home, R.string.welcome_place_hint),
        Triple("work", Icons.Rounded.Work, R.string.welcome_place_hint),
        Triple("school", Icons.Rounded.School, R.string.welcome_place_optional),
    ).forEach { (kind, icon, hint) ->
        val p = saved[kind]
        val cs = MaterialTheme.colorScheme
        Surface(onClick = { picking = kind }, shape = RoundedCornerShape(20.dp), color = cs.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).background(if (p != null) cs.primary else cs.secondaryContainer, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = if (p != null) cs.onPrimary else cs.onSecondaryContainer)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(placeKindName(kind), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(p?.name ?: stringResource(hint), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1)
                }
                Icon(if (p != null) Icons.Rounded.CheckCircle else Icons.Rounded.ChevronRight, null,
                    tint = if (p != null) cs.tertiary else cs.onSurfaceVariant)
            }
        }
    }
    picking?.let { kind ->
        val title = placeKindName(kind)
        com.nisredvoznje.app.ui.screens.PlacePicker(
            places = vm.tripPlaces,
            title = title,
            onMe = {
                picking = null
                scope.launch {
                    val here = Locator.current(ctx)
                    if (here == null) Toast.makeText(ctx, R.string.trip_no_location, Toast.LENGTH_SHORT).show()
                    else SavedPlaces.set(ctx, kind, SavedPlace(ctx.getString(R.string.my_location), here.latitude, here.longitude))
                }
            },
            onMap = { picking = null; onMap = kind },
            onPick = { p: TripPlace -> picking = null; SavedPlaces.set(ctx, kind, SavedPlace(p.name, p.lat, p.lon)) },
            onDismiss = { picking = null },
        )
    }
    onMap?.let { kind ->
        com.nisredvoznje.app.ui.screens.SpotPicker(
            title = placeKindName(kind),
            start = saved[kind]?.let { it.lat to it.lon },
            onPick = { lat, lon ->
                onMap = null
                SavedPlaces.set(ctx, kind, SavedPlace(ctx.getString(R.string.spot_name), lat, lon))
            },
            onDismiss = { onMap = null },
        )
    }
}

// ⑤ Pin your lines: tap a number, it goes on top of the Lines tab
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PinStep(vm: MainViewModel) {
    StepHead(Icons.Rounded.PushPin, R.string.welcome_pin_title, R.string.welcome_pin_text)
    val lines = (vm.lines.collectAsStateWithLifecycle().value as? UiState.Ready)?.data
    val pinned by vm.favorites.collectAsStateWithLifecycle()
    var suburban by rememberSaveable { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        PillToggle(
            pill = MaterialTheme.colorScheme.secondary, onPill = MaterialTheme.colorScheme.onSecondary, // same as the app's other choice pills
            options = listOf(stringResource(R.string.welcome_city), stringResource(R.string.welcome_suburban)),
            selected = if (suburban) 1 else 0,
            onSelect = { suburban = it == 1 },
            icons = PillIcons.cityOrSuburb,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.welcome_pinned_count, pinned.size), style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
    }
    if (lines == null) {
        LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 16.dp))
        return
    }
    val shown = lines.filter { if (suburban) it.group == LineGroup.SUBURBAN else it.group != LineGroup.SUBURBAN }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        shown.forEach { l ->
            val on = l.id in pinned
            Surface(
                onClick = { vm.toggleFavorite(l.id) },
                shape = RoundedCornerShape(16.dp),
                color = if (on) cs.primary else cs.surfaceContainerHigh,
                contentColor = if (on) cs.onPrimary else cs.onSurface,
                modifier = Modifier.heightIn(min = 52.dp).widthIn(min = 62.dp),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                    Text(l.number, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

// ⑥ Faster maps: download the map of Niš once (on Wi-Fi, also on mobile data, or not)
@Composable
private fun MapStep(choice: String, onChoice: (String) -> Unit) {
    StepHead(Icons.Rounded.Map, R.string.welcome_map_title, R.string.welcome_map_text)
    Spacer(Modifier.height(10.dp))
    listOf(
        Triple(com.nisredvoznje.app.data.OfflineMapAuto.WIFI, R.string.map_dl_wifi, R.string.map_dl_wifi_desc),
        Triple(com.nisredvoznje.app.data.OfflineMapAuto.ANY, R.string.map_dl_any, R.string.map_dl_any_desc),
        Triple(com.nisredvoznje.app.data.OfflineMapAuto.OFF, R.string.map_dl_off, R.string.map_dl_off_desc),
    ).forEach { (key, title, desc) ->
        val cs = MaterialTheme.colorScheme
        val on = key == choice
        Surface(
            onClick = { onChoice(key) },
            shape = RoundedCornerShape(20.dp),
            color = if (on) cs.surfaceContainerLowest else cs.surfaceContainerHigh,
            border = if (on) BorderStroke(2.dp, cs.primary) else null,
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        ) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(stringResource(desc), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                }
                if (on) Icon(Icons.Rounded.Check, null, tint = cs.primary)
            }
        }
    }
    // Manual: a button to start it right here (or later in Settings → Advanced)
    if (choice == com.nisredvoznje.app.data.OfflineMapAuto.OFF) {
        val ctx = LocalContext.current
        val progress by com.nisredvoznje.app.data.OfflineMap.progress.collectAsStateWithLifecycle()
        val failed by com.nisredvoznje.app.data.OfflineMap.failed.collectAsStateWithLifecycle()
        LaunchedEffect(Unit) { com.nisredvoznje.app.data.OfflineMap.refresh(ctx) }
        val p = progress
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            when {
                p == null || failed -> FilledTonalButton(onClick = { com.nisredvoznje.app.data.OfflineMap.download(ctx) }) {
                    Text(stringResource(R.string.map_dl_now), fontWeight = FontWeight.Bold)
                }
                p >= 1f -> Text(stringResource(R.string.map_dl_done), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                else -> {
                    CircularProgressIndicator(progress = { p }, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.offline_map_downloading, (p * 100).toInt()), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

// ⑦ Ready: light / dark / like the phone, and a look (the same cards as Settings → Appearance)
@Composable
private fun LookStep(vm: MainViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    StepHead(Icons.Rounded.Check, R.string.welcome_ready_title, R.string.welcome_ready_text, done = true)
    Spacer(Modifier.height(20.dp))
    val modes = ThemeMode.entries
    PillToggle(
        pill = MaterialTheme.colorScheme.secondary, onPill = MaterialTheme.colorScheme.onSecondary, // same as the app's other choice pills
        options = listOf(R.string.theme_system, R.string.theme_light, R.string.theme_dark).map { stringResource(it) },
        selected = modes.indexOf(settings.themeMode).coerceAtLeast(0),
        onSelect = { vm.setThemeMode(modes[it]) },
        icons = PillIcons.theme,
    )
    Spacer(Modifier.height(16.dp))
    com.nisredvoznje.app.ui.screens.ThemeCards(vm, settings)
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Lightbulb, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.welcome_tip), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
