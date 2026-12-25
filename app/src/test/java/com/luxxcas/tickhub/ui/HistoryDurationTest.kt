package com.luxxcas.tickhub.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryDurationTest {
    @Test
    fun `formatDuration 输出两位分秒`() {
        assertEquals("00m00s", formatDuration(0))
        assertEquals("00m09s", formatDuration(9))
        assertEquals("01m23s", formatDuration(83))
        assertEquals("12m05s", formatDuration(725))
        assertEquals("00m00s", formatDuration(-5))
    }

    @Test
    fun `运行中任务按触发起点逐秒计时`() {
        assertEquals(
            42L,
            runningDurationSeconds(
                firedAt = 1_000L,
                durationMs = 0L,
                nowMs = 43_000L,
                runningExecutions = emptyMap(),
                executionKey = "rule-1",
            )
        )
    }

    @Test
    fun `无 firedAt 时从运行态表取起点`() {
        assertEquals(
            65L,
            runningDurationSeconds(
                firedAt = null,
                durationMs = 0L,
                nowMs = 66_000L,
                runningExecutions = mapOf("log-manual" to 1_000L),
                executionKey = "log-manual",
            )
        )
    }

    @Test
    fun `不低于后台已落盘的实时耗时`() {
        assertEquals(
            20L,
            runningDurationSeconds(
                firedAt = 1_000L,
                durationMs = 20_000L,
                nowMs = 11_000L,
                runningExecutions = emptyMap(),
                executionKey = "rule-1",
            )
        )
    }

    @Test
    fun `无起点且无落盘耗时时返回 0`() {
        assertEquals(
            0L,
            runningDurationSeconds(
                firedAt = null,
                durationMs = 0L,
                nowMs = 99_000L,
                runningExecutions = emptyMap(),
                executionKey = "rule-1",
            )
        )
    }
}
