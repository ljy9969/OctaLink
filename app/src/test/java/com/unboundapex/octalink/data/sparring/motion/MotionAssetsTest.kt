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
        val feint = lib["jab_feint"]!!.marks
        assertEquals(1, feint.hits.size)
        assertTrue("속임은 손 거두는 시각이 주먹 표시 안에 있어야 함", feint.pullMs!! in feint.hits[0].tellMs..feint.hits[0].impactMs)
        assertEquals(2, lib["onetwo"]!!.marks.hits.size)
    }

    @Test fun feintHandTravelsLessThanHalfARealJab() {
        val feint = lib["jab_feint"]!!
        val jab = lib["jab"]!!
        val guardZ = feint.keys.first().pose[Joint.L_GL].z
        val feintReach = feint.keys.maxOf { it.pose[Joint.L_GL].z } - guardZ
        val jabReach = jab.poseAt(jab.marks.hits[0].impactMs.toFloat())[Joint.L_GL].z - guardZ
        assertTrue("속임 앞손 $feintReach vs 진짜 잽 $jabReach", feintReach < jabReach / 2)
    }

    @Test fun realJabAndFeintLookDifferentWhenLearnModePauses() {
        // 배우기 모드가 멈추는 순간(예비 동작의 80%)에 진짜 잽은 몸이 앞으로 들어오고(머리·앞 어깨 앞, 골반 낮음),
        // 속임은 몸은 그대로인 채 앞손만 나와 있어야 둘을 보고 가를 수 있다.
        val jab = lib["jab"]!!
        val feint = lib["jab_feint"]!!
        fun pauseAt(c: MotionClip) = c.marks.hits.first().let { it.tellMs + 0.8f * minOf(300, it.impactMs - it.tellMs) }
        val j = jab.poseAt(pauseAt(jab))
        val f = feint.poseAt(pauseAt(feint))
        assertTrue("머리: 잽 ${j[Joint.HEAD].z} 속임 ${f[Joint.HEAD].z}", j[Joint.HEAD].z > f[Joint.HEAD].z + 0.06f)
        assertTrue("앞 어깨: 잽 ${j[Joint.L_SH].z} 속임 ${f[Joint.L_SH].z}", j[Joint.L_SH].z > f[Joint.L_SH].z + 0.05f)
        assertTrue("골반: 잽 ${j[Joint.L_HIP].y} 속임 ${f[Joint.L_HIP].y}", j[Joint.L_HIP].y < f[Joint.L_HIP].y - 0.02f)
        assertTrue("앞손: 잽 ${j[Joint.L_GL].z} 속임 ${f[Joint.L_GL].z}", f[Joint.L_GL].z > j[Joint.L_GL].z + 0.15f)
    }
}
