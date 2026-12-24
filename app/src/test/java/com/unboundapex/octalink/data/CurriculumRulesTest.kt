package com.unboundapex.octalink.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** 커리큘럼 수정 — 저장 전 정리와 화면에 보여 줄 목록 고르기 (2026-12-23). */
class CurriculumRulesTest {
    private fun day(
        d: DayOfWeek,
        theme: String = "주제",
        drills: List<String> = listOf("a"),
        coach: String = "코치",
        tag: String = "MMA",
    ) = CurriculumDay(d, theme, drills, coach, tag)

    @Test
    fun normalize_trimsCutsAndDropsBlankDrills() {
        val r = normalizeCurriculum(
            listOf(
                day(
                    DayOfWeek.MONDAY,
                    theme = "  " + "가".repeat(40) + " ",
                    drills = listOf(" 1 ", "", "  ", "2", "3", "4", "5", "6"),
                    coach = " 박 ",
                    tag = "스트라이킹스트라이킹!",
                ),
            ),
        )
        val m = r.single()
        assertEquals(30, m.theme.length)
        assertEquals(listOf("1", "2", "3", "4", "5"), m.drills)
        assertEquals("박", m.coach)
        assertEquals(10, m.tag.length)
    }

    @Test
    fun normalize_keepsWeekdaysOnlyInOrder() {
        val r = normalizeCurriculum(
            listOf(
                day(DayOfWeek.SATURDAY),
                day(DayOfWeek.FRIDAY),
                day(DayOfWeek.MONDAY),
                day(DayOfWeek.MONDAY, theme = "중복"),
            ),
        )
        assertEquals(listOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), r.map { it.dayOfWeek })
        assertEquals("주제", r.first().theme)
    }

    @Test
    fun visible_usesBundledWhenNothingSaved_andHidesBlankTheme() {
        assertEquals(weeklyCurriculum.map { it.dayOfWeek }, visibleCurriculum(null).map { it.dayOfWeek })
        val saved = listOf(
            day(DayOfWeek.WEDNESDAY),
            day(DayOfWeek.MONDAY, theme = " "),
            day(DayOfWeek.TUESDAY),
        )
        assertEquals(
            listOf(DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY),
            visibleCurriculum(saved).map { it.dayOfWeek },
        )
    }

    @Test
    fun editable_alwaysFiveWeekdays() {
        val e = editableCurriculum(listOf(day(DayOfWeek.TUESDAY, theme = "화")))
        assertEquals(EDITABLE_CURRICULUM_DAYS, e.map { it.dayOfWeek })
        assertEquals("화", e[1].theme)
        assertEquals("", e[0].theme)
        assertEquals(weeklyCurriculum.first().theme, editableCurriculum(null).first().theme)
    }

    @Test
    fun today_matchesWeekday() {
        val days = listOf(day(DayOfWeek.MONDAY, theme = "월"))
        assertEquals("월", curriculumForToday(days, LocalDate.of(2026, 12, 21))?.theme) // 월요일
        assertNull(curriculumForToday(days, LocalDate.of(2026, 12, 22)))
    }
}
