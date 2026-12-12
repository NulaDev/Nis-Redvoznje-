package com.nisredvoznje.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import com.nisredvoznje.app.R

/**
 * Changes per version, newest first (texts in res/values…/changelog.xml).
 * Older entries cover several versions: they come from comparing the saved copies of the code.
 */
val changelog: List<Pair<String, Int>> = listOf(
    "4.28.0" to R.array.changelog_4_28_0,
    "4.27.1" to R.array.changelog_4_27_1,
    "4.27.0" to R.array.changelog_4_27_0,
    "4.26.1" to R.array.changelog_4_26_1,
    "4.26.0" to R.array.changelog_4_26_0,
    "4.25.3" to R.array.changelog_4_25_3,
    "4.25.2" to R.array.changelog_4_25_2,
    "4.25.1" to R.array.changelog_4_25_1,
    "4.25.0" to R.array.changelog_4_25_0,
    "4.24.1" to R.array.changelog_4_24_1,
    "4.24.0" to R.array.changelog_4_24_0,
    "4.23.0" to R.array.changelog_4_23_0,
    "4.22.0" to R.array.changelog_4_22_0,
    "4.21.0" to R.array.changelog_4_21_0,
    "4.20.0" to R.array.changelog_4_20_0,
    "4.19.0" to R.array.changelog_4_19_0,
    "4.18.2" to R.array.changelog_4_18_2,
    "4.18.1" to R.array.changelog_4_18_1,
    "4.18.0" to R.array.changelog_4_18_0,
    "4.17.3" to R.array.changelog_4_17_3,
    "4.17.2" to R.array.changelog_4_17_2,
    "4.17.1" to R.array.changelog_4_17_1,
    "4.17.0" to R.array.changelog_4_17_0,
    "4.16.1" to R.array.changelog_4_16_1,
    "4.16.0" to R.array.changelog_4_16_0,
    "4.15.1" to R.array.changelog_4_15_1,
    "4.15.0" to R.array.changelog_4_15_0,
    "4.14.2" to R.array.changelog_4_14_2,
    "4.14.1" to R.array.changelog_4_14_1,
    "4.14.0" to R.array.changelog_4_14_0,
    "4.13.3" to R.array.changelog_4_13_3,
    "4.13.2" to R.array.changelog_4_13_2,
    "4.13.1" to R.array.changelog_4_13_1,
    "4.13.0" to R.array.changelog_4_13_0,
    "4.12.2" to R.array.changelog_4_12_2,
    "4.12.1" to R.array.changelog_4_12_1,
    "4.12.0" to R.array.changelog_4_12_0,
    "4.11.0" to R.array.changelog_4_11_0,
    "4.10.0" to R.array.changelog_4_10_0,
    "4.9.13" to R.array.changelog_4_9_13,
    "4.9.12" to R.array.changelog_4_9_12,
    "4.9.11" to R.array.changelog_4_9_11,
    "4.9.10" to R.array.changelog_4_9_10,
    "4.9.9" to R.array.changelog_4_9_9,
    "4.9.8" to R.array.changelog_4_9_8,
    "4.9.7" to R.array.changelog_4_9_7,
    "4.9.6" to R.array.changelog_4_9_6,
    "4.9.5" to R.array.changelog_4_9_5,
    "4.9.4" to R.array.changelog_4_9_4,
    "4.9.3" to R.array.changelog_4_9_3,
    "4.9.2" to R.array.changelog_4_9_2,
    "4.9.1" to R.array.changelog_4_9_1,
    "4.9.0" to R.array.changelog_4_9_0,
    "4.8.9" to R.array.changelog_4_8_9,
    "4.8.8" to R.array.changelog_4_8_8,
    "4.8.7" to R.array.changelog_4_8_7,
    "4.8.6" to R.array.changelog_4_8_6,
    "4.8.5" to R.array.changelog_4_8_5,
    "4.8.4" to R.array.changelog_4_8_4,
    "4.8.3" to R.array.changelog_4_8_3,
    "4.8.2" to R.array.changelog_4_8_2,
    "4.8.1" to R.array.changelog_4_8_1,
    "4.8.0" to R.array.changelog_4_8_0,
    "4.7.3" to R.array.changelog_4_7_3,
    "4.7.2" to R.array.changelog_4_7_2,
    "4.7.1" to R.array.changelog_4_7_1,
    "4.7.0" to R.array.changelog_4_7_0,
    "4.6.0" to R.array.changelog_4_6_0,
    "4.5.0" to R.array.changelog_4_5_0,
    "4.4.0" to R.array.changelog_4_4_0,
    "4.3.0" to R.array.changelog_4_3_0,
    "4.2.0" to R.array.changelog_4_2_0,
    "4.1.1" to R.array.changelog_4_1_1,
    "4.1.0" to R.array.changelog_4_1_0,
    "4.0.9" to R.array.changelog_4_0_9,
    "4.0.8" to R.array.changelog_4_0_8,
    "4.0.7" to R.array.changelog_4_0_7,
    "4.0.6" to R.array.changelog_4_0_6,
    "4.0.5" to R.array.changelog_4_0_5,
    "4.0.4" to R.array.changelog_4_0_4,
    "4.0.3" to R.array.changelog_4_0_3,
    "4.0.2" to R.array.changelog_4_0_2,
    "4.0.1" to R.array.changelog_4_0_1,
    "4.0.0" to R.array.changelog_4_0_0,
    "3.99.10" to R.array.changelog_3_99_10,
    "3.99.9" to R.array.changelog_3_99_9,
    "3.99.8" to R.array.changelog_3_99_8,
    "3.99.7" to R.array.changelog_3_99_7,
    "3.99.6" to R.array.changelog_3_99_6,
    "3.99.5" to R.array.changelog_3_99_5,
    "3.99.4" to R.array.changelog_3_99_4,
    "3.99.3" to R.array.changelog_3_99_3,
    "3.99.2" to R.array.changelog_3_99_2,
    "3.99.1" to R.array.changelog_3_99_1,
    "3.99.0" to R.array.changelog_3_99_0,
    "3.98.0" to R.array.changelog_3_98_0,
    "3.97.0" to R.array.changelog_3_97_0,
    "3.96.1" to R.array.changelog_3_96_1,
    "3.96.0" to R.array.changelog_3_96_0,
    "3.95.0" to R.array.changelog_3_95_0,
    "3.94.3" to R.array.changelog_3_94_3,
    "3.94.2" to R.array.changelog_3_94_2,
    "3.94.1" to R.array.changelog_3_94_1,
    "3.94.0" to R.array.changelog_3_94_0,
    "3.93.1" to R.array.changelog_3_93_1,
    "3.93.0" to R.array.changelog_3_93_0,
    "3.92.3" to R.array.changelog_3_92_3,
    "3.92.1" to R.array.changelog_3_92_1,
    "3.92.0" to R.array.changelog_3_92_0,
    "3.91.3" to R.array.changelog_3_91_3,
    "3.91.2" to R.array.changelog_3_91_2,
    "3.91.1" to R.array.changelog_3_91_1,
    "3.91.0" to R.array.changelog_3_91_0,
    "3.90.3" to R.array.changelog_3_90_3,
    "3.90.0" to R.array.changelog_3_90_0,
    "3.89.4" to R.array.changelog_3_89_4,
    "3.89.3" to R.array.changelog_3_89_3,
    "3.89.2" to R.array.changelog_3_89_2,
    "3.89.1" to R.array.changelog_3_89_1,
    "3.88.0" to R.array.changelog_3_88_0,
    "3.87.0" to R.array.changelog_3_87_0,
    "3.86.1" to R.array.changelog_3_86_1,
    "3.86.0" to R.array.changelog_3_86_0,
    "3.85.1" to R.array.changelog_3_85_1,
    "3.85.0" to R.array.changelog_3_85_0,
    "3.84.0" to R.array.changelog_3_84_0,
    "3.83.2" to R.array.changelog_3_83_2,
    "3.83.1" to R.array.changelog_3_83_1,
    "3.83.0" to R.array.changelog_3_83_0,
    "3.82.0" to R.array.changelog_3_82_0,
    "3.81.0" to R.array.changelog_3_81_0,
    "3.80.2" to R.array.changelog_3_80_2,
    "3.80.1" to R.array.changelog_3_80_1,
    "3.80.0" to R.array.changelog_3_80_0,
    "3.79.0" to R.array.changelog_3_79_0,
    "3.78.0" to R.array.changelog_3_78_0,
    "3.77.1" to R.array.changelog_3_77_1,
    "3.77.0" to R.array.changelog_3_77_0,
    "3.76.0" to R.array.changelog_3_76_0,
    "3.75.0" to R.array.changelog_3_75_0,
    "3.74.1" to R.array.changelog_3_74_1,
    "3.74.0" to R.array.changelog_3_74_0,
    "3.73.3" to R.array.changelog_3_73_3,
    "3.73.2" to R.array.changelog_3_73_2,
    "3.73.1" to R.array.changelog_3_73_1,
    "3.73.0" to R.array.changelog_3_73_0,
    "3.72.0" to R.array.changelog_3_72_0,
    "3.71.0" to R.array.changelog_3_71_0,
    "3.70.0" to R.array.changelog_3_70_0,
    "3.69.0" to R.array.changelog_3_69_0,
    "3.68.0" to R.array.changelog_3_68_0,
    "3.67.0" to R.array.changelog_3_67_0,
    "3.66.0" to R.array.changelog_3_66_0,
    "3.65.0" to R.array.changelog_3_65_0,
    "3.64.0" to R.array.changelog_3_64_0,
    "3.63.0" to R.array.changelog_3_63_0,
    "3.62.0" to R.array.changelog_3_62_0,
    "3.61.1" to R.array.changelog_3_61_1,
    "3.61.0" to R.array.changelog_3_61_0,
    "3.60.0" to R.array.changelog_3_60_0,
    "3.59.1" to R.array.changelog_3_59_1,
    "3.59.0" to R.array.changelog_3_59_0,
    "3.58.0" to R.array.changelog_3_58_0,
    "3.57.0" to R.array.changelog_3_57_0,
    "3.56.0" to R.array.changelog_3_56_0,
    "3.55.1" to R.array.changelog_3_55_1,
    "3.55.0" to R.array.changelog_3_55_0,
    "3.54.1" to R.array.changelog_3_54_1,
    "3.54.0" to R.array.changelog_3_54_0,
    "3.53.2" to R.array.changelog_3_53_2,
    "3.53.1" to R.array.changelog_3_53_1,
    "3.53.0" to R.array.changelog_3_53_0,
    "3.52.2" to R.array.changelog_3_52_2,
    "3.52.1" to R.array.changelog_3_52_1,
    "3.52.0" to R.array.changelog_3_52_0,
    "3.51.0" to R.array.changelog_3_51_0,
    "3.50.1" to R.array.changelog_3_50_1,
    "3.50.0" to R.array.changelog_3_50_0,
    "3.49.2" to R.array.changelog_3_49_2,
    "3.49.1" to R.array.changelog_3_49_1,
    "3.49.0" to R.array.changelog_3_49_0,
    "3.48.4" to R.array.changelog_3_48_4,
    "3.48.3" to R.array.changelog_3_48_3,
    "3.48.2" to R.array.changelog_3_48_2,
    "3.48.1" to R.array.changelog_3_48_1,
    "3.48.0" to R.array.changelog_3_48_0,
    "3.47.0" to R.array.changelog_3_47_0,
    "3.46.1" to R.array.changelog_3_46_1,
    "3.46.0" to R.array.changelog_3_46_0,
    "3.45.2" to R.array.changelog_3_45_2,
    "3.45.1" to R.array.changelog_3_45_1,
    "3.45.0" to R.array.changelog_3_45_0,
    "3.44.0" to R.array.changelog_3_44_0,
    "3.43.0" to R.array.changelog_3_43_0,
    "3.42.2" to R.array.changelog_3_42_2,
    "3.42.1" to R.array.changelog_3_42_1,
    "3.42.0" to R.array.changelog_3_42_0,
    "3.41.0" to R.array.changelog_3_41_0,
    "3.40.0" to R.array.changelog_3_40_0,
    "3.39.5" to R.array.changelog_3_39_5,
    "3.39.4" to R.array.changelog_3_39_4,
    "3.39.3" to R.array.changelog_3_39_3,
    "3.39.2" to R.array.changelog_3_39_2,
    "3.39.1" to R.array.changelog_3_39_1,
    "3.39.0" to R.array.changelog_3_39_0,
    "3.38.1" to R.array.changelog_3_38_1,
    "3.38.0" to R.array.changelog_3_38_0,
    "3.37.1" to R.array.changelog_3_37_1,
    "3.37.0" to R.array.changelog_3_37_0,
    "3.36.2" to R.array.changelog_3_36_2,
    "3.36.1" to R.array.changelog_3_36_1,
    "3.36.0" to R.array.changelog_3_36_0,
    "3.35.0" to R.array.changelog_3_35_0,
    "3.34.0" to R.array.changelog_3_34_0,
    "3.33.0" to R.array.changelog_3_33_0,
    "3.32.0" to R.array.changelog_3_32_0,
    "3.31.0" to R.array.changelog_3_31_0,
    "3.30.0" to R.array.changelog_3_30_0,
    "3.29.0" to R.array.changelog_3_29_0,
    "3.28.1" to R.array.changelog_3_28_1,
    "3.28.0" to R.array.changelog_3_28_0,
    "3.27.1" to R.array.changelog_3_27_1,
    "3.27.0" to R.array.changelog_3_27_0,
    "3.26.2" to R.array.changelog_3_26_2,
    "3.26.1" to R.array.changelog_3_26_1,
    "3.26.0" to R.array.changelog_3_26_0,
    "3.25.0" to R.array.changelog_3_25_0,
    "3.24.0" to R.array.changelog_3_24_0,
    "3.23.0" to R.array.changelog_3_23_0,
    "3.22.0" to R.array.changelog_3_22_0,
    "3.21.0" to R.array.changelog_3_21_0,
    "3.20.0" to R.array.changelog_3_20_0,
    "3.19.1" to R.array.changelog_3_19_1,
    "3.19.0" to R.array.changelog_3_19_0,
    "3.18.4" to R.array.changelog_3_18_4,
    "3.18.3" to R.array.changelog_3_18_3,
    "3.18.2" to R.array.changelog_3_18_2,
    "3.18.1" to R.array.changelog_3_18_1,
    "3.18.0" to R.array.changelog_3_18_0,
    "3.17.0" to R.array.changelog_3_17_0,
    "3.16.0" to R.array.changelog_3_16_0,
    "3.15.0" to R.array.changelog_3_15_0,
    "3.14.0" to R.array.changelog_3_14_0,
    "3.13.1" to R.array.changelog_3_13_1,
    "3.13.0" to R.array.changelog_3_13_0,
    "3.12.1" to R.array.changelog_3_12_1,
    "3.12.0" to R.array.changelog_3_12_0,
    "3.11.2" to R.array.changelog_3_11_2,
    "3.11.1" to R.array.changelog_3_11_1,
    "3.11.0" to R.array.changelog_3_11_0,
    "3.10.0" to R.array.changelog_3_10_0,
    "3.9.2" to R.array.changelog_3_9_2,
    "3.9.1" to R.array.changelog_3_9_1,
    "3.9.0" to R.array.changelog_3_9_0,
    "3.8.0" to R.array.changelog_3_8_0,
    "3.7.4" to R.array.changelog_3_7_4,
    "3.7.3" to R.array.changelog_3_7_3,
    "3.7.2" to R.array.changelog_3_7_2,
    "3.7.1" to R.array.changelog_3_7_1,
    "3.7.0" to R.array.changelog_3_7_0,
    "3.6.0" to R.array.changelog_3_6_0,
    "3.5.1" to R.array.changelog_3_5_1,
    "3.5.0" to R.array.changelog_3_5_0,
    "3.4.0" to R.array.changelog_3_4_0,
    "3.3.0" to R.array.changelog_3_3_0,
    "3.2.0" to R.array.changelog_3_2_0,
    "3.1.0" to R.array.changelog_3_1_0,
    "3.0.1" to R.array.changelog_3_0_1,
    "2.25.3 – 3.0.0" to R.array.changelog_3_0_0,
    "2.20.1 – 2.25.2" to R.array.changelog_2_25_2,
    "2.19.2 – 2.20.0" to R.array.changelog_2_20_0,
    "2.15.2 – 2.19.1" to R.array.changelog_2_19_1,
)

/** One change: its kind (from the "[new] " etc. tag at the start of the text) and the text. */
private enum class ChangeKind(val label: Int) { NEW(R.string.changelog_tag_new), LOOK(R.string.changelog_tag_look), FIX(R.string.changelog_tag_fix), MASTER(R.string.changelog_tag_master) }

/** [route] = the screen a tap opens ("[new@settings/general] …"), or null. */
private data class Change(val kind: ChangeKind, val text: String, val route: String?)

private fun parseChange(raw: String): Change {
    val m = Regex("""^\[(\w+)(?:@([\w/?=]+))?]\s*""").find(raw) ?: return Change(ChangeKind.NEW, raw, null)
    val kind = when (m.groupValues[1]) { "look" -> ChangeKind.LOOK; "fix" -> ChangeKind.FIX; "master" -> ChangeKind.MASTER; else -> ChangeKind.NEW }
    return Change(kind, raw.substring(m.range.last + 1), m.groupValues[2].ifEmpty { null })
}

/** Only changes in this many newest versions can be tapped (older ones may point to screens that changed). */
private const val LINKED_VERSIONS = 5

/**
 * What's new as a feed: a filter (All / New / Look / Fixes), then per version a small badge
 * and each change as its own rounded tile with a symbol for its kind. More versions load at the end.
 */
@Composable
fun ChangelogFeed(onOpen: (String) -> Unit = {}) {
    // Links only in the newest versions: older ones are shown as plain text
    val linked = changelog.take(LINKED_VERSIONS).map { it.first }.toSet()
    val all = changelog.map { (name, res) ->
        name to stringArrayResource(res).map(::parseChange)
            .filter { HAS_CHANNEL_PANEL || it.kind != ChangeKind.MASTER }
            .map { if (name in linked) it else it.copy(route = null) }
    }
    var filter by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
    var count by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(8) }
    val kinds = listOf(null, ChangeKind.NEW, ChangeKind.LOOK, ChangeKind.FIX)
    val want = kinds[filter]
    val versions = all.map { (n, c) -> n to c.filter { want == null || it.kind == want } }.filter { it.second.isNotEmpty() }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        com.nisredvoznje.app.ui.screens.TileGroup {
            PillToggle(
                options = listOf(stringResource(R.string.changelog_filter_all)) + kinds.drop(1).map { stringResource(it!!.label) },
                selected = filter,
                onSelect = { filter = it; count = 8 },
                icons = PillIcons.changes,
                pill = MaterialTheme.colorScheme.secondary,
                onPill = MaterialTheme.colorScheme.onSecondary,
            )
        }
        versions.take(count).forEachIndexed { i, (name, changes) ->
            Row(Modifier.padding(start = 12.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    name,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                if (name == com.nisredvoznje.app.BuildConfig.VERSION_NAME) {
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.changelog_you_have), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            com.nisredvoznje.app.ui.screens.TileGroup {
                changes.forEach { c -> ChangeRow(c.kind, c.text, c.route?.let { r -> { onOpen(r) } }) }
            }
        }
        if (versions.size > count) {
            androidx.compose.material3.FilledTonalButton(
                onClick = { count += 15 },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) { Text(stringResource(R.string.changelog_more)) }
        }
    }
}

@Composable
private fun ChangeRow(kind: ChangeKind, text: String, onClick: (() -> Unit)? = null) {
    val cs = MaterialTheme.colorScheme
    val (bg, fg, icon) = when (kind) {
        ChangeKind.NEW -> Triple(cs.primaryContainer, cs.onPrimaryContainer, androidx.compose.material.icons.Icons.Rounded.AutoAwesome)
        ChangeKind.LOOK -> Triple(cs.secondaryContainer, cs.onSecondaryContainer, androidx.compose.material.icons.Icons.Rounded.Palette)
        ChangeKind.FIX -> Triple(cs.tertiaryContainer, cs.onTertiaryContainer, androidx.compose.material.icons.Icons.Rounded.Build)
        ChangeKind.MASTER -> Triple(cs.surfaceContainerHighest, cs.onSurfaceVariant, androidx.compose.material.icons.Icons.Rounded.Science)
    }
    Row(
        // A tile with a link: the whole row can be tapped, with an arrow at the end
        if (onClick != null) Modifier.clip(MaterialTheme.shapes.medium).clickable(onClick = onClick) else Modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.layout.Box(
            Modifier.size(36.dp).clip(androidx.compose.foundation.shape.CircleShape).background(bg),
            contentAlignment = Alignment.Center,
        ) { androidx.compose.material3.Icon(icon, stringResource(kind.label), Modifier.size(20.dp), tint = fg) }
        Spacer(Modifier.width(14.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        if (onClick != null) {
            Spacer(Modifier.width(8.dp))
            androidx.compose.material3.Icon(
                androidx.compose.material.icons.Icons.AutoMirrored.Rounded.KeyboardArrowRight, null,
                Modifier.size(24.dp), tint = cs.onSurfaceVariant,
            )
        }
    }
}

/** The first [max] changes of the version you have now, as plain text (for the bell's What's new card). */
@Composable
fun currentVersionHighlights(max: Int = 3): Pair<List<String>, Int> {
    val res = changelog.firstOrNull { it.first == com.nisredvoznje.app.BuildConfig.VERSION_NAME }?.second
        ?: return emptyList<String>() to 0
    val all = stringArrayResource(res).map(::parseChange).filter { HAS_CHANNEL_PANEL || it.kind != ChangeKind.MASTER }
    return all.take(max).map { it.text } to all.size
}
