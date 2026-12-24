package com.unboundapex.octalink.data.repo.inmemory

import com.unboundapex.octalink.data.CurriculumDay
import com.unboundapex.octalink.data.repo.CurriculumRepository
import com.unboundapex.octalink.data.repo.SavedCurriculum
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant

/** 모의 단계용. 처음엔 저장본 없음 → 화면은 앱 속 기본값. */
class InMemoryCurriculumRepository : CurriculumRepository {
    private val _saved = MutableStateFlow<SavedCurriculum?>(null)

    override fun observe(): Flow<SavedCurriculum?> = _saved.asStateFlow()

    override suspend fun save(days: List<CurriculumDay>, byUid: String) {
        _saved.value = SavedCurriculum(days, Instant.now())
    }
}
