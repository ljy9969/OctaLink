package com.unboundapex.octalink.data.sparring.judge

import com.unboundapex.octalink.data.sparring.motion.Hand
import com.unboundapex.octalink.data.sparring.motion.HitMark
import com.unboundapex.octalink.data.sparring.motion.MotionClip
import com.unboundapex.octalink.data.sparring.motion.MotionKey
import com.unboundapex.octalink.data.sparring.motion.MotionMarks
import com.unboundapex.octalink.data.sparring.motion.Pose
import com.unboundapex.octalink.data.sparring.motion.Vec3
import com.unboundapex.octalink.data.sparring.script.Action
import com.unboundapex.octalink.data.sparring.script.Action.CROSS
import com.unboundapex.octalink.data.sparring.script.Action.GUARD
import com.unboundapex.octalink.data.sparring.script.Action.HOOK
import com.unboundapex.octalink.data.sparring.script.Action.JAB
import com.unboundapex.octalink.data.sparring.script.Action.SLIP_LEFT
import com.unboundapex.octalink.data.sparring.script.Action.SLIP_RIGHT
import com.unboundapex.octalink.data.sparring.script.Scenario
import com.unboundapex.octalink.data.sparring.script.ScenarioKind
import org.junit.Assert.assertEquals
import org.junit.Test

class ResponseJudgeTest {
    private fun attack(
        defenses: List<Action> = listOf(SLIP_RIGHT),
        counter: List<Action> = listOf(CROSS),
        hits: List<HitWindow> = listOf(HitWindow(1000, 1520)),
        scale: Float = 1f,
    ) = ResponseJudge(JudgePlan("s", ScenarioKind.ATTACK, hits, null, defenses, counter, scale))

    private fun opening() = ResponseJudge(JudgePlan("o", ScenarioKind.OPENING, emptyList(), 1000, emptyList(), listOf(JAB, CROSS), 1f))
    private fun feint() = ResponseJudge(JudgePlan("f", ScenarioKind.FEINT, listOf(HitWindow(1000, 1520)), null, emptyList(), emptyList(), 1f))
    private fun ResponseJudge.key(a: Action, t: Long) = press(InputEvent(a, t))
    private fun List<JudgeEvent>.finished() = filterIsInstance<JudgeEvent.Finished>().single().result
    private val none = emptyList<JudgeEvent>()

    @Test fun fastDodgeAndCounter_isPerfect() {
        val j = attack()
        assertEquals(listOf(JudgeEvent.Dodged(0, 200)), j.key(SLIP_RIGHT, 1200))
        assertEquals(none, j.tick(1520))
        val ev = j.key(CROSS, 1700)
        assertEquals(JudgeEvent.CounterLanded(0, CROSS, true), ev[0])
        val r = ev.finished()
        assertEquals(Verdict.PERFECT, r.verdict)
        assertEquals(200L, r.reactionMs)
        assertEquals(75, r.score)   // (30 + 20) × 1.5
    }

    @Test fun slowDodge_isGood() {
        val j = attack()
        j.key(SLIP_RIGHT, 1400)   // 반응 400ms > 350
        val r = j.key(CROSS, 1600).finished()
        assertEquals(Verdict.GOOD, r.verdict)
        assertEquals(50, r.score)
    }

    @Test fun noKey_hurtLateAfterGrace() {
        val j = attack()
        assertEquals(none, j.tick(1580))   // 타격 순간 + 60ms 까지는 기다린다
        val ev = j.tick(1581)
        assertEquals(JudgeEvent.Hurt(0, Verdict.HURT_LATE), ev[0])
        assertEquals(Verdict.HURT_LATE, ev.finished().verdict)
    }

    @Test fun wrongDirection_hurtArrivesAtImpact() {
        val j = attack()
        assertEquals(none, j.key(SLIP_LEFT, 1200))
        assertEquals(none, j.tick(1519))
        val ev = j.tick(1520)
        assertEquals(JudgeEvent.Hurt(0, Verdict.HURT_WRONG), ev[0])
        assertEquals(Verdict.HURT_WRONG, ev.finished().verdict)
    }

    @Test fun attackKeyBeforeDefending_isWrong() {
        val j = attack()
        j.key(CROSS, 1200)
        assertEquals(Verdict.HURT_WRONG, j.tick(1520).finished().verdict)
    }

    @Test fun earlyGuess_isHurtEarly_butFarEarlyIsWasted() {
        val far = attack()
        assertEquals(listOf(JudgeEvent.Wasted), far.key(SLIP_RIGHT, 749))
        val near = attack()
        near.key(SLIP_RIGHT, 750)
        assertEquals(Verdict.HURT_EARLY, near.tick(1520).finished().verdict)
    }

    @Test fun onlyFirstDefenseCounts_secondKeyBreaksCounter() {
        val j = attack()
        j.key(SLIP_RIGHT, 1200)
        val ev = j.key(SLIP_LEFT, 1250)
        assertEquals(JudgeEvent.CounterBlocked, ev[0])
        assertEquals(Verdict.DODGED, ev.finished().verdict)
        assertEquals(30, ev.finished().score)
    }

    @Test fun counterWindowAndGap() {
        val late = attack()
        late.key(SLIP_RIGHT, 1200)
        assertEquals(Verdict.DODGED, late.tick(2421).finished().verdict)   // 1520 + 900 지남
        val gap = attack(counter = listOf(JAB, CROSS))
        gap.key(SLIP_RIGHT, 1200); gap.key(JAB, 1600)
        assertEquals(Verdict.DODGED, gap.tick(2051).finished().verdict)    // 1600 + 450 지남
        val ok = attack(counter = listOf(JAB, CROSS))
        ok.key(SLIP_RIGHT, 1200); ok.key(JAB, 1600)
        assertEquals(Verdict.PERFECT, ok.key(CROSS, 2050).finished().verdict)
    }

    @Test fun twoPunches_eachJudged() {
        val hits = listOf(HitWindow(1000, 1520), HitWindow(1600, 1820))
        val j = attack(defenses = listOf(SLIP_RIGHT, SLIP_LEFT), counter = listOf(HOOK), hits = hits)
        j.key(SLIP_RIGHT, 1100); j.key(SLIP_LEFT, 1700)
        val r = j.key(HOOK, 1900).finished()
        assertEquals(Verdict.PERFECT, r.verdict)
        assertEquals(120, r.score)   // (30 + 30 + 20) × 1.5
        val hurt = attack(defenses = listOf(SLIP_RIGHT, SLIP_LEFT), counter = listOf(HOOK), hits = hits)
        hurt.key(SLIP_RIGHT, 1100)
        val ev = hurt.tick(1881)
        assertEquals(JudgeEvent.Hurt(1, Verdict.HURT_LATE), ev[0])
        assertEquals(30, ev.finished().score)
    }

    @Test fun guardOnly_noCounterNeeded() {
        val j = attack(defenses = listOf(GUARD), counter = emptyList())
        assertEquals(Verdict.PERFECT, j.key(GUARD, 1200).finished().verdict)
    }

    @Test fun openingRules() {
        val good = opening()
        good.key(JAB, 1100)
        assertEquals(Verdict.PERFECT, good.key(CROSS, 1400).finished().verdict)
        val guard = opening()
        val ev = guard.key(GUARD, 1100)
        assertEquals(JudgeEvent.Missed, ev[0])
        assertEquals(Verdict.MISSED, ev.finished().verdict)
        assertEquals(Verdict.MISSED, opening().tick(1701).finished().verdict)
        val half = opening()
        half.key(JAB, 1100)
        assertEquals(Verdict.PARTIAL, half.tick(1551).finished().verdict)
        assertEquals(listOf(JudgeEvent.Wasted), opening().key(JAB, 999))
    }

    @Test fun feintRules() {
        val ev = feint().tick(1581)
        assertEquals(JudgeEvent.Resisted, ev[0])
        assertEquals(Verdict.RESISTED, ev.finished().verdict)
        assertEquals(30, ev.finished().score)
        val ev2 = feint().key(GUARD, 1200)
        assertEquals(JudgeEvent.Flinched, ev2[0])
        assertEquals(Verdict.FLINCHED, ev2.finished().verdict)
        assertEquals(listOf(JudgeEvent.Wasted), feint().key(GUARD, 900))
    }

    @Test fun slowSpeed_stretchesGrace() {
        val j = attack(hits = listOf(HitWindow(2000, 3040)), scale = 2f)
        assertEquals(none, j.tick(3160))   // 60ms × 2
        assertEquals(Verdict.HURT_LATE, j.tick(3161).finished().verdict)
    }

    @Test fun wastedKeysCostPoints_andKeysAfterFinishAreIgnored() {
        val j = attack()
        j.key(JAB, 100); j.key(SLIP_RIGHT, 1200)
        val r = j.key(CROSS, 1600).finished()
        assertEquals(65, r.score)   // 75 − 10
        assertEquals(1, r.wasted)
        assertEquals(none, j.key(CROSS, 1700))
    }

    @Test fun planFromClip_scalesTimes() {
        val pose = Pose(List(14) { Vec3(0f, 0f, 0f) })
        val clip = MotionClip("jab", listOf(MotionKey(0, pose), MotionKey(850, pose)), MotionMarks(listOf(HitMark(0, 520, Hand.LEFT)), null, 850))
        val s = Scenario("s", "t", "", ScenarioKind.ATTACK, "jab", listOf(SLIP_RIGHT), listOf(CROSS), emptyList())
        assertEquals(listOf(HitWindow(1000, 2040)), JudgePlan.of(s, clip, 1000, 2f).hits)
    }
}
