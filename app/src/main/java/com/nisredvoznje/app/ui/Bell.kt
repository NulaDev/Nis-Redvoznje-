package com.nisredvoznje.app.ui

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nisredvoznje.app.BuildConfig
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.NewsItem
import com.nisredvoznje.app.update.Updater

/** The news from jgpnis.rs, for the bell (empty until they load). */
val LocalBellNews = compositionLocalOf<List<NewsItem>> { emptyList() }

/** Opens any screen by its route ("settings/updates", "newsItem/…", "news", "alerts?pick=1"). */
val LocalOpenRoute = staticCompositionLocalOf<((String) -> Unit)?> { null }

/** What the bell has already shown (news you've seen, the version whose notes you've seen). */
private object BellSeen {
    private fun prefs(c: Context) = c.getSharedPreferences("bell", Context.MODE_PRIVATE)

    fun news(c: Context): Set<String>? = prefs(c).getStringSet("news", null)
    fun setNews(c: Context, ids: Set<String>) = prefs(c).edit().putStringSet("news", ids.toSet()).apply()
    fun version(c: Context): String? = prefs(c).getString("version", null)
    fun setVersion(c: Context) = prefs(c).edit().putString("version", BuildConfig.VERSION_NAME).apply()
}

/**
 * 🔔 in the top bar (instead of the news button): a number when there's something new —
 * an app update, news from jgpnis.rs you haven't seen, or the notes of the version you just got.
 * Tap: one list with all of it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BellButton() {
    val ctx = LocalContext.current
    val open = LocalOpenRoute.current ?: return
    val news = LocalBellNews.current
    val offer by Updater.offer.collectAsStateWithLifecycle()
    // Changes when the list is opened, so the number is worked out again
    var seenTick by remember { mutableIntStateOf(0) }
    val seenNews = remember(seenTick, news) {
        BellSeen.news(ctx) ?: news.map { it.id }.toSet().also { if (news.isNotEmpty()) BellSeen.setNews(ctx, it) }
    }
    val newNews = news.filter { it.id !in seenNews }
    val newVersion = remember(seenTick) { BellSeen.version(ctx) != BuildConfig.VERSION_NAME }
    val count = (if (offer != null) 1 else 0) + newNews.size + (if (newVersion) 1 else 0)

    var sheet by remember { mutableStateOf(false) }
    // What was new when the list opened: those rows keep their dot while it's open
    var dots by remember { mutableStateOf(emptySet<String>()) }
    BouncyIconButton(onClick = {
        dots = newNews.map { it.id }.toSet() + (if (newVersion) setOf("version") else emptySet()) +
            (if (offer != null) setOf("update") else emptySet())
        if (news.isNotEmpty()) BellSeen.setNews(ctx, seenNews + news.map { it.id })
        BellSeen.setVersion(ctx)
        seenTick++
        sheet = true
    }) {
        BadgedBox(badge = {
            if (count > 0) Badge { Text(if (count > 9) "9+" else count.toString()) }
        }) {
            Icon(Icons.Rounded.Notifications, stringResource(R.string.bell_title))
        }
    }

    if (sheet) ModalBottomSheet(onDismissRequest = { sheet = false }) {
        fun go(route: String) { sheet = false; open(route) }
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                stringResource(R.string.bell_title),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp, bottom = 12.dp),
            )
            val rows = buildList<@Composable (Boolean, Boolean) -> Unit> {
                offer?.let { r ->
                    add { f, l -> InboxRow(Icons.Rounded.SystemUpdate, stringResource(R.string.update_title, r.version),
                        stringResource(R.string.bell_update_sub), "update" in dots, f, l) { go("settings/updates") } }
                }
                news.take(5).forEach { n ->
                    add { f, l -> InboxRow(Icons.Rounded.Newspaper, n.title, stringResource(R.string.bell_news_sub, n.date.take(10)),
                        n.id in dots, f, l) { go("newsItem/${Uri.encode(n.id)}") } }
                }
                add { f, l -> InboxRow(Icons.Rounded.Newspaper, stringResource(R.string.bell_all_news), null, false, f, l) { go("news") } }
                add { f, l -> InboxRow(Icons.Rounded.AutoAwesome, stringResource(R.string.bell_whats_new, BuildConfig.VERSION_NAME),
                    null, "version" in dots, f, l) { go("settings/news") } }
            }
            rows.forEachIndexed { i, row -> row(i == 0, i == rows.lastIndex) }
        }
    }
}

@Composable
private fun InboxRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String, sub: String?, dot: Boolean, first: Boolean, last: Boolean, onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val big = 24.dp
    val small = 6.dp
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(
            topStart = if (first) big else small, topEnd = if (first) big else small,
            bottomStart = if (last) big else small, bottomEnd = if (last) big else small,
        ),
        color = cs.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = cs.onSurfaceVariant, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant) }
            }
            if (dot) Box(Modifier.padding(start = 8.dp).size(10.dp).clip(CircleShape).background(cs.error))
            else Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = cs.onSurfaceVariant)
        }
    }
}
