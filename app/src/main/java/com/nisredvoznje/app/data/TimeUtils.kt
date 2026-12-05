package com.nisredvoznje.app.data

import java.text.Normalizer
import java.time.LocalTime
import java.util.Locale

object TimeUtils {

    /** "05:30", "05:30*" or "24:15" (after midnight) → minutes since midnight. */
    fun toMinutes(hhmm: String): Int? {
        val parts = hhmm.trim().split(':', '.')
        if (parts.size < 2) return null
        val h = parts[0].trim().toIntOrNull() ?: return null
        val m = parts[1].trim().takeWhile { it.isDigit() }.toIntOrNull() ?: return null
        if (m !in 0..59 || h !in 0..30) return null
        return h * 60 + m
    }

    /** Footnote marker after a time: "07:05*" → "*" */
    fun marker(hhmm: String): String = hhmm.trim().takeLastWhile { it == '*' }

    /** Stored form keeps hours past 24 so night departures sort last. */
    fun store(minutes: Int): String =
        String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60)

    /** Minutes from now until [departure]; handles 24:xx departures shortly after midnight. */
    fun waitMinutes(departure: Int, now: Int): Int =
        if (departure >= 1440 && now < 300) departure - 1440 - now else departure - now

    fun format(minutes: Int): String =
        String.format(Locale.ROOT, "%02d:%02d", (minutes / 60) % 24, minutes % 60)

    fun two(value: Int): String = String.format(Locale.ROOT, "%02d", value)

    fun nowMinutes(): Int = LocalTime.now().let { it.hour * 60 + it.minute }

    private fun sorted(deps: List<String>) = deps.mapNotNull(::toMinutes).distinct().sorted()

    /** Groups departures into (hour, [(minute, marker)]) rows for the timetable grid. */
    fun byHour(deps: List<String>): List<Pair<Int, List<Pair<Int, String>>>> =
        deps.mapNotNull { d -> toMinutes(d)?.let { it to marker(d) } }
            .distinctBy { it.first }
            .sortedBy { it.first }
            .groupBy { it.first / 60 }
            .map { (h, list) -> h to list.map { (it.first % 60) to it.second } }

    fun next(deps: List<String>, now: Int): Int? {
        val s = sorted(deps)
        // Shortly after midnight, last night's 24:xx departures are the next ones.
        if (now < 300) s.firstOrNull { it >= now + 1440 }?.let { late ->
            val early = s.firstOrNull { it in now until 1440 }
            return if (early == null || late - 1440 < early) late else early
        }
        return s.firstOrNull { it >= now }
    }

    /** Gap between the departure before "now" and the one after it, like "Interval dolaska". */
    fun interval(deps: List<String>, now: Int): Int? {
        val s = sorted(deps)
        if (s.size < 2) return null
        val nextIdx = s.indexOfFirst { it > now }
        return when {
            nextIdx > 0 -> s[nextIdx] - s[nextIdx - 1]
            nextIdx == 0 -> s[1] - s[0]
            else -> null
        }
    }
}

/**
 * Lowercase, accent-free key so "niska" matches "NIŠKA", "cair" matches "Čair",
 * "djordje" matches "Đorđe", and Cyrillic typing ("чаир") matches the Latin names.
 */
fun String.searchKey(): String {
    searchKeys[this]?.let { return it }
    val latin = buildString(length) { for (ch in this@searchKey.lowercase()) append(CYRILLIC[ch] ?: ch) }
    val key = Normalizer.normalize(latin, Normalizer.Form.NFD).replace(MARKS, "").replace('đ', 'd').replace("dj", "d")
    if (searchKeys.size > 4000) searchKeys.clear()
    searchKeys[this] = key
    return key
}

private val MARKS = Regex("\\p{M}+")

/** Serbian Cyrillic → Latin (the stop names are in Latin). */
private val CYRILLIC: Map<Char, String> = mapOf(
    'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'ђ' to "đ", 'е' to "e", 'ж' to "ž", 'з' to "z",
    'и' to "i", 'ј' to "j", 'к' to "k", 'л' to "l", 'љ' to "lj", 'м' to "m", 'н' to "n", 'њ' to "nj", 'о' to "o",
    'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t", 'ћ' to "ć", 'у' to "u", 'ф' to "f", 'х' to "h", 'ц' to "c",
    'ч' to "č", 'џ' to "dž", 'ш' to "š",
)
/** The same names are compared again with every letter typed. */
private val searchKeys = java.util.concurrent.ConcurrentHashMap<String, String>()
