package com.nisredvoznje.app.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.io.IOException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

object Http {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()
}

/**
 * Reads data from https://jgpnis.rs
 *
 * - Line list:   https://jgpnis.rs/red-voznje/  (HTML, links to each line page)
 * - Line pages:  parsed by [TimetableParser]
 * - News:        WordPress REST API  /wp-json/wp/v2/posts  (falls back to RSS /feed/)
 *
 * All calls are blocking; call them from Dispatchers.IO.
 */
class JgpNisSource(private val client: OkHttpClient) {

    companion object {
        const val BASE_URL = "https://jgpnis.rs"
        const val TIMETABLE_URL = "$BASE_URL/red-voznje/"
        const val NEWS_API_URL =
            "$BASE_URL/wp-json/wp/v2/posts?per_page=20&_fields=id,date,link,title,excerpt,content"
        const val NEWS_RSS_URL = "$BASE_URL/feed/"

        private const val MAX_INDEX_PAGES = 8
        private val LINE_WITH_NAME = Regex(
            """^\s*(?:linija\s*(?:br(?:oj)?\.?)?\s*)?(\d{1,3}[a-zA-Z]?)\s*[-–.:)]?\s+(.{3,})$""",
            RegexOption.IGNORE_CASE,
        )
        private val LINE_ONLY = Regex(
            """^\s*(?:linija\s*(?:br(?:oj)?\.?)?\s*)?(\d{1,3}[a-zA-Z]?)\s*$""",
            RegexOption.IGNORE_CASE,
        )
        private val DASHES = Regex("""\s+[-–]\s+""")
    }

    private val json = Json { ignoreUnknownKeys = true }

    private fun get(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "NisRedvoznje/1.0 (Android; unofficial timetable app)")
            .header("Accept-Language", "sr,en;q=0.8")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code} — $url")
            return response.body?.string() ?: throw IOException("Empty response — $url")
        }
    }

    // ---------- Lines ----------

    /**
     * Reads the line list. Handles:
     *  - city and suburban lines on the same page (tabs, sections, headings)
     *  - city / suburban lists on separate sub-pages linked from /red-voznje/
     *  - lists inside an iframe
     *  - the same line number existing in both groups
     */
    fun fetchLineIndex(): List<BusLine> {
        // jgpnis.rs has every city and suburban timetable on /red-voznje/ itself.
        val doc = Jsoup.parse(get(TIMETABLE_URL), TIMETABLE_URL)
        val parsed = runCatching { JgpNisPageParser.parse(doc) }.getOrDefault(emptyList())
        if (parsed.isNotEmpty()) return parsed
        // Fallback if the site layout changes: look for links to separate line pages.
        return fetchLineIndexGeneric()
    }

    private fun fetchLineIndexGeneric(): List<BusLine> {
        val found = LinkedHashMap<String, BusLine>()
        val visited = HashSet<String>()
        val queue = ArrayDeque<IndexPage>()
        queue += IndexPage(TIMETABLE_URL, LineGroup.OTHER, depth = 0)

        while (queue.isNotEmpty() && visited.size < MAX_INDEX_PAGES) {
            val page = queue.removeFirst()
            if (!visited.add(page.url.substringBefore('#').trimEnd('/'))) continue
            val doc = try {
                Jsoup.parse(get(page.url), page.url)
            } catch (e: Exception) {
                if (page.depth == 0) throw e else continue
            }

            // Sub-pages such as "Gradske linije" / "Prigradske linije" (also from the menu).
            if (page.depth == 0) {
                for (a in doc.select("a[href]")) {
                    val href = a.absUrl("href")
                    val text = clean(a.text())
                    if (!href.contains("jgpnis.rs") || href.endsWith(".pdf", true)) continue
                    if (isLineLink(text)) continue
                    val g = groupFrom("$text $href")
                    val timetableLink = href.contains("red-voznje") || href.contains("red_voznje")
                    if ((g != null && (timetableLink || "linij" in text.searchKey())) ||
                        (timetableLink && text.length in 3..60)
                    ) {
                        queue += IndexPage(href, g ?: LineGroup.OTHER, depth = 1)
                    }
                }
            }

            val root = contentRoot(doc)
            root.select("iframe[src]").filterNot { inChrome(it) }.forEach { f ->
                val src = f.absUrl("src")
                if (src.startsWith("http")) queue += IndexPage(src, page.group, page.depth + 1)
            }

            val before = found.size
            for (a in root.select("a[href]")) {
                val href = a.absUrl("href")
                if (!href.startsWith("http") || href.substringBefore('#').trimEnd('/') == TIMETABLE_URL.trimEnd('/')) continue
                if (inChrome(a)) continue
                val text = clean(a.text())
                val (number, name) = parseLineLink(a, text, href) ?: continue
                val group = groupFrom(href)
                    ?: groupFromContext(a)
                    ?: page.group
                addLine(found, number, name, href, group)
            }

        }
        return found.values.sortedWith(lineOrder)
    }

    private data class IndexPage(val url: String, val group: LineGroup, val depth: Int)

    private fun addLine(
        found: LinkedHashMap<String, BusLine>,
        number: String,
        name: String,
        url: String?,
        group: LineGroup,
    ) {
        val num = number.uppercase()
        val key = "${group.name}|$num"
        val existing = found[key]
        if (existing != null && (existing.url == url || group != LineGroup.OTHER)) return
        val id = when (group) {
            LineGroup.CITY -> "c-$num"
            LineGroup.SUBURBAN -> "p-$num"
            LineGroup.OTHER -> "o-$num"
        }.let { base -> if (found.values.any { it.id == base }) "$base-${found.size}" else base }
        found[if (existing == null) key else "$key|${found.size}"] =
            BusLine(id = id, number = num, name = name.trim(), url = url, group = group)
    }

    private fun isLineLink(text: String) =
        LINE_WITH_NAME.matchEntire(text) != null || LINE_ONLY.matchEntire(text) != null

    private fun parseLineLink(a: org.jsoup.nodes.Element, text: String, href: String): Pair<String, String>? {
        LINE_WITH_NAME.matchEntire(text)?.let { return it.groupValues[1] to it.groupValues[2] }
        val only = LINE_ONLY.matchEntire(text) ?: return null
        val parentText = clean(a.parent()?.text().orEmpty()).replace(text, "").trim(' ', '-', '–', ':')
        return only.groupValues[1] to parentText.ifBlank { slugToName(href) }
    }

    private val CHROME = "header, footer, nav, .site-header, .site-footer, #masthead, #colophon, .menu, #menu"

    /** Page body; links in header, footer and menus are skipped with [inChrome]. */
    private fun contentRoot(doc: org.jsoup.nodes.Document): org.jsoup.nodes.Element = doc.body()

    private fun inChrome(el: org.jsoup.nodes.Element) = runCatching { el.closest(CHROME) != null }.getOrDefault(false)

    private fun clean(s: String) = s.replace(' ', ' ').trim()

    private fun groupFrom(text: String): LineGroup? {
        val t = text.searchKey()
        return when {
            "prigradsk" in t || "suburb" in t || "medjumesn" in t || "mesovit" in t -> LineGroup.SUBURBAN
            "gradsk" in t || "city" in t || "urban" in t -> LineGroup.CITY
            else -> null
        }
    }

    /**
     * Looks at what is above the link: headings before it, tab panels it sits in
     * (aria-labelledby or an id that a tab button links to), and class/id names.
     */
    private fun groupFromContext(el: org.jsoup.nodes.Element): LineGroup? {
        val doc = el.ownerDocument()
        var cur: org.jsoup.nodes.Element? = el
        var depth = 0
        while (cur != null && depth < 12) {
            groupFrom(cur.className() + " " + cur.id())?.let { return it }
            cur.attr("aria-labelledby").takeIf { it.isNotBlank() }?.let { id ->
                doc?.getElementById(id)?.text()?.let { t -> groupFrom(t)?.let { return it } }
            }
            val id = cur.id()
            if (id.isNotBlank() && id.all { it.isLetterOrDigit() || it == '-' || it == '_' }) {
                val tab = runCatching {
                    doc?.selectFirst("a[href=\"#$id\"], [aria-controls=\"$id\"], [data-tab=\"$id\"], [data-target=\"#$id\"]")
                }.getOrNull()
                tab?.text()?.let { t -> groupFrom(t)?.let { return it } }
            }
            var sib = cur.previousElementSibling()
            var steps = 0
            while (sib != null && steps < 15) {
                val tag = sib.tagName()
                val t = clean(sib.text())
                if ((tag.matches(Regex("h[1-6]")) || tag == "strong" || tag == "p" || "title" in sib.className()) && t.length < 80) {
                    groupFrom(t)?.let { return it }
                }
                sib = sib.previousElementSibling()
                steps++
            }
            cur = cur.parent()
            depth++
        }
        return null
    }

    fun fetchLineDetail(line: BusLine): BusLine {
        val url = line.url ?: return line
        val doc = Jsoup.parse(get(url), url)
        val root = doc.selectFirst(".entry-content, article, main, #content") ?: doc.body()

        var directions = TimetableParser.parse(root).mapIndexed { i, d ->
            if (d.name.isNotBlank()) d else d.copy(name = defaultDirectionName(line.name, i))
        }

        // Stops embedded in a map widget (data-lat / data-lng attributes), if present.
        val stops = root.select("[data-lat][data-lng]").mapNotNull { el ->
            val lat = el.attr("data-lat").toDoubleOrNull() ?: return@mapNotNull null
            val lon = el.attr("data-lng").toDoubleOrNull() ?: return@mapNotNull null
            Stop(el.attr("data-title").ifBlank { el.text() }.ifBlank { "•" }, lat, lon)
        }
        if (stops.isNotEmpty() && directions.isNotEmpty()) {
            directions = directions.mapIndexed { i, d ->
                d.copy(stops = if (i % 2 == 0) stops else stops.reversed())
            }
        }
        return line.copy(directions = directions)
    }

    fun fetchCustomBundle(url: String): TimetableBundle =
        json.decodeFromString(TimetableBundle.serializer(), get(url))

    // ---------- News ----------

    fun fetchNews(): List<NewsItem> =
        try {
            fetchNewsRest()
        } catch (e: Exception) {
            fetchNewsRss()
        }

    private fun fetchNewsRest(): List<NewsItem> {
        val array = Json.parseToJsonElement(get(NEWS_API_URL)).jsonArray
        return array.map { el ->
            val o = el.jsonObject
            fun rendered(key: String) =
                o[key]?.jsonObject?.get("rendered")?.jsonPrimitive?.content.orEmpty()
            NewsItem(
                id = o["id"]?.jsonPrimitive?.content.orEmpty(),
                title = Jsoup.parse(rendered("title")).text(),
                date = o["date"]?.jsonPrimitive?.content.orEmpty(),
                excerpt = Jsoup.parse(rendered("excerpt")).text(),
                contentHtml = rendered("content"),
                link = o["link"]?.jsonPrimitive?.content.orEmpty(),
            )
        }
    }

    private fun fetchNewsRss(): List<NewsItem> {
        val doc = Jsoup.parse(get(NEWS_RSS_URL), "", Parser.xmlParser())
        return doc.select("item").mapIndexed { i, item ->
            val link = item.selectFirst("link")?.text().orEmpty()
            val html = item.selectFirst("content|encoded")?.text()
                ?: item.selectFirst("description")?.text().orEmpty()
            val date = item.selectFirst("pubDate")?.text()?.let { raw ->
                runCatching {
                    ZonedDateTime.parse(raw, DateTimeFormatter.RFC_1123_DATE_TIME)
                        .toLocalDateTime().toString()
                }.getOrNull()
            }.orEmpty()
            NewsItem(
                id = item.selectFirst("guid")?.text()?.ifBlank { null } ?: link.ifBlank { "rss-$i" },
                title = item.selectFirst("title")?.text().orEmpty(),
                date = date,
                excerpt = Jsoup.parse(item.selectFirst("description")?.text().orEmpty()).text(),
                contentHtml = html,
                link = link,
            )
        }
    }

    // ---------- helpers ----------

    private fun slugToName(href: String): String =
        href.trimEnd('/').substringAfterLast('/').replace('-', ' ').uppercase()

    private fun defaultDirectionName(lineName: String, index: Int): String =
        if (index % 2 == 0) lineName
        else lineName.split(DASHES).reversed().joinToString(" - ")
}

/** City lines first, then suburban; inside a group 1, 2, 2A, 3 … 10, 12. */
val lineOrder = Comparator<BusLine> { a, b ->
    fun num(s: String) = s.takeWhile { it.isDigit() }.toIntOrNull() ?: Int.MAX_VALUE
    val byGroup = a.group.ordinal.compareTo(b.group.ordinal)
    if (byGroup != 0) return@Comparator byGroup
    val byNum = num(a.number).compareTo(num(b.number))
    if (byNum != 0) byNum else a.number.compareTo(b.number)
}
