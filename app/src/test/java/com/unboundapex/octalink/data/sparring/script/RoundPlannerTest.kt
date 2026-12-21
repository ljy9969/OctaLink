package com.unboundapex.octalink.data.sparring.script

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RoundPlannerTest {
    private fun sc(id: String) = Scenario(id, id, "", ScenarioKind.FEINT, "jab_feint", emptyList(), emptyList(), emptyList())

    @Test fun sameSeed_sameOrder() {
        val deck = listOf(sc("a"), sc("b"), sc("c"))
        val x = RoundPlanner(deck, Random(7))
        val y = RoundPlanner(deck, Random(7))
        assertEquals(List(20) { x.next().id }, List(20) { y.next().id })
    }

    @Test fun neverSameTwiceInARow() {
        val p = RoundPlanner(listOf(sc("a"), sc("b")), Random(1))
        val seq = List(50) { p.next().id }
        assertTrue(seq.zipWithNext().none { (a, b) -> a == b })
    }

    @Test fun singleScenarioRepeats() {
        val p = RoundPlanner(listOf(sc("a")), Random(1))
        assertEquals(listOf("a", "a", "a"), List(3) { p.next().id })
    }

    @Test fun weakScenarioComesMoreOften() {
        val p = RoundPlanner(listOf(sc("a"), sc("b"), sc("c")), Random(3))
        repeat(5) { p.record("a", false); p.record("b", true); p.record("c", true) }
        assertEquals(3.0, p.weight("a"), 1e-9)
        assertEquals(1.0, p.weight("b"), 1e-9)
        val counts = List(3000) { p.next().id }.groupingBy { it }.eachCount()
        // 연속 금지 때문에 이론값은 a:b = 1.5:1 — 여유를 두고 1.3 배 넘게.
        assertTrue("$counts", counts.getValue("a") > counts.getValue("b") * 1.3)
    }
}
