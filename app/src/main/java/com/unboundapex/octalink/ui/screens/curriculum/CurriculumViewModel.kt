package com.unboundapex.octalink.ui.screens.curriculum

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.unboundapex.octalink.data.CurriculumDay
import com.unboundapex.octalink.data.normalizeCurriculum
import com.unboundapex.octalink.data.repo.RepositoryProvider
import com.unboundapex.octalink.data.repo.SavedCurriculum
import com.unboundapex.octalink.data.visibleCurriculum
import com.unboundapex.octalink.ui.screens.home.SaveState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 저장된 커리큘럼 불러오기 상태. */
sealed interface CurriculumLoad {
    data object Loading : CurriculumLoad

    /** [saved] 가 null 이면 저장본 없음(또는 읽기 실패) — 앱 속 기본값을 쓴다. */
    data class Ready(val saved: SavedCurriculum?) : CurriculumLoad
}

/**
 * 커리큘럼 탭·홈 "오늘의 커리큘럼"·운영진 편집 화면 공용.
 * 운영진이 저장하면 실시간 구독으로 회원 화면이 바로 바뀐다.
 */
class CurriculumViewModel : ViewModel() {
    private val repo = RepositoryProvider.curriculum

    val load: StateFlow<CurriculumLoad> = repo.observe()
        .map<SavedCurriculum?, CurriculumLoad> { CurriculumLoad.Ready(it) }
        .catch { e ->
            android.util.Log.e("OctaLink.Curriculum", "load error", e)
            emit(CurriculumLoad.Ready(null))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CurriculumLoad.Loading)

    /** 회원 화면용 목록 — 불러오는 동안은 비워 둔다(앱 속 기본값이 잠깐 비치지 않게). */
    val visible: StateFlow<List<CurriculumDay>> = load
        .map { if (it is CurriculumLoad.Ready) visibleCurriculum(it.saved?.days) else emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _saveState = MutableStateFlow<SaveState>(SaveState.Idle)
    val saveState: StateFlow<SaveState> = _saveState.asStateFlow()

    fun resetSaveState() {
        _saveState.value = SaveState.Idle
    }

    /** 정리([normalizeCurriculum]) 후 덮어쓰기 저장. */
    fun save(days: List<CurriculumDay>, byUid: String) {
        val cleaned = normalizeCurriculum(days)
        _saveState.value = SaveState.Saving
        viewModelScope.launch {
            runCatching { repo.save(cleaned, byUid) }
                .onSuccess { _saveState.value = SaveState.Done }
                .onFailure { e ->
                    android.util.Log.e("OctaLink.Curriculum", "save FAILED", e)
                    _saveState.value = SaveState.Error("저장하지 못했어요. 잠시 후 다시 시도해 주세요.")
                }
        }
    }
}
