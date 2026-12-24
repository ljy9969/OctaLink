# 커리큘럼 수정 기능 구현 계획

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 팀파시 운영진이 관리 > 운영진 공통에서 월~금 커리큘럼(주제·분류·코치·연습 항목)을 고치고, 회원의 커리큘럼 탭·홈 카드에 바로 반영되게 한다.

**Architecture:** 주간 미션과 같은 구조. `gyms/{gymId}/settings/curriculum` 문서 하나를 `CurriculumRepository` 가 실시간 구독·덮어쓰기 하고, 저장본이 없으면 앱 속 `weeklyCurriculum` 을 기본값으로 쓴다. 정리·고르기는 순수 함수(`CurriculumRules.kt`), 문서 변환도 순수 함수(`CurriculumDocMapping.kt`)로 두어 JVM 단위 시험으로 확인한다.

**Tech Stack:** Kotlin, Jetpack Compose(Material3), Firebase Firestore, JUnit4.

## Global Constraints

- 설계 문서: `docs/superpowers/specs/2026-12-23-curriculum-edit-design.md`
- 요일 월~금만. 글자 수: 주제 30, 분류 10, 코치 20, 연습 항목 40. 연습 항목 최대 5개.
- 주제가 빈 요일은 회원 화면에서 뺀다.
- 팀파시(`SessionState.hasBundledGymContent`) 운영진(`role.isStaff`)만 편집. 회원 화면도 팀파시만(지금과 같음).
- 보안 규칙 변경 없음(`gyms/{gymId}/settings/{docId}` 기존 규칙).
- 판 번호 0.9.9(22) 유지. 커밋은 사용자 요청 때만.
- 화면 문구는 한국어 존댓말, 영어 섞지 않음.

## 파일

- Create `app/src/main/java/com/unboundapex/octalink/data/CurriculumRules.kt` — 제한값·정리·고르기 순수 함수
- Modify `app/src/main/java/com/unboundapex/octalink/data/Curriculum.kt` — `curriculumForToday(days, now)` 로 바꾸고 주석 갱신
- Create `app/src/main/java/com/unboundapex/octalink/data/repo/CurriculumRepository.kt` — 인터페이스 + `SavedCurriculum`
- Create `app/src/main/java/com/unboundapex/octalink/data/repo/firestore/CurriculumDocMapping.kt` — 문서 ↔ `CurriculumDay`
- Create `app/src/main/java/com/unboundapex/octalink/data/repo/firestore/FirestoreCurriculumRepository.kt`
- Create `app/src/main/java/com/unboundapex/octalink/data/repo/inmemory/InMemoryCurriculumRepository.kt`
- Modify `data/repo/RepositoryProvider.kt`, `data/schema/Schema.kt`(`CURRICULUM_DOC_ID`)
- Create `app/src/main/java/com/unboundapex/octalink/ui/screens/curriculum/CurriculumViewModel.kt`
- Create `app/src/main/java/com/unboundapex/octalink/ui/screens/curriculum/CurriculumEditScreen.kt`
- Modify `ui/screens/curriculum/CurriculumScreen.kt`, `ui/screens/home/HomeScreen.kt`, `ui/screens/admin/AdminScreen.kt`, `navigation/PosseApp.kt`
- Test `app/src/test/java/com/unboundapex/octalink/data/CurriculumRulesTest.kt`, `app/src/test/java/com/unboundapex/octalink/data/repo/firestore/CurriculumDocMappingTest.kt`

---

### Task 1: 정리·고르기 순수 함수

**Interfaces:**
- Produces: `normalizeCurriculum(List<CurriculumDay>): List<CurriculumDay>`, `visibleCurriculum(List<CurriculumDay>?): List<CurriculumDay>`, `editableCurriculum(List<CurriculumDay>?): List<CurriculumDay>`, `curriculumForToday(List<CurriculumDay>, LocalDate): CurriculumDay?`, 상수 `CURRICULUM_*`, `EDITABLE_CURRICULUM_DAYS`, `CURRICULUM_TAG_SUGGESTIONS`

- [ ] **Step 1: 실패하는 시험** — `CurriculumRulesTest.kt`

```kotlin
package com.unboundapex.octalink.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class CurriculumRulesTest {
    private fun day(d: DayOfWeek, theme: String = "주제", drills: List<String> = listOf("a"), coach: String = "코치", tag: String = "MMA") =
        CurriculumDay(d, theme, drills, coach, tag)

    @Test fun normalize_trimsCutsAndDropsBlankDrills() {
        val r = normalizeCurriculum(listOf(day(DayOfWeek.MONDAY, theme = "  " + "가".repeat(40) + " ",
            drills = listOf(" 1 ", "", "  ", "2", "3", "4", "5", "6"), coach = " 박 ", tag = "스트라이킹스트라이킹!")))
        val m = r.single()
        assertEquals(30, m.theme.length)
        assertEquals(listOf("1", "2", "3", "4", "5"), m.drills)
        assertEquals("박", m.coach)
        assertEquals(10, m.tag.length)
    }

    @Test fun normalize_keepsWeekdaysOnlyInOrder() {
        val r = normalizeCurriculum(listOf(day(DayOfWeek.SATURDAY), day(DayOfWeek.FRIDAY), day(DayOfWeek.MONDAY), day(DayOfWeek.MONDAY, theme = "중복")))
        assertEquals(listOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), r.map { it.dayOfWeek })
        assertEquals("주제", r.first().theme)
    }

    @Test fun visible_usesBundledWhenNothingSaved_andHidesBlankTheme() {
        assertEquals(weeklyCurriculum.map { it.dayOfWeek }, visibleCurriculum(null).map { it.dayOfWeek })
        val saved = listOf(day(DayOfWeek.WEDNESDAY), day(DayOfWeek.MONDAY, theme = " "), day(DayOfWeek.TUESDAY))
        assertEquals(listOf(DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY), visibleCurriculum(saved).map { it.dayOfWeek })
    }

    @Test fun editable_alwaysFiveWeekdays() {
        val e = editableCurriculum(listOf(day(DayOfWeek.TUESDAY, theme = "화")))
        assertEquals(EDITABLE_CURRICULUM_DAYS, e.map { it.dayOfWeek })
        assertEquals("화", e[1].theme)
        assertEquals("", e[0].theme)
        assertEquals(weeklyCurriculum.first().theme, editableCurriculum(null).first().theme)
    }

    @Test fun today_matchesWeekday() {
        val days = listOf(day(DayOfWeek.MONDAY, theme = "월"))
        assertEquals("월", curriculumForToday(days, LocalDate.of(2026, 12, 21))?.theme) // 월요일
        assertNull(curriculumForToday(days, LocalDate.of(2026, 12, 22)))
    }
}
```

- [ ] **Step 2: 실행해 실패 확인** — `./gradlew :app:testDebugUnitTest --tests "*CurriculumRulesTest"` → 컴파일 실패(함수 없음)

- [ ] **Step 3: 구현** — `CurriculumRules.kt`

```kotlin
package com.unboundapex.octalink.data

import java.time.DayOfWeek

/** 커리큘럼 편집 요일 — 월~금 (토요일은 개인 수업이라 넣지 않음). */
val EDITABLE_CURRICULUM_DAYS: List<DayOfWeek> = listOf(
    DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY,
)

const val CURRICULUM_THEME_MAX = 30
const val CURRICULUM_TAG_MAX = 10
const val CURRICULUM_COACH_MAX = 20
const val CURRICULUM_DRILL_MAX = 40
const val CURRICULUM_DRILLS_MAX = 5

/** 편집 화면에서 눌러 채우는 자주 쓰는 분류. */
val CURRICULUM_TAG_SUGGESTIONS: List<String> = listOf("스트라이킹", "킥복싱", "그래플링", "MMA", "스파링")

/** 저장 전 정리 — 월~금만·요일 순·요일당 하나, 앞뒤 공백 제거, 글자 수 자르기, 빈 연습 항목 버리기, 최대 5개. */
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
```

`Curriculum.kt` 의 `curriculumForToday` 교체:

```kotlin
/** [days] 중 오늘 요일 (없으면 null — 주말·수업 없는 요일). */
fun curriculumForToday(
    days: List<CurriculumDay>,
    now: LocalDate = LocalDate.now(ZoneId.of("Asia/Seoul")),
): CurriculumDay? = days.firstOrNull { it.dayOfWeek == now.dayOfWeek }
```

- [ ] **Step 4: 시험 통과 확인** (HomeScreen 호출부는 Task 4 에서 고치므로 이 단계에선 컴파일을 위해 Task 4 의 HomeScreen 수정까지 같이 반영해도 됨)

### Task 2: 문서 변환과 저장소

**Interfaces:**
- Produces: `data class SavedCurriculum(days: List<CurriculumDay>, updatedAt: Instant?)`, `interface CurriculumRepository { fun observe(): Flow<SavedCurriculum?>; suspend fun save(days: List<CurriculumDay>, byUid: String) }`, `RepositoryProvider.curriculum`, `curriculumDaysFromFirestore(Any?)`, `curriculumDaysToFirestore(List<CurriculumDay>)`

- [ ] **Step 1: 실패하는 시험** — `CurriculumDocMappingTest.kt`

```kotlin
package com.unboundapex.octalink.data.repo.firestore

import com.unboundapex.octalink.data.CurriculumDay
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek

class CurriculumDocMappingTest {
    @Test fun roundTrip() {
        val days = listOf(CurriculumDay(DayOfWeek.MONDAY, "잽", listOf("1-2", "패드"), "코치 박", "스트라이킹"))
        assertEquals(days, curriculumDaysFromFirestore(curriculumDaysToFirestore(days)))
    }

    @Test fun skipsUnknownDays_defaultsMissingFields() {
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
```

- [ ] **Step 2: 구현** — `CurriculumDocMapping.kt`

```kotlin
package com.unboundapex.octalink.data.repo.firestore

import com.unboundapex.octalink.data.CurriculumDay
import java.time.DayOfWeek

/** `gyms/{gymId}/settings/curriculum` 의 `days` 배열 → [CurriculumDay]. 모르는 요일·모양이 틀린 칸은 건너뜀. */
internal fun curriculumDaysFromFirestore(raw: Any?): List<CurriculumDay> =
    (raw as? List<*>).orEmpty().mapNotNull { item ->
        val m = item as? Map<*, *> ?: return@mapNotNull null
        val day = (m["dayOfWeek"] as? String)
            ?.let { name -> DayOfWeek.entries.firstOrNull { it.name == name } }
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
```

`CurriculumRepository.kt`:

```kotlin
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
```

`FirestoreCurriculumRepository.kt`:

```kotlin
package com.unboundapex.octalink.data.repo.firestore

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.firestore
import com.unboundapex.octalink.data.CurriculumDay
import com.unboundapex.octalink.data.SessionGym
import com.unboundapex.octalink.data.repo.CurriculumRepository
import com.unboundapex.octalink.data.repo.SavedCurriculum
import com.unboundapex.octalink.data.schema.Collections
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.Instant

/** Firestore 기반 [CurriculumRepository]. 경로 `gyms/{gymId}/settings/curriculum` — 호출 시점의 [SessionGym.gymId]. */
class FirestoreCurriculumRepository : CurriculumRepository {
    private val db = Firebase.firestore

    private fun ref() = SessionGym.gymId?.takeIf { it.isNotBlank() }?.let { gid ->
        db.collection(Collections.GYMS).document(gid)
            .collection(Collections.GYM_SETTINGS_SUB)
            .document(Collections.CURRICULUM_DOC_ID)
    }

    override fun observe(): Flow<SavedCurriculum?> = callbackFlow {
        val ref = ref()
        if (ref == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        val sub = ref.addSnapshotListener { snap, err ->
            if (err != null) {
                android.util.Log.e("OctaLink.Curriculum", "observe error", err)
                trySend(null) // 기본값으로라도 보이게
                close()
                return@addSnapshotListener
            }
            if (snap == null || !snap.exists()) {
                trySend(null)
                return@addSnapshotListener
            }
            val ts = snap.get("updatedAt") as? Timestamp
            trySend(
                SavedCurriculum(
                    days = curriculumDaysFromFirestore(snap.get("days")),
                    updatedAt = ts?.let { Instant.ofEpochSecond(it.seconds, it.nanoseconds.toLong()) },
                ),
            )
        }
        awaitClose { sub.remove() }
    }

    override suspend fun save(days: List<CurriculumDay>, byUid: String) {
        val ref = ref() ?: error("소속 체육관이 없어 커리큘럼을 저장할 수 없어요")
        ref.set(
            mapOf(
                "days" to curriculumDaysToFirestore(days),
                "updatedAt" to FieldValue.serverTimestamp(),
                "updatedBy" to byUid,
            ),
        ).await()
    }
}
```

`InMemoryCurriculumRepository.kt`:

```kotlin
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
```

`Schema.kt` 의 `Collections` 에 `const val CURRICULUM_DOC_ID = "curriculum"`, `RepositoryProvider` 에 `lateinit var curriculum: CurriculumRepository` + `curriculum = FirestoreCurriculumRepository()`.

- [ ] **Step 3: 시험 통과 확인** — `./gradlew :app:testDebugUnitTest`

### Task 3: 화면 모델

**Interfaces:**
- Consumes: Task 1·2
- Produces: `CurriculumViewModel` — `load: StateFlow<CurriculumLoad>`, `visible: StateFlow<List<CurriculumDay>>`, `saveState: StateFlow<SaveState>`, `save(days, byUid)`, `resetSaveState()`. `sealed interface CurriculumLoad { Loading; Ready(saved: SavedCurriculum?) }`

```kotlin
package com.unboundapex.octalink.ui.screens.curriculum

// import 생략 없이 실제 파일엔 모두 적는다: ViewModel, viewModelScope, CurriculumDay, normalizeCurriculum,
// visibleCurriculum, RepositoryProvider, SavedCurriculum, SaveState, flow 연산자들, launch

sealed interface CurriculumLoad {
    data object Loading : CurriculumLoad
    data class Ready(val saved: SavedCurriculum?) : CurriculumLoad
}

/** 커리큘럼 탭·홈 카드·편집 화면 공용. 운영진이 저장하면 실시간으로 바뀐다. */
class CurriculumViewModel : ViewModel() {
    private val repo = RepositoryProvider.curriculum

    val load: StateFlow<CurriculumLoad> = repo.observe()
        .map<SavedCurriculum?, CurriculumLoad> { CurriculumLoad.Ready(it) }
        .catch { e -> android.util.Log.e("OctaLink.Curriculum", "load error", e); emit(CurriculumLoad.Ready(null)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CurriculumLoad.Loading)

    /** 회원 화면용 — 불러오는 동안은 빈 목록(앱 속 기본값이 잠깐 비치지 않게). */
    val visible: StateFlow<List<CurriculumDay>> = load
        .map { if (it is CurriculumLoad.Ready) visibleCurriculum(it.saved?.days) else emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _saveState = MutableStateFlow<SaveState>(SaveState.Idle)
    val saveState: StateFlow<SaveState> = _saveState.asStateFlow()

    fun resetSaveState() { _saveState.value = SaveState.Idle }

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
```

### Task 4: 회원 화면 연결

- `CurriculumScreen(vm: CurriculumViewModel = viewModel())` — `items(weeklyCurriculum)` → `items(visible)`; 비었고 Ready 면 "등록된 커리큘럼이 없어요." 카드.
- `HomeScreen` 매개변수에 `curriculumVm: CurriculumViewModel = viewModel()`; `val curriculumDays by curriculumVm.visible.collectAsState()`; `val todayCurriculum = curriculumForToday(curriculumDays, today)` (remember 제거 — 목록이 바뀌면 다시 계산).

### Task 5: 편집 화면과 진입

- `Route.CurriculumEdit : Route("curriculum_edit", "커리큘럼 수정", Icons.AutoMirrored.Outlined.Assignment)`.
- `PosseApp`: `composable(Route.CurriculumEdit.path) { GymOnly(session.hasBundledGymContent && session.role.isStaff, backToHome) { CurriculumEditScreen(onBack = { navController.popBackStack() }, sessionVm = sessionVm) } }`, `AdminScreen(onOpenCurriculumEdit = { navController.navigate(Route.CurriculumEdit.path) })`.
- `AdminScreen`: 매개변수 `onOpenCurriculumEdit: () -> Unit = {}`, 운영진 공통 카드에 `if (session.hasBundledGymContent) StaffAction("커리큘럼 수정") { onOpenCurriculumEdit() }` (주간 미션 아래).
- `CurriculumEditScreen` 동작:
  - `load` 가 Ready 가 되면 `draft`/`initial` 을 `editableCurriculum(saved?.days)` 로 한 번 채움. Loading 이면 "불러오는 중…".
  - 요일 카드(월~금): 제목 "월요일"(+주제 비면 "수업 없음"), 주제·분류·코치 `OutlinedTextField`(입력 단계에서 최대 글자 수 넘으면 자름, 아래에 `n/최대`), 분류 아래 자주 쓰는 분류 `TagChip` 을 눌러 채움, 연습 항목 칸 목록(각 칸 옆 "빼기"), "+ 연습 항목 추가"(5개 미만일 때).
  - 안내: "주제를 비우면 그 요일은 수업 없는 날로 보여요."
  - 마지막 수정: `saved.updatedAt` 을 서울 시각 `M/d HH:mm` 으로.
  - "저장" 단추: 바뀐 게 있고 저장 중이 아닐 때만. Done 이면 `initial = draft = normalizeCurriculum(draft)` 로 맞추고 "저장했어요. 회원 화면에 바로 반영돼요." 표시. Error 면 메시지.
  - 뒤로(위 "← 뒤로" 단추·기기 뒤로): 바뀐 게 있으면 `AlertDialog` "저장하지 않고 나갈까요?"(나가기/계속 고치기).

### Task 6: 확인·문서

- [ ] `./gradlew :app:testDebugUnitTest :app:bundleRelease :app:assembleRelease` 통과, 판 번호 22 확인
- [ ] 빌드 노트 `docs/test-builds/2026-12-22-v0.9.9-b22.md` 에 커리큘럼 수정 추가, 출시 노트 한 줄 추가
- [ ] 기억 파일에 커리큘럼 저장 위치 기록
