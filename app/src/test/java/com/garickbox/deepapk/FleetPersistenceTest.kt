package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class FleetPersistenceTest {

    private fun worker(
        id: Long = 1L,
        status: FleetWorkerStatus = FleetWorkerStatus.RUNNING,
        error: String? = null,
        step: String = "работает"
    ) = FleetWorkerState(
        id = id,
        name = "w$id",
        role = "scout",
        task = "задача $id",
        status = status,
        startedAt = 1_000L,
        finishedAt = if (status == FleetWorkerStatus.RUNNING) null else 2_000L,
        currentStep = step,
        error = error
    )

    @Test
    fun running_worker_becomes_error_after_process_death() {
        val restored = AgentFleet.restoreAfterProcessDeath(listOf(worker()), now = 9_000L)
        assertEquals(1, restored.size)
        val w = restored.single()
        assertEquals(FleetWorkerStatus.ERROR, w.status)
        assertEquals(9_000L, w.finishedAt)
        assertEquals("", w.currentStep)
        assertEquals("Процесс был завершён — воркер прерван", w.error)
        assertEquals(0, AgentFleet.activeCount(restored))
    }

    @Test
    fun running_worker_keeps_existing_error_text() {
        val restored = AgentFleet.restoreAfterProcessDeath(listOf(worker(error = "своя ошибка")), now = 5L)
        assertEquals("своя ошибка", restored.single().error)
    }

    @Test
    fun finished_workers_unchanged() {
        val done = worker(id = 2L, status = FleetWorkerStatus.DONE, step = "")
        val timeout = worker(id = 3L, status = FleetWorkerStatus.TIMEOUT, step = "")
        val cancelled = worker(id = 4L, status = FleetWorkerStatus.CANCELLED, step = "")
        val restored = AgentFleet.restoreAfterProcessDeath(listOf(done, timeout, cancelled), now = 9_999L)
        assertEquals(listOf(done, timeout, cancelled), restored)
    }

    @Test
    fun mixed_list_order_and_size_preserved() {
        val saved = listOf(
            worker(id = 1L),
            worker(id = 2L, status = FleetWorkerStatus.DONE, step = ""),
            worker(id = 3L)
        )
        val restored = AgentFleet.restoreAfterProcessDeath(saved, now = 7L)
        assertEquals(listOf(1L, 2L, 3L), restored.map { it.id })
        assertEquals(
            listOf(FleetWorkerStatus.ERROR, FleetWorkerStatus.DONE, FleetWorkerStatus.ERROR),
            restored.map { it.status }
        )
    }

    @Test
    fun empty_list_stays_empty() {
        assertTrue(AgentFleet.restoreAfterProcessDeath(emptyList(), now = 1L).isEmpty())
    }
}
