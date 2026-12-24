package com.unboundapex.octalink.data.repo

import com.unboundapex.octalink.data.CurriculumDay
import kotlinx.coroutines.flow.Flow
import java.time.Instant

/** 운영진이 저장한 커리큘럼. */
data class SavedCurriculum(val days: List<CurriculumDay>, val updatedAt: Instant?)

/**
 * 체육관 커리큘럼(요일별 반복표) 저장소 — `gyms/{gymId}/settings/curriculum` 문서 하나.
 * 읽기: 같은 체육관 APPROVED / 쓰기: 같은 체육관 운영진 (기존 settings 규칙).
 */
interface CurriculumRepository {
    /** 실시간 구독. 문서 없음·체육관 없음·읽기 실패면 null (화면은 앱 속 기본값을 씀). */
    fun observe(): Flow<SavedCurriculum?>

    /** 덮어쓰기 저장. 정리는 호출자가 [com.unboundapex.octalink.data.normalizeCurriculum] 로. */
    suspend fun save(days: List<CurriculumDay>, byUid: String)
}
