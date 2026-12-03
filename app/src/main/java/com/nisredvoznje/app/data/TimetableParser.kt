package com.nisredvoznje.app.data

import org.jsoup.nodes.Element
import org.jsoup.select.Elements

/**
 * Heuristic parser for a jgpnis.rs line page.
 *
 * It understands the common layouts used by Serbian transit sites:
 *  - tables with an hour column and a minutes column ("Sat | Minut")
 *  - tables with an hour column + one column per day (Radni dan | Subota | Nedelja)
 *  - tables/cells listing full times ("05:40 06:30 ...")
 *  - plain text with headings for direction and day
 *
 * If the site layout differs, adjust this file only — the rest of the app
 * works with the [Direction] model.
 */
internal object TimetableParser {

    private val HOUR_CELL = Regex("""^\s*([01]?\d|2[0-4])\s*h?\s*$""", RegexOption.IGNORE_CASE)
    private val MINUTE = Regex("""(?<!\d)([0-5]\d)(?!\d)""")
    /** HH:MM or HH.MM, but not part of a date such as 01.09.2024 */
    private val TIME = Regex("""(?<![\d.:])([01]?\d|2[0-4])[:.]([0-5]\d)(?!\d|\.\d)""")
    private val TIME_COLON = Regex("""(?<![\d.:])([01]?\d|2[0-4]):([0-5]\d)(?!\d)""")

    private class DirBuilder(var name: String) {
        val days = DayType.entries.associateWith { sortedSetOf<Int>() }
        fun add(day: DayType, minutes: Int) { days.getValue(day).add(minutes) }
        fun isEmpty() = days.values.all { it.isEmpty() }
        fun build(label: String) = Direction(
            label = label,
            name = name,
            weekday = days.getValue(DayType.WEEKDAY).map(TimeUtils::format),
            saturday = days.getValue(DayType.SATURDAY).map(TimeUtils::format),
            sunday = days.getValue(DayType.SUNDAY).map(TimeUtils::format),
        )
    }

    fun dayFrom(text: String): DayType? {
        val t = text.lowercase()
        return when {
            "radn" in t || "радн" in t || "weekday" in t || "ponedeljak" in t -> DayType.WEEKDAY
            "subot" in t || "субот" in t || "saturday" in t -> DayType.SATURDAY
            "nedelj" in t || "недељ" in t || "sunday" in t || "praznik" in t || "празни" in t -> DayType.SUNDAY
            else -> null
        }
    }

    private fun clean(s: String) = s.replace(' ', ' ').trim()

    private fun looksLikeDirection(text: String): Boolean =
        text.length in 5..120 &&
            (" - " in text || " – " in text || text.lowercase().startsWith("smer")) &&
            !TIME.containsMatchIn(text) && dayFrom(text) == null

    fun parse(root: Element): List<Direction> {
        val tables = root.select("table")
        val fromTables = if (tables.isNotEmpty()) parseTables(tables) else emptyList()
        return fromTables.ifEmpty { parseText(root) }
    }

    private fun build(dirs: Collection<DirBuilder>): List<Direction> =
        dirs.filterNot { it.isEmpty() }.mapIndexed { i, b -> b.build(('A' + i).toString()) }

    private fun parseTables(tables: Elements): List<Direction> {
        val dirs = LinkedHashMap<String, DirBuilder>()
        val tablesPerKey = HashMap<String, Int>()

        tables.forEachIndexed { index, table ->
            val context = precedingTexts(table)
            val headingDir = context.firstOrNull(::looksLikeDirection)
            val tableDay = context.firstNotNullOfOrNull(::dayFrom)
            val rows = table.select("tr")

            // Header row with day names → column index to day
            var colDays: Map<Int, DayType> = emptyMap()
            for (tr in rows) {
                val texts = tr.select("th, td").map { clean(it.text()) }
                if (texts.isEmpty()) continue
                val labels = texts.withIndex()
                    .mapNotNull { (i, t) -> dayFrom(t)?.let { i to it } }
                    .toMap()
                if (labels.isNotEmpty() && texts.none { TIME.containsMatchIn(it) } &&
                    !HOUR_CELL.matches(texts.first())
                ) {
                    colDays = labels
                    break
                }
            }

            val key = headingDir ?: if (colDays.size >= 2) "#t$index" else "#g${index / 3}"
            val seen = tablesPerKey.getOrDefault(key, 0)
            tablesPerKey[key] = seen + 1
            val builder = dirs.getOrPut(key) { DirBuilder(headingDir.orEmpty()) }
            val fallbackDay = tableDay ?: DayType.entries[seen % 3]

            for (tr in rows) {
                val texts = tr.select("th, td").map { clean(it.text()) }
                if (texts.isEmpty()) continue
                val hourMatch = HOUR_CELL.matchEntire(texts.first())
                if (hourMatch != null && texts.size >= 2) {
                    val hour = hourMatch.groupValues[1].toInt()
                    for (i in 1 until texts.size) {
                        val day = colDays[i]
                            ?: if (texts.size == 2) fallbackDay
                            else DayType.entries.getOrElse(i - 1) { fallbackDay }
                        MINUTE.findAll(texts[i]).forEach {
                            builder.add(day, hour * 60 + it.groupValues[1].toInt())
                        }
                    }
                } else {
                    texts.forEachIndexed { i, t ->
                        val day = colDays[i] ?: fallbackDay
                        TIME.findAll(t).forEach { m ->
                            builder.add(day, m.groupValues[1].toInt() * 60 + m.groupValues[2].toInt())
                        }
                    }
                }
            }
        }
        return build(dirs.values)
    }

    /** Short texts right before [el] (headings, labels), nearest first. */
    private fun precedingTexts(el: Element, limit: Int = 4): List<String> {
        val out = mutableListOf<String>()
        var cur: Element? = el
        var depth = 0
        while (cur != null && out.size < limit && depth < 4) {
            var sib = cur.previousElementSibling()
            while (sib != null && out.size < limit) {
                if (sib.tagName() != "table" && sib.selectFirst("table") == null) {
                    val t = clean(sib.text())
                    if (t.isNotEmpty() && t.length <= 140) out += t
                }
                sib = sib.previousElementSibling()
            }
            cur = cur.parent()
            depth++
        }
        return out
    }

    private fun parseText(root: Element): List<Direction> {
        val dirs = LinkedHashMap<String, DirBuilder>()
        var currentKey = "#0"
        var currentDay = DayType.WEEKDAY
        for (el in root.allElements) {
            val own = clean(el.ownText())
            if (own.isEmpty()) continue
            if (looksLikeDirection(own)) {
                currentKey = own
                continue
            }
            val matches = TIME_COLON.findAll(own).toList()
            dayFrom(own)?.let { if (matches.isEmpty()) currentDay = it }
            if (matches.isEmpty()) continue
            val b = dirs.getOrPut(currentKey) {
                DirBuilder(if (currentKey.startsWith("#")) "" else currentKey)
            }
            matches.forEach { m ->
                b.add(currentDay, m.groupValues[1].toInt() * 60 + m.groupValues[2].toInt())
            }
        }
        return build(dirs.values)
    }
}
