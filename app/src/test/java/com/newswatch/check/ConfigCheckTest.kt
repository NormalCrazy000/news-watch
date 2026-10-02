package com.newswatch.check

import com.newswatch.data.WatchImport
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Runs a config (or plain URL) through the app's real checking code, twice, to prove it works and
 * is stable. Used by the analyze-site skill (-Pconfig=<file>); skipped otherwise.
 */
class ConfigCheckTest {
    @Test
    fun checkConfig() = runTest {
        val path = System.getProperty("config").orEmpty()
        assumeTrue(path.isNotBlank())
        try {
            run(File(path).readText())
        } catch (e: Exception) {
            println("RESULT error=${e.javaClass.simpleName}: ${e.message}")
            throw e
        }
    }

    private suspend fun run(text: String) {
        when (val imp = WatchImport.parse(text)) {
            is WatchImport.Url -> {
                val det = AutoDetect.detect(imp.url)
                println("RESULT auto-detect name=${det.name}")
                println("RESULT config=${det.config.toJson()}")
                println("RESULT snapshot=${det.snapshot}")
                det.note?.let { println("RESULT note=$it") }
            }
            is WatchImport.Spec -> {
                val a = Checker.check(imp.config)
                val b = Checker.check(imp.config)
                println("RESULT snapshot=$a")
                println("RESULT stable=${a.fingerprint == b.fingerprint}")
                assertEquals("fingerprint changes between two fetches", a.fingerprint, b.fingerprint)
            }
        }
    }
}
