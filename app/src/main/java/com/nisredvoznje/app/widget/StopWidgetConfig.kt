package com.nisredvoznje.app.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import com.nisredvoznje.app.MainActivity
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.FavoriteStop
import com.nisredvoznje.app.data.Prefs
import com.nisredvoznje.app.ui.theme.NisRedvoznjeTheme
import kotlinx.coroutines.launch

/**
 * Opens when a stop widget is placed (and on long-press → reconfigure): pick which favourite stop it shows.
 * The one-bus widget (B) then also asks which line.
 */
class StopWidgetConfig : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId)
        val isBig = info?.provider?.className == BigBusWidgetReceiver::class.java.name
        val stops = StopWidgetData.favorites(this)
        val current = StopWidgetData.stopFor(this, widgetId)
        val settings = Prefs(this).settings.value
        setContent {
            val dark = when (settings.themeMode) {
                com.nisredvoznje.app.data.ThemeMode.LIGHT -> false
                com.nisredvoznje.app.data.ThemeMode.DARK -> true
                com.nisredvoznje.app.data.ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            var stop by remember { mutableStateOf<FavoriteStop?>(null) }
            NisRedvoznjeTheme(darkTheme = dark, dynamicColor = settings.dynamicColor, amoled = settings.amoled, style = settings.style) {
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val picked = stop
                        if (picked == null) {
                            Text(stringResource(R.string.sw_choose_stop), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            if (stops.isEmpty()) {
                                Text(stringResource(R.string.sw_no_stops), style = MaterialTheme.typography.bodyLarge)
                                Button(onClick = {
                                    startActivity(Intent(this@StopWidgetConfig, MainActivity::class.java).putExtra(EXTRA_ROUTE, "favorites"))
                                    finish()
                                }) { Text(stringResource(R.string.walk_widget_open)) }
                            }
                            stops.forEach { s ->
                                Choice(s.name, null, selected = s.key == current?.key) {
                                    if (isBig) stop = s else pick(widgetId, s, null, isBig)
                                }
                            }
                        } else {
                            // B: which line at this stop (the soonest, whichever line, is the first choice)
                            Text(stringResource(R.string.sw_choose_line), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text(picked.name, style = MaterialTheme.typography.bodyLarge)
                            Choice(stringResource(R.string.sw_any_line), null, selected = false) { pick(widgetId, picked, null, isBig) }
                            val rows = remember(picked) {
                                StopWidgetData.next(this@StopWidgetConfig, picked, perDirection = 1).distinctBy { it.row }
                            }
                            rows.forEach { b -> Choice(b.a.towards, b.a.badge, selected = false) { pick(widgetId, picked, b.row, isBig) } }
                        }
                    }
                }
            }
        }
    }

    private fun pick(widgetId: Int, stop: FavoriteStop, row: String?, isBig: Boolean) {
        StopWidgetData.choose(this, widgetId, stop, row)
        lifecycleScope.launch {
            runCatching {
                val glanceId = GlanceAppWidgetManager(this@StopWidgetConfig).getGlanceIdBy(widgetId)
                val widget: GlanceAppWidget = when (AppWidgetManager.getInstance(this@StopWidgetConfig).getAppWidgetInfo(widgetId)?.provider?.className) {
                    BigBusWidgetReceiver::class.java.name -> BigBusWidget()
                    StripWidgetReceiver::class.java.name -> StripWidget()
                    else -> StopBoardWidget()
                }
                widget.update(this@StopWidgetConfig, glanceId)
            }
            WidgetRefreshWorker.schedule(this@StopWidgetConfig)
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
            finish()
        }
    }
}

@Composable
private fun Choice(title: String, badge: String?, selected: Boolean, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (badge != null) {
                Box(
                    Modifier.background(MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
                ) { Text(badge, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.width(12.dp))
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
