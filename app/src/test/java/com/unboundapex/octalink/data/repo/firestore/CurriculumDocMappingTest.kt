package com.unboundapex.octalink.data.repo.firestore

import com.unboundapex.octalink.data.CurriculumDay
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek

/** `gyms/{gymId}/settings/curriculum` 문서 ↔ [CurriculumDay] 변환. */
class CurriculumDocMappingTest {
    @Test
    fun roundTrip() {
        val days = listOf(CurriculumDay(DayOfWeek.MONDAY, "잽", listOf("1-2", "패드"), "코치 박", "스트라이킹"))
        assertEquals(days, curriculumDaysFromFirestore(curriculumDaysToFirestore(days)))
    }

    @Test
    fun skipsUnknownDays_defaultsMissingFields() {
        val raw = listOf(
            mapOf("dayOfWeek" to "FUNDAY", "theme" to "x"),
            mapOf("theme" to "요일 없음"),
            mapOf("dayOfWeek" to "TUESDAY", "drills" to listOf("a", 3, null)),
            "문자열",
        )
        assertEquals(
            listOf(CurriculumDay(DayOfWeek.TUESDAY, "", listOf("a"), "", "")),
            curriculumDaysFromFirestore(raw),
        )
        assertEquals(emptyList<CurriculumDay>(), curriculumDaysFromFirestore(null))
    }
}
