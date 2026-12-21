package com.unboundapex.octalink.ui.screens.sparring

import com.unboundapex.octalink.data.sparring.judge.JudgeEvent
import com.unboundapex.octalink.data.sparring.judge.ScenarioResult
import com.unboundapex.octalink.data.sparring.judge.Verdict
import com.unboundapex.octalink.data.sparring.script.Action
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test fun perfectWithoutCounter_isNotAHit() {
        // 어퍼 → 가드처럼 반격이 없는 상황 — 때린 효과(불꽃·'팍'·멈칫) 없이 글자와 퍼펙트 진동만
        val f = FeedbackMap.of(JudgeEvent.Finished(ScenarioResult("s", Verdict.PERFECT, 290, 45, 0)), noCounter = true)!!
        assertNull(f.sfx)   // 피함 소리가 이미 났으므로 겹치지 않게
        assertEquals(Haptic.PERFECT, f.haptic)
        assertNull(f.visual)
        assertEquals("퍼펙트", f.text)
        assertEquals("+45점 · 반응 0.29초", f.sub)
    }

    @Test fun earlierBannerIsNotOverwrittenByMissedOrPartialFinish() {
        fun fin(v: Verdict) = JudgeEvent.Finished(ScenarioResult("s", v, null, 0, 0))
        assertTrue(FeedbackMap.keepsEarlierBanner(fin(Verdict.DODGED), true))
        assertTrue(FeedbackMap.keepsEarlierBanner(fin(Verdict.PARTIAL), true))
        assertFalse(FeedbackMap.keepsEarlierBanner(fin(Verdict.DODGED), false))   // 앞 글자가 없으면 띄운다
        assertFalse(FeedbackMap.keepsEarlierBanner(fin(Verdict.PERFECT), true))   // 성공 글자는 덮어도 된다
        assertFalse(FeedbackMap.keepsEarlierBanner(fin(Verdict.GOOD), true))
    }

    @Test fun wastedShowsPenalty() {
        // 설계 4장 "헛손질 −10점"을 알린다(전에는 아무 표시 없이 null 이었다)
        assertEquals(Feedback(sfx = Sfx.TICK, text = "헛손질", sub = "−10점", tone = Tone.BAD), FeedbackMap.of(JudgeEvent.Wasted))
    }

    @Test fun missedCounterAndPartial_haveText() {
        val dodged = FeedbackMap.of(JudgeEvent.Finished(ScenarioResult("s", Verdict.DODGED, 300, 30, 0)))
        assertEquals(Feedback(text = "반격을 놓쳤어요", tone = Tone.NEUTRAL), dodged)
        val partial = FeedbackMap.of(JudgeEvent.Finished(ScenarioResult("o", Verdict.PARTIAL, 120, 20, 0)))
        assertEquals(Feedback(text = "조금 아까워요", sub = "+20점 · 반응 0.12초", tone = Tone.NEUTRAL), partial)
    }

    @Test fun quietEvents() {
        assertNull(FeedbackMap.of(JudgeEvent.Finished(ScenarioResult("s", Verdict.HURT_LATE, null, 0, 0))))
        assertNull(FeedbackMap.of(JudgeEvent.Flinched)!!.haptic)
        assertEquals("잘 참았어요", FeedbackMap.of(JudgeEvent.Resisted)!!.text)
    }

    @Test fun learnDodgeHasNoReactionText() {
        assertNull(FeedbackMap.of(JudgeEvent.Dodged(0, 0))!!.sub)
        assertEquals("반응 0.20초", FeedbackMap.of(JudgeEvent.Dodged(0, 200))!!.sub)
    }

    // 해설 "정답은 '…'이에요/예요" — 마지막 한글 음절 받침
    @Test fun ieyo_batchimTakesIeyo() {
        assertEquals("이에요", ieyo("↘ 더킹하고 훅"))
        assertEquals("이에요", ieyo("→ 슬립, ← 슬립하고 훅"))
    }

    @Test fun ieyo_openSyllableTakesYeyo() {
        assertEquals("예요", ieyo("→ 슬립하고 투"))
        assertEquals("예요", ieyo("가드로 막기"))
    }

    @Test fun ieyo_nonHangulTakesIeyo() {
        assertEquals("이에요", ieyo("1-2"))
        assertEquals("이에요", ieyo(""))
    }

    @Test fun effectProgress() {
        val e = ActiveEffect(Visual.SPARK, 1000)
        assertEquals(0.5f, e.progress(1090), 1e-4f)
        assertEquals(1f, e.progress(5000), 0f)
    }
}
