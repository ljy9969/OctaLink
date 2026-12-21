package com.unboundapex.octalink.ui.screens.sparring

import com.unboundapex.octalink.data.sparring.motion.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SparringCameraTest {
    private val cam = SparringCamera(focalPx = 260f, cx = 400f, cy = 130f)

    @Test fun eyeLevelCenterLandsOnCenter() {
        val p = cam.project(Vec3(0f, 1.45f, 0f))
        assertEquals(400f, p.x, 1e-3f)
        assertEquals(130f, p.y, 1e-3f)
        assertEquals(100f, p.scale, 1e-3f)   // 260 / 2.6
    }

    @Test fun closerLooksBigger() {
        assertTrue(cam.project(Vec3(0f, 1.45f, 0.9f)).scale > cam.project(Vec3(0f, 1.45f, 0f)).scale)
    }

    @Test fun rightAndDownMapToScreen() {
        val p = cam.project(Vec3(0.26f, 0.45f, 0f))
        assertEquals(426f, p.x, 1e-3f)
        assertEquals(230f, p.y, 1e-3f)
    }

    @Test fun neverDividesByZero() {
        assertTrue(cam.project(Vec3(0f, 0f, 2.6f)).scale.isFinite())
    }
}
