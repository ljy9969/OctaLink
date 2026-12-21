package com.unboundapex.octalink.ui.screens.sparring

/**
 * 게임 시계 — 실제 시각(real, ms)에서 멈춘 시간과 시작 직후 가로 전환을 기다린 시간을 뺀 시각.
 * 안드로이드 의존 없는 순수 코드. 모든 함수는 실제 시각을 받는다.
 */
class GameClock {
    private var pausedTotal = 0L
    private var pausedAt: Long? = null
    /** 시작 직후 가로 전환을 기다리는 동안의 시작 시각(null = 기다리지 않음). 이 동안 게임 시계는 멈춘다. */
    private var waitingSince: Long? = null

    val paused: Boolean get() = pausedAt != null
    val waiting: Boolean get() = waitingSince != null

    /** 게임 시간이 흐르는 중인지(멈춤·대기 아님) — 판정·키 입력은 이때만. */
    val running: Boolean get() = pausedAt == null && waitingSince == null

    /** 새 라운드 — 쌓인 멈춤 시간을 지우고 가로 전환 대기부터. */
    fun restart(real: Long) {
        pausedTotal = 0
        pausedAt = null
        waitingSince = real
    }

    fun now(real: Long): Long =
        real - pausedTotal - (pausedAt?.let { real - it } ?: 0L) - (waitingSince?.let { real - it } ?: 0L)

    /** 대기를 끝내고 시계를 흘린다. 대기 중이었을 때만 true(부른 쪽이 종을 울린다), 아니면 아무것도 안 한다. */
    fun begin(real: Long): Boolean {
        val w = waitingSince ?: return false
        pausedTotal += real - w
        waitingSince = null
        return true
    }

    /** 멈춘다. 이미 멈췄으면 무시. 대기 중이면 대기를 풀고(게임 시간은 그대로) 바로 멈춘다. */
    fun pause(real: Long) {
        if (pausedAt != null) return
        waitingSince?.let { pausedTotal += real - it }
        waitingSince = null
        pausedAt = real
    }

    /** 이어 한다. 멈춘 게 아니면 무시. */
    fun resume(real: Long) {
        pausedAt?.let { pausedTotal += real - it }
        pausedAt = null
    }

    /** 그만두기 — 멈춤·대기를 푼다(다음 [restart] 까지 쓰지 않는다). */
    fun stop() {
        pausedAt = null
        waitingSince = null
    }
}
