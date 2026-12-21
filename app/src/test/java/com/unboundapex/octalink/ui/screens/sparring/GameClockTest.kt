package com.unboundapex.octalink.ui.screens.sparring

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 게임 시계 — 실제 시각에서 가로 전환 대기·멈춘 시간을 뺀다. 시각은 모두 실제 ms. */
class GameClockTest {
    /** 1000 에 시작해 1500 에 시계를 흘린 시계 — 게임 시각 = 실제 − 500. */
    private fun running() = GameClock().apply {
        restart(1000)
        begin(1500)
    }

    @Test fun waiting_freezesTime() {
        val c = GameClock()
        c.restart(1000)
        assertTrue(c.waiting)
        assertFalse(c.running)
        assertEquals(1000, c.now(1000))
        assertEquals(1000, c.now(1400))   // 가로 전환을 기다리는 동안 흐르지 않는다
    }

    @Test fun begin_startsFlowFromWhereItWaited() {
        val c = GameClock()
        c.restart(1000)
        assertTrue(c.begin(1500))         // 대기 중이었다 → 부른 쪽이 종을 울린다
        assertTrue(c.running)
        assertEquals(1000, c.now(1500))
        assertEquals(1200, c.now(1700))
    }

    @Test fun begin_twice_isSafe() {
        val c = running()
        assertFalse(c.begin(1600))        // 이미 흐르는 중 — 아무것도 안 하고 종도 안 울린다
        assertEquals(1200, c.now(1700))
    }

    @Test fun pauseResume_continuesWithoutJump() {
        val c = running()
        assertEquals(1500, c.now(2000))
        c.pause(2000)
        assertTrue(c.paused)
        assertFalse(c.running)
        assertEquals(1500, c.now(2700))   // 멈춘 동안 그대로
        c.resume(2700)
        assertFalse(c.paused)
        assertEquals(1500, c.now(2700))   // 이어 해도 튀지 않는다
        assertEquals(1600, c.now(2800))
    }

    @Test fun pauseWhileWaiting_thenResume() {
        val c = GameClock()
        c.restart(1000)
        c.pause(1300)                     // 대기를 풀고(게임 시간 그대로) 바로 멈춘다
        assertFalse(c.waiting)
        assertTrue(c.paused)
        assertEquals(1000, c.now(2000))
        c.resume(2000)
        assertTrue(c.running)
        assertEquals(1000, c.now(2000))
        assertEquals(1100, c.now(2100))
        assertFalse(c.begin(2100))        // 대기는 이미 풀렸다 — 종 없음
    }

    @Test fun pause_twice_isSafe() {
        val c = running()
        c.pause(2000)
        c.pause(2300)                     // 두 번째 멈춤은 무시(멈춘 시각이 바뀌지 않는다)
        c.resume(2500)
        assertEquals(1500, c.now(2500))
        c.resume(2600)                    // 멈춘 게 아니면 이어 하기도 무시
        assertEquals(1600, c.now(2600))
    }

    @Test fun restart_resetsEverything() {
        val c = running()
        c.pause(2000)
        c.restart(5000)
        assertFalse(c.paused)
        assertTrue(c.waiting)
        assertEquals(5000, c.now(5000))   // 쌓인 멈춤 시간도 지워진다
        assertEquals(5000, c.now(5300))
        c.begin(5300)
        assertEquals(5100, c.now(5400))
    }

    @Test fun stop_clearsPauseAndWaiting() {
        val c = GameClock()
        c.restart(1000)
        c.pause(1200)
        c.stop()
        assertFalse(c.paused)
        assertFalse(c.waiting)
        assertTrue(c.running)
    }
}
