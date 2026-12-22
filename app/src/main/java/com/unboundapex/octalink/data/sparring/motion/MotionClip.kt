package com.unboundapex.octalink.data.sparring.motion

/** 상대가 주먹을 내는 손(상대 기준). */
enum class Hand { LEFT, RIGHT }

/**
 * 상대 주먹 하나의 시각(동작 시작 기준 ms).
 * 속임 동작은 주먹이 실제로 나오지 않으며, [impactMs] 는 "나왔다면 닿았을 시각"(판정 시간의 끝을 정하는 데 쓴다).
 */
data class HitMark(val tellMs: Int, val impactMs: Int, val hand: Hand)

/**
 * @param openMs 빈틈(가드 내림)이 시작되는 시각 — 빈틈 동작에만 있다.
 * @param pullMs 속임 동작에서 손을 거두는 시각 — 이때부터 경고 빛이 사라진다(진짜 주먹과 다르게 보이도록). 속임 동작에만 있다.
 */
data class MotionMarks(val hits: List<HitMark>, val openMs: Int?, val endMs: Int, val pullMs: Int? = null)

data class MotionKey(val tMs: Int, val pose: Pose)

/**
 * 상대 동작 하나 — 키 자세와 시각. 손으로 만든 것과 Mixamo 에서 뽑은 것이 같은 형식이다.
 * 모든 동작은 가드 자세로 시작하고 끝난다(동작끼리 이어 붙여도 튀지 않게).
 */
data class MotionClip(val id: String, val keys: List<MotionKey>, val marks: MotionMarks) {
    init {
        require(keys.isNotEmpty()) { "$id: 키 자세가 없습니다" }
        require(keys.first().tMs == 0) { "$id: 첫 키 자세는 0ms 여야 합니다" }
        require(keys.zipWithNext().all { (a, b) -> a.tMs < b.tMs }) { "$id: 키 자세 시각은 계속 늘어나야 합니다" }
    }

    val durationMs: Int get() = keys.last().tMs

    /** 시각 [tMs] 의 자세 — 키 자세 사이를 부드럽게(smoothstep) 잇는다. 범위 밖이면 처음·마지막 자세. */
    fun poseAt(tMs: Float): Pose {
        if (tMs <= 0f) return keys.first().pose
        if (tMs >= durationMs) return keys.last().pose
        val i = keys.indexOfLast { it.tMs <= tMs }
        val a = keys[i]
        val b = keys[i + 1]
        val u = (tMs - a.tMs) / (b.tMs - a.tMs)
        return a.pose.blend(b.pose, u * u * (3f - 2f * u))
    }
}
