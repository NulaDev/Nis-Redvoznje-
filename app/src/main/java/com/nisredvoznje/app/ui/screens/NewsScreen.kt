package com.nisredvoznje.app.ui.screens

import com.nisredvoznje.app.ui.AppTopBar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nisredvoznje.app.R
import com.nisredvoznje.app.data.NewsItem
import com.nisredvoznje.app.ui.EmptyState
import com.nisredvoznje.app.ui.LoadingBox
import com.nisredvoznje.app.ui.MainViewModel
import com.nisredvoznje.app.ui.OriginBanner
import com.nisredvoznje.app.ui.UiState
import com.nisredvoznje.app.ui.formatNewsDate
import org.jsoup.Jsoup

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsScreen(vm: MainViewModel, onOpen: (String) -> Unit, onBack: () -> Unit = {}) {
    val state by vm.news.collectAsStateWithLifecycle()
    val refreshing by vm.newsRefreshing.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(R.string.news_title),
                onBack = onBack,
                actions = {
                    IconButton(onClick = { vm.refreshNews(force = true) }) {
                        Icon(Icons.Rounded.Refresh, stringResource(R.string.refresh))
                    }
                },
            )
        },
    ) { inner ->
        when (val s = state) {
            UiState.Loading -> LoadingBox(Modifier.padding(inner))
            is UiState.Ready -> PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { vm.refreshNews(force = true) },
                modifier = Modifier.fillMaxSize().padding(inner),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (s.error != null) item { OriginBanner(s.origin, s.error) }
                    if (s.data.isEmpty()) {
                        item { EmptyState(Icons.Rounded.Newspaper, stringResource(R.string.news_empty)) }
                    }
                    items(s.data, key = { it.id }) { news ->
                        NewsCard(news, onClick = { onOpen(news.id) }, modifier = Modifier.animateItem())
                    }
                }
            }
        }
    }
}

@Composable
private fun NewsCard(news: NewsItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = com.nisredvoznje.app.ui.theme.cardShape(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(56.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Newspaper, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    news.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    formatNewsDate(news.date),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsDetailScreen(vm: MainViewModel, newsId: String, onBack: () -> Unit) {
    val state by vm.news.collectAsStateWithLifecycle()
    val news = (state as? UiState.Ready)?.data?.firstOrNull { it.id == newsId }
    val uriHandler = LocalUriHandler.current
    val body = remember(news) {
        news?.let { n ->
            val doc = Jsoup.parse(n.contentHtml.ifBlank { n.excerpt })
            val blocks = doc.select("p, li, h2, h3, h4").map { it.text().trim() }.filter { it.isNotEmpty() }
            if (blocks.isNotEmpty()) blocks.joinToString("\n\n") else doc.text()
        }.orEmpty()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    scrolledContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                ),
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
                    }
                },
            )
        },
    ) { inner ->
        if (news == null) {
            LoadingBox(Modifier.padding(inner))
            return@Scaffold
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(news.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                formatNewsDate(news.date),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(body, style = MaterialTheme.typography.bodyLarge)
            if (news.link.isNotBlank()) {
                Button(onClick = { uriHandler.openUri(news.link) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.open_website))
                }
            }
            Spacer(Modifier.size(24.dp))
        }
    }
}
