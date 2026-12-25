package com.luxxcas.tickhub.domain

import com.luxxcas.tickhub.data.Rule
import com.luxxcas.tickhub.data.RuleStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleEngineResyncGuardTest {
    private fun rule(
        status: RuleStatus = RuleStatus.ENABLED,
        nextFireAt: Long? = 1_000L,
        retryAt: Long? = null,
    ) = Rule(id = "r1", status = status, nextFireAt = nextFireAt, retryAt = retryAt)

    @Test
    fun `正常重算允许写回`() {
        assertTrue(RuleEngine.canApplyRecomputedSlot(rule(), 1_000L, 2_000L))
    }

    @Test
    fun `规则已被禁用或完成时不得写回`() {
        assertFalse(RuleEngine.canApplyRecomputedSlot(rule(status = RuleStatus.DISABLED), 1_000L, 2_000L))
        assertFalse(RuleEngine.canApplyRecomputedSlot(rule(status = RuleStatus.COMPLETED), 1_000L, 2_000L))
    }

    @Test
    fun `并发挂上待处理 retry 时不得写回普通槽`() {
        assertFalse(RuleEngine.canApplyRecomputedSlot(rule(retryAt = 9_000L), 1_000L, 2_000L))
    }

    @Test
    fun `Worker 已推进槽位时不得回退旧槽`() {
        assertFalse(RuleEngine.canApplyRecomputedSlot(rule(nextFireAt = 3_000L), 1_000L, 2_000L))
        assertFalse(RuleEngine.canApplyRecomputedSlot(rule(), 4_000L, 2_000L))
    }

    @Test
    fun `重算结果与原槽相同则无需写回`() {
        assertFalse(RuleEngine.canApplyRecomputedSlot(rule(), 1_000L, 1_000L))
    }
}
