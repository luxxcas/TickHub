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
        assertEquals(42L, runningDurationSeconds(1_000L, 0L, 43_000L))
    }

    @Test
    fun `不低于后台已落盘的实时耗时`() {
        assertEquals(20L, runningDurationSeconds(1_000L, 20_000L, 11_000L))
    }

    @Test
    fun `无起点且无落盘耗时时返回 0`() {
        assertEquals(0L, runningDurationSeconds(null, 0L, 99_000L))
    }
}
