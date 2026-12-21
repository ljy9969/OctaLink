package com.unboundapex.octalink.data.sparring.judge

import com.unboundapex.octalink.data.sparring.motion.MotionClip
import com.unboundapex.octalink.data.sparring.script.Action
import com.unboundapex.octalink.data.sparring.script.Scenario
import com.unboundapex.octalink.data.sparring.script.ScenarioKind

/** "어떤 키를 언제" — 엄지 키와 (3단계) 카메라 인식이 같은 형태로 넘긴다. 시각은 상황 시작 기준 ms. */
data class InputEvent(val action: Action, val atMs: Long, val source: Source = Source.TAP) {
    enum class Source { TAP, CAMERA }
}

enum class Verdict(val label: String, val success: Boolean, val hurt: Boolean) {
    PERFECT("퍼펙트", true, false),
    GOOD("좋아요", true, false),
    DODGED("피함", false, false),
    PARTIAL("조금 아까워요", false, false),
    HURT_LATE("늦었어요", false, true),
    HURT_WRONG("틀렸어요", false, true),
    HURT_EARLY("빨라요", false, true),
    RESISTED("잘 참았어요", true, false),
    FLINCHED("움찔했어요", false, false),
    MISSED("기회를 놓쳤어요", false, false),
}

data class ScenarioResult(
    val scenarioId: String,
    val verdict: Verdict,
    /** 가장 느린 방어(빈틈은 첫 공격 키)의 반응 시간. 속임·배우기는 null. */
    val reactionMs: Long?,
    val score: Int,
    val wasted: Int,
)

sealed interface JudgeEvent {
    data class Dodged(val hitIndex: Int, val reactionMs: Long) : JudgeEvent
    data class Hurt(val hitIndex: Int, val reason: Verdict) : JudgeEvent
    data class CounterLanded(val index: Int, val action: Action, val last: Boolean) : JudgeEvent
    data object CounterBlocked : JudgeEvent
    data object Flinched : JudgeEvent
    data object Resisted : JudgeEvent
    data object Missed : JudgeEvent
    data object Wasted : JudgeEvent
    data class Finished(val result: ScenarioResult) : JudgeEvent
}

/** 보통 속도 기준 시간(ms) — 속도 배수를 곱해 쓴다. 실기기에서 조정할 첫 값. */
object JudgeTiming {
    const val EARLY_MS = 250L
    const val GRACE_MS = 60L
    const val COUNTER_WINDOW_MS = 900L
    const val COUNTER_GAP_MS = 450L
    const val OPEN_WINDOW_MS = 700L
    const val PERFECT_MS = 350L
}

object Points {
    const val DODGE = 30
    const val COUNTER_HIT = 20
    const val RESIST = 30
    const val WASTED = -10
    const val STREAK_EVERY = 5
    const val STREAK_BONUS = 50
}

data class HitWindow(val tellMs: Long, val impactMs: Long)

/** 상황 하나의 판정표. 시각은 상황 시작(대기 포함) 기준 실제 ms — 속도 배수가 이미 반영돼 있다. */
data class JudgePlan(
    val scenarioId: String,
    val kind: ScenarioKind,
    val hits: List<HitWindow>,
    val openMs: Long?,
    val defenses: List<Action>,
    val counter: List<Action>,
    val scale: Float,
) {
    companion object {
        /** @param clipStartMs 상황 시작부터 상대 동작이 시작되기까지(대기 시간). */
        fun of(s: Scenario, clip: MotionClip, clipStartMs: Long, scale: Float) = JudgePlan(
            scenarioId = s.id,
            kind = s.kind,
            hits = clip.marks.hits.map {
                HitWindow(clipStartMs + (it.tellMs * scale).toLong(), clipStartMs + (it.impactMs * scale).toLong())
            },
            openMs = clip.marks.openMs?.let { clipStartMs + (it * scale).toLong() },
            defenses = s.defenses,
            counter = s.counter,
            scale = scale,
        )
    }
}
