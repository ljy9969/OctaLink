package com.unboundapex.octalink.data.sparring.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionJsonTest {
    @Test fun parsesClip() {
        val c = MotionJson.parse(TestClips.json())
        assertEquals("jab", c.id)
        assertEquals(200, c.durationMs)
        assertEquals(listOf(HitMark(0, 100, Hand.LEFT)), c.marks.hits)
        assertNull(c.marks.openMs)
        assertEquals(2f, c.keys[1].pose[Joint.L_GL].x, 0f)
    }

    @Test fun parsesOpenMarkAndRightHand() {
        val c = MotionJson.parse(TestClips.json(hits = """[{"tell":0,"impact":100,"hand":"r"}]""", extraMarks = ""","open":50"""))
        assertEquals(50, c.marks.openMs)
        assertEquals(Hand.RIGHT, c.marks.hits[0].hand)
    }

    @Test fun parsesPullMark() {
        assertNull(MotionJson.parse(TestClips.json()).marks.pullMs)
        assertEquals(60, MotionJson.parse(TestClips.json(extraMarks = ""","pull":60""")).marks.pullMs)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsPullOutsideItsPunch() {
        MotionJson.parse(TestClips.json(extraMarks = ""","pull":150"""))   // 주먹 표시 [0, 100] 밖
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsWrongJointOrder() {
        MotionJson.parse(TestClips.json().replace("\"head\",\"neck\"", "\"neck\",\"head\""))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsImpactBeyondClip() {
        MotionJson.parse(TestClips.json(hits = """[{"tell":0,"impact":500,"hand":"l"}]"""))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnknownHand() {
        MotionJson.parse(TestClips.json(hits = """[{"tell":0,"impact":100,"hand":"x"}]"""))
    }

    @Test fun library_keepsGoodFiles_andReportsBadOnes() {
        val lib = MotionLibrary.fromTexts(listOf("jab.json" to TestClips.json("jab"), "bad.json" to "{nope"))
        assertNotNull(lib["jab"])
        assertEquals(setOf("jab"), lib.ids)
        assertEquals(1, lib.errors.size)
        assertTrue(lib.errors[0].startsWith("bad.json"))
    }

    @Test fun telegraph_rampsBeforeImpact_andFadesAfter() {
        val c = MotionJson.parse(TestClips.json(hits = """[{"tell":0,"impact":200,"hand":"l"}]"""))
        assertEquals(0f to null, c.telegraph(-1f))
        assertEquals(0.5f, c.telegraph(100f).first, 1e-4f)   // 경사 = min(300, 200) = 200
        assertEquals(Hand.LEFT, c.telegraph(100f).second)
        assertEquals(1f, c.telegraph(200f).first, 1e-4f)
        assertEquals(0.5f, c.telegraph(275f).first, 1e-4f)   // 타격 뒤 150ms 동안 사라짐
        assertEquals(0f to null, c.telegraph(400f))
    }
}
