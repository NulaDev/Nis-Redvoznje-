package com.nisredvoznje.app.data

import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URL
import java.util.Base64
import java.util.zip.GZIPOutputStream
import java.util.zip.ZipInputStream

/** Temporary: builds gtfs_routes.json from the newest city feed on GitHub's runner and prints it. */
class GtfsBuildTmpTest {
    @Test fun build() {
        val dir = File("build/tmp-gtfs").apply { deleteRecursively(); mkdirs() }
        ZipInputStream(URL("https://data.gov.rs/sr/datasets/r/b8fdbafe-10af-4b1a-a647-5f50e1dd33fb").openStream()).use { z ->
            while (true) { val e = z.nextEntry ?: break; if (!e.isDirectory) File(dir, e.name.substringAfterLast('/')).writeBytes(z.readBytes()) }
        }
        val geo = File("build/tmp-route-lin.geojson").apply { writeBytes(URL("https://data.gov.rs/sr/datasets/r/9664542f-447d-4645-9135-d980c710ead4").openStream().readBytes()) }
        val out = File("build/tmp-gtfs_routes.json")
        val p = ProcessBuilder("python3", "../tools/build_routes.py", dir.path, out.path, geo.path).redirectErrorStream(true).start()
        val log = p.inputStream.bufferedReader().readText()
        println("GTFSLOG exit=${p.waitFor()}")
        log.lines().forEach { println("GTFSLOG $it") }
        val bytes = ByteArrayOutputStream().also { b -> GZIPOutputStream(b).use { it.write(out.readBytes()) } }.toByteArray()
        Base64.getEncoder().encodeToString(bytes).chunked(4000).forEachIndexed { i, c -> println("B64 %04d %s".format(i, c)) }
    }
}
