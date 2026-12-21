package com.unboundapex.octalink.data.sparring.judge

import com.unboundapex.octalink.data.sparring.script.ScenarioKind
import kotlin.math.roundToInt

/**
 * 상황 하나의 판정기 — 설계 문서 4장. 순수 코드(시계는 밖에서 넣어 준다).
 * [press] 는 키를 누른 순간, [tick] 은 매 프레임 부른다. 둘 다 그 시각까지 생긴 일을 [JudgeEvent] 로 돌려준다.
 * 피함·반격 적중은 누른 순간, 맞음은 상대 주먹이 닿는 순간에 알린다.
 */
class ResponseJudge(private val plan: JudgePlan) {
    private fun scaled(ms: Long) = (ms * plan.scale).toLong()
    private val early = scaled(JudgeTiming.EARLY_MS)
    private val grace = scaled(JudgeTiming.GRACE_MS)
    private val counterWindow = scaled(JudgeTiming.COUNTER_WINDOW_MS)
    private val counterGap = scaled(JudgeTiming.COUNTER_GAP_MS)
    private val openWindow = scaled(JudgeTiming.OPEN_WINDOW_MS)
    private val perfect = scaled(JudgeTiming.PERFECT_MS)

    private enum class Phase { DEFENSE, COUNTER, DONE }

    private var phase = Phase.DEFENSE
    private var hitIdx = 0
    private val reactions = mutableListOf<Long>()
    private var pendingHurt: Pair<Int, Verdict>? = null
    private var counterIdx = 0
    private var counterDeadline = Long.MAX_VALUE
    private var score = 0
    private var wasted = 0
    private var verdict: Verdict? = null
    private var finishedSent = false

    /** [JudgeEvent.Finished] 를 이미 보냈는지. */
    val finished: Boolean get() = finishedSent

    /** 첫 단계(방어·빈틈 기다림·속임 참기) 차례면 지금 상대 주먹 번호(빈틈·속임은 0), 아니면 null. */
    val defenseIndex: Int? get() = if (phase == Phase.DEFENSE) hitIdx else null

    /** 반격 차례면 다음에 넣을 반격 키 번호, 아니면 null. 판정이 끝났으면 둘 다 null. */
    val counterIndex: Int? get() = if (phase == Phase.COUNTER) counterIdx else null

    fun press(e: InputEvent): List<JudgeEvent> {
        val out = mutableListOf<JudgeEvent>()
        advance(e.atMs, out)
        if (phase != Phase.DONE) {
            when (plan.kind) {
                ScenarioKind.ATTACK -> pressAttack(e, out)
                ScenarioKind.OPENING -> pressOpening(e, out)
                ScenarioKind.FEINT -> pressFeint(e, out)
            }
        }
        advance(e.atMs, out)   // 타격 순간이 이미 지났으면 맞음을 바로 알린다
        maybeFinish(out)
        return out
    }

    fun tick(nowMs: Long): List<JudgeEvent> {
        val out = mutableListOf<JudgeEvent>()
        advance(nowMs, out)
        maybeFinish(out)
        return out
    }

    fun result(): ScenarioResult {
        val v = checkNotNull(verdict) { "아직 판정이 끝나지 않았습니다" }
        val base = if (v == Verdict.PERFECT) (score * 1.5f).roundToInt() else score
        return ScenarioResult(plan.scenarioId, v, reactions.maxOrNull(), base + wasted * Points.WASTED, wasted)
    }

    private fun advance(now: Long, out: MutableList<JudgeEvent>) {
        pendingHurt?.let { (i, reason) ->
            if (now >= plan.hits[i].impactMs) {
                out += JudgeEvent.Hurt(i, reason)
                pendingHurt = null
            }
        }
        when (phase) {
            Phase.DEFENSE -> when (plan.kind) {
                ScenarioKind.ATTACK -> if (now > plan.hits[hitIdx].impactMs + grace) {
                    out += JudgeEvent.Hurt(hitIdx, Verdict.HURT_LATE)
                    end(Verdict.HURT_LATE)
                }
                ScenarioKind.OPENING -> if (now > plan.openMs!! + openWindow) {
                    out += JudgeEvent.Missed
                    end(Verdict.MISSED)
                }
                ScenarioKind.FEINT -> if (now > plan.hits[0].impactMs + grace) {
                    score += Points.RESIST
                    out += JudgeEvent.Resisted
                    end(Verdict.RESISTED)
                }
            }
            Phase.COUNTER -> if (now > counterDeadline) end(partialVerdict())
            Phase.DONE -> Unit
        }
    }

    private fun pressAttack(e: InputEvent, out: MutableList<JudgeEvent>) {
        if (phase == Phase.COUNTER) return counterKey(e, out)
        val t = e.atMs
        val h = plan.hits[hitIdx]
        when {
            t < h.tellMs - early -> wasteKey(out)
            t < h.tellMs -> if (e.action.isDefense) hurtLater(Verdict.HURT_EARLY) else wasteKey(out)
            e.action == plan.defenses[hitIdx] -> {
                val r = t - h.tellMs
                reactions += r
                score += Points.DODGE
                out += JudgeEvent.Dodged(hitIdx, r)
                hitIdx++
                if (hitIdx == plan.hits.size) {
                    if (plan.counter.isEmpty()) {
                        end(fullVerdict())
                    } else {
                        phase = Phase.COUNTER
                        counterDeadline = plan.hits.last().impactMs + counterWindow
                    }
                }
            }
            else -> hurtLater(Verdict.HURT_WRONG)
        }
    }

    private fun pressOpening(e: InputEvent, out: MutableList<JudgeEvent>) {
        if (phase == Phase.COUNTER) return counterKey(e, out)
        val open = plan.openMs!!
        when {
            e.atMs < open -> wasteKey(out)
            e.action.isDefense -> {
                out += JudgeEvent.Missed
                end(Verdict.MISSED)
            }
            else -> {
                reactions += e.atMs - open
                phase = Phase.COUNTER
                counterKey(e, out)
            }
        }
    }

    private fun pressFeint(e: InputEvent, out: MutableList<JudgeEvent>) {
        if (e.atMs < plan.hits[0].tellMs) return wasteKey(out)
        out += JudgeEvent.Flinched
        end(Verdict.FLINCHED)
    }

    private fun counterKey(e: InputEvent, out: MutableList<JudgeEvent>) {
        if (e.action == plan.counter[counterIdx]) {
            score += Points.COUNTER_HIT
            counterIdx++
            val last = counterIdx == plan.counter.size
            out += JudgeEvent.CounterLanded(counterIdx - 1, e.action, last)
            if (last) end(fullVerdict()) else counterDeadline = e.atMs + counterGap
        } else {
            out += JudgeEvent.CounterBlocked
            end(partialVerdict())
        }
    }

    private fun fullVerdict(): Verdict =
        if ((reactions.maxOrNull() ?: Long.MAX_VALUE) <= perfect) Verdict.PERFECT else Verdict.GOOD

    /** 반격을 끝까지 못 했을 때. */
    private fun partialVerdict(): Verdict = when {
        plan.kind == ScenarioKind.ATTACK -> Verdict.DODGED
        counterIdx == 0 -> Verdict.MISSED
        else -> Verdict.PARTIAL
    }

    private fun hurtLater(reason: Verdict) {
        pendingHurt = hitIdx to reason
        end(reason)
    }

    private fun wasteKey(out: MutableList<JudgeEvent>) {
        wasted++
        out += JudgeEvent.Wasted
    }

    private fun end(v: Verdict) {
        verdict = v
        phase = Phase.DONE
    }

    private fun maybeFinish(out: MutableList<JudgeEvent>) {
        if (phase == Phase.DONE && pendingHurt == null && !finishedSent) {
            finishedSent = true
            out += JudgeEvent.Finished(result())
        }
    }
}
