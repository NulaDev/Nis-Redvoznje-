package com.nisredvoznje.app.ui

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.graphicsLayer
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
    // Easter egg: long-press the bell → it swings and rings like a tram bell
    var rungAt by remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    val swing = rememberWobble(rungAt, amplitude = 22f, seconds = 1.2f)
    BouncyIconButton(onLongClick = {
        rungAt = System.currentTimeMillis()
        tramBell(ctx)
        Hunt.found("bell")
    }, onClick = {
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
            Icon(
                Icons.Rounded.Notifications, stringResource(R.string.bell_title),
                Modifier.graphicsLayer {
                    rotationZ = swing
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.1f)
                },
            )
        }
    }

    if (sheet) ModalBottomSheet(onDismissRequest = { sheet = false }) {
        fun go(route: String) { sheet = false; open(route) }
        val cs = MaterialTheme.colorScheme
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.bell_title),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
            )
            // 1. An app update waiting: first, it needs you
            offer?.let { r ->
                AccentCard(Icons.Rounded.SystemUpdate, stringResource(R.string.update_title, r.version), dot = "update" in dots,
                    onClick = { go("settings/updates") }) {
                    Text(stringResource(R.string.bell_update_sub), style = MaterialTheme.typography.bodySmall, color = cs.onPrimaryContainer)
                }
            }
            // 2. What's new in the version you just got: its first changes right here, until you've seen them once
            val (highlights, total) = currentVersionHighlights(3)
            if ("version" in dots && highlights.isNotEmpty()) {
                Surface(
                    onClick = { go("settings/news") },
                    shape = RoundedCornerShape(24.dp),
                    color = cs.primaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = cs.onPrimaryContainer, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                stringResource(R.string.bell_new_in, BuildConfig.VERSION_NAME),
                                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                                color = cs.onPrimaryContainer, modifier = Modifier.weight(1f),
                            )
                            Box(Modifier.size(10.dp).clip(CircleShape).background(cs.error))
                        }
                        highlights.forEach { h ->
                            Text("·  $h", style = MaterialTheme.typography.bodySmall, color = cs.onPrimaryContainer,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Text(
                            if (total > highlights.size) stringResource(R.string.bell_all_changes_more, total - highlights.size)
                            else stringResource(R.string.bell_all_changes),
                            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = cs.onPrimaryContainer,
                        )
                    }
                }
            }
            // 3. News from jgpnis.rs as a short timeline: the day on the left, the title in Latin
            if (news.isNotEmpty()) Surface(shape = RoundedCornerShape(24.dp), color = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                Column {
                    val shown = news.take(5)
                    shown.forEachIndexed { i, n ->
                        NewsLine(n, dot = n.id in dots) { go("newsItem/${Uri.encode(n.id)}") }
                        if (i < shown.lastIndex) androidx.compose.material3.HorizontalDivider(
                            Modifier.padding(start = 72.dp, end = 16.dp), color = cs.outlineVariant.copy(alpha = 0.5f),
                        )
                    }
                }
            }
            // 4. The rest: all news; What's new stays here after you've seen it
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SmallLink(stringResource(R.string.bell_all_news), Modifier.weight(1f)) { go("news") }
                if ("version" !in dots || highlights.isEmpty()) {
                    SmallLink(stringResource(R.string.bell_whats_new, BuildConfig.VERSION_NAME), Modifier.weight(1f)) { go("settings/news") }
                }
            }
        }
    }
}

/** A colored card on top (an app update): icon, title, a line under it; tap opens it. */
@Composable
private fun AccentCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, dot: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = cs.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = cs.onPrimaryContainer)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.onPrimaryContainer)
                content()
            }
            if (dot) Box(Modifier.size(10.dp).clip(CircleShape).background(cs.error))
        }
    }
}

/** One news row: day and month on the left, the title (Cyrillic → Latin) on the right, a dot if new. */
@Composable
private fun NewsLine(n: NewsItem, dot: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val months = androidx.compose.ui.res.stringArrayResource(R.array.months_short)
    val d = runCatching { java.time.LocalDate.parse(n.date.take(10)) }.getOrNull()
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(d?.dayOfMonth?.toString() ?: "–", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(d?.let { months[it.monthValue - 1] } ?: "", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
        }
        Spacer(Modifier.width(16.dp))
        Text(
            com.nisredvoznje.app.data.Translit.toLatin(n.title),
            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        if (dot) Box(Modifier.padding(start = 10.dp).size(10.dp).clip(CircleShape).background(cs.error))
    }
}

/** A small rounded button under the list ("All news", "What's new in …"). */
@Composable
private fun SmallLink(text: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 12.dp),
        )
    }
}
