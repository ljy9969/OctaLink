package com.unboundapex.octalink.data

import java.time.DayOfWeek

/**
 * 커리큘럼 수정(2026-12-23) — 운영진이 고친 요일별 반복표의 정리와 화면에 보여 줄 목록 고르기.
 * 저장은 `gyms/{gymId}/settings/curriculum`([com.unboundapex.octalink.data.repo.CurriculumRepository]),
 * 저장본이 없으면 앱 속 [weeklyCurriculum] 이 기본값.
 */

/** 커리큘럼 편집 요일 — 월~금 (토요일은 개인 수업이라 넣지 않음). */
val EDITABLE_CURRICULUM_DAYS: List<DayOfWeek> = listOf(
    DayOfWeek.MONDAY,
    DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY,
)

const val CURRICULUM_THEME_MAX = 30
const val CURRICULUM_TAG_MAX = 10
const val CURRICULUM_COACH_MAX = 20
const val CURRICULUM_DRILL_MAX = 40
const val CURRICULUM_DRILLS_MAX = 5

/** 편집 화면에서 눌러 채우는 자주 쓰는 분류. */
val CURRICULUM_TAG_SUGGESTIONS: List<String> = listOf("스트라이킹", "킥복싱", "그래플링", "MMA", "스파링")

/**
 * 저장 전 정리 — 월~금만·요일 순·요일당 하나, 앞뒤 공백 제거, 글자 수 자르기,
 * 빈 연습 항목 버리기, 연습 항목 최대 [CURRICULUM_DRILLS_MAX]개.
 */
fun normalizeCurriculum(days: List<CurriculumDay>): List<CurriculumDay> =
    days.filter { it.dayOfWeek in EDITABLE_CURRICULUM_DAYS }
        .distinctBy { it.dayOfWeek }
        .sortedBy { it.dayOfWeek }
        .map { d ->
            d.copy(
                theme = d.theme.trim().take(CURRICULUM_THEME_MAX),
                tag = d.tag.trim().take(CURRICULUM_TAG_MAX),
                coach = d.coach.trim().take(CURRICULUM_COACH_MAX),
                drills = d.drills.map { it.trim().take(CURRICULUM_DRILL_MAX) }
                    .filter { it.isNotEmpty() }
                    .take(CURRICULUM_DRILLS_MAX),
            )
        }

/** 회원 화면에 보여 줄 목록 — 저장본(없으면 앱 속 기본값)에서 주제 있는 요일만, 요일 순. */
fun visibleCurriculum(saved: List<CurriculumDay>?): List<CurriculumDay> =
    (saved ?: weeklyCurriculum).filter { it.theme.isNotBlank() }.sortedBy { it.dayOfWeek }

/** 편집 화면 시작값 — 월~금 다섯 칸을 모두 채운다(저장본에 없는 요일은 빈 칸). */
fun editableCurriculum(saved: List<CurriculumDay>?): List<CurriculumDay> {
    val byDay = (saved ?: weeklyCurriculum).associateBy { it.dayOfWeek }
    return EDITABLE_CURRICULUM_DAYS.map { d ->
        byDay[d] ?: CurriculumDay(dayOfWeek = d, theme = "", drills = emptyList(), coach = "", tag = "")
    }
}
