package com.nisredvoznje.app.data

import java.time.LocalDate

/**
 * Which recent jgpnis.rs news posts talk about a line ("линије 2, 4 и 8 мењају трасу", "Ванредна линија 8Л").
 * The posts are in Cyrillic or Latin; both are turned into plain lowercase Latin first ([searchKey]).
 */
object LineNews {

    /** Only fresh posts: older detours are usually over. */
    const val MAX_DAYS = 14

    private val TAG = Regex("<[^>]+>")
    private val ENTITY = Regex("&[a-z#0-9]+;")
    /** A line number: 1–3 digits and maybe one letter, not part of a date or a time ("29.10.", "07:30"). */
    private val NUMBER = Regex("""(?<![\d.:/])(\d{1,3}[a-z]?)(?![\d:/]|\.\d)""")

    /** Line numbers (as in [BusLine.number], lowercase) mentioned near the word "linija" in [item]. */
    fun linesIn(item: NewsItem, known: Set<String>): Set<String> {
        val text = (item.title + " " + item.excerpt + " " + item.contentHtml.replace(TAG, " ").replace(ENTITY, " ")).searchKey()
        val out = HashSet<String>()
        var at = text.indexOf("linij")
        while (at >= 0) {
            // The numbers that follow: "linije 2 (bubanj – ...), 4 i 8" — up to the end of the sentence-ish
            val window = text.substring(at, minOf(text.length, at + 160))
            NUMBER.findAll(window).forEach { m -> m.groupValues[1].let { if (it in known) out += it } }
            at = text.indexOf("linij", at + 5)
        }
        return out
    }

    /** The newest fresh post about the line with [number] (null = none). */
    fun forLine(news: List<NewsItem>, number: String, allNumbers: Set<String>, today: LocalDate = AppClock.today()): NewsItem? {
        val key = number.searchKey()
        val known = allNumbers.map { it.searchKey() }.toSet()
        return news
            .filter { n -> dateOf(n)?.let { !it.isBefore(today.minusDays(MAX_DAYS.toLong())) } ?: false }
            .sortedByDescending { it.date }
            .firstOrNull { key in linesIn(it, known) }
    }

    private fun dateOf(n: NewsItem): LocalDate? = runCatching { LocalDate.parse(n.date.take(10)) }.getOrNull()
}
