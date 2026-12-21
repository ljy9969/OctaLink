package com.unboundapex.octalink.data.sparring.play

import com.unboundapex.octalink.data.sparring.judge.Points
import com.unboundapex.octalink.data.sparring.judge.ScenarioResult

data class ScenarioStat(
    val scenarioId: String,
    val tries: Int,
    val successes: Int,
    val reactionSumMs: Long,
    val reactionCount: Int,
) {
    val successRate: Float get() = if (tries == 0) 0f else successes.toFloat() / tries
    val avgReactionMs: Long? get() = if (reactionCount == 0) null else reactionSumMs / reactionCount
}

data class RoundSummary(
    val score: Int,
    val tries: Int,
    val successes: Int,
    val hurt: Int,
    val avgReactionMs: Long?,
    val stats: List<ScenarioStat>,
) {
    /** 한 번 이상 해 본 상황 중 성공률이 가장 낮은 것(같으면 먼저 나온 것). */
    val weakestId: String? get() = stats.filter { it.tries > 0 }.minByOrNull { it.successRate }?.scenarioId
}

/** 한 라운드(또는 배우기 한 바퀴)의 누적 — 점수·연속·보조 표시·상황별 통계. */
class SessionTally {
    var score = 0
        private set
    var streak = 0
        private set
    var tries = 0
        private set
    var successes = 0
        private set
    var hurt = 0
        private set

    private val stats = linkedMapOf<String, ScenarioStat>()
    private val assistRun = mutableMapOf<String, Int>()

    /** 연습 보조 표시 — 같은 상황을 3번 연속 성공하면 끈다. 한 번 틀리면 다시 켠다. */
    fun showAssist(scenarioId: String): Boolean = (assistRun[scenarioId] ?: 0) < 3

    /** 결과 하나를 더하고, 이번에 받은 연속 보너스 점수를 돌려준다. */
    fun add(r: ScenarioResult): Int {
        tries++
        score += r.score
        if (r.verdict.hurt) hurt++
        var bonus = 0
        if (r.verdict.success) {
            successes++
            streak++
            if (streak % Points.STREAK_EVERY == 0) {
                bonus = Points.STREAK_BONUS
                score += bonus
            }
            assistRun[r.scenarioId] = (assistRun[r.scenarioId] ?: 0) + 1
        } else {
            streak = 0
            assistRun[r.scenarioId] = 0
        }
        val s = stats[r.scenarioId] ?: ScenarioStat(r.scenarioId, 0, 0, 0, 0)
        stats[r.scenarioId] = s.copy(
            tries = s.tries + 1,
            successes = s.successes + if (r.verdict.success) 1 else 0,
            reactionSumMs = s.reactionSumMs + (r.reactionMs ?: 0),
            reactionCount = s.reactionCount + if (r.reactionMs != null) 1 else 0,
        )
        return bonus
    }

    fun summary(): RoundSummary {
        val all = stats.values.toList()
        val n = all.sumOf { it.reactionCount }
        return RoundSummary(score, tries, successes, hurt, if (n == 0) null else all.sumOf { it.reactionSumMs } / n, all)
    }
}
