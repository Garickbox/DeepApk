package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class AgentFleetStateTest {

    private fun worker(id: Long, status: FleetWorkerStatus = FleetWorkerStatus.RUNNING, report: String = "") =
        AgentFleet.started(id, "scout$id", "scout", "задача", now = 1000L, model = "m1")
            .let { if (status == FleetWorkerStatus.RUNNING) it else AgentFleet.finished(it, status, report, now = 2500L) }

    @Test
    fun upsert_replaces_by_id_and_trims() {
        var list = emptyList<FleetWorkerState>()
        list = AgentFleet.upsert(list, worker(1))
        list = AgentFleet.upsert(list, worker(1, FleetWorkerStatus.DONE, "ok"))
        assertEquals(1, list.size)
        assertEquals(FleetWorkerStatus.DONE, list[0].status)
        repeat(25) { i -> list = AgentFleet.upsert(list, worker(100L + i)) }
        assertTrue(list.size <= AgentFleet.MAX_WORKERS)
    }

    @Test
    fun active_and_duration_and_format() {
        val running = worker(1)
        val done = worker(2, FleetWorkerStatus.DONE, "готово")
        assertEquals(1, AgentFleet.activeCount(listOf(running, done)))
        assertEquals(1500L, AgentFleet.durationMs(done, 9999L))
        assertEquals("1 с", AgentFleet.formatDuration(1500L))
        assertEquals("500 мс", AgentFleet.formatDuration(500L))
        assertEquals("работакет".take(0) + "работает", AgentFleet.statusLabel(FleetWorkerStatus.RUNNING))
    }

    @Test
    fun cache_percent_and_context_tokens() {
        assertEquals(2, AgentFleet.cachePercent("usage ⚡2%"))
        assertNull(AgentFleet.cachePercent("без кэша"))
        val snap = FleetContextSnapshot(systemChars = 4000, historyChars = 8000, attachmentsChars = 0)
        assertEquals(12000, snap.totalChars)
        assertEquals(3000, snap.estimatedTokens)
    }

    @Test
    fun report_text_joins_only_nonblank() {
        val text = AgentFleet.buildReportText(listOf(worker(1, FleetWorkerStatus.DONE, "факты"), worker(2)))
        assertTrue(text.startsWith("[SUBAGENTS REPORT]"))
        assertTrue(text.contains("факты"))
        assertFalse(text.contains("scout2"))
    }

    @Test
    fun upsert_by_id_not_by_name() {
        val a = AgentFleet.started(1, "scout", "scout", "t", now = 1000L)
        val b = AgentFleet.started(2, "scout", "scout", "t", now = 1000L)
        val list = AgentFleet.upsert(AgentFleet.upsert(emptyList(), a), b)
        assertEquals(2, list.size)
    }

    @Test
    fun finished_preserves_attempts_safsteps_and_model() {
        val w = AgentFleet.started(7, "s", "scout", "t", now = 1000L, model = "m1").copy(attempts = 3, safSteps = 5)
        val f = AgentFleet.finished(w, FleetWorkerStatus.DONE, "ok", now = 2000L)
        assertEquals(3, f.attempts)
        assertEquals(5, f.safSteps)
        assertEquals("m1", f.model)
        val f2 = AgentFleet.finished(w, FleetWorkerStatus.DONE, "ok", model = "m2", now = 2000L)
        assertEquals("m2", f2.model)
    }
}