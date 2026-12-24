package com.unboundapex.octalink.data.repo.firestore

import com.unboundapex.octalink.data.CurriculumDay
import java.time.DayOfWeek

/** `gyms/{gymId}/settings/curriculum` 의 `days` 배열 → [CurriculumDay]. 모르는 요일·모양이 틀린 칸은 건너뜀. */
internal fun curriculumDaysFromFirestore(raw: Any?): List<CurriculumDay> =
    (raw as? List<*>).orEmpty().mapNotNull { item ->
        val m = item as? Map<*, *> ?: return@mapNotNull null
        val day = (m["dayOfWeek"] as? String)
            ?.let { name -> runCatching { DayOfWeek.valueOf(name) }.getOrNull() }
            ?: return@mapNotNull null
        CurriculumDay(
            dayOfWeek = day,
            theme = m["theme"] as? String ?: "",
            drills = (m["drills"] as? List<*>).orEmpty().filterIsInstance<String>(),
            coach = m["coach"] as? String ?: "",
            tag = m["tag"] as? String ?: "",
        )
    }

/** [CurriculumDay] → `days` 배열 원소. */
internal fun curriculumDaysToFirestore(days: List<CurriculumDay>): List<Map<String, Any>> =
    days.map {
        mapOf(
            "dayOfWeek" to it.dayOfWeek.name,
            "theme" to it.theme,
            "tag" to it.tag,
            "coach" to it.coach,
            "drills" to it.drills,
        )
    }
