package com.nisredvoznje.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.TimeUtils
import com.nisredvoznje.app.data.WayChoice

/** How the pills of a line are named and laid out (plain logic, tested). */
object PillLogic {
    /** Where a direction goes: one or two ends, or the main one and how many more. */
    fun direction(ways: List<WayChoice>): String {
        val ends = ways.map { it.to }.distinct()
        return if (ends.size <= 2) ends.joinToString(" / ") else ends[0] + " +" + (ends.size - 1)
    }

    /** Pill texts of a direction: starts when all end at the same place, otherwise ends. */
    fun label(c: WayChoice, sameEnd: Boolean) = if (sameEnd) c.from else c.to

    /** Rows of pill indexes: one row when short enough to read, otherwise two per row. */
    fun rows(labels: List<String>): List<List<Int>> {
        val all = labels.indices.toList()
        val oneRow = labels.size <= 1 || labels.size == 2 || (labels.size == 3 && labels.sumOf { it.length } <= 34)
        return if (oneRow) listOf(all) else all.chunked(2)
    }

    /** Wider pill for a longer name, but never tiny or huge. */
    fun weight(label: String): Float = label.length.coerceIn(8, 18).toFloat()
}

/** Text that gets smaller until it fits its lines. */
@Composable
private fun FitText(text: String, style: TextStyle, modifier: Modifier = Modifier, lines: Int = 1) {
    var size by remember(text, style.fontSize) { mutableFloatStateOf(style.fontSize.value) }
    Text(
        text,
        style = style,
        fontSize = TextUnit(size, TextUnitType.Sp),
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
        onTextLayout = { if (it.hasVisualOverflow && size > 10f) size -= 1f },
    )
}

@Composable
private fun Pill(on: Boolean, onClick: () -> Unit, modifier: Modifier, faded: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (on) scheme.secondaryContainer else scheme.surfaceContainerLow, label = "pill")
    val line by animateColorAsState(if (on) scheme.primary else scheme.outlineVariant, label = "pillLine")
    Surface(
        selected = on,
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = fill,
        contentColor = if (on) scheme.onSecondaryContainer else scheme.onSurface,
        border = BorderStroke(if (on) 2.dp else 1.dp, line),
        modifier = modifier.heightIn(min = 48.dp).alpha(if (faded && !on) 0.6f else 1f),
    ) {
        Column(
            Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}

/**
 * Direction, then route (only when there is a choice). [next] = the next departure of each choice, null = none any more today.
 */
@Composable
fun RoutePills(choices: List<WayChoice>, selected: Int, next: List<Int?>, now: Int, onPick: (Int) -> Unit) {
    val dir = choices.getOrNull(selected)?.dirIndex ?: return
    val groups = choices.indices.groupBy { choices[it].dirIndex }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (groups.size > 1) Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            groups.forEach { (d, mine) ->
                val name = PillLogic.direction(mine.map { choices[it] })
                Pill(
                    on = d == dir,
                    // The route whose bus leaves first, or the usual one
                    onClick = { if (d != dir) onPick(mine.filter { next[it] != null }.minByOrNull { next[it]!! } ?: mine.first()) },
                    modifier = Modifier.weight(PillLogic.weight(name)).fillMaxHeight(),
                ) { FitText(name, MaterialTheme.typography.titleSmall, lines = 2) }
            }
        }
        val mine = groups[dir].orEmpty()
        if (mine.size > 1) {
            val sameEnd = mine.map { choices[it].to }.distinct().size == 1
            Text(
                stringResource(if (sameEnd) R.string.pill_starts else R.string.pill_goes),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val labels = mine.map { PillLogic.label(choices[it], sameEnd) }
            PillLogic.rows(labels).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { n ->
                        val i = mine[n]
                        val c = choices[i]
                        val at = next.getOrNull(i)
                        Pill(
                            on = i == selected,
                            onClick = { onPick(i) },
                            faded = at == null,
                            modifier = Modifier.weight(PillLogic.weight(labels[n])).fillMaxHeight(),
                        ) {
                            FitText(labels[n], MaterialTheme.typography.labelLarge)
                            if (!sameEnd && c.showFrom) FitText(stringResource(R.string.from_start, c.from), MaterialTheme.typography.labelSmall)
                            Text(
                                when {
                                    at == null -> stringResource(R.string.pill_none)
                                    at - now <= 0 -> stringResource(R.string.due_now)
                                    at - now < 60 -> stringResource(R.string.min_short, at - now)
                                    else -> TimeUtils.format(at)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
