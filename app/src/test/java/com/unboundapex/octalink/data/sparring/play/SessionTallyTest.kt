package com.unboundapex.octalink.data.sparring.play

import com.unboundapex.octalink.data.sparring.judge.ScenarioResult
import com.unboundapex.octalink.data.sparring.judge.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionTallyTest {
    private fun r(id: String, v: Verdict, ms: Long? = 300, score: Int = 50) = ScenarioResult(id, v, ms, score, 0)

    @Test fun streakBonusEveryFifthSuccess() {
        val t = SessionTally()
        repeat(4) { assertEquals(0, t.add(r("a", Verdict.GOOD))) }
        assertEquals(50, t.add(r("a", Verdict.GOOD)))
        assertEquals(5 * 50 + 50, t.score)
    }

    @Test fun failureResetsStreak() {
        val t = SessionTally()
        repeat(4) { t.add(r("a", Verdict.GOOD)) }
        t.add(r("a", Verdict.HURT_LATE, null, 0))
        assertEquals(0, t.streak)
        assertEquals(1, t.hurt)
        repeat(4) { t.add(r("a", Verdict.GOOD)) }
        assertEquals(4, t.streak)
    }

    @Test fun assistTurnsOffAfterThreeAndBackOnAfterMiss() {
        val t = SessionTally()
        assertTrue(t.showAssist("a"))
        repeat(3) { t.add(r("a", Verdict.GOOD)) }
        assertFalse(t.showAssist("a"))
        assertTrue(t.showAssist("b"))
        t.add(r("a", Verdict.FLINCHED, null, 0))
        assertTrue(t.showAssist("a"))
    }

    @Test fun summaryStatsAndWeakest() {
        val t = SessionTally()
        t.add(r("a", Verdict.GOOD, 200))
        t.add(r("a", Verdict.GOOD, 400))
        t.add(r("b", Verdict.HURT_WRONG, 300, 0))
        t.add(r("c", Verdict.RESISTED, null, 30))
        val s = t.summary()
        assertEquals(4, s.tries)
        assertEquals(3, s.successes)
        assertEquals(300L, s.avgReactionMs)   // (200 + 400 + 300) / 3
        assertEquals(listOf("a", "b", "c"), s.stats.map { it.scenarioId })
        assertEquals(300L, s.stats[0].avgReactionMs)
        assertEquals("b", s.weakestId)
    }
}
