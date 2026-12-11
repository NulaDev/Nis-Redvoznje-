package com.nisredvoznje.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nisredvoznje.app.R
import com.nisredvoznje.app.reminder.AppSounds
import com.nisredvoznje.app.reminder.AppSounds.Buzz
import com.nisredvoznje.app.reminder.AppSounds.Kind
import com.nisredvoznje.app.reminder.AppSounds.Sound

private class SoundRow(val kind: Kind, val icon: ImageVector, val label: Int)

private val rows = listOf(
    SoundRow(Kind.WALK, Icons.AutoMirrored.Rounded.DirectionsWalk, R.string.sound_walk),
    SoundRow(Kind.BUS, Icons.Rounded.DirectionsBus, R.string.sound_bus),
    SoundRow(Kind.REMINDER, Icons.Rounded.Alarm, R.string.sound_reminder),
    SoundRow(Kind.INFO, Icons.Rounded.Newspaper, R.string.sound_info),
    SoundRow(Kind.DOWNLOADED, Icons.Rounded.Download, R.string.sound_downloaded),
    SoundRow(Kind.UPDATED, Icons.Rounded.Celebration, R.string.sound_updated),
)

private fun soundLabel(s: Sound) = when (s) { Sound.APP -> R.string.snd_app; Sound.PHONE -> R.string.snd_phone; Sound.NONE -> R.string.snd_none }
private fun soundShort(s: Sound) = when (s) { Sound.APP -> R.string.snd_app_short; Sound.PHONE -> R.string.snd_phone_short; Sound.NONE -> R.string.snd_none }
private fun buzzLabel(b: Buzz) = when (b) {
    Buzz.TWO_SHORT -> R.string.buzz_two; Buzz.THREE_SHORT -> R.string.buzz_three; Buzz.ONE_LONG -> R.string.buzz_long
    Buzz.ONE_TINY -> R.string.buzz_tiny; Buzz.PHONE -> R.string.buzz_phone; Buzz.NONE -> R.string.buzz_none
}

/**
 * Settings → Sound and vibration → Notification sounds: one row per kind of notice. Tap a row to open it and
 * choose its sound (the app's, the phone's, none) and its vibration, with ▶ to try both. Closed, a row shows its
 * choice in short ("App · 2 short"). One row open at a time.
 */
@Composable
fun SoundRows() {
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    // Bumped on every change, so the summaries read the new choice
    var tick by remember { mutableStateOf(0) }
    Column {
        rows.forEachIndexed { i, row ->
            if (i > 0) HorizontalDivider(Modifier.padding(start = 40.dp))
            val sound = remember(tick) { AppSounds.sound(context, row.kind) }
            val buzz = remember(tick) { AppSounds.buzz(context, row.kind) }
            val isOpen = open == row.kind.key
            Row(
                Modifier.fillMaxWidth().clickable { open = if (isOpen) null else row.kind.key }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(row.icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(row.label), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(soundShort(sound)) + " · " + stringResource(buzzLabel(buzz)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(if (isOpen) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AnimatedVisibility(visible = isOpen) {
                Column(Modifier.padding(start = 40.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.snd_sound), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Picker(stringResource(soundLabel(sound)), Sound.entries.map { it to stringResource(soundLabel(it)) }, sound) {
                            AppSounds.setSound(context, row.kind, it); tick++
                        }
                        Spacer(Modifier.width(8.dp))
                        FilledTonalIconButton(onClick = { AppSounds.preview(context, row.kind) }) {
                            Icon(Icons.Rounded.PlayArrow, stringResource(R.string.sounds_play))
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.snd_vibration), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Picker(stringResource(buzzLabel(buzz)), Buzz.entries.map { it to stringResource(buzzLabel(it)) }, buzz) {
                            AppSounds.setBuzz(context, row.kind, it); tick++
                        }
                        // Same width as ▶ above, so both pickers line up
                        Spacer(Modifier.width(48.dp))
                    }
                }
            }
        }
    }
}

/** A small button with the current choice and ▾; tap for the list. */
@Composable
private fun <T> Picker(current: String, options: List<Pair<T, String>>, selected: T, onPick: (T) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { menu = true }, contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = 6.dp)) {
            Text(current, style = MaterialTheme.typography.labelLarge)
            Icon(Icons.Rounded.ArrowDropDown, null)
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            options.forEach { (value, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = { menu = false; onPick(value) },
                    trailingIcon = if (value == selected) ({ Icon(Icons.Rounded.Check, null) }) else null,
                )
            }
        }
    }
}
