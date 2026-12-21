package com.unboundapex.octalink.ui.screens.sparring

import com.unboundapex.octalink.data.sparring.script.Action
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PadLayoutTest {
    @Test fun everyActionHasExactlyOneKey() {
        val all = PadLayout.defense + PadLayout.attack
        assertEquals(Action.entries.size, all.size)
        assertEquals(Action.entries.toSet(), all.map { it.action }.toSet())
    }

    @Test fun leftPadDefends_rightPadAttacks() {
        assertTrue(PadLayout.defense.all { it.action.isDefense })
        assertTrue(PadLayout.attack.none { it.action.isDefense })
        assertTrue((PadLayout.defense + PadLayout.attack).all { it.fx in 0f..1f && it.fy in 0f..1f })
    }
}
