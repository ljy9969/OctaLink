package com.unboundapex.octalink.ui.screens.sparring

import com.unboundapex.octalink.data.sparring.judge.JudgeEvent
import com.unboundapex.octalink.data.sparring.judge.Points
import com.unboundapex.octalink.data.sparring.judge.ScenarioResult
import com.unboundapex.octalink.data.sparring.judge.Verdict
import com.unboundapex.octalink.data.sparring.script.Action
import java.util.Locale

enum class Sfx { HURT, WHOOSH, HIT, BLOCK, TICK, BELL }
enum class Haptic { HURT, DODGE, HIT, PERFECT, ROUND_END }

/** 그래픽 효과와 길이(ms). HURT = 흔들림 + 붉은 가장자리, PASS = 스쳐 가는 잔상, SPARK = 불꽃, BOUNCE = 가드에 튕김. */
enum class Visual(val durationMs: Long) { HURT(250), PASS(220), SPARK(180), SPARK_BIG(280), BOUNCE(200) }

enum class Tone { GOOD, BAD, NEUTRAL }

data class Feedback(
    val sfx: Sfx? = null,
    val rate: Float = 1f,
    val haptic: Haptic? = null,
    val visual: Visual? = null,
    val text: String? = null,
    val sub: String? = null,
    val tone: Tone = Tone.NEUTRAL,
)

data class ActiveEffect(val visual: Visual, val startMs: Long) {
    fun progress(now: Long): Float = ((now - startMs).toFloat() / visual.durationMs).coerceIn(0f, 1f)
}

/** 판정 → 소리·진동·그래픽·글자(설계 문서 5장 표). null = 아무것도 안 함. */
object FeedbackMap {
    /** @param noCounter 그 상황에 반격이 없는지(어퍼 → 가드 등) — 퍼펙트여도 때린 효과를 내지 않는다. */
    fun of(e: JudgeEvent, noCounter: Boolean = false): Feedback? = when (e) {
        is JudgeEvent.Dodged -> Feedback(Sfx.WHOOSH, 1f, Haptic.DODGE, Visual.PASS, "피함", if (e.reactionMs > 0) "반응 ${seconds(e.reactionMs)}" else null, Tone.GOOD)
        is JudgeEvent.Hurt -> Feedback(Sfx.HURT, 1f, Haptic.HURT, Visual.HURT, "맞았어요", e.reason.label, Tone.BAD)
        is JudgeEvent.CounterLanded -> Feedback(Sfx.HIT, pitch(e.action), Haptic.HIT, Visual.SPARK)
        JudgeEvent.CounterBlocked -> Feedback(Sfx.BLOCK, 1f, null, Visual.BOUNCE, "막혔어요", null, Tone.NEUTRAL)
        JudgeEvent.Flinched -> Feedback(Sfx.TICK, 1f, null, null, Verdict.FLINCHED.label, null, Tone.BAD)
        JudgeEvent.Resisted -> Feedback(text = Verdict.RESISTED.label, tone = Tone.GOOD)
        JudgeEvent.Missed -> Feedback(text = Verdict.MISSED.label, tone = Tone.NEUTRAL)
        // Points.WASTED(-10)를 빼기 기호(−)로 보여 준다
        JudgeEvent.Wasted -> Feedback(sfx = Sfx.TICK, text = "헛손질", sub = "−${-Points.WASTED}점", tone = Tone.BAD)
        is JudgeEvent.Finished -> when (e.result.verdict) {
            Verdict.PERFECT -> if (noCounter) {
                Feedback(haptic = Haptic.PERFECT, text = "퍼펙트", sub = resultSub(e.result), tone = Tone.GOOD)
            } else {
                Feedback(Sfx.HIT, 0.85f, Haptic.PERFECT, Visual.SPARK_BIG, "퍼펙트", resultSub(e.result), Tone.GOOD)
            }
            Verdict.GOOD -> Feedback(text = "좋아요", sub = resultSub(e.result), tone = Tone.GOOD)
            Verdict.DODGED -> Feedback(text = "반격을 놓쳤어요", tone = Tone.NEUTRAL)
            Verdict.PARTIAL -> Feedback(text = Verdict.PARTIAL.label, sub = resultSub(e.result), tone = Tone.NEUTRAL)
            else -> null
        }
    }

    /** 같은 판정 묶음에서 앞 이벤트가 이미 글자를 띄웠다면, 이 이벤트의 글자(놓침·아까움)로 덮지 않는다. 성공 끝 글자는 덮어도 된다. */
    fun keepsEarlierBanner(e: JudgeEvent, earlierBannerShown: Boolean): Boolean =
        earlierBannerShown && e is JudgeEvent.Finished &&
            (e.result.verdict == Verdict.DODGED || e.result.verdict == Verdict.PARTIAL)

    /** 반격 효과음 높낮이 — 펀치마다 조금씩 다르게. */
    fun pitch(a: Action): Float = when (a) {
        Action.JAB -> 1.25f
        Action.CROSS -> 1f
        Action.HOOK -> 0.9f
        Action.UPPERCUT -> 1.1f
        else -> 1f
    }

    private fun seconds(ms: Long) = String.format(Locale.ROOT, "%.2f초", ms / 1000f)

    /** 성공 판정 밑 작은 글씨 — "+75점 · 반응 0.29초"(점수 떠오름). */
    private fun resultSub(r: ScenarioResult) =
        listOfNotNull("+${r.score}점", r.reactionMs?.let { "반응 ${seconds(it)}" }).joinToString(" · ")
}

/**
 * "'…'이에요/예요"의 조사 — 마지막 글자가 받침 있는 한글 음절이면 "이에요", 받침이 없으면 "예요".
 * 한글로 끝나지 않으면 "이에요".
 */
internal fun ieyo(word: String): String {
    val c = word.trimEnd().lastOrNull() ?: return "이에요"
    if (c !in '가'..'힣') return "이에요"
    return if ((c - '가') % 28 == 0) "예요" else "이에요"
}
