package com.unboundapex.octalink.data.repo.firestore

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SelfRatedSkillsMappingTest {
    @Test
    fun `서버가 저장한 자가 점수를 Float 로 읽고 모르는 키는 버린다`() {
        val raw = mapOf<String, Any?>(
            "striking" to 0.5,
            "grappling" to 0.25,
            "technique" to 0.25,
            "speed" to 1L,
            "unknown" to 0.75,
            "mental" to "높음",
        )
        assertEquals(
            mapOf("striking" to 0.5f, "grappling" to 0.25f, "technique" to 0.25f, "speed" to 1f),
            selfRatedSkillsFromFirestore(raw),
        )
    }

    @Test
    fun `값은 0에서 1 사이로 자른다`() {
        assertEquals(
            mapOf("striking" to 1f, "stamina" to 0f),
            selfRatedSkillsFromFirestore(mapOf("striking" to 3.0, "stamina" to -1.0)),
        )
    }

    @Test
    fun `없거나 비었거나 맵이 아니면 null`() {
        assertNull(selfRatedSkillsFromFirestore(null))
        assertNull(selfRatedSkillsFromFirestore(emptyMap<String, Any?>()))
        assertNull(selfRatedSkillsFromFirestore("striking"))
        assertNull(selfRatedSkillsFromFirestore(mapOf("unknown" to 0.5)))
    }
}
