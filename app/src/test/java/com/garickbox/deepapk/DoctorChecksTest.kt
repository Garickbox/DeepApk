package com.garickbox.deepapk

import org.junit.Test
import org.junit.Assert.*

class DoctorChecksTest {

    @Test
    fun all_ok_when_everything_ready() {
        val checks = DoctorChecks.build(
            safReady = true,
            termuxPermission = true,
            modelLabel = "deepseek-flash",
            contextKnown = true,
            keyPresent = true,
            checkpoints = 3,
            cachePct = 42
        )
        assertEquals(6, checks.size)
        assertTrue(checks.all { it.status == DoctorStatus.OK })
        assertTrue(checks.first { it.name.contains("Чекпоинты") }.detail.contains("3"))
    }

    @Test
    fun errors_when_saf_and_key_missing() {
        val checks = DoctorChecks.build(
            safReady = false,
            termuxPermission = false,
            modelLabel = "",
            contextKnown = false,
            keyPresent = false,
            checkpoints = 0,
            cachePct = 2
        )
        val byName = checks.associateBy { it.name }
        assertEquals(DoctorStatus.ERROR, byName["Папка проекта (SAF)"]?.status)
        assertEquals(DoctorStatus.ERROR, byName["Ключ провайдера"]?.status)
        assertEquals(DoctorStatus.ERROR, byName["Модель"]?.status)
        assertEquals(DoctorStatus.WARN, byName["Termux (RUN_COMMAND)"]?.status)
        assertEquals(DoctorStatus.WARN, byName["Кэш префикса"]?.status)
    }

    @Test
    fun during_stream_unchecked_parts_are_warn_not_error() {
        val checks = DoctorChecks.build(
            safReady = null,
            termuxPermission = null,
            modelLabel = "kilo-auto/free",
            contextKnown = true,
            keyPresent = true,
            checkpoints = null,
            cachePct = null
        )
        assertTrue(checks.none { it.status == DoctorStatus.ERROR })
        assertTrue(checks.first { it.name.contains("SAF") }.detail.contains("не проверено"))
    }
}
