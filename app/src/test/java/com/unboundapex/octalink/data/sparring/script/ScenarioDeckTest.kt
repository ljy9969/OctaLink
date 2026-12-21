package com.unboundapex.octalink.data.sparring.script

import com.unboundapex.octalink.data.sparring.motion.TestClips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScenarioDeckTest {
    private val lib = TestClips.realLibrary()
    private val deck = ScenarioDeck.all

    @Test fun eightUniqueScenarios() {
        assertEquals(8, deck.size)
        assertEquals(8, deck.map { it.id }.toSet().size)
    }

    @Test fun everyScenarioMatchesItsMotion() {
        for (s in deck) {
            val clip = lib[s.clipId]
            assertNotNull("${s.id}: ${s.clipId} 동작 없음", clip)
            val hits = clip!!.marks.hits
            when (s.kind) {
                ScenarioKind.ATTACK -> {
                    assertEquals("${s.id}: 주먹 수와 방어 수", hits.size, s.defenses.size)
                    assertTrue(s.id, s.defenses.all { it.isDefense })
                }
                ScenarioKind.OPENING -> {
                    assertNotNull(s.id, clip.marks.openMs)
                    assertTrue(s.id, s.defenses.isEmpty() && s.counter.isNotEmpty())
                }
                ScenarioKind.FEINT -> {
                    assertEquals(s.id, 1, hits.size)
                    assertTrue(s.id, s.defenses.isEmpty() && s.counter.isEmpty())
                }
            }
            assertTrue("${s.id}: 반격은 공격 키만", s.counter.none { it.isDefense })
        }
    }

    @Test fun learnChoices_threeWithExactlyOneCorrect() {
        for (s in deck) {
            assertEquals(s.id, 3, s.choices.size)
            assertEquals(s.id, 1, s.choices.count { it.correct })
            assertTrue(s.id, s.choices.all { it.label.isNotBlank() && it.why.isNotBlank() })
        }
    }

    @Test fun answerChips() {
        val s = deck.first { it.id == "onetwo_slip_slip_hook" }
        assertEquals(listOf("→ 슬립", "← 슬립", "훅"), s.answerChips)
    }
}
