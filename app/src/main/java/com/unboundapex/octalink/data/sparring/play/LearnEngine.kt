package com.unboundapex.octalink.data.sparring.play

import com.unboundapex.octalink.data.sparring.judge.JudgeEvent
import com.unboundapex.octalink.data.sparring.judge.ScenarioResult
import com.unboundapex.octalink.data.sparring.judge.Verdict
import com.unboundapex.octalink.data.sparring.motion.MotionClip
import com.unboundapex.octalink.data.sparring.motion.MotionLibrary
import com.unboundapex.octalink.data.sparring.motion.telegraph
import com.unboundapex.octalink.data.sparring.script.Choice
import com.unboundapex.octalink.data.sparring.script.Scenario
import com.unboundapex.octalink.data.sparring.script.ScenarioKind
import kotlin.random.Random

enum class LearnStage { INTRO, CHOOSING, OUTCOME, EXPLAIN, DONE }

/** 배우기 — 상황마다 멈추고 셋 중 고르기. 시간 판정 없음(설계 문서 2장). */
class LearnEngine(
    private val deck: List<Scenario>,
    private val library: MotionLibrary,
    private val speed: Speed,
    private val random: Random,
) {
    init {
        require(deck.isNotEmpty()) { "상황이 하나 이상 있어야 합니다" }
    }

    val tally = SessionTally()
    private val guard = requireNotNull(library["guard"]) { "guard 동작이 없습니다" }

    var index = 0
        private set
    var stage = LearnStage.INTRO
        private set

    /** 화면에 보이는 순서의 보기(상황마다 섞는다). */
    var choices: List<Choice> = emptyList()
        private set
    var chosen: Choice? = null
        private set

    val scenario: Scenario get() = deck[index]
    private val clip: MotionClip get() = requireNotNull(library[scenario.clipId]) { "${scenario.clipId} 동작이 없습니다" }

    private var startMs = 0L
    private var clipStart = 0L
    private var pauseT = 0f
    private var resumeAt = 0L
    private var explainAt = Long.MAX_VALUE
    private val scheduled = ArrayDeque<Pair<Long, JudgeEvent>>()
    private var reaction: Pair<MotionClip, Long>? = null

    fun start(nowMs: Long) {
        startMs = nowMs
        enter(nowMs)
    }

    private fun enter(now: Long) {
        stage = LearnStage.INTRO
        chosen = null
        choices = scenario.choices.shuffled(random)
        clipStart = now + (500 * speed.scale).toLong()
        pauseT = pausePoint(scenario, clip)
        scheduled.clear()
        explainAt = Long.MAX_VALUE
        reaction = null
    }

    /** 멈출 동작 시각 — 첫 주먹 예비 동작의 80%, 빈틈은 가드가 내려가기 시작한 뒤 100ms. */
    private fun pausePoint(s: Scenario, c: MotionClip): Float = when (s.kind) {
        ScenarioKind.OPENING -> (c.marks.openMs ?: 0) + 100f
        else -> c.marks.hits.first().let { it.tellMs + 0.8f * minOf(300, it.impactMs - it.tellMs) }
    }

    private fun clipTime(now: Long) = (now - clipStart) / speed.scale

    fun tick(nowMs: Long): List<JudgeEvent> {
        val out = mutableListOf<JudgeEvent>()
        when (stage) {
            LearnStage.INTRO -> if (clipTime(nowMs) >= pauseT) stage = LearnStage.CHOOSING
            LearnStage.OUTCOME -> {
                while (scheduled.isNotEmpty() && scheduled.first().first <= nowMs) {
                    val e = scheduled.removeFirst().second
                    if (e is JudgeEvent.CounterLanded) library["hit_react"]?.let { reaction = it to nowMs }
                    out += e
                }
                if (nowMs >= explainAt) stage = LearnStage.EXPLAIN
            }
            else -> Unit
        }
        return out
    }

    fun choose(i: Int, nowMs: Long) {
        if (stage != LearnStage.CHOOSING) return
        val c = choices[i]
        chosen = c
        stage = LearnStage.OUTCOME
        resumeAt = nowMs
        val s = scenario
        val k = clip
        fun at(clipMs: Int) = resumeAt + ((clipMs - pauseT) * speed.scale).toLong().coerceAtLeast(0)
        val events = mutableListOf<Pair<Long, JudgeEvent>>()
        val verdict = when (s.kind) {
            ScenarioKind.ATTACK -> if (c.correct) {
                k.marks.hits.forEachIndexed { n, h -> events += at(h.impactMs) to JudgeEvent.Dodged(n, 0) }
                val base = at(k.marks.hits.last().impactMs) + 150
                s.counter.forEachIndexed { n, a -> events += (base + n * 250L) to JudgeEvent.CounterLanded(n, a, n == s.counter.lastIndex) }
                Verdict.GOOD
            } else {
                events += at(k.marks.hits.first().impactMs) to JudgeEvent.Hurt(0, Verdict.HURT_WRONG)
                Verdict.HURT_WRONG
            }
            ScenarioKind.OPENING -> if (c.correct) {
                s.counter.forEachIndexed { n, a -> events += (resumeAt + 150 + n * 250L) to JudgeEvent.CounterLanded(n, a, n == s.counter.lastIndex) }
                Verdict.GOOD
            } else {
                events += (resumeAt + 300) to JudgeEvent.Missed
                Verdict.MISSED
            }
            ScenarioKind.FEINT -> if (c.correct) {
                events += at(k.marks.hits.first().impactMs) to JudgeEvent.Resisted
                Verdict.RESISTED
            } else {
                events += resumeAt to JudgeEvent.Flinched
                Verdict.FLINCHED
            }
        }
        events.sortBy { it.first }
        scheduled.addAll(events)
        explainAt = maxOf(at(k.durationMs), events.maxOf { it.first } + 600)
        tally.add(ScenarioResult(s.id, verdict, null, 0, 0))
    }

    /** 해설을 본 뒤 "다음". 마지막 상황이면 끝. */
    fun next(nowMs: Long) {
        if (stage != LearnStage.EXPLAIN) return
        if (index == deck.lastIndex) {
            stage = LearnStage.DONE
        } else {
            index++
            enter(nowMs)
        }
    }

    fun frame(nowMs: Long): OpponentFrame {
        reaction?.let { (c, at) ->
            val t = (nowMs - at).toFloat()
            if (t < c.durationMs) return OpponentFrame(c.id, t)
            reaction = null
        }
        val k = clip
        return when (stage) {
            LearnStage.INTRO -> if (nowMs < clipStart) idle(nowMs) else frameAt(k, clipTime(nowMs).coerceAtMost(pauseT))
            LearnStage.CHOOSING -> frameAt(k, pauseT)
            LearnStage.OUTCOME -> {
                val t = pauseT + (nowMs - resumeAt) / speed.scale
                if (t < k.durationMs) frameAt(k, t) else idle(nowMs)
            }
            LearnStage.EXPLAIN, LearnStage.DONE -> idle(nowMs)
        }
    }

    private fun frameAt(k: MotionClip, t: Float): OpponentFrame {
        val (g, h) = k.telegraph(t)
        return OpponentFrame(k.id, t, g, h)
    }

    private fun idle(now: Long) = OpponentFrame(guard.id, ((now - startMs) % guard.durationMs).toFloat())
}
