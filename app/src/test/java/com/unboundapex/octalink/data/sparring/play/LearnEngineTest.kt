package com.unboundapex.octalink.data.sparring.play

import com.unboundapex.octalink.data.sparring.judge.JudgeEvent
import com.unboundapex.octalink.data.sparring.judge.Verdict
import com.unboundapex.octalink.data.sparring.motion.TestClips
import com.unboundapex.octalink.data.sparring.script.Action
import com.unboundapex.octalink.data.sparring.script.ScenarioDeck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LearnEngineTest {
    private val lib = TestClips.realLibrary()
    private fun learn(vararg ids: String) =
        LearnEngine(ids.map { id -> ScenarioDeck.all.first { it.id == id } }, lib, Speed.NORMAL, Random(2)).also { it.start(0) }

    /** [from]~[to] 를 10ms 간격으로 흘려보낸다. */
    private fun LearnEngine.flow(from: Long, to: Long): List<JudgeEvent> = (from..to step 10).flatMap { tick(it) }

    @Test fun pausesThenCorrectChoicePlaysDodgeAndCounter() {
        val e = learn("jab_slip_cross")
        e.flow(0, 2000)
        assertEquals(LearnStage.CHOOSING, e.stage)
        assertEquals(240f, e.frame(2000).clipTimeMs, 0.01f)   // 예비 동작 300ms 의 80%
        e.choose(e.choices.indexOfFirst { it.correct }, 2000)
        val ev = e.flow(2000, 4000)
        assertTrue(ev.first() is JudgeEvent.Dodged)
        assertEquals(JudgeEvent.CounterLanded(0, Action.CROSS, true), ev.last())
        assertEquals(LearnStage.EXPLAIN, e.stage)
        assertEquals(1, e.tally.successes)
    }

    @Test fun wrongChoiceShowsHurt() {
        val e = learn("jab_slip_cross")
        e.flow(0, 2000)
        e.choose(e.choices.indexOfFirst { !it.correct }, 2000)
        assertEquals(listOf(JudgeEvent.Hurt(0, Verdict.HURT_WRONG)), e.flow(2000, 4000))
        assertEquals(0, e.tally.successes)
    }

    @Test fun feintCorrect_isResisted() {
        val e = learn("jab_feint_hold")
        e.flow(0, 2000)
        e.choose(e.choices.indexOfFirst { it.correct }, 2000)
        assertEquals(listOf(JudgeEvent.Resisted), e.flow(2000, 4000))
    }

    @Test fun nextGoesThroughDeckThenDone() {
        val e = learn("jab_slip_cross", "uppercut_guard")
        e.flow(0, 2000); e.choose(0, 2000); e.flow(2000, 4000); e.next(4000)
        assertEquals(1, e.index)
        assertEquals(LearnStage.INTRO, e.stage)
        e.flow(4000, 6000); e.choose(0, 6000); e.flow(6000, 8000); e.next(8000)
        assertEquals(LearnStage.DONE, e.stage)
    }

    @Test fun choicesKeepExactlyOneCorrect() {
        val e = learn("jab_slip_cross")
        assertEquals(3, e.choices.size)
        assertEquals(1, e.choices.count { it.correct })
    }
}
