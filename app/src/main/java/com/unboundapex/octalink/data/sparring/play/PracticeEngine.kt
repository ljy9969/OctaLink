package com.unboundapex.octalink.data.sparring.play

import com.unboundapex.octalink.data.sparring.judge.InputEvent
import com.unboundapex.octalink.data.sparring.judge.JudgeEvent
import com.unboundapex.octalink.data.sparring.judge.JudgePlan
import com.unboundapex.octalink.data.sparring.judge.ResponseJudge
import com.unboundapex.octalink.data.sparring.judge.ScenarioResult
import com.unboundapex.octalink.data.sparring.motion.Hand
import com.unboundapex.octalink.data.sparring.motion.MotionClip
import com.unboundapex.octalink.data.sparring.motion.MotionLibrary
import com.unboundapex.octalink.data.sparring.motion.telegraph
import com.unboundapex.octalink.data.sparring.script.Action
import com.unboundapex.octalink.data.sparring.script.RoundPlanner
import com.unboundapex.octalink.data.sparring.script.Scenario
import com.unboundapex.octalink.data.sparring.script.ScenarioKind
import kotlin.random.Random

/** 상대 속도 — 모든 시간(동작·판정)에 곱하는 배수. */
enum class Speed(val scale: Float, val label: String) {
    SLOW(2.0f, "느리게"),
    NORMAL(1.0f, "보통"),
    FAST(0.7f, "빠르게"),
}

/** 화면이 그릴 상대 — 어떤 동작의 몇 ms 지점인지, 예비 동작 경고 빛(0~1)을 어느 손에. */
data class OpponentFrame(val clipId: String, val clipTimeMs: Float, val glow: Float = 0f, val glowHand: Hand? = null)

sealed interface EngineEvent {
    data class Judge(val event: JudgeEvent) : EngineEvent
    data class ScenarioDone(val result: ScenarioResult, val streakBonus: Int) : EngineEvent
    data object RoundOver : EngineEvent
}

/** 연습 라운드 — 설계 문서 2·4장. 시각은 모두 같은 게임 시계(ms). */
class PracticeEngine(
    deck: List<Scenario>,
    private val library: MotionLibrary,
    private val speed: Speed,
    private val roundMs: Long,
    private val random: Random,
) {
    val tally = SessionTally()
    private val planner = RoundPlanner(deck, random)
    private val guard = requireNotNull(library["guard"]) { "guard 동작이 없습니다" }
    private var roundStart = 0L
    private var clip: MotionClip? = null
    private var scenarioStart = 0L
    private var judge: ResponseJudge? = null
    private var plan: JudgePlan? = null
    private var nextAt = Long.MAX_VALUE
    private var reaction: Pair<MotionClip, Long>? = null

    var scenario: Scenario? = null
        private set

    /** 지금 상황에서 상대 동작이 시작되는 시각. */
    var clipStartMs = 0L
        private set

    var over = false
        private set

    fun start(nowMs: Long) {
        roundStart = nowMs
        begin(nowMs)
    }

    fun remainingMs(nowMs: Long): Long = (roundMs - (nowMs - roundStart)).coerceAtLeast(0)

    /** 지금 상황의 보조 표시(정답 키·경고 빛)를 켤지. */
    fun showAssist(): Boolean = scenario?.let { tally.showAssist(it.id) } ?: false

    private fun begin(now: Long) {
        val s = planner.next()
        val c = requireNotNull(library[s.clipId]) { "${s.clipId} 동작이 없습니다" }
        scenario = s
        clip = c
        scenarioStart = now
        val idle = ((600 + random.nextInt(901)) * speed.scale).toLong()
        clipStartMs = now + idle
        val p = JudgePlan.of(s, c, idle, speed.scale)
        plan = p
        judge = ResponseJudge(p)
        nextAt = Long.MAX_VALUE
    }

    fun press(action: Action, nowMs: Long): List<EngineEvent> {
        if (over) return emptyList()
        val j = judge ?: return emptyList()
        return handle(j.press(InputEvent(action, nowMs - scenarioStart)), nowMs)
    }

    fun tick(nowMs: Long): List<EngineEvent> {
        if (over) return emptyList()
        val j = judge ?: return emptyList()
        val out = handle(j.tick(nowMs - scenarioStart), nowMs).toMutableList()
        if (j.finished && nowMs >= nextAt) {
            if (remainingMs(nowMs) == 0L) {
                over = true
                out += EngineEvent.RoundOver
            } else {
                begin(nowMs)
            }
        }
        return out
    }

    private fun handle(events: List<JudgeEvent>, now: Long): List<EngineEvent> {
        val out = mutableListOf<EngineEvent>()
        for (e in events) {
            out += EngineEvent.Judge(e)
            when (e) {
                is JudgeEvent.CounterLanded -> library["hit_react"]?.let { reaction = it to now }
                JudgeEvent.CounterBlocked -> library["block"]?.let { reaction = it to now }
                is JudgeEvent.Finished -> {
                    val clipEnd = clipStartMs + ((clip?.durationMs ?: 0) * speed.scale).toLong()
                    nextAt = maxOf(clipEnd, now + GAP_MS)
                    val bonus = tally.add(e.result)
                    planner.record(e.result.scenarioId, e.result.verdict.success)
                    out += EngineEvent.ScenarioDone(e.result, bonus)
                }
                else -> Unit
            }
        }
        return out
    }

    /**
     * 지금 열린 정답 키(보조 표시 빛남용) — 누르면 맞는 때에만 돌려준다. 대기 중·다음 주먹 예비 동작 전·속임·판정 뒤는 null.
     * 방어 i번째 키는 i번째 주먹 예비 동작부터 그 주먹 판정까지, 반격 키는 반격 차례에 순서대로, 빈틈은 가드가 내려간 뒤.
     */
    fun openKey(nowMs: Long): Action? {
        if (over) return null
        val s = scenario ?: return null
        val p = plan ?: return null
        val j = judge ?: return null
        j.counterIndex?.let { return s.counter.getOrNull(it) }
        val i = j.defenseIndex ?: return null
        val t = nowMs - scenarioStart
        return when (s.kind) {
            ScenarioKind.ATTACK -> if (t >= p.hits[i].tellMs) s.defenses.getOrNull(i) else null
            ScenarioKind.OPENING -> if (t >= p.openMs!!) s.counter.firstOrNull() else null
            ScenarioKind.FEINT -> null
        }
    }

    fun frame(nowMs: Long): OpponentFrame {
        reaction?.let { (c, at) ->
            val t = (nowMs - at).toFloat()
            if (t < c.durationMs) return OpponentFrame(c.id, t)
            reaction = null
        }
        val c = clip
        if (c != null && nowMs >= clipStartMs) {
            val t = (nowMs - clipStartMs) / speed.scale
            if (t < c.durationMs) {
                val (glow, hand) = if (showAssist()) c.telegraph(t) else 0f to null
                return OpponentFrame(c.id, t, glow, hand)
            }
        }
        return OpponentFrame(guard.id, ((nowMs - roundStart) % guard.durationMs).toFloat())
    }

    companion object {
        const val GAP_MS = 400L
    }
}
