package com.nisredvoznje.app.data

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.net.URLDecoder
import java.util.Base64

/**
 * Parser for https://jgpnis.rs/red-voznje/ — built against the real page (Elementor, Cyrillic).
 *
 * The whole timetable is on that one page:
 *
 * CITY LINES (ГРАДСКЕ ЛИНИЈЕ) — 1…13, 34, 36
 *   [column "ЛИНИЈА 1"] [column with two cards]
 *   each card: h3.elementor-icon-box-title (from) + p.elementor-icon-box-description (to)
 *              + a "ПОГЛЕДАЈ" button whose href holds a base64 popup id
 *   popup  [data-elementor-type=popup][data-elementor-id=ID]
 *          .eael-advance-tabs → nav li: РАДНИ ДАН / СУБОТА / НЕДЕЉА
 *                             → .eael-tabs-content > div: tables "час | минута" (or HH:MM text)
 *          footnotes: <p> starting with "*"
 *
 * SUBURBAN LINES (ПРИГРАДСКЕ ЛИНИЈЕ) — 14, 14A, 15, 15Л …
 *   two popups ("ПОЛАСЦИ ИЗ НИША" / "ПОЛАСЦИ ЗА НИШ"), each a <ul> of
 *   <li><a.uk-accordion-title><span.uk-label>14</span> НИШ - Бреница</a>
 *       p.content_radni_dan / p.content_subota / p.content_nedelja  "04:00, 05:00, 07:05*, …"
 */
object JgpNisPageParser {

    private val TIME = Regex("""(?<![\d:])(\d{1,2})[:.](\d{2})(?!\d)(\**)""")
    private val MINUTE = Regex("""(\d{1,2})\s*(\**)""")
    private val LINE_LABEL = Regex("""(?:ЛИНИЈА|LINIJA)\s+(\d{1,3}\p{L}?)(?![\p{L}\d])""", RegexOption.IGNORE_CASE)
    private val SPACES = Regex("""\s+""")

    private class DirData(val name: String, val days: Map<DayType, List<String>>, val notes: List<String>)

    private class LineBuilder(val number: String, val group: LineGroup, var name: String?) {
        val dirs = mutableListOf<DirData>()
    }

    fun parse(doc: Document): List<BusLine> {
        val lines = LinkedHashMap<String, LineBuilder>()
        parseCity(doc, lines)
        parseSuburban(doc, lines)
        return lines.map { (id, b) ->
            BusLine(
                id = id,
                number = b.number,
                name = b.name ?: b.dirs.firstOrNull()?.name.orEmpty(),
                url = JgpNisSource.TIMETABLE_URL,
                group = b.group,
                directions = b.dirs.mapIndexed { i, d ->
                    Direction(
                        label = ('A' + i).toString(),
                        name = d.name,
                        weekday = d.days[DayType.WEEKDAY].orEmpty(),
                        saturday = d.days[DayType.SATURDAY].orEmpty(),
                        sunday = d.days[DayType.SUNDAY].orEmpty(),
                        notes = d.notes,
                    )
                },
            )
        }.sortedWith(lineOrder)
    }

    // ---------------- city ----------------

    private fun parseCity(doc: Document, lines: LinkedHashMap<String, LineBuilder>) {
        for (button in doc.select("a[href*=popup]")) {
            val popupId = popupId(button.attr("href")) ?: continue
            val popup = doc.selectFirst("[data-elementor-type=popup][data-elementor-id=\"$popupId\"]") ?: continue
            val tabs = popup.selectFirst(".eael-advance-tabs") ?: continue
            val number = lineNumberBefore(button) ?: continue

            val card = button.parents().firstOrNull { it.tagName() == "section" }
            val from = card?.selectFirst(".elementor-icon-box-title")?.text().orEmpty()
            val to = card?.selectFirst(".elementor-icon-box-description")?.text().orEmpty()
            val dirName = latin(listOf(from, to).filter { it.isNotBlank() }.joinToString(" - "))

            val titles = tabs.select(".eael-tabs-nav li").map { it.text() }
            val contents = tabs.selectFirst(".eael-tabs-content")?.children()?.toList().orEmpty()
            val days = HashMap<DayType, List<String>>()
            val notes = mutableListOf<String>()

            titles.zip(contents).forEach { (title, content) ->
                val day = TimetableParser.dayFrom(title) ?: return@forEach
                days[day] = format(sequence(cityTimes(content)))
                footnotes(content).forEach { if (it !in notes) notes += it }
            }
            if (days.values.all { it.isEmpty() }) continue

            val b = lines.getOrPut("c-$number") { LineBuilder(number, LineGroup.CITY, dirName) }
            b.dirs += DirData(dirName, days, notes)
        }
    }

    /** "*saobraća do A pojasci označeni ** saobraćaju od B" → one note per marker, "* saobraća do A", "** saobraćaju od B". */
    internal fun footnotes(content: Element): List<String> {
        val text = content.clone()
        text.select("table").remove()
        return NOTE.findAll(latin(text.text())).mapNotNull { m ->
            val words = m.groupValues[2].replace('\u00a0', ' ').replace(LEAD, "").trim().trim('-', '–', ' ')
            if (words.count { it.isLetter() } < 6) null else m.groupValues[1] + " " + words
        }.toList()
    }

    private val NOTE = Regex("""(\*+)([^*]+)""")
    private val LEAD = Regex("""\s*(?:polasci\s+)?(?:označeni\s*)?$|\s*polasci\s*$""", RegexOption.IGNORE_CASE)

    private fun cityTimes(content: Element): List<Triple<Int, Int, String>> {
        val times = mutableListOf<Triple<Int, Int, String>>()
        for (row in content.select("table tr")) {
            val cells = row.select("td")
            if (cells.size < 2) continue
            val hour = cells[0].text().trim().toIntOrNull() ?: continue
            MINUTE.findAll(cells[1].text()).forEach { m ->
                val minute = m.groupValues[1].toInt()
                if (minute < 60) times += Triple(hour, minute, m.groupValues[2])
            }
        }
        if (times.isEmpty()) {
            // e.g. line 36: "ТРГ КРАЉА АЛЕКСАНДРА – Мрамор 04:45, 05:35, 06:35 …"
            TIME.findAll(content.text()).forEach { m ->
                times += Triple(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3])
            }
        }
        return times
    }

    /** Popup id from "#elementor-action%3Aaction%3Dpopup%3Aopen%26settings%3DeyJpZCI6IjEzMyIs…" */
    private fun popupId(href: String): String? {
        val decoded = runCatching { URLDecoder.decode(href, "UTF-8") }.getOrDefault(href).replace(' ', '+')
        val b64 = Regex("""settings=([A-Za-z0-9+/_\-]+)""").find(decoded)?.groupValues?.get(1) ?: return null
        val padded = b64 + "=".repeat((4 - b64.length % 4) % 4)
        val json = runCatching { String(Base64.getDecoder().decode(padded)) }.getOrNull()
            ?: runCatching { String(Base64.getUrlDecoder().decode(padded)) }.getOrNull()
            ?: return null
        return Regex(""""id"\s*:\s*"?(\d+)""").find(json)?.groupValues?.get(1)
    }

    /** The "ЛИНИЈА 1" column sits right before the column holding the line's two cards. */
    private fun lineNumberBefore(button: Element): String? {
        val column = button.parents().firstOrNull { it.hasClass("elementor-top-column") } ?: return null
        var sib = column.previousElementSibling()
        while (sib != null) {
            LINE_LABEL.find(sib.text())?.let { return normalizeNumber(it.groupValues[1]) }
            sib = sib.previousElementSibling()
        }
        return null
    }

    // ---------------- suburban ----------------

    private fun parseSuburban(doc: Document, lines: LinkedHashMap<String, LineBuilder>) {
        val lists = doc.select("ul").filter { ul ->
            ul.children().any { li -> li.children().any { it.tagName() == "a" && it.hasClass("uk-accordion-title") } }
        }
        // Outbound ("ИЗ НИША") first, so it becomes direction A.
        val ordered = lists.mapIndexed { i, ul -> ul to isInbound(ul, i) }.sortedBy { it.second }

        for ((ul, inbound) in ordered) {
            val seen = HashMap<String, Int>()
            for (li in ul.children()) {
                val title = li.children().firstOrNull { it.tagName() == "a" && it.hasClass("uk-accordion-title") } ?: continue
                val labelText = title.selectFirst(".uk-label")?.text()?.trim().orEmpty()
                if (labelText.isEmpty()) continue
                val number = normalizeNumber(labelText)
                val name = latin(title.text().trim().removePrefix(labelText).trim())

                val days = HashMap<DayType, List<String>>()
                val notes = mutableListOf<String>()
                listOf(
                    DayType.WEEKDAY to "content_radni_dan",
                    DayType.SATURDAY to "content_subota",
                    DayType.SUNDAY to "content_nedelja",
                ).forEach { (day, cls) ->
                    val text = li.selectFirst(".$cls")?.text().orEmpty()
                    val times = TIME.findAll(text).map {
                        Triple(it.groupValues[1].toInt(), it.groupValues[2].toInt(), it.groupValues[3])
                    }.toList()
                    days[day] = format(sequence(times))
                    val rest = TIME.replace(text, "").replace(SPACES, " ").trim(' ', ',')
                    if (rest.isNotEmpty() && !rest.equals("Не саобраћа", ignoreCase = true)) {
                        latin(rest).let { if (it !in notes) notes += it }
                    }
                }

                // Line 35 is listed twice with different routes → keep both.
                val count = (seen[number] ?: 0) + 1
                seen[number] = count
                val id = if (count == 1) "p-$number" else "p-$number-$count"
                val b = lines.getOrPut(id) { LineBuilder(number, LineGroup.SUBURBAN, null) }
                if (!inbound && b.name == null) b.name = name
                b.dirs += DirData(name, days, notes)
            }
        }
    }

    private fun isInbound(ul: Element, index: Int): Boolean {
        val popup = ul.parents().firstOrNull { it.attr("data-elementor-type") == "popup" }
        val heading = popup?.select("h1, h2, h3, h4, h5, h6")?.text()?.uppercase().orEmpty()
        return when {
            "ЗА НИШ" in heading || "ZA NIŠ" in heading -> true
            "ИЗ НИША" in heading || "IZ NIŠA" in heading -> false
            else -> index % 2 == 1
        }
    }

    // ---------------- helpers ----------------

    private fun latin(s: String) = Translit.toLatin(s.replace(SPACES, " ").trim())

    /** "27А" (Cyrillic А) → "27A", "15Л" → "15L" */
    private fun normalizeNumber(raw: String) = Translit.toLatin(raw.replace(SPACES, "")).uppercase()

    /** Puts after-midnight departures (00:15 after 23:40) at the end of the day as 24:15. */
    private fun sequence(times: List<Triple<Int, Int, String>>): List<Pair<Int, String>> {
        val out = ArrayList<Pair<Int, String>>(times.size)
        var prev: Int? = null
        for ((h, m, mark) in times) {
            var v = h * 60 + m
            if (prev != null && v < prev - 360) v += 1440
            prev = v
            out += v to mark
        }
        return out
    }

    private fun format(times: List<Pair<Int, String>>): List<String> =
        times.distinctBy { it.first }.sortedBy { it.first }.map { (v, mark) -> TimeUtils.store(v) + mark }
}
