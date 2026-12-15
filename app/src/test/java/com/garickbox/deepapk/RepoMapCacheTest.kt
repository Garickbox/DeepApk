package com.garickbox.deepapk

import org.junit.After
import org.junit.Test
import org.junit.Assert.*

class RepoMapCacheTest {

    @After
    fun reset() {
        RepoMapCache.resetForTests()
        RepoMapCache.clock = { System.currentTimeMillis() }
    }

    @Test
    fun put_get_and_ttl_expiry() {
        var now = 1000L
        RepoMapCache.clock = { now }
        RepoMapCache.resetForTests()
        RepoMapCache.put("app/src", "map")
        assertEquals("map", RepoMapCache.get("app/src"))
        now += 6 * 60_000L
        assertNull(RepoMapCache.get("app/src"))
    }

    @Test
    fun invalidate_clears_entries() {
        RepoMapCache.put("a", "1")
        RepoMapCache.invalidate()
        assertNull(RepoMapCache.get("a"))
    }

    @Test
    fun blank_path_normalized_to_root() {
        RepoMapCache.put("", "root")
        assertEquals("root", RepoMapCache.get("/"))
        assertEquals("root", RepoMapCache.get("   "))
    }
}