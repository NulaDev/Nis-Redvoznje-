package com.nisredvoznje.app.ui.screens

import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.AppSettings
import com.nisredvoznje.app.data.ThemeMode
import com.nisredvoznje.app.ui.LineNumberBadge
import com.nisredvoznje.app.ui.theme.NisRedvoznjeTheme

/** Small window showing the app in a new look before it's applied. */
@Composable
fun ThemePreviewDialog(
    look: AppSettings,
    /** Pure black only shows in dark mode: preview it there. */
    amoledChanged: Boolean,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
) {
    val dark = amoledChanged || when (look.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        // The phone's own setting, not the app's (which may be forced light / dark)
        ThemeMode.SYSTEM -> (Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.preview_title)) },
        text = {
            NisRedvoznjeTheme(dark, look.dynamicColor, look.amoled, look.style) { MiniApp() }
        },
        confirmButton = { Button(onClick = onApply) { Text(stringResource(R.string.preview_apply)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** A small picture of the Lines screen (made-up times, nothing to tap). */
@Composable
private fun MiniApp() {
    val c = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = c.background,
        border = androidx.compose.foundation.BorderStroke(1.dp, c.outlineVariant),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.lines_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = c.onBackground,
                modifier = Modifier.padding(start = 14.dp, top = 12.dp),
            )
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = c.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    stringResource(R.string.search_lines),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
            MiniLine("1", "Niška Banja", 4, pinned = true)
            MiniLine("10", "Naselje 9. maj", 12, pinned = false)
            Spacer(Modifier.height(8.dp))
            Surface(color = c.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(16.dp), color = c.secondaryContainer) {
                        Icon(Icons.Filled.DirectionsBus, null, Modifier.padding(horizontal = 14.dp, vertical = 4.dp).size(20.dp), tint = c.onSecondaryContainer)
                    }
                    Icon(Icons.Outlined.StarOutline, null, Modifier.size(20.dp), tint = c.onSurfaceVariant)
                    Icon(Icons.Outlined.Place, null, Modifier.size(20.dp), tint = c.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun MiniLine(number: String, name: String, minutes: Int, pinned: Boolean) {
    val c = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (pinned) c.secondaryContainer else c.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            LineNumberBadge(number, height = 40.dp, corner = 12.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    stringResource(R.string.next_in, minutes),
                    style = MaterialTheme.typography.labelMedium,
                    color = c.primary,
                )
            }
        }
    }
}
