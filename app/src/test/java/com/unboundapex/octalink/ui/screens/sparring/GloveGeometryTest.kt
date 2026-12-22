package com.unboundapex.octalink.ui.screens.sparring

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

/** 화면 장갑 방향 — 손목(커프)은 팔꿈치 쪽, 엄지는 몸 가운데 쪽, 팔이 나를 향하면 손목이 짧아진다. */
class GloveGeometryTest {
    private val g = Offset(100f, 100f)

    @Test fun cuffPointsTowardElbow() {
        // 모양의 기본 아래(0, 1) 방향을 팔꿈치 쪽으로 돌리는 각도(화면 시계 방향 +)
        assertEquals(0f, glovePose(g, Offset(100f, 200f), Offset(0f, 0f), 100f).angleDeg, 1e-3f)    // 팔꿈치가 아래
        assertEquals(-90f, glovePose(g, Offset(200f, 100f), Offset(0f, 0f), 100f).angleDeg, 1e-3f)  // 오른쪽
        assertEquals(90f, glovePose(g, Offset(0f, 100f), Offset(0f, 0f), 100f).angleDeg, 1e-3f)     // 왼쪽
    }

    @Test fun elbowHiddenBehindGlove_keepsCuffDown() {
        assertEquals(0f, glovePose(g, g, Offset(0f, 0f), 100f).angleDeg, 1e-3f)
    }

    @Test fun thumbFacesBodyCenter() {
        val elbowBelow = Offset(100f, 200f)
        assertEquals(-1f, glovePose(g, elbowBelow, Offset(50f, 100f), 100f).thumbSign)   // 몸 가운데가 왼쪽
        assertEquals(1f, glovePose(g, elbowBelow, Offset(150f, 100f), 100f).thumbSign)   // 오른쪽
        // 손목이 오른쪽을 향하면 모양의 +x 는 화면 위쪽 — 가운데가 위에 있으면 +1
        assertEquals(1f, glovePose(g, Offset(200f, 100f), Offset(100f, 20f), 100f).thumbSign)
    }

    @Test fun cuffShortensWhenForearmPointsAtMe() {
        assertEquals(1f, glovePose(g, Offset(100f, 200f), Offset(0f, 0f), 100f).cuff, 1e-4f)
        assertEquals(0.3f, glovePose(g, Offset(100f, 130f), Offset(0f, 0f), 100f).cuff, 1e-4f)
        assertEquals(0.25f, glovePose(g, Offset(100f, 105f), Offset(0f, 0f), 100f).cuff, 1e-4f)   // 너무 짧아지진 않게
        assertEquals(1f, glovePose(g, Offset(100f, 400f), Offset(0f, 0f), 100f).cuff, 1e-4f)
    }
}
