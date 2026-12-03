package com.nisredvoznje.app.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The timetable built into the app. To refresh it: save https://jgpnis.rs/red-voznje/ as a file and run
 * `env TIMETABLE_HTML=<file> ./gradlew testPubReleaseUnitTest --tests "*BuiltInTimetable*"`.
 */
class BuiltInTimetableTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val file = File("src/main/assets/fallback_timetable.json")

    @Test fun isComplete() {
        System.getenv("TIMETABLE_HTML")?.let { html ->
            val lines = JgpNisPageParser.parse(org.jsoup.Jsoup.parse(File(html), "UTF-8", "https://jgpnis.rs/red-voznje/"))
            check(lines.size > 40)
            file.writeText(json.encodeToString(TimetableBundle.serializer(), TimetableBundle(1, "jgpnis.rs, " + java.time.LocalDate.now(), lines)))
        }
        val lines = json.decodeFromString(TimetableBundle.serializer(), file.readText()).lines
        assertEquals(15, lines.count { it.group == LineGroup.CITY })
        assertTrue(lines.count { it.group == LineGroup.SUBURBAN } > 30)
        assertTrue(lines.filter { it.group == LineGroup.CITY }.all { l -> l.directions.size == 2 && l.directions.all { it.weekday.size > 10 } })
    }
}
