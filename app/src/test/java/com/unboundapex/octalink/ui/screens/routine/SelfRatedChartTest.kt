package com.unboundapex.octalink.ui.screens.routine

import org.junit.Assert.assertEquals
import org.junit.Test

class SelfRatedChartTest {
    private val saved = mapOf("striking" to 0.5f, "grappling" to 0.25f)

    @Test
    fun `지금 고르는 값이 있으면 그 값을 그린다`() {
        val local = mapOf("striking" to 0.75f)
        assertEquals(local, selfRatedChartValues(local, saved))
    }

    @Test
    fun `화면에 다시 들어와 고른 값이 없으면 이번 주 루틴에 저장된 값을 그린다`() {
        assertEquals(saved, selfRatedChartValues(emptyMap(), saved))
    }

    @Test
    fun `둘 다 없으면 빈 값`() {
        assertEquals(emptyMap<String, Float>(), selfRatedChartValues(emptyMap(), null))
    }
}
