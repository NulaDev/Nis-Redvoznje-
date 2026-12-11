package com.nisredvoznje.app.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.NotificationImportant
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.nisredvoznje.app.R
import com.nisredvoznje.app.reminder.AppSounds
import com.nisredvoznje.app.reminder.AppSounds.Buzz
import com.nisredvoznje.app.reminder.AppSounds.Kind
import com.nisredvoznje.app.reminder.AppSounds.Profile
import com.nisredvoznje.app.reminder.AppSounds.Sound

private class ProfileItem(val p: Profile, val icon: ImageVector, val name: Int, val desc: Int)

private val profiles = listOf(
    ProfileItem(Profile.NORMAL, Icons.AutoMirrored.Rounded.VolumeUp, R.string.prof_normal, R.string.prof_normal_desc),
    ProfileItem(Profile.IMPORTANT, Icons.Rounded.NotificationImportant, R.string.prof_important, R.string.prof_important_desc),
    ProfileItem(Profile.VIBRATE, Icons.Rounded.Vibration, R.string.prof_vibrate, R.string.prof_vibrate_desc),
    ProfileItem(Profile.SILENT, Icons.Rounded.NotificationsOff, R.string.prof_silent, R.string.prof_silent_desc),
)

private class SoundRow(val kind: Kind, val icon: ImageVector, val label: Int)

private val rows = listOf(
    SoundRow(Kind.WALK, Icons.AutoMirrored.Rounded.DirectionsWalk, R.string.sound_walk),
    SoundRow(Kind.BUS, Icons.Rounded.DirectionsBus, R.string.sound_bus),
    SoundRow(Kind.REMINDER, Icons.Rounded.Alarm, R.string.sound_reminder),
    SoundRow(Kind.INFO, Icons.Rounded.Newspaper, R.string.sound_info),
    SoundRow(Kind.DOWNLOADED, Icons.Rounded.Download, R.string.sound_downloaded),
    SoundRow(Kind.UPDATED, Icons.Rounded.Celebration, R.string.sound_updated),
)

/**
 * Settings → Sound and vibration → Notification sounds.
 * One pill with the 4 profiles: the picked one grows and shows its icon and name, the others show only their icon.
 * Under it one row, "One by one", opens a sheet with a switch per kind of notice (▶ to hear it, and a small icon
 * for what it will do now: sound, vibration only, or nothing).
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SoundRows() {
    val context = LocalContext.current
    var profile by remember { mutableStateOf(AppSounds.profile(context)) }
    var tick by remember { mutableIntStateOf(0) } // bumped on every change, so the rows read the new state
    var sheet by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // The pill: the picked profile widens (icon + name); the others are just icons.
        // Same colours as every other pill switch in the app (PillToggle): secondary on surfaceContainerHigh
        Row(
            Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(50))
                .background(cs.surfaceContainerHigh).padding(4.dp),
        ) {
            profiles.forEach { item ->
                val on = item.p == profile
                val grow by androidx.compose.animation.core.animateFloatAsState(
                    if (on) 3.2f else 1f,
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
                    label = "pillGrow",
                )
                val bg by androidx.compose.animation.animateColorAsState(if (on) cs.secondary else cs.surfaceContainerHigh, label = "pillBg")
                val fg by androidx.compose.animation.animateColorAsState(if (on) cs.onSecondary else cs.onSurfaceVariant, label = "pillFg")
                Row(
                    Modifier.weight(grow).fillMaxHeight().clip(RoundedCornerShape(50)).background(bg)
                        .clickable(role = Role.RadioButton) { profile = item.p; AppSounds.setProfile(context, item.p); tick++ }
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(item.icon, stringResource(item.name), tint = fg, modifier = Modifier.size(22.dp))
                    androidx.compose.animation.AnimatedVisibility(on) {
                        Text(
                            stringResource(item.name),
                            style = MaterialTheme.typography.labelLarge,
                            color = fg,
                            maxLines = 1,
                            softWrap = false,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }
        }
        // One by one: opens the extra menu with a switch per kind
        val onCount = remember(tick) { rows.count { AppSounds.enabled(context, it.kind) } }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { sheet = true }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Tune, null, Modifier.size(24.dp), tint = cs.onSurfaceVariant)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.snd_each), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.snd_each_count, onCount, rows.size), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
        }
    }
    if (sheet) {
        androidx.compose.material3.ModalBottomSheet(onDismissRequest = { sheet = false }) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
                Text(stringResource(R.string.snd_each), style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(profiles.first { it.p == profile }.desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
                )
                rows.forEachIndexed { i, row ->
                    if (i > 0) HorizontalDivider(Modifier.padding(start = 40.dp))
                    val on = remember(tick) { AppSounds.enabled(context, row.kind) }
                    val sound = remember(tick) { AppSounds.sound(context, row.kind) }
                    val buzz = remember(tick) { AppSounds.buzz(context, row.kind) }
                    val (stateIcon, stateTint, stateDesc) = when {
                        sound == Sound.APP -> Triple(Icons.AutoMirrored.Rounded.VolumeUp, cs.primary, R.string.snd_state_sound)
                        buzz != Buzz.NONE -> Triple(Icons.Rounded.Vibration, cs.tertiary, R.string.snd_state_vibrate)
                        else -> Triple(Icons.Rounded.NotificationsOff, cs.onSurfaceVariant, R.string.snd_state_off)
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(row.icon, null, Modifier.size(24.dp), tint = cs.onSurfaceVariant)
                        Spacer(Modifier.width(16.dp))
                        Text(stringResource(row.label), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Icon(stateIcon, stringResource(stateDesc), Modifier.size(20.dp), tint = stateTint)
                        Spacer(Modifier.width(4.dp))
                        FilledTonalIconButton(
                            onClick = { AppSounds.preview(context, row.kind) },
                            modifier = Modifier.size(36.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(),
                        ) { Icon(Icons.Rounded.PlayArrow, stringResource(R.string.sounds_play), Modifier.size(20.dp)) }
                        Spacer(Modifier.width(4.dp))
                        Switch(checked = on, onCheckedChange = { AppSounds.setEnabled(context, row.kind, it); tick++ })
                    }
                }
            }
        }
    }
}
