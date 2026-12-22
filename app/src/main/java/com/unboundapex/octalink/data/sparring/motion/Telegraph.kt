package com.unboundapex.octalink.data.sparring.motion

private const val FADE_MS = 150f

/**
 * 예비 동작 경고 빛(0~1)과 그 손. 예비 동작 시작부터 최대 300ms 동안 차오르고, 타격 순간까지 유지,
 * 타격 뒤 150ms 동안 사라진다. 시각은 동작 시간(속도 배수 적용 전) ms.
 * 여러 주먹 동작에서는 [tell, impact] 안에 든 주먹이 앞 주먹의 사라지는 빛보다 먼저다(다음 경고가 늦게 켜지지 않게).
 * 속임 동작은 손을 거두는 시각([MotionMarks.pullMs])부터 그때의 빛에서 150ms 동안 사라진다.
 */
fun MotionClip.telegraph(tMs: Float): Pair<Float, Hand?> {
    val pull = marks.pullMs
    if (pull != null && tMs > pull) {
        val (peak, hand) = punchGlow(pull.toFloat())
        val g = peak * (1f - (tMs - pull) / FADE_MS)
        return if (g > 0f) g to hand else 0f to null
    }
    return punchGlow(tMs)
}

private fun MotionClip.punchGlow(tMs: Float): Pair<Float, Hand?> {
    for (h in marks.hits) {
        val ramp = minOf(300, h.impactMs - h.tellMs).coerceAtLeast(1)
        if (tMs >= h.tellMs && tMs <= h.impactMs) return ((tMs - h.tellMs) / ramp).coerceIn(0f, 1f) to h.hand
    }
    for (h in marks.hits) {
        if (tMs > h.impactMs && tMs <= h.impactMs + FADE_MS) return (1f - (tMs - h.impactMs) / FADE_MS) to h.hand
    }
    return 0f to null
}
