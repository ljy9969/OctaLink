package com.unboundapex.octalink.data.sparring.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionAssetsTest {
    private val lib = TestClips.realLibrary()

    @Test fun allFilesParse() {
        assertEquals(emptyList<String>(), lib.errors)
    }

    @Test fun hasEveryClipTheDeckNeeds() {
        val need = setOf("guard", "jab", "cross", "lead_hook", "uppercut", "onetwo", "guard_drop", "jab_feint", "hit_react", "block")
        assertTrue("없는 동작: ${need - lib.ids}", lib.ids.containsAll(need))
    }

    @Test fun everyClipStartsAndEndsInGuard() {
        val guard = lib["guard"]!!.keys.first().pose
        for (id in lib.ids) {
            val c = lib[id]!!
            assertEquals("$id 시작", guard, c.keys.first().pose)
            assertEquals("$id 끝", guard, c.keys.last().pose)
        }
    }

    @Test fun punchesTravelTowardMe() {
        // 타격 순간 주먹은 가드 때보다 나에게 20cm 넘게 가깝다(속임 동작 제외).
        for (id in listOf("jab", "cross", "lead_hook", "uppercut", "onetwo")) {
            val c = lib[id]!!
            for (h in c.marks.hits) {
                val glove = if (h.hand == Hand.LEFT) Joint.L_GL else Joint.R_GL
                val atImpact = c.poseAt(h.impactMs.toFloat())[glove].z
                val atGuard = c.keys.first().pose[glove].z
                assertTrue("$id ${h.impactMs}ms: $atImpact vs $atGuard", atImpact > atGuard + 0.2f)
            }
        }
    }

    @Test fun openingAndFeintMarks() {
        assertEquals(250, lib["guard_drop"]!!.marks.openMs)
        assertEquals(1, lib["jab_feint"]!!.marks.hits.size)
        assertEquals(2, lib["onetwo"]!!.marks.hits.size)
    }
}
