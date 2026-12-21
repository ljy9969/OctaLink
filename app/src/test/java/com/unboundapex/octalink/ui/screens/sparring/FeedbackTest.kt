package com.unboundapex.octalink.ui.screens.sparring

import com.unboundapex.octalink.data.sparring.judge.JudgeEvent
import com.unboundapex.octalink.data.sparring.judge.ScenarioResult
import com.unboundapex.octalink.data.sparring.judge.Verdict
import com.unboundapex.octalink.data.sparring.script.Action
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackTest {
    @Test fun hurtIsStrong() {
        val f = FeedbackMap.of(JudgeEvent.Hurt(0, Verdict.HURT_LATE))!!
        assertEquals(Sfx.HURT, f.sfx)
        assertEquals(Haptic.HURT, f.haptic)
        assertEquals(Visual.HURT, f.visual)
        assertEquals("맞았어요", f.text)
        assertEquals("늦었어요", f.sub)
        assertEquals(Tone.BAD, f.tone)
    }

    @Test fun counterPitchDiffersByPunch() {
        val jab = FeedbackMap.of(JudgeEvent.CounterLanded(0, Action.JAB, false))!!
        val hook = FeedbackMap.of(JudgeEvent.CounterLanded(0, Action.HOOK, true))!!
        assertEquals(Visual.SPARK, jab.visual)
        assertTrue(jab.rate > hook.rate)
        assertNull(jab.text)
    }

    @Test fun perfectIsBigger() {
        val f = FeedbackMap.of(JudgeEvent.Finished(ScenarioResult("s", Verdict.PERFECT, 290, 75, 0)))!!
        assertEquals(Visual.SPARK_BIG, f.visual)
        assertEquals(Haptic.PERFECT, f.haptic)
        assertEquals("퍼펙트", f.text)
        assertEquals("+75점 · 반응 0.29초", f.sub)   // 점수가 판정 글자 밑에 떠오른다
    }

    @Test fun quietEvents() {
        assertNull(FeedbackMap.of(JudgeEvent.Wasted))
        assertNull(FeedbackMap.of(JudgeEvent.Finished(ScenarioResult("s", Verdict.HURT_LATE, null, 0, 0))))
        assertNull(FeedbackMap.of(JudgeEvent.Flinched)!!.haptic)
        assertEquals("잘 참았어요", FeedbackMap.of(JudgeEvent.Resisted)!!.text)
    }

    @Test fun learnDodgeHasNoReactionText() {
        assertNull(FeedbackMap.of(JudgeEvent.Dodged(0, 0))!!.sub)
        assertEquals("반응 0.20초", FeedbackMap.of(JudgeEvent.Dodged(0, 200))!!.sub)
    }

    @Test fun effectProgress() {
        val e = ActiveEffect(Visual.SPARK, 1000)
        assertEquals(0.5f, e.progress(1090), 1e-4f)
        assertEquals(1f, e.progress(5000), 0f)
    }
}
