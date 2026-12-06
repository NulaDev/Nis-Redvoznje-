package com.nisredvoznje.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.SavedPlace
import com.nisredvoznje.app.data.SavedPlaces

@Composable
fun placeKindName(kind: String) = stringResource(
    when (kind) { "home" -> R.string.place_home; "work" -> R.string.place_work; "school" -> R.string.place_school; else -> R.string.place_other },
)

/** Home / Work / School side by side. Tap: go there. Not set yet, or press and hold: set or change it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SavedPlacesRow(
    onGo: (SavedPlace) -> Unit,
    onSet: (String) -> Unit,
    onlySaved: Boolean = false,
    /** Shown even when not saved yet, so people find them (My stops: Home and Work). */
    always: Set<String> = emptySet(),
    /** Under the label: the place's own name ("Kuća" → "Bulevar Nemanjića 5"). Off on My stops, where it only repeated the label. */
    showName: Boolean = true,
    /** One more tile at the end of the row (My stops: "+ Stanica"). */
    extra: (@Composable RowScope.() -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val version by SavedPlaces.version.collectAsStateWithLifecycle()
    val places = remember(version) { SavedPlaces.all(ctx) }
    val kinds = SavedPlaces.KINDS.filter { !onlySaved || it in places || it in always }
    if (kinds.isEmpty() && extra == null) return
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        kinds.forEach { kind ->
            val place = places[kind]
            var menu by remember { mutableStateOf(false) }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (place != null) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = if (place != null) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(20.dp)).combinedClickable(
                    onClick = { if (place != null) onGo(place) else onSet(kind) },
                    onLongClick = { if (place != null) menu = true else onSet(kind) },
                ),
            ) {
                Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        when (kind) { "home" -> Icons.Rounded.Home; "work" -> Icons.Rounded.Work; "school" -> Icons.Rounded.School; else -> Icons.Rounded.Star },
                        null,
                    )
                    Text(if (kind == "other") place?.name ?: placeKindName(kind) else placeKindName(kind), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                    if (showName || place == null) Text(
                        place?.name ?: stringResource(R.string.place_set),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.place_change)) }, onClick = { menu = false; onSet(kind) })
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.place_remove)) },
                        onClick = { menu = false; SavedPlaces.set(ctx, kind, null) },
                    )
                }
            }
        }
        extra?.invoke(this)
    }
}

/** A dashed "+" tile for the places row: same size as Kuća / Posao. */
@Composable
fun RowScope.AddTile(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.primary,
        border = androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
        modifier = Modifier.weight(1f).fillMaxHeight(),
    ) {
        Column(
            Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Rounded.AddLocationAlt, null)
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/** Home / Work / School as small chips (trip planner). Tap: go there. Not set: tap to set. Press and hold: change or remove. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SavedPlacesChips(onGo: (SavedPlace) -> Unit, onSet: (String) -> Unit) {
    val ctx = LocalContext.current
    val version by SavedPlaces.version.collectAsStateWithLifecycle()
    val places = remember(version) { SavedPlaces.all(ctx) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SavedPlaces.KINDS.forEach { kind ->
            val place = places[kind]
            var menu by remember { mutableStateOf(false) }
            Box {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (place != null) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                    contentColor = if (place != null) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    border = if (place == null) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                    modifier = Modifier.clip(RoundedCornerShape(50)).combinedClickable(
                        onClick = { if (place != null) onGo(place) else onSet(kind) },
                        onLongClick = { if (place != null) menu = true else onSet(kind) },
                    ),
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            when (kind) { "home" -> Icons.Rounded.Home; "work" -> Icons.Rounded.Work; "school" -> Icons.Rounded.School; else -> Icons.Rounded.Star },
                            null,
                            Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            (if (place == null) "+ " else "") + (if (kind == "other") place?.name ?: placeKindName(kind) else placeKindName(kind)),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.place_change)) }, onClick = { menu = false; onSet(kind) })
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.place_remove)) },
                        onClick = { menu = false; SavedPlaces.set(ctx, kind, null) },
                    )
                }
            }
        }
    }
}
