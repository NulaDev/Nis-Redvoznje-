package com.nisredvoznje.app.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.LocalSize

/**
 * Text and badge sizes that follow the widget's real size (SizeMode.Exact):
 * bigger text on a wider widget, and no header row when the widget is only one row tall.
 */
data class WidgetScale(val factor: Float, val compact: Boolean) {
    fun sp(base: Float): TextUnit = (base * factor).sp
    fun dp(base: Float) = (base * factor).dp
}

@Composable
fun widgetScale(): WidgetScale {
    val size = LocalSize.current
    val factor = (size.width.value / 230f).coerceIn(1f, 1.3f)
    return WidgetScale(factor = factor, compact = size.height < 110.dp)
}
