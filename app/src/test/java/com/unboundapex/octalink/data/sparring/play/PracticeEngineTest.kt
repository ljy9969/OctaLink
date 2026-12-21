package com.unboundapex.octalink.data.sparring.play

import com.unboundapex.octalink.data.sparring.judge.JudgeEvent
import com.unboundapex.octalink.data.sparring.judge.ScenarioResult
import com.unboundapex.octalink.data.sparring.judge.Verdict
import com.unboundapex.octalink.data.sparring.motion.TestClips
import com.unboundapex.octalink.data.sparring.script.Action
import com.unboundapex.octalink.data.sparring.script.ScenarioDeck
import com.unboundapex.octalink.ui.screens.sparring.EnginePart
import com.unboundapex.octalink.ui.screens.sparring.splitEngineEvents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PracticeEngineTest {
    private val lib = TestClips.realLibrary()
    private val jab = ScenarioDeck.all.first { it.id == "jab_slip_cross" }
    private fun engine(round: Long = 60_000) =
        PracticeEngine(listOf(jab), lib, Speed.NORMAL, round, Random(5)).also { it.start(0) }

    /** 상황 하나만 도는 엔진(보통 속도 — 동작 시각 그대로). */
    private fun only(id: String) =
        PracticeEngine(ScenarioDeck.all.filter { it.id == id }, lib, Speed.NORMAL, 60_000, Random(5)).also { it.start(0) }

    @Test fun perfectRun_thenNextScenarioAfterClipEnds() {
        val e = engine()
        val tell = e.clipStartMs
        assertEquals("guard", e.frame(tell - 1).clipId)
        assertEquals("jab", e.frame(tell + 100).clipId)
        e.press(Action.SLIP_RIGHT, tell + 150)
        val done = e.press(Action.CROSS, tell + 600).filterIsInstance<EngineEvent.ScenarioDone>().single()
        assertEquals(Verdict.PERFECT, done.result.verdict)
        assertEquals("hit_react", e.frame(tell + 650).clipId)
        val first = e.clipStartMs
        e.tick(tell + 849)            // 동작(850ms)이 아직 안 끝났다
        assertEquals(first, e.clipStartMs)
        e.tick(tell + 1100)           // 끝난 순간(600) + 400ms 도 지났다 → 다음 상황
        assertTrue(e.clipStartMs > first)
    }

    @Test fun noInput_countsHurt() {
        val e = engine()
        val ev = e.tick(e.clipStartMs + 600)   // 타격 520 + 60 지남
        assertTrue(ev.contains(EngineEvent.Judge(JudgeEvent.Hurt(0, Verdict.HURT_LATE))))
        assertEquals(1, e.tally.hurt)
    }

    @Test fun roundOver_onlyAfterCurrentScenarioFinishes() {
        val e = engine(round = 1_000)
        val tell = e.clipStartMs
        val all = e.tick(tell + 2000) + e.tick(tell + 2500)
        assertEquals(1, all.count { it == EngineEvent.RoundOver })
        assertTrue(e.over)
        assertEquals(emptyList<EngineEvent>(), e.press(Action.GUARD, tell + 2600))
    }

    @Test fun assistGlowFadesOutAfterThreeSuccesses() {
        val e = engine()
        repeat(3) {
            val tell = e.clipStartMs
            assertTrue(e.frame(tell + 200).glow > 0f)
            e.press(Action.SLIP_RIGHT, tell + 150)
            e.press(Action.CROSS, tell + 600)
            e.tick(tell + 1100)
        }
        assertEquals(0f, e.frame(e.clipStartMs + 200).glow)
    }

    // 정답 키 빛남 — 그 키가 지금 열렸을 때만(대기 중·다음 주먹 예비 동작 전·판정 뒤에는 없음).
    // onetwo: 첫 주먹 tell 0 / 타격 520, 둘째 주먹 tell 600 / 타격 820.
    @Test fun openKey_followsTwoPunchesThenCounter() {
        val e = only("onetwo_slip_slip_hook")
        val c = e.clipStartMs
        assertNull(e.openKey(0))                        // 새 상황 대기 중
        assertNull(e.openKey(c - 1))
        assertEquals(Action.SLIP_RIGHT, e.openKey(c))   // 첫 주먹 예비 동작부터
        e.press(Action.SLIP_RIGHT, c + 150)
        assertNull(e.openKey(c + 151))                  // 첫 주먹을 피한 뒤, 둘째 주먹 예비 동작 전
        assertNull(e.openKey(c + 599))
        assertEquals(Action.SLIP_LEFT, e.openKey(c + 600))
        e.press(Action.SLIP_LEFT, c + 700)
        assertEquals(Action.HOOK, e.openKey(c + 701))   // 반격 차례
        e.press(Action.HOOK, c + 900)
        assertEquals(1, e.tally.tries)
        assertNull(e.openKey(c + 901))                  // 판정이 끝났다(다음 상황 전)
    }

    @Test fun openKey_counterInOrder_andNullAfterHurt() {
        val e = only("onetwo_guard_return")
        val c = e.clipStartMs
        e.press(Action.GUARD, c + 100)
        e.press(Action.GUARD, c + 650)
        assertEquals(Action.JAB, e.openKey(c + 700))
        e.press(Action.JAB, c + 900)
        assertEquals(Action.CROSS, e.openKey(c + 950))  // 반격 키 순서대로

        val h = only("jab_slip_cross")
        val t = h.clipStartMs
        assertEquals(Action.SLIP_RIGHT, h.openKey(t + 300))
        h.tick(t + 600)                                 // 타격 520 + 60 지남 → 맞음
        assertNull(h.openKey(t + 601))
    }

    @Test fun openKey_opening_afterOpenOnly() {
        val e = only("opening_onetwo")
        val open = e.clipStartMs + 250                  // guard_drop 빈틈 250ms
        assertNull(e.openKey(open - 1))
        assertEquals(Action.JAB, e.openKey(open))
        e.press(Action.JAB, open + 100)
        assertEquals(Action.CROSS, e.openKey(open + 101))
    }

    @Test fun openKey_feint_neverGlows() {
        val e = only("jab_feint_hold")
        val c = e.clipStartMs
        for (t in listOf(0L, c, c + 200, c + 519)) assertNull(e.openKey(t))
    }

    // 느리게(배수 2.0): 둘째 주먹 예비 동작(600ms)은 600 × 2 = 1200ms 에 열린다.
    @Test fun openKey_slowSpeed_opensAtScaledTell() {
        val e = PracticeEngine(ScenarioDeck.all.filter { it.id == "onetwo_slip_slip_hook" }, lib, Speed.SLOW, 60_000, Random(5))
            .also { it.start(0) }
        val c = e.clipStartMs
        assertEquals(Action.SLIP_RIGHT, e.openKey(c))
        e.press(Action.SLIP_RIGHT, c + 300)
        assertNull(e.openKey(c + 1199))
        assertEquals(Action.SLIP_LEFT, e.openKey(c + 1200))
    }

    // 반격 키를 틀리면 CounterBlocked 와 Finished 가 한 번에 오므로 한 묶음으로 나뉘어야 한다.
    @Test fun splitEngineEvents_groupsConsecutiveJudgesThenKeepsOrder() {
        val blocked = JudgeEvent.CounterBlocked
        val result = ScenarioResult(jab.id, Verdict.DODGED, null, 0, 0)
        val fin = JudgeEvent.Finished(result)
        val done = EngineEvent.ScenarioDone(result, 0)
        val parts = splitEngineEvents(listOf(EngineEvent.Judge(blocked), EngineEvent.Judge(fin), done, EngineEvent.RoundOver))
        assertEquals(listOf(EnginePart.Judges(listOf(blocked, fin)), EnginePart.Other(done), EnginePart.Other(EngineEvent.RoundOver)), parts)
    }
}
