package com.nisredvoznje.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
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
    when (kind) { "home" -> R.string.place_home; "work" -> R.string.place_work; else -> R.string.place_school },
)

/** Home / Work / School side by side. Tap: go there. Not set yet, or press and hold: set or change it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SavedPlacesRow(onGo: (SavedPlace) -> Unit, onSet: (String) -> Unit, onlySaved: Boolean = false) {
    val ctx = LocalContext.current
    val version by SavedPlaces.version.collectAsStateWithLifecycle()
    val places = remember(version) { SavedPlaces.all(ctx) }
    val kinds = SavedPlaces.KINDS.filter { !onlySaved || it in places }
    if (kinds.isEmpty()) return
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
                        when (kind) { "home" -> Icons.Rounded.Home; "work" -> Icons.Rounded.Work; else -> Icons.Rounded.School },
                        null,
                    )
                    Text(placeKindName(kind), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(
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
    }
}
