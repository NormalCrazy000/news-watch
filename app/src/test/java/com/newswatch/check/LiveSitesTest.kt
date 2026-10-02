package com.newswatch.check

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

/** Hits the real network: run by hand (`./gradlew testDebugUnitTest -Plive`) when changing detection. */
class LiveSitesTest {

    @Before
    fun onlyWhenAsked() = assumeTrue(System.getProperty("live") == "true")

    @Test
    fun ebinterIsDetectedAsWordpressCategory() = runTest {
        val det = AutoDetect.detect("https://www.ebinter.it/news-dagli-ebt/")
        println("${det.name} -> ${det.config.toJson()} -> ${det.snapshot}")
        assertEquals("json", det.config.strategy)
        assert("categories=6" in det.config.source)
        assertNotNull(det.snapshot.date)
        assertNotNull(det.snapshot.title)
    }

    @Test
    fun cssFallbackIsStable() = runTest {
        val det = AutoDetect.detect("https://example.com/")
        println("${det.config.toJson()} -> ${det.snapshot} (${det.note})")
        assertEquals("css", det.config.strategy)
        assertEquals(det.snapshot.fingerprint, Checker.check(det.config).fingerprint)
    }

    @Test
    fun rssFeed() = runTest {
        val det = AutoDetect.detect("https://www.ansa.it/sito/ansait_rss.xml")
        println("${det.config.toJson()} -> ${det.snapshot}")
        assertEquals("rss", det.config.strategy)
        assertNotNull(det.snapshot.title)
    }
}
