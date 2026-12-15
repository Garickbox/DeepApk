package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class CompletionNotifyPolicyTest {

    private fun worker(
        status: FleetWorkerStatus,
        startedAt: Long = 0L,
        finishedAt: Long? = null,
        error: String? = null
    ) = FleetWorkerState(
        id = 7L,
        name = "scout-1",
        role = "scout",
        task = "задача",
        status = status,
        startedAt = startedAt,
        finishedAt = finishedAt,
        error = error
    )

    @Test
    fun agent_notify_threshold_30s() {
        assertFalse(
            CompletionNotifyPolicy.shouldNotifyAgent(
                worker(FleetWorkerStatus.DONE, finishedAt = 29_999L), now = 100_000L
            )
        )
        assertTrue(
            CompletionNotifyPolicy.shouldNotifyAgent(
                worker(FleetWorkerStatus.DONE, finishedAt = 30_000L), now = 100_000L
            )
        )
        assertTrue(
            CompletionNotifyPolicy.shouldNotifyAgent(
                worker(FleetWorkerStatus.ERROR, finishedAt = 60_000L, error = "boom"), now = 100_000L
            )
        )
        assertTrue(
            CompletionNotifyPolicy.shouldNotifyAgent(
                worker(FleetWorkerStatus.TIMEOUT, finishedAt = 180_000L), now = 200_000L
            )
        )
    }

    @Test
    fun agent_no_notify_for_running_or_cancelled() {
        assertFalse(
            CompletionNotifyPolicy.shouldNotifyAgent(
                worker(FleetWorkerStatus.RUNNING), now = 10_000_000L
            )
        )
        assertFalse(
            CompletionNotifyPolicy.shouldNotifyAgent(
                worker(FleetWorkerStatus.CANCELLED, finishedAt = 500_000L), now = 600_000L
            )
        )
    }

    @Test
    fun agent_titles_and_text() {
        val done = worker(FleetWorkerStatus.DONE, finishedAt = 45_000L)
        assertTrue(CompletionNotifyPolicy.agentTitle(done).contains("scout-1"))
        assertTrue(CompletionNotifyPolicy.agentTitle(done).contains("готов"))

        val err = worker(FleetWorkerStatus.ERROR, finishedAt = 45_000L, error = "сеть упала")
        assertTrue(CompletionNotifyPolicy.agentTitle(err).contains("ошибкой"))
        val text = CompletionNotifyPolicy.agentText(err, now = 100_000L)
        assertTrue(text.contains("ошибка"))
        assertTrue(text.contains("45 с"))
        assertTrue(text.contains("сеть упала"))
    }

    @Test
    fun agent_text_truncates_long_error() {
        val err = worker(FleetWorkerStatus.ERROR, finishedAt = 40_000L, error = "x".repeat(500))
        val text = CompletionNotifyPolicy.agentText(err, now = 50_000L)
        assertTrue(text.length <= 200)
    }

    @Test
    fun termux_notify_policy() {
        assertTrue(CompletionNotifyPolicy.shouldNotifyTermux(30_000L, 0))
        assertTrue(CompletionNotifyPolicy.shouldNotifyTermux(120_000L, 1))
        assertFalse(CompletionNotifyPolicy.shouldNotifyTermux(29_999L, 0))
        assertFalse(CompletionNotifyPolicy.shouldNotifyTermux(120_000L, null))
        assertTrue(CompletionNotifyPolicy.termuxTitle().contains("Termux"))
        val text = CompletionNotifyPolicy.termuxText(65_000L, 2)
        assertTrue(text.contains("exit=2"))
        assertTrue(text.contains("1 мин"))
    }
}
