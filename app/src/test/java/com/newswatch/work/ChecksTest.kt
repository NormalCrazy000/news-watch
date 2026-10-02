package com.newswatch.work

import com.newswatch.check.Snapshot
import com.newswatch.data.Watch
import com.newswatch.data.WatchConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChecksTest {
    private val w = Watch("id", "name", "https://x", WatchConfig("rss", "https://x/feed"), addedAt = 0)

    @Test
    fun firstCheckIsBaselineWithoutNotifying() {
        val r = Checks.apply(w, Snapshot("a", date = 100, title = "t"), now = 500)
        assertEquals("a", r.fingerprint)
        assertEquals(100L, r.lastChangedAt)
        assertFalse(r.unseen)
    }

    @Test
    fun newItemNotifiesWithItsDate() {
        val base = w.copy(fingerprint = "a", lastChangedAt = 100)
        val r = Checks.apply(base, Snapshot("b", date = 200, title = "new"), now = 500)
        assertTrue(r.unseen)
        assertEquals(200L, r.lastChangedAt)
        assertEquals("new", r.lastTitle)
    }

    @Test
    fun changeWithoutDateUsesNow() {
        val r = Checks.apply(w.copy(fingerprint = "a"), Snapshot("b"), now = 500)
        assertTrue(r.unseen)
        assertEquals(500L, r.lastChangedAt)
    }

    @Test
    fun deletedNewestItemIsQuiet() {
        val base = w.copy(fingerprint = "b", lastChangedAt = 200)
        val r = Checks.apply(base, Snapshot("a", date = 100), now = 500)
        assertFalse(r.unseen)
        assertEquals("a", r.fingerprint)
    }

    @Test
    fun sameFingerprintOnlyUpdatesCheckTime() {
        val base = w.copy(fingerprint = "a", lastChangedAt = 100, lastError = "old")
        val r = Checks.apply(base, Snapshot("a"), now = 500)
        assertEquals(base.copy(lastCheckedAt = 500, lastError = null), r)
    }
}
