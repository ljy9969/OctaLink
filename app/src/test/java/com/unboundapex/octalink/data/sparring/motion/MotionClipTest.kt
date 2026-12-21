package com.unboundapex.octalink.data.sparring.motion

import org.junit.Assert.assertEquals
import org.junit.Test

class MotionClipTest {
    private fun pose(x: Float) = Pose(List(14) { Vec3(x, 0f, 0f) })
    private val clip = MotionClip(
        "t",
        listOf(MotionKey(0, pose(0f)), MotionKey(100, pose(1f)), MotionKey(300, pose(3f))),
        MotionMarks(listOf(HitMark(0, 100, Hand.LEFT)), null, 300),
    )

    @Test fun atKeyTime_returnsKeyPose() {
        assertEquals(pose(1f), clip.poseAt(100f))
    }

    @Test fun betweenKeys_usesSmoothstep() {
        assertEquals(0.5f, clip.poseAt(50f)[Joint.HEAD].x, 1e-4f)      // u=0.5 → 0.5
        assertEquals(0.15625f, clip.poseAt(25f)[Joint.HEAD].x, 1e-4f)  // u=0.25 → 0.15625
        assertEquals(2f, clip.poseAt(200f)[Joint.R_AN].x, 1e-4f)       // 1 + 2×0.5
    }

    @Test fun outsideRange_clamps() {
        assertEquals(pose(0f), clip.poseAt(-5f))
        assertEquals(pose(3f), clip.poseAt(999f))
        assertEquals(300, clip.durationMs)
    }

    @Test(expected = IllegalArgumentException::class)
    fun keyTimesMustIncrease() {
        MotionClip("x", listOf(MotionKey(0, pose(0f)), MotionKey(0, pose(1f))), MotionMarks(emptyList(), null, 0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun poseNeedsFourteenJoints() {
        Pose(List(13) { Vec3(0f, 0f, 0f) })
    }
}
