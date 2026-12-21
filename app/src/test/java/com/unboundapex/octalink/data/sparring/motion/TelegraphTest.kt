package com.unboundapex.octalink.data.sparring.motion

import org.junit.Assert.assertEquals
import org.junit.Test

/** 여러 주먹 동작의 예비 동작 빛 — 다음 주먹 경고가 앞 주먹의 사라지는 빛에 가리지 않아야 한다. */
class TelegraphTest {
    // onetwo: 왼손 tell 0 / 타격 520(사라짐 520~670), 오른손 tell 600 / 타격 820 → 경사 min(300, 220) = 220
    private val onetwo = TestClips.realLibrary()["onetwo"]!!

    @Test fun secondPunchGlowStartsAtItsTell() {
        assertEquals(0f to Hand.RIGHT, onetwo.telegraph(600f))
        val (glow, hand) = onetwo.telegraph(610f)
        assertEquals(Hand.RIGHT, hand)
        assertEquals(10f / 220f, glow, 1e-4f)   // 시작값부터 차오른다
    }

    @Test fun fadeStillShownBetweenPunches() {
        val (glow, hand) = onetwo.telegraph(560f)   // 첫 주먹 타격 뒤, 둘째 주먹 예비 동작 전
        assertEquals(Hand.LEFT, hand)
        assertEquals(1f - 40f / 150f, glow, 1e-4f)
        assertEquals(Hand.RIGHT, onetwo.telegraph(900f).second)   // 둘째 주먹이 사라지는 중
    }
}
