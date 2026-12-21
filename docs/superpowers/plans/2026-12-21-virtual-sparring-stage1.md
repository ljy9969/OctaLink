# 가상 스파링 1단계(펀치·선택지) 구현 계획

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 화면 속 상대 선수의 펀치를 보고 엄지 키(또는 배우기 모드의 보기 고르기)로 피하고 반격하는 "가상 스파링"을 OctaLink 안드로이드 앱에 넣는다.

**Architecture:** 판정·진행·기록은 화면과 떨어진 순수 Kotlin(`data/sparring/…`)으로 만들고 JUnit 으로 시험한다. 상대는 관절 14개 좌표 파일(assets JSON)을 원근 투영해 Compose Canvas 로 그린다. 화면은 경로 하나(`virtual_sparring`) 안에서 시작 → 플레이(가로 고정) → 두려움 점수 → 결과를 전환하고, `SparringViewModel` 이 게임 시계와 효과(소리·진동·그래픽)를 맡는다.

**Tech Stack:** Kotlin, Jetpack Compose(Material3, Canvas), AndroidX ViewModel·Lifecycle, `org.json`(안드로이드 기본), `SoundPool`, `Vibrator`, SharedPreferences, JUnit 4. PC 도구는 Python 3(numpy)·HTML.

**설계 문서:** `docs/superpowers/specs/2026-12-21-virtual-sparring-design.md` (화면 초안 `scripts/sparring-motion/mockup.html`)

## Global Constraints

- 앱 패키지: `com.unboundapex.octalink`. 새 코드는 `data/sparring/{motion,script,judge,play,record}` 와 `ui/screens/sparring/` 아래.
- **앱에 새 라이브러리를 넣지 않는다.** 시험 전용으로 `testImplementation("org.json:json:20240303")` 하나만 더한다(로컬 단위 시험에서 안드로이드 `org.json` 은 빈 껍데기라서).
- 사용자에게 보이는 문구는 모두 한국어 해요체. 영어 단어를 섞지 않는다(고유명사 제외).
- 기록·두려움 점수·설정은 **휴대폰 안(SharedPreferences "sparring")에만**. Firestore·서버·분석 도구로 보내지 않는다. 개인정보 처리방침은 바꾸지 않는다.
- 맞는 효과는 "알려 주는 수준": 피·깨지는 유리·비명 표현 금지, 게임 오버 없음.
- 판정 숫자는 `JudgeTiming`·`Points` 상수에만 둔다(보통 속도 기준). 속도 배수: 느리게 2.0, 보통 1.0, 빠르게 0.7.
- 좌표 좌표계: 미터, 원점 상대 골반 가운데, y 위, x 화면 오른쪽(상대의 왼쪽), z 나를 향하는 쪽. `l*`/`r*`·`hand` 는 **상대 기준**. 키(`Action`)의 좌우는 **내 기준**.
- 상황 8개의 정답·더킹 방향은 코치님 감수 전 초안. 이 계획은 **폰 설치까지**이고, Play 비공개 테스트 배포는 감수 뒤 따로 한다.
- 명령은 저장소 루트(`d:/source/JEON2/OctaLink`)의 Git Bash 기준. 단위 시험: `./gradlew :app:testDebugUnitTest --tests "<패턴>"`.
- Git: `main` 브랜치에 바로 커밋. 이 작업에서 만든 파일만 `git add`(저장소의 다른 미추적 파일은 건드리지 않는다). 커밋 메시지는 한국어, 끝에 `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

---

## 파일 구조

| 파일 | 책임 |
|---|---|
| `app/src/main/java/com/unboundapex/octalink/data/sparring/motion/Pose.kt` | `Vec3`, `Joint`, `Pose` |
| `…/data/sparring/motion/MotionClip.kt` | `Hand`, `HitMark`, `MotionMarks`, `MotionKey`, `MotionClip`(+`poseAt`) |
| `…/data/sparring/motion/MotionJson.kt` | 좌표 파일 → `MotionClip` |
| `…/data/sparring/motion/MotionLibrary.kt` | 이름으로 동작 찾기, assets 읽기 |
| `…/data/sparring/motion/Telegraph.kt` | 예비 동작 경고 빛 세기 |
| `…/data/sparring/script/Action.kt` | 키 9개 |
| `…/data/sparring/script/Scenario.kt` | `ScenarioKind`, `Choice`, `Scenario` |
| `…/data/sparring/script/ScenarioDeck.kt` | 첫 상황 8개 |
| `…/data/sparring/script/RoundPlanner.kt` | 연습 라운드 다음 상황 고르기 |
| `…/data/sparring/judge/JudgeTypes.kt` | 입력·판정·이벤트·시간·점수 자료형 |
| `…/data/sparring/judge/ResponseJudge.kt` | 상황 하나의 판정기 |
| `…/data/sparring/play/SessionTally.kt` | 점수·연속·보조 표시·상황별 통계 |
| `…/data/sparring/play/PracticeEngine.kt` | `Speed`, `OpponentFrame`, `EngineEvent`, 연습 라운드 진행 |
| `…/data/sparring/play/LearnEngine.kt` | 배우기 진행 |
| `…/data/sparring/record/RecordCodec.kt` | `SparringRecord` ↔ JSON, 최근 30개 |
| `…/data/sparring/record/SparringStore.kt` | SharedPreferences 저장·설정 |
| `…/ui/screens/sparring/Feedback.kt` | 판정 → 소리·진동·그래픽·글자 규칙, `ActiveEffect` |
| `…/ui/screens/sparring/SparringSounds.kt` | `SoundPool` 효과음 |
| `…/ui/screens/sparring/SparringHaptics.kt` | 진동 |
| `…/ui/screens/sparring/SparringCamera.kt` | 원근 투영 |
| `…/ui/screens/sparring/SparringColors.kt` | 게임 화면 색 |
| `…/ui/screens/sparring/OpponentCanvas.kt` | 링·상대·효과 그리기 |
| `…/ui/screens/sparring/PadLayout.kt` | 키 배치 데이터 |
| `…/ui/screens/sparring/TapPad.kt` | 키 패드 |
| `…/ui/screens/sparring/SparringViewModel.kt` | 게임 시계·진행·효과·화면 상태 |
| `…/ui/screens/sparring/VirtualSparringScreen.kt` | 경로 진입점, 화면 방향·수명 주기 |
| `…/ui/screens/sparring/SparringSetup.kt` | 시작 화면, 두려움 점수 고르기 |
| `…/ui/screens/sparring/SparringPlay.kt` | 플레이 화면 |
| `…/ui/screens/sparring/SparringResult.kt` | 끝난 뒤 두려움 점수, 결과 화면 |
| `app/src/main/assets/sparring/motions/*.json` | 상대 동작 10개(생성물) |
| `app/src/main/res/raw/sparring_*.wav` | 효과음 6개(생성물) |
| `scripts/sparring-motion/handmade_motions.py` | 손으로 만든 동작 → JSON |
| `scripts/sparring-motion/preview.html` | 좌표 파일 미리보기 |
| `scripts/sparring-motion/make_sounds.py` | 효과음 합성 |
| 수정: `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `…/navigation/PosseApp.kt`, `…/ui/screens/home/HomeScreen.kt` | 시험 의존성, 진동 권한, 경로·하단 탭 숨김, 홈 카드 |

시험 파일은 `app/src/test/java/com/unboundapex/octalink/` 아래 같은 패키지 경로.

---

### Task 1: 동작 자료형

**Files:**
- Create: `app/src/main/java/com/unboundapex/octalink/data/sparring/motion/Pose.kt`
- Create: `app/src/main/java/com/unboundapex/octalink/data/sparring/motion/MotionClip.kt`
- Test: `app/src/test/java/com/unboundapex/octalink/data/sparring/motion/MotionClipTest.kt`

**Interfaces:**
- Produces: `Vec3(x,y,z)`, `enum Joint(key)`(14개, 순서 고정), `Pose(points)`(`get(Joint)`, `blend(Pose, t)`), `enum Hand { LEFT, RIGHT }`, `HitMark(tellMs, impactMs, hand)`, `MotionMarks(hits, openMs, endMs)`, `MotionKey(tMs, pose)`, `MotionClip(id, keys, marks)`(`durationMs`, `poseAt(tMs: Float): Pose`).

- [ ] **Step 1: 실패하는 시험 쓰기**

```kotlin
package com.unboundapex.octalink.data.sparring.motion

import org.junit.Assert.assertEquals
import org.junit.Test

class MotionClipTest {
    private fun pose(x: Float) = Pose(List(14) { Vec3(x, 0f, 0f) })
    private val clip = MotionClip(
        "t",
        listOf(MotionKey(0, pose(0f)), MotionKey(100, pose(1f)), MotionKey(300, pose(3f))),
        MotionMarks(listOf(HitMark(0, 100, Hand.LEFT)), null, 300),
    )

    @Test fun atKeyTime_returnsKeyPose() {
        assertEquals(pose(1f), clip.poseAt(100f))
    }

    @Test fun betweenKeys_usesSmoothstep() {
        assertEquals(0.5f, clip.poseAt(50f)[Joint.HEAD].x, 1e-4f)      // u=0.5 → 0.5
        assertEquals(0.15625f, clip.poseAt(25f)[Joint.HEAD].x, 1e-4f)  // u=0.25 → 0.15625
        assertEquals(2f, clip.poseAt(200f)[Joint.R_AN].x, 1e-4f)       // 1 + 2×0.5
    }

    @Test fun outsideRange_clamps() {
        assertEquals(pose(0f), clip.poseAt(-5f))
        assertEquals(pose(3f), clip.poseAt(999f))
        assertEquals(300, clip.durationMs)
    }

    @Test(expected = IllegalArgumentException::class)
    fun keyTimesMustIncrease() {
        MotionClip("x", listOf(MotionKey(0, pose(0f)), MotionKey(0, pose(1f))), MotionMarks(emptyList(), null, 0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun poseNeedsFourteenJoints() {
        Pose(List(13) { Vec3(0f, 0f, 0f) })
    }
}
```

- [ ] **Step 2: 실패 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.data.sparring.motion.*"`
Expected: 컴파일 실패(`Unresolved reference: MotionClip` 등).

- [ ] **Step 3: 구현**

`Pose.kt`:

```kotlin
package com.unboundapex.octalink.data.sparring.motion

/** 3D 점(미터). 원점 = 상대 골반 가운데, y 위, x 화면 오른쪽(상대의 왼쪽), z 나를 향하는 쪽. */
data class Vec3(val x: Float, val y: Float, val z: Float) {
    fun lerp(o: Vec3, t: Float) = Vec3(x + (o.x - x) * t, y + (o.y - y) * t, z + (o.z - z) * t)
}

/** 상대 관절 14개. L/R 은 **상대 기준**(정파 상대의 잽 손 = [L_GL]). [key] 는 좌표 파일 속 이름. */
enum class Joint(val key: String) {
    HEAD("head"), NECK("neck"),
    L_SH("lSh"), R_SH("rSh"), L_EL("lEl"), R_EL("rEl"), L_GL("lGl"), R_GL("rGl"),
    L_HIP("lHip"), R_HIP("rHip"), L_KN("lKn"), R_KN("rKn"), L_AN("lAn"), R_AN("rAn"),
}

/** 한 순간의 자세 — [Joint] 순서대로 점 14개. */
class Pose(val points: List<Vec3>) {
    init {
        require(points.size == Joint.entries.size) { "관절 ${Joint.entries.size}개가 필요합니다(받은 수 ${points.size})" }
    }

    operator fun get(j: Joint): Vec3 = points[j.ordinal]

    fun blend(o: Pose, t: Float): Pose = Pose(points.indices.map { points[it].lerp(o.points[it], t) })

    override fun equals(other: Any?) = other is Pose && other.points == points
    override fun hashCode() = points.hashCode()
    override fun toString() = "Pose($points)"
}
```

`MotionClip.kt`:

```kotlin
package com.unboundapex.octalink.data.sparring.motion

/** 상대가 주먹을 내는 손(상대 기준). */
enum class Hand { LEFT, RIGHT }

/**
 * 상대 주먹 하나의 시각(동작 시작 기준 ms).
 * 속임 동작은 주먹이 실제로 나오지 않으며, [impactMs] 는 "나왔다면 닿았을 시각"(판정 시간의 끝을 정하는 데 쓴다).
 */
data class HitMark(val tellMs: Int, val impactMs: Int, val hand: Hand)

/** @param openMs 빈틈(가드 내림)이 시작되는 시각 — 빈틈 동작에만 있다. */
data class MotionMarks(val hits: List<HitMark>, val openMs: Int?, val endMs: Int)

data class MotionKey(val tMs: Int, val pose: Pose)

/**
 * 상대 동작 하나 — 키 자세와 시각. 손으로 만든 것과 Mixamo 에서 뽑은 것이 같은 형식이다.
 * 모든 동작은 가드 자세로 시작하고 끝난다(동작끼리 이어 붙여도 튀지 않게).
 */
data class MotionClip(val id: String, val keys: List<MotionKey>, val marks: MotionMarks) {
    init {
        require(keys.isNotEmpty()) { "$id: 키 자세가 없습니다" }
        require(keys.first().tMs == 0) { "$id: 첫 키 자세는 0ms 여야 합니다" }
        require(keys.zipWithNext().all { (a, b) -> a.tMs < b.tMs }) { "$id: 키 자세 시각은 계속 늘어나야 합니다" }
    }

    val durationMs: Int get() = keys.last().tMs

    /** 시각 [tMs] 의 자세 — 키 자세 사이를 부드럽게(smoothstep) 잇는다. 범위 밖이면 처음·마지막 자세. */
    fun poseAt(tMs: Float): Pose {
        if (tMs <= 0f) return keys.first().pose
        if (tMs >= durationMs) return keys.last().pose
        val i = keys.indexOfLast { it.tMs <= tMs }
        val a = keys[i]
        val b = keys[i + 1]
        val u = (tMs - a.tMs) / (b.tMs - a.tMs)
        return a.pose.blend(b.pose, u * u * (3f - 2f * u))
    }
}
```

- [ ] **Step 4: 통과 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.data.sparring.motion.*"`
Expected: `BUILD SUCCESSFUL`, 시험 5개 통과.

- [ ] **Step 5: 커밋**

```bash
git add app/src/main/java/com/unboundapex/octalink/data/sparring/motion/Pose.kt app/src/main/java/com/unboundapex/octalink/data/sparring/motion/MotionClip.kt app/src/test/java/com/unboundapex/octalink/data/sparring/motion/MotionClipTest.kt
git commit -m "가상 스파링: 상대 동작 자료형(자세·키 자세·보간)

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 2: 좌표 파일 읽기와 예비 동작 경고 빛

**Files:**
- Modify: `app/build.gradle.kts` (`testImplementation("junit:junit:4.13.2")` 바로 아래)
- Create: `app/src/main/java/com/unboundapex/octalink/data/sparring/motion/MotionJson.kt`
- Create: `app/src/main/java/com/unboundapex/octalink/data/sparring/motion/MotionLibrary.kt`
- Create: `app/src/main/java/com/unboundapex/octalink/data/sparring/motion/Telegraph.kt`
- Test: `app/src/test/java/com/unboundapex/octalink/data/sparring/motion/TestClips.kt`
- Test: `app/src/test/java/com/unboundapex/octalink/data/sparring/motion/MotionJsonTest.kt`

**Interfaces:**
- Consumes: Task 1 자료형.
- Produces: `MotionJson.parse(text: String): MotionClip`(틀리면 `IllegalArgumentException` 또는 `org.json.JSONException`), `MotionLibrary(clips, errors)`(`get(id): MotionClip?`, `ids: Set<String>`, `errors: List<String>`, `fromTexts(List<Pair<String,String>>)`, `fromAssets(AssetManager)`), `MotionClip.telegraph(tMs: Float): Pair<Float, Hand?>`. 시험 도우미 `TestClips.json(...)`.

좌표 파일 형식(설계 문서 3장):

```json
{"id":"jab","joints":["head","neck","lSh","rSh","lEl","rEl","lGl","rGl","lHip","rHip","lKn","rKn","lAn","rAn"],
 "keys":[{"t":0,"pose":[[0.03,1.6,0.04], …14개]}, …],
 "marks":{"hits":[{"tell":0,"impact":520,"hand":"l"}],"end":850}}
```

빈틈 동작은 `marks` 에 `"open": 250` 이 더 있다.

- [ ] **Step 1: 시험 의존성 추가**

`app/build.gradle.kts` 의 `testImplementation("junit:junit:4.13.2")` 다음 줄에:

```kotlin
    // 로컬 단위 시험에서 안드로이드 org.json 은 빈 껍데기라 실제 구현을 넣는다(앱에는 안 들어감).
    testImplementation("org.json:json:20240303")
```

- [ ] **Step 2: 실패하는 시험 쓰기**

`TestClips.kt`:

```kotlin
package com.unboundapex.octalink.data.sparring.motion

/** 시험용 좌표 파일 문자열. */
object TestClips {
    private val joints = Joint.entries.joinToString(",") { "\"${it.key}\"" }

    fun poseJson(x: Double) = (1..14).joinToString(",", "[", "]") { "[$x,1.0,0.0]" }

    fun json(
        id: String = "jab",
        hits: String = """[{"tell":0,"impact":100,"hand":"l"}]""",
        extraMarks: String = "",
        end: Int = 200,
    ) = """{"id":"$id","joints":[$joints],
        "keys":[{"t":0,"pose":${poseJson(0.0)}},{"t":200,"pose":${poseJson(2.0)}}],
        "marks":{"hits":$hits$extraMarks,"end":$end}}"""
}
```

`MotionJsonTest.kt`:

```kotlin
package com.unboundapex.octalink.data.sparring.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionJsonTest {
    @Test fun parsesClip() {
        val c = MotionJson.parse(TestClips.json())
        assertEquals("jab", c.id)
        assertEquals(200, c.durationMs)
        assertEquals(listOf(HitMark(0, 100, Hand.LEFT)), c.marks.hits)
        assertNull(c.marks.openMs)
        assertEquals(2f, c.keys[1].pose[Joint.L_GL].x, 0f)
    }

    @Test fun parsesOpenMarkAndRightHand() {
        val c = MotionJson.parse(TestClips.json(hits = """[{"tell":0,"impact":100,"hand":"r"}]""", extraMarks = ""","open":50"""))
        assertEquals(50, c.marks.openMs)
        assertEquals(Hand.RIGHT, c.marks.hits[0].hand)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsWrongJointOrder() {
        MotionJson.parse(TestClips.json().replace("\"head\",\"neck\"", "\"neck\",\"head\""))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsImpactBeyondClip() {
        MotionJson.parse(TestClips.json(hits = """[{"tell":0,"impact":500,"hand":"l"}]"""))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnknownHand() {
        MotionJson.parse(TestClips.json(hits = """[{"tell":0,"impact":100,"hand":"x"}]"""))
    }

    @Test fun library_keepsGoodFiles_andReportsBadOnes() {
        val lib = MotionLibrary.fromTexts(listOf("jab.json" to TestClips.json("jab"), "bad.json" to "{nope"))
        assertNotNull(lib["jab"])
        assertEquals(setOf("jab"), lib.ids)
        assertEquals(1, lib.errors.size)
        assertTrue(lib.errors[0].startsWith("bad.json"))
    }

    @Test fun telegraph_rampsBeforeImpact_andFadesAfter() {
        val c = MotionJson.parse(TestClips.json(hits = """[{"tell":0,"impact":200,"hand":"l"}]"""))
        assertEquals(0f to null, c.telegraph(-1f))
        assertEquals(0.5f, c.telegraph(100f).first, 1e-4f)   // 경사 = min(300, 200) = 200
        assertEquals(Hand.LEFT, c.telegraph(100f).second)
        assertEquals(1f, c.telegraph(200f).first, 1e-4f)
        assertEquals(0.5f, c.telegraph(275f).first, 1e-4f)   // 타격 뒤 150ms 동안 사라짐
        assertEquals(0f to null, c.telegraph(400f))
    }
}
```

- [ ] **Step 3: 실패 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.data.sparring.motion.*"`
Expected: 컴파일 실패(`Unresolved reference: MotionJson`).

- [ ] **Step 4: 구현**

`MotionJson.kt`:

```kotlin
package com.unboundapex.octalink.data.sparring.motion

import org.json.JSONArray
import org.json.JSONObject

/** 좌표 파일(assets/sparring/motions/*.json) 읽기 — 형식은 설계 문서 3장. */
object MotionJson {
    fun parse(text: String): MotionClip {
        val o = JSONObject(text)
        val id = o.getString("id")
        val names = o.getJSONArray("joints").let { a -> List(a.length()) { a.getString(it) } }
        require(names == Joint.entries.map { it.key }) { "$id: 관절 이름·순서가 다릅니다: $names" }
        val keysArr = o.getJSONArray("keys")
        val keys = List(keysArr.length()) { i ->
            val k = keysArr.getJSONObject(i)
            val p = k.getJSONArray("pose")
            MotionKey(k.getInt("t"), Pose(List(p.length()) { j -> vec(p.getJSONArray(j)) }))
        }
        val m = o.getJSONObject("marks")
        val hitsArr = m.optJSONArray("hits") ?: JSONArray()
        val hits = List(hitsArr.length()) { i ->
            val h = hitsArr.getJSONObject(i)
            val hand = when (h.getString("hand")) {
                "l" -> Hand.LEFT
                "r" -> Hand.RIGHT
                else -> throw IllegalArgumentException("$id: hand 는 l 또는 r 이어야 합니다")
            }
            HitMark(h.getInt("tell"), h.getInt("impact"), hand)
        }
        val open = if (m.has("open")) m.getInt("open") else null
        val clip = MotionClip(id, keys, MotionMarks(hits, open, m.getInt("end")))
        require(clip.marks.endMs <= clip.durationMs) { "$id: end 가 동작 길이를 넘습니다" }
        require(hits.all { it.tellMs < it.impactMs && it.impactMs <= clip.durationMs }) { "$id: 주먹 표시가 동작 범위 밖입니다" }
        require(open == null || open in 0..clip.durationMs) { "$id: open 이 동작 범위 밖입니다" }
        return clip
    }

    private fun vec(a: JSONArray) = Vec3(a.getDouble(0).toFloat(), a.getDouble(1).toFloat(), a.getDouble(2).toFloat())
}
```

`MotionLibrary.kt`:

```kotlin
package com.unboundapex.octalink.data.sparring.motion

import android.content.res.AssetManager

/** 이름으로 동작 찾기. 깨진 파일은 빼고 [errors] 에 "파일 이름: 이유" 로 남긴다. */
class MotionLibrary(clips: List<MotionClip>, val errors: List<String> = emptyList()) {
    private val byId = clips.associateBy { it.id }

    operator fun get(id: String): MotionClip? = byId[id]

    val ids: Set<String> get() = byId.keys

    companion object {
        /** [files] = (파일 이름, 내용) 목록. */
        fun fromTexts(files: List<Pair<String, String>>): MotionLibrary {
            val ok = mutableListOf<MotionClip>()
            val bad = mutableListOf<String>()
            for ((name, text) in files) {
                runCatching { MotionJson.parse(text) }
                    .onSuccess { ok += it }
                    .onFailure { bad += "$name: ${it.message}" }
            }
            return MotionLibrary(ok, bad)
        }

        /** 앱 assets/sparring/motions 에서 읽는다. */
        fun fromAssets(assets: AssetManager): MotionLibrary {
            val dir = "sparring/motions"
            val names = assets.list(dir).orEmpty().filter { it.endsWith(".json") }.sorted()
            return fromTexts(names.map { n -> n to assets.open("$dir/$n").bufferedReader().use { it.readText() } })
        }
    }
}
```

`Telegraph.kt`:

```kotlin
package com.unboundapex.octalink.data.sparring.motion

/**
 * 예비 동작 경고 빛(0~1)과 그 손. 예비 동작 시작부터 최대 300ms 동안 차오르고, 타격 순간까지 유지,
 * 타격 뒤 150ms 동안 사라진다. 시각은 동작 시간(속도 배수 적용 전) ms.
 */
fun MotionClip.telegraph(tMs: Float): Pair<Float, Hand?> {
    for (h in marks.hits) {
        val ramp = minOf(300, h.impactMs - h.tellMs).coerceAtLeast(1)
        if (tMs >= h.tellMs && tMs <= h.impactMs) return ((tMs - h.tellMs) / ramp).coerceIn(0f, 1f) to h.hand
        if (tMs > h.impactMs && tMs <= h.impactMs + 150) return (1f - (tMs - h.impactMs) / 150f) to h.hand
    }
    return 0f to null
}
```

- [ ] **Step 5: 통과 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.data.sparring.motion.*"`
Expected: `BUILD SUCCESSFUL`, 시험 12개 통과.

- [ ] **Step 6: 커밋**

```bash
git add app/build.gradle.kts app/src/main/java/com/unboundapex/octalink/data/sparring/motion/MotionJson.kt app/src/main/java/com/unboundapex/octalink/data/sparring/motion/MotionLibrary.kt app/src/main/java/com/unboundapex/octalink/data/sparring/motion/Telegraph.kt app/src/test/java/com/unboundapex/octalink/data/sparring/motion/TestClips.kt app/src/test/java/com/unboundapex/octalink/data/sparring/motion/MotionJsonTest.kt
git commit -m "가상 스파링: 좌표 파일 읽기, 동작 목록, 예비 동작 경고 빛

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 3: 손으로 만든 상대 동작 10개와 미리보기

**Files:**
- Create: `scripts/sparring-motion/handmade_motions.py`
- Create(생성물): `app/src/main/assets/sparring/motions/{guard,jab,cross,lead_hook,uppercut,onetwo,guard_drop,jab_feint,hit_react,block}.json`
- Create: `scripts/sparring-motion/preview.html`
- Modify: `app/src/test/java/com/unboundapex/octalink/data/sparring/motion/TestClips.kt` (`realLibrary()` 추가)
- Test: `app/src/test/java/com/unboundapex/octalink/data/sparring/motion/MotionAssetsTest.kt`

**Interfaces:**
- Consumes: Task 2 `MotionLibrary.fromTexts`.
- Produces: 동작 이름 10개(위 파일 이름과 같음). `TestClips.realLibrary(): MotionLibrary`(저장소의 실제 파일).

- [ ] **Step 1: 실패하는 시험 쓰기**

`TestClips.kt` 의 `object TestClips {` 안 맨 끝에 추가(파일 맨 위에 `import java.io.File`):

```kotlin
    /** 저장소의 실제 좌표 파일(app/src/main/assets/sparring/motions). 단위 시험 작업 폴더는 보통 app/ 이다. */
    fun realLibrary(): MotionLibrary {
        val dir = listOf(File("src/main/assets/sparring/motions"), File("app/src/main/assets/sparring/motions"))
            .first { it.isDirectory }
        val files = dir.listFiles { f -> f.extension == "json" }!!.sortedBy { it.name }
        return MotionLibrary.fromTexts(files.map { it.name to it.readText() })
    }
```

`MotionAssetsTest.kt`:

```kotlin
package com.unboundapex.octalink.data.sparring.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionAssetsTest {
    private val lib = TestClips.realLibrary()

    @Test fun allFilesParse() {
        assertEquals(emptyList<String>(), lib.errors)
    }

    @Test fun hasEveryClipTheDeckNeeds() {
        val need = setOf("guard", "jab", "cross", "lead_hook", "uppercut", "onetwo", "guard_drop", "jab_feint", "hit_react", "block")
        assertTrue("없는 동작: ${need - lib.ids}", lib.ids.containsAll(need))
    }

    @Test fun everyClipStartsAndEndsInGuard() {
        val guard = lib["guard"]!!.keys.first().pose
        for (id in lib.ids) {
            val c = lib[id]!!
            assertEquals("$id 시작", guard, c.keys.first().pose)
            assertEquals("$id 끝", guard, c.keys.last().pose)
        }
    }

    @Test fun punchesTravelTowardMe() {
        // 타격 순간 주먹은 가드 때보다 나에게 20cm 넘게 가깝다(속임 동작 제외).
        for (id in listOf("jab", "cross", "lead_hook", "uppercut", "onetwo")) {
            val c = lib[id]!!
            for (h in c.marks.hits) {
                val glove = if (h.hand == Hand.LEFT) Joint.L_GL else Joint.R_GL
                val atImpact = c.poseAt(h.impactMs.toFloat())[glove].z
                val atGuard = c.keys.first().pose[glove].z
                assertTrue("$id ${h.impactMs}ms: $atImpact vs $atGuard", atImpact > atGuard + 0.2f)
            }
        }
    }

    @Test fun openingAndFeintMarks() {
        assertEquals(250, lib["guard_drop"]!!.marks.openMs)
        assertEquals(1, lib["jab_feint"]!!.marks.hits.size)
        assertEquals(2, lib["onetwo"]!!.marks.hits.size)
    }
}
```

- [ ] **Step 2: 실패 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.data.sparring.motion.MotionAssetsTest"`
Expected: FAIL — `NoSuchElementException`(좌표 폴더 없음).

- [ ] **Step 3: 생성 스크립트 쓰기** — `scripts/sparring-motion/handmade_motions.py`

```python
"""손으로 만든 상대 동작 10개 → app/src/main/assets/sparring/motions/*.json
실행(저장소 루트): python scripts/sparring-motion/handmade_motions.py
좌표: 미터, 원점 = 상대 골반 가운데, y 위, x 화면 오른쪽(상대의 왼쪽), z 나를 향하는 쪽. l/r 은 상대 기준.
2단계에서 Mixamo 에서 뽑은 파일로 같은 이름 그대로 바꿔 끼운다. 모양은 scripts/sparring-motion/preview.html 로 확인."""
import json
import pathlib

JOINTS = ["head", "neck", "lSh", "rSh", "lEl", "rEl", "lGl", "rGl", "lHip", "rHip", "lKn", "rKn", "lAn", "rAn"]
OUT = pathlib.Path(__file__).resolve().parents[2] / "app/src/main/assets/sparring/motions"

GUARD = {
    "head": (0.03, 1.60, 0.04), "neck": (0.02, 1.46, 0.00),
    "lSh": (0.19, 1.41, 0.06), "rSh": (-0.19, 1.39, -0.06),
    "lEl": (0.25, 1.17, 0.20), "rEl": (-0.23, 1.14, 0.06),
    "lGl": (0.13, 1.43, 0.33), "rGl": (-0.08, 1.44, 0.20),
    "lHip": (0.12, 0.95, 0.04), "rHip": (-0.12, 0.95, -0.04),
    "lKn": (0.21, 0.52, 0.16), "rKn": (-0.21, 0.50, -0.10),
    "lAn": (0.24, 0.07, 0.24), "rAn": (-0.27, 0.06, -0.22),
}


def p(base, **changes):
    d = dict(base)
    d.update(changes)
    return d


def lower(base, dy):
    """발목은 그대로 두고 몸 전체를 dy 만큼 올리거나 내린다(무릎 굽힘·숨쉬기)."""
    return {k: (v[0], v[1] + (0 if k in ("lAn", "rAn") else dy), v[2]) for k, v in base.items()}


TELL_JAB = p(GUARD, head=(0.04, 1.59, 0.03), lSh=(0.20, 1.40, 0.04), lEl=(0.29, 1.18, 0.15), lGl=(0.18, 1.37, 0.27))
JAB = p(GUARD, head=(0.00, 1.58, 0.08), neck=(0.01, 1.46, 0.05), lSh=(0.16, 1.42, 0.16), lEl=(0.10, 1.45, 0.54),
        lGl=(0.03, 1.48, 0.94), rGl=(-0.06, 1.45, 0.24))
JAB_BACK = p(GUARD, lSh=(0.18, 1.41, 0.10), lEl=(0.18, 1.30, 0.35), lGl=(0.10, 1.45, 0.45),
             rSh=(-0.21, 1.38, -0.10), rGl=(-0.12, 1.40, 0.14))
TELL_CROSS = p(GUARD, rSh=(-0.21, 1.38, -0.10), rEl=(-0.26, 1.12, 0.02), rGl=(-0.12, 1.40, 0.14), rHip=(-0.13, 0.95, -0.07))
CROSS = p(GUARD, head=(0.06, 1.58, 0.06), neck=(0.04, 1.46, 0.04), lSh=(0.21, 1.41, -0.02), rSh=(-0.14, 1.42, 0.16),
          rEl=(-0.08, 1.45, 0.55), rGl=(0.00, 1.48, 0.95), lGl=(0.10, 1.46, 0.26),
          lHip=(0.13, 0.95, -0.02), rHip=(-0.11, 0.95, 0.03))
TELL_HOOK = p(GUARD, head=(0.05, 1.59, 0.02), lSh=(0.20, 1.40, 0.00), lEl=(0.33, 1.30, 0.10), lGl=(0.30, 1.42, 0.22))
HOOK = p(GUARD, head=(-0.02, 1.58, 0.06), lSh=(0.15, 1.42, 0.15), lEl=(0.22, 1.46, 0.45), lGl=(-0.06, 1.50, 0.58),
         rGl=(-0.07, 1.45, 0.22))
TELL_UPPER = p(lower(GUARD, -0.04), rSh=(-0.20, 1.33, -0.04), rEl=(-0.22, 1.02, 0.10), rGl=(-0.12, 1.10, 0.16))
UPPER = p(GUARD, head=(0.04, 1.61, 0.05), rSh=(-0.15, 1.42, 0.12), rEl=(-0.12, 1.25, 0.45), rGl=(-0.02, 1.52, 0.62))
GUARD_DOWN = p(GUARD, head=(0.03, 1.61, 0.02), lEl=(0.27, 1.05, 0.12), rEl=(-0.25, 1.03, 0.02),
               lGl=(0.20, 1.12, 0.26), rGl=(-0.16, 1.10, 0.18))
FEINT_POP = p(TELL_JAB, lSh=(0.19, 1.41, 0.10), lEl=(0.20, 1.30, 0.30), lGl=(0.12, 1.42, 0.45))
HIT = p(GUARD, head=(0.10, 1.61, -0.10), neck=(0.05, 1.47, -0.04), lSh=(0.21, 1.42, 0.00), rSh=(-0.16, 1.40, -0.10),
        lEl=(0.33, 1.16, 0.10), lGl=(0.34, 1.30, 0.22), rEl=(-0.27, 1.12, 0.00), rGl=(-0.22, 1.30, 0.12))
BLOCK = p(GUARD, head=(0.03, 1.57, 0.02), lEl=(0.18, 1.25, 0.22), rEl=(-0.18, 1.24, 0.18),
          lGl=(0.07, 1.52, 0.28), rGl=(-0.07, 1.52, 0.26))


def clip(clip_id, keys, hits=(), open_=None):
    data = {
        "id": clip_id,
        "joints": JOINTS,
        "keys": [{"t": t, "pose": [[round(c, 3) for c in pose[j]] for j in JOINTS]} for t, pose in keys],
        "marks": {"hits": [{"tell": a, "impact": b, "hand": h} for a, b, h in hits], "end": keys[-1][0]},
    }
    if open_ is not None:
        data["marks"]["open"] = open_
    return data


CLIPS = [
    clip("guard", [(0, GUARD), (600, lower(GUARD, -0.012)), (1200, GUARD)]),
    clip("jab", [(0, GUARD), (300, TELL_JAB), (520, JAB), (850, GUARD)], hits=[(0, 520, "l")]),
    clip("cross", [(0, GUARD), (300, TELL_CROSS), (520, CROSS), (880, GUARD)], hits=[(0, 520, "r")]),
    clip("lead_hook", [(0, GUARD), (300, TELL_HOOK), (540, HOOK), (900, GUARD)], hits=[(0, 540, "l")]),
    clip("uppercut", [(0, GUARD), (300, TELL_UPPER), (540, UPPER), (900, GUARD)], hits=[(0, 540, "r")]),
    clip("onetwo", [(0, GUARD), (300, TELL_JAB), (520, JAB), (600, JAB_BACK), (820, CROSS), (1150, GUARD)],
         hits=[(0, 520, "l"), (600, 820, "r")]),
    clip("guard_drop", [(0, GUARD), (250, GUARD_DOWN), (950, GUARD_DOWN), (1200, GUARD)], open_=250),
    clip("jab_feint", [(0, GUARD), (300, TELL_JAB), (420, FEINT_POP), (700, GUARD)], hits=[(0, 520, "l")]),
    clip("hit_react", [(0, GUARD), (90, HIT), (450, GUARD)]),
    clip("block", [(0, GUARD), (80, BLOCK), (300, BLOCK), (500, GUARD)]),
]


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for c in CLIPS:
        (OUT / f"{c['id']}.json").write_text(json.dumps(c, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print(f"{len(CLIPS)}개 → {OUT}")


if __name__ == "__main__":
    main()
```

- [ ] **Step 4: 생성하고 시험 통과 확인**

Run: `python scripts/sparring-motion/handmade_motions.py`
Expected: `10개 → …\app\src\main\assets\sparring\motions`

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.data.sparring.motion.*"`
Expected: `BUILD SUCCESSFUL`, 시험 17개 통과.

- [ ] **Step 5: 미리보기 도구 쓰기** — `scripts/sparring-motion/preview.html`

```html
<!doctype html>
<html lang="ko">
<head>
<meta charset="utf-8">
<title>상대 동작 미리보기</title>
<style>
  body { margin: 0; padding: 16px; display: grid; gap: 12px; background: #0B0B0F; color: #F5F2EC; font-family: "Malgun Gothic", sans-serif; font-size: 14px; }
  .bar { display: flex; gap: 8px; flex-wrap: wrap; align-items: center; }
  button, select { background: #1E212B; color: #F5F2EC; border: 1px solid #3A3A42; border-radius: 8px; padding: 6px 10px; font: inherit; }
  button.on { border-color: #FFB020; color: #FFB020; }
  #cv { width: 800px; height: 360px; border-radius: 16px; }
  #tl { width: 800px; height: 28px; }
  small { color: #8A8A93; }
</style>
</head>
<body>
<div class="bar">
  <input type="file" id="files" accept=".json" multiple>
  <label>속도 <select id="speed"><option value="2">느리게</option><option value="1" selected>보통</option><option value="0.7">빠르게</option></select></label>
  <button id="pauseBtn">멈춤</button>
  <small id="info">app/src/main/assets/sparring/motions 의 json 파일을 모두 고르세요</small>
</div>
<div class="bar" id="list"></div>
<canvas id="cv" width="1600" height="720"></canvas>
<canvas id="tl" width="1600" height="56"></canvas>
<script>
// 앱(OpponentCanvas)과 같은 투영·그리기로 좌표 파일을 돌려 본다. 노란 띠 = 예비 동작~타격, 빨간 금 = 타격 순간, 초록 금 = 빈틈 시작.
const clips = {}; let cur = null, t0 = performance.now(), paused = false, lastT = 0;
const $ = id => document.getElementById(id);
$('files').onchange = async e => {
  for (const f of e.target.files) {
    try { const c = JSON.parse(await f.text()); clips[c.id] = c; } catch (err) { $('info').textContent = f.name + ' 읽기 실패: ' + err.message; }
  }
  if (!cur) cur = Object.keys(clips).sort()[0] || null;
  renderList();
};
$('pauseBtn').onclick = () => {
  paused = !paused; $('pauseBtn').textContent = paused ? '이어서' : '멈춤';
  if (!paused) t0 = performance.now() - lastT * Number($('speed').value);
};
function renderList() {
  const box = $('list'); box.innerHTML = '';
  Object.keys(clips).sort().forEach(id => {
    const b = document.createElement('button'); b.textContent = id; b.className = id === cur ? 'on' : '';
    b.onclick = () => { cur = id; t0 = performance.now(); renderList(); }; box.appendChild(b);
  });
}
const ease = u => u * u * (3 - 2 * u);
function poseAt(c, t) {
  const k = c.keys; if (t <= 0) return k[0].pose;
  const last = k[k.length - 1]; if (t >= last.t) return last.pose;
  let i = 0; while (k[i + 1].t <= t) i++;
  const a = k[i], b = k[i + 1], u = ease((t - a.t) / (b.t - a.t));
  return a.pose.map((p, j) => p.map((v, n) => v + (b.pose[j][n] - v) * u));
}
function telegraph(c, t) {
  for (const h of c.marks.hits || []) {
    const ramp = Math.max(1, Math.min(300, h.impact - h.tell));
    if (t >= h.tell && t <= h.impact) return [Math.min(1, (t - h.tell) / ramp), h.hand];
    if (t > h.impact && t <= h.impact + 150) return [1 - (t - h.impact) / 150, h.hand];
  }
  return [0, null];
}
function project(cam, p) { const s = cam.F / Math.max(0.3, cam.D - p[2]); return { x: cam.cx + p[0] * s, y: cam.cy + (cam.eye - p[1]) * s, s }; }
function arena(ctx, w, h, cam) {
  const g = ctx.createLinearGradient(0, 0, 0, h); g.addColorStop(0, '#1B1C24'); g.addColorStop(1, '#0B0B0F');
  ctx.fillStyle = g; ctx.fillRect(0, 0, w, h);
  const f = [[-3.2, 0, -1.8], [3.2, 0, -1.8], [3.2, 0, 1.6], [-3.2, 0, 1.6]].map(p => project(cam, p));
  ctx.fillStyle = '#17181F'; ctx.beginPath(); f.forEach((q, i) => i ? ctx.lineTo(q.x, q.y) : ctx.moveTo(q.x, q.y)); ctx.fill();
  [0.45, 0.85, 1.25].forEach(y => { const a = project(cam, [-3.2, y, -1.8]), b = project(cam, [3.2, y, -1.8]);
    ctx.strokeStyle = 'rgba(200,16,46,.55)'; ctx.lineWidth = 2.2; ctx.beginPath(); ctx.moveTo(a.x, a.y); ctx.lineTo(b.x, b.y); ctx.stroke(); });
}
function fighter(ctx, cam, P, glow, hand) {
  const J = {}; for (const k in P) J[k] = project(cam, P[k]);
  ctx.fillStyle = 'rgba(0,0,0,.55)';
  ctx.beginPath(); ctx.ellipse((J.lAn.x + J.rAn.x) / 2, (J.lAn.y + J.rAn.y) / 2 + 4, Math.abs(J.lAn.x - J.rAn.x) * 0.9 + 24, 10, 0, 0, Math.PI * 2); ctx.fill();
  const items = [];
  const seg = (a, b, th, col) => items.push({ z: (P[a][2] + P[b][2]) / 2, draw() {
    const A = J[a], B = J[b], w = th * (A.s + B.s) / 2; ctx.lineCap = 'round';
    ctx.strokeStyle = '#0A0A0D'; ctx.lineWidth = w + 3; ctx.beginPath(); ctx.moveTo(A.x, A.y); ctx.lineTo(B.x, B.y); ctx.stroke();
    ctx.strokeStyle = col; ctx.lineWidth = w; ctx.beginPath(); ctx.moveTo(A.x, A.y); ctx.lineTo(B.x, B.y); ctx.stroke(); } });
  const LIMB = '#30333F', LEG = '#22242C';
  seg('lHip', 'lKn', .15, LEG); seg('lKn', 'lAn', .11, LEG); seg('rHip', 'rKn', .15, LEG); seg('rKn', 'rAn', .11, LEG);
  items.push({ z: 0, draw() {
    ctx.fillStyle = '#30333F'; ctx.strokeStyle = '#0A0A0D'; ctx.lineWidth = 3; ctx.lineJoin = 'round';
    ctx.beginPath(); ctx.moveTo(J.lSh.x + 6, J.lSh.y); ctx.lineTo(J.rSh.x - 6, J.rSh.y); ctx.lineTo(J.rHip.x - 2, J.rHip.y); ctx.lineTo(J.lHip.x + 2, J.lHip.y); ctx.closePath(); ctx.stroke(); ctx.fill();
    ctx.strokeStyle = '#C8102E'; ctx.lineWidth = 5; ctx.beginPath(); ctx.moveTo(J.rHip.x - 2, J.rHip.y); ctx.lineTo(J.lHip.x + 2, J.lHip.y); ctx.stroke(); } });
  seg('neck', 'head', .09, LIMB); seg('rSh', 'rEl', .095, LIMB); seg('rEl', 'rGl', .085, LIMB); seg('lSh', 'lEl', .095, LIMB); seg('lEl', 'lGl', .085, LIMB);
  items.push({ z: P.head[2], draw() {
    const H = J.head, r = 0.118 * H.s; ctx.fillStyle = '#3A0E16'; ctx.strokeStyle = '#0A0A0D'; ctx.lineWidth = 3;
    ctx.beginPath(); ctx.arc(H.x, H.y, r, 0, Math.PI * 2); ctx.stroke(); ctx.fill();
    ctx.fillStyle = '#121318'; ctx.beginPath(); ctx.ellipse(H.x, H.y + r * 0.18, r * 0.55, r * 0.62, 0, 0, Math.PI * 2); ctx.fill(); } });
  const glove = (k, tell) => items.push({ z: P[k][2] + 0.01, draw() {
    const G = J[k], r = 0.088 * G.s;
    if (tell && glow > 0) { const h = ctx.createRadialGradient(G.x, G.y, r * 0.6, G.x, G.y, r * 2.6);
      h.addColorStop(0, `rgba(255,176,32,${0.55 * glow})`); h.addColorStop(1, 'rgba(255,176,32,0)'); ctx.fillStyle = h; ctx.beginPath(); ctx.arc(G.x, G.y, r * 2.6, 0, Math.PI * 2); ctx.fill(); }
    ctx.fillStyle = '#C8102E'; ctx.strokeStyle = tell && glow > 0.3 ? `rgba(255,176,32,${glow})` : '#0A0A0D'; ctx.lineWidth = 3;
    ctx.beginPath(); ctx.arc(G.x, G.y, r, 0, Math.PI * 2); ctx.fill(); ctx.stroke(); } });
  glove('rGl', hand === 'r'); glove('lGl', hand === 'l');
  items.sort((a, b) => a.z - b.z).forEach(i => i.draw());
}
function timeline(c, t, end) {
  const ctx = $('tl').getContext('2d'); ctx.setTransform(2, 0, 0, 2, 0, 0);
  ctx.fillStyle = '#15161B'; ctx.fillRect(0, 0, 800, 28);
  const X = ms => 10 + (ms / (end + 400)) * 780;
  ctx.fillStyle = '#3A3A42'; ctx.fillRect(X(0), 12, X(end) - X(0), 4);
  for (const hm of c.marks.hits || []) { ctx.fillStyle = '#FFB020'; ctx.fillRect(X(hm.tell), 10, X(hm.impact) - X(hm.tell), 8); ctx.fillStyle = '#C8102E'; ctx.fillRect(X(hm.impact) - 1, 4, 3, 20); }
  if (c.marks.open != null) { ctx.fillStyle = '#3DDC97'; ctx.fillRect(X(c.marks.open) - 1, 4, 3, 20); }
  ctx.fillStyle = '#F5F2EC'; ctx.fillRect(X(t) - 1, 0, 2, 28);
}
function frame(now) {
  const ctx = $('cv').getContext('2d'); ctx.setTransform(2, 0, 0, 2, 0, 0);
  const w = 800, h = 360, cam = { F: h * 0.92, D: 2.6, eye: 1.45, cx: w / 2, cy: h * 0.36 };
  arena(ctx, w, h, cam);
  const c = clips[cur];
  if (c) {
    const sp = Number($('speed').value), end = c.keys[c.keys.length - 1].t;
    const t = paused ? lastT : ((now - t0) / sp) % (end + 400);
    lastT = t;
    const pose = poseAt(c, Math.min(t, end)), P = {}; c.joints.forEach((n, i) => P[n] = pose[i]);
    const [g, hand] = telegraph(c, t);
    fighter(ctx, cam, P, g, hand);
    timeline(c, t, end);
    $('info').textContent = `${c.id} · ${Math.round(t)} / ${end}ms`;
  }
  requestAnimationFrame(frame);
}
requestAnimationFrame(frame);
</script>
</body>
</html>
```

- [ ] **Step 6: 눈으로 확인**

`scripts/sparring-motion/preview.html` 을 브라우저(3번 모니터)로 열고, 생성된 JSON 10개를 모두 고른다. 동작마다 확인:
- `jab`·`cross`·`lead_hook`·`uppercut`·`onetwo` — 노란 띠 동안 해당 글러브가 빛나고, 빨간 금에서 주먹이 가장 앞(크게)이다. 훅은 옆에서 돌아 들어오고, 어퍼는 아래에서 올라온다.
- `guard_drop` — 초록 금부터 두 손이 가슴 아래로 내려가 있다.
- `jab_feint` — 잽 예비 동작 뒤 주먹이 반쯤만 나오다 돌아간다.
- `hit_react` — 고개가 뒤로 젖혀졌다 돌아온다. `block` — 두 글러브가 얼굴 앞으로 모인다.
어색하면 `handmade_motions.py` 의 자세 숫자만 고치고 Step 4 를 다시 실행한다.

- [ ] **Step 7: 커밋**

```bash
git add scripts/sparring-motion/handmade_motions.py scripts/sparring-motion/preview.html app/src/main/assets/sparring/motions app/src/test/java/com/unboundapex/octalink/data/sparring/motion/TestClips.kt app/src/test/java/com/unboundapex/octalink/data/sparring/motion/MotionAssetsTest.kt
git commit -m "가상 스파링: 손으로 만든 상대 동작 10개, 좌표 미리보기 도구

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 4: 키와 상황 대본, 라운드 짜기

**Files:**
- Create: `app/src/main/java/com/unboundapex/octalink/data/sparring/script/Action.kt`
- Create: `app/src/main/java/com/unboundapex/octalink/data/sparring/script/Scenario.kt`
- Create: `app/src/main/java/com/unboundapex/octalink/data/sparring/script/ScenarioDeck.kt`
- Create: `app/src/main/java/com/unboundapex/octalink/data/sparring/script/RoundPlanner.kt`
- Test: `app/src/test/java/com/unboundapex/octalink/data/sparring/script/ScenarioDeckTest.kt`
- Test: `app/src/test/java/com/unboundapex/octalink/data/sparring/script/RoundPlannerTest.kt`

**Interfaces:**
- Consumes: `TestClips.realLibrary()`(시험), `MotionClip.marks`.
- Produces: `enum Action(label, arrow, side)`(`chip`, `isDefense`), `enum ScenarioKind { ATTACK, OPENING, FEINT }`, `Choice(label, correct, why)`, `Scenario(id, title, situation, kind, clipId, defenses, counter, choices)`(`answerChips`), `ScenarioDeck.all: List<Scenario>`, `RoundPlanner(deck, random)`(`record(id, success)`, `weight(id)`, `next(): Scenario`).

- [ ] **Step 1: 실패하는 시험 쓰기**

`ScenarioDeckTest.kt`:

```kotlin
package com.unboundapex.octalink.data.sparring.script

import com.unboundapex.octalink.data.sparring.motion.TestClips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScenarioDeckTest {
    private val lib = TestClips.realLibrary()
    private val deck = ScenarioDeck.all

    @Test fun eightUniqueScenarios() {
        assertEquals(8, deck.size)
        assertEquals(8, deck.map { it.id }.toSet().size)
    }

    @Test fun everyScenarioMatchesItsMotion() {
        for (s in deck) {
            val clip = lib[s.clipId]
            assertNotNull("${s.id}: ${s.clipId} 동작 없음", clip)
            val hits = clip!!.marks.hits
            when (s.kind) {
                ScenarioKind.ATTACK -> {
                    assertEquals("${s.id}: 주먹 수와 방어 수", hits.size, s.defenses.size)
                    assertTrue(s.id, s.defenses.all { it.isDefense })
                }
                ScenarioKind.OPENING -> {
                    assertNotNull(s.id, clip.marks.openMs)
                    assertTrue(s.id, s.defenses.isEmpty() && s.counter.isNotEmpty())
                }
                ScenarioKind.FEINT -> {
                    assertEquals(s.id, 1, hits.size)
                    assertTrue(s.id, s.defenses.isEmpty() && s.counter.isEmpty())
                }
            }
            assertTrue("${s.id}: 반격은 공격 키만", s.counter.none { it.isDefense })
        }
    }

    @Test fun learnChoices_threeWithExactlyOneCorrect() {
        for (s in deck) {
            assertEquals(s.id, 3, s.choices.size)
            assertEquals(s.id, 1, s.choices.count { it.correct })
            assertTrue(s.id, s.choices.all { it.label.isNotBlank() && it.why.isNotBlank() })
        }
    }

    @Test fun answerChips() {
        val s = deck.first { it.id == "onetwo_slip_slip_hook" }
        assertEquals(listOf("→ 슬립", "← 슬립", "훅"), s.answerChips)
    }
}
```

`RoundPlannerTest.kt`:

```kotlin
package com.unboundapex.octalink.data.sparring.script

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RoundPlannerTest {
    private fun sc(id: String) = Scenario(id, id, "", ScenarioKind.FEINT, "jab_feint", emptyList(), emptyList(), emptyList())

    @Test fun sameSeed_sameOrder() {
        val deck = listOf(sc("a"), sc("b"), sc("c"))
        val x = RoundPlanner(deck, Random(7))
        val y = RoundPlanner(deck, Random(7))
        assertEquals(List(20) { x.next().id }, List(20) { y.next().id })
    }

    @Test fun neverSameTwiceInARow() {
        val p = RoundPlanner(listOf(sc("a"), sc("b")), Random(1))
        val seq = List(50) { p.next().id }
        assertTrue(seq.zipWithNext().none { (a, b) -> a == b })
    }

    @Test fun singleScenarioRepeats() {
        val p = RoundPlanner(listOf(sc("a")), Random(1))
        assertEquals(listOf("a", "a", "a"), List(3) { p.next().id })
    }

    @Test fun weakScenarioComesMoreOften() {
        val p = RoundPlanner(listOf(sc("a"), sc("b"), sc("c")), Random(3))
        repeat(5) { p.record("a", false); p.record("b", true); p.record("c", true) }
        assertEquals(3.0, p.weight("a"), 1e-9)
        assertEquals(1.0, p.weight("b"), 1e-9)
        val counts = List(3000) { p.next().id }.groupingBy { it }.eachCount()
        // 연속 금지 때문에 이론값은 a:b = 1.5:1 — 여유를 두고 1.3 배 넘게.
        assertTrue("$counts", counts.getValue("a") > counts.getValue("b") * 1.3)
    }
}
```

- [ ] **Step 2: 실패 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.data.sparring.script.*"`
Expected: 컴파일 실패(`Unresolved reference: Scenario`).

- [ ] **Step 3: 구현**

`Action.kt`:

```kotlin
package com.unboundapex.octalink.data.sparring.script

enum class ActionSide { DEFENSE, ATTACK }

/**
 * 키 9개. 좌우는 **내 기준**(화면 기준). 3단계에서 쉐도우 코치 `Technique` 과 대응표를 둔다.
 * 2단계(킥·테이크다운)에서 키를 더할 때는 여기와 `ui/screens/sparring/PadLayout.kt` 만 고친다.
 */
enum class Action(val label: String, val arrow: String?, val side: ActionSide) {
    GUARD("가드", "↑", ActionSide.DEFENSE),
    SLIP_LEFT("슬립", "←", ActionSide.DEFENSE),
    SLIP_RIGHT("슬립", "→", ActionSide.DEFENSE),
    DUCK_LEFT("더킹", "↙", ActionSide.DEFENSE),
    DUCK_RIGHT("더킹", "↘", ActionSide.DEFENSE),
    JAB("원", null, ActionSide.ATTACK),
    CROSS("투", null, ActionSide.ATTACK),
    HOOK("훅", null, ActionSide.ATTACK),
    UPPERCUT("어퍼", null, ActionSide.ATTACK);

    /** 지시 칩 글자 — "→ 슬립", "투". */
    val chip: String get() = if (arrow != null) "$arrow $label" else label

    val isDefense: Boolean get() = side == ActionSide.DEFENSE
}
```

`Scenario.kt`:

```kotlin
package com.unboundapex.octalink.data.sparring.script

/** ATTACK = 상대가 친다(방어 → 반격), OPENING = 상대 가드가 내려간다(공격), FEINT = 속임 동작(참기). */
enum class ScenarioKind { ATTACK, OPENING, FEINT }

/** 배우기 보기 하나와 해설. */
data class Choice(val label: String, val correct: Boolean, val why: String)

/** 상황 하나 — 설계 문서 2장의 표. */
data class Scenario(
    val id: String,
    /** 결과 화면 이름 — "잽 → 슬립·투". */
    val title: String,
    /** 배우기 질문 위 작은 글씨 — "상대가 잽을 냅니다". */
    val situation: String,
    val kind: ScenarioKind,
    val clipId: String,
    /** ATTACK: 상대 주먹마다 정답 방어 하나(순서대로). 그 밖에는 빈 목록. */
    val defenses: List<Action>,
    /** 마지막에 넣을 공격 키 순서. FEINT 와 반격 없는 방어 상황은 빈 목록. */
    val counter: List<Action>,
    /** 배우기 보기 3개 — 정답은 정확히 1개. */
    val choices: List<Choice>,
) {
    /** 연습 화면 지시 칩 — 방어들 다음 반격. */
    val answerChips: List<String> get() = (defenses + counter).map { it.chip }
}
```

`ScenarioDeck.kt`:

```kotlin
package com.unboundapex.octalink.data.sparring.script

import com.unboundapex.octalink.data.sparring.script.Action.CROSS
import com.unboundapex.octalink.data.sparring.script.Action.DUCK_RIGHT
import com.unboundapex.octalink.data.sparring.script.Action.GUARD
import com.unboundapex.octalink.data.sparring.script.Action.HOOK
import com.unboundapex.octalink.data.sparring.script.Action.JAB
import com.unboundapex.octalink.data.sparring.script.Action.SLIP_LEFT
import com.unboundapex.octalink.data.sparring.script.Action.SLIP_RIGHT

/**
 * 첫 상황 8개 — **초안. 정답과 더킹 방향은 코치님 감수가 필요하다**(감수 전에는 테스터에게 열지 않는다).
 * 오답 보기에는 실제로 흔한 실수를 쓴다(첫 스파링 체크리스트의 "등 돌리지 않기" 등).
 */
object ScenarioDeck {
    val all: List<Scenario> = listOf(
        Scenario(
            "jab_slip_cross", "잽 → 슬립·투", "상대가 잽을 냅니다", ScenarioKind.ATTACK, "jab",
            listOf(SLIP_RIGHT), listOf(CROSS),
            listOf(
                Choice("→ 슬립하고 투", true, "바깥쪽으로 빠지면 상대 왼손이 어깨 위로 지나가고, 비어 있는 얼굴에 투가 들어가요."),
                Choice("눈 감고 등 돌리기", false, "등을 돌리면 더 위험해요. 가드를 올리고 상대를 보면서 피해야 해요."),
                Choice("제자리에서 같이 잽", false, "피하지 않고 같이 내면 상대 잽을 그대로 맞아요. 먼저 머리를 빼야 해요."),
            ),
        ),
        Scenario(
            "onetwo_guard_return", "원투 → 가드·원투", "상대가 원투를 냅니다", ScenarioKind.ATTACK, "onetwo",
            listOf(GUARD, GUARD), listOf(JAB, CROSS),
            listOf(
                Choice("가드로 두 번 막고 원투", true, "두 주먹을 가드로 받고 바로 원투로 돌려주면, 상대가 손을 거두는 순간이 빈틈이 돼요."),
                Choice("뒤돌아 물러나기", false, "등을 보이면 다음 주먹을 볼 수 없어요. 막고 바로 돌려줘야 해요."),
                Choice("손을 내리고 고개 숙이기", false, "손을 내리면 두 번째 주먹이 그대로 들어와요. 가드는 얼굴 앞에 둬요."),
            ),
        ),
        Scenario(
            "hook_duck_hook", "왼훅 → 더킹·훅", "상대가 왼훅을 냅니다", ScenarioKind.ATTACK, "lead_hook",
            listOf(DUCK_RIGHT), listOf(HOOK),
            listOf(
                Choice("↘ 더킹하고 훅", true, "무릎을 굽혀 훅 아래로 빠지면 주먹이 머리 위로 지나가고, 일어서며 훅을 돌려줄 수 있어요."),
                Choice("옆으로 슬립", false, "훅은 옆에서 휘어 들어와서, 옆으로 머리만 빼면 따라와 맞기 쉬워요. 아래로 빠지는 게 안전해요."),
                Choice("뒤로 젖히며 버티기", false, "몸을 뒤로 젖히면 중심이 무너지고 다음 주먹을 못 봐요."),
            ),
        ),
        Scenario(
            "cross_slip_hook", "투 → 슬립·훅", "상대가 오른손 스트레이트를 냅니다", ScenarioKind.ATTACK, "cross",
            listOf(SLIP_LEFT), listOf(HOOK),
            listOf(
                Choice("← 슬립하고 훅", true, "왼쪽으로 빠지면 상대 오른손이 바깥으로 흘러가고, 열린 옆얼굴에 훅이 들어가요."),
                Choice("눈 감고 버티기", false, "눈을 감으면 피할 수도 막을 수도 없어요. 끝까지 상대를 봐요."),
                Choice("→ 슬립하고 투", false, "안쪽으로 빠지면 상대 왼손이 바로 따라올 수 있어요. 처음엔 바깥쪽으로 빠지는 걸 익혀요."),
            ),
        ),
        Scenario(
            "opening_onetwo", "빈틈 → 원투", "상대 가드가 내려갑니다", ScenarioKind.OPENING, "guard_drop",
            emptyList(), listOf(JAB, CROSS),
            listOf(
                Choice("바로 원투", true, "가드가 내려간 순간이 기회예요. 가장 빠른 원투로 바로 들어가요."),
                Choice("가드 올리고 기다리기", false, "기다리면 상대가 가드를 다시 올려요. 빈틈은 짧아요."),
                Choice("크게 훅 한 방", false, "크게 휘두르면 늦어서 상대가 다시 막아요. 빈틈엔 곧고 빠른 주먹이 먼저예요."),
            ),
        ),
        Scenario(
            "uppercut_guard", "어퍼 → 가드", "상대가 어퍼를 냅니다", ScenarioKind.ATTACK, "uppercut",
            listOf(GUARD), emptyList(),
            listOf(
                Choice("가드로 막기", true, "어퍼는 아래에서 올라와요. 팔꿈치를 붙이고 가드를 단단히 하면 막을 수 있어요."),
                Choice("↘ 더킹", false, "아래에서 올라오는 주먹이라, 고개를 숙이면 오히려 얼굴이 주먹 쪽으로 가요."),
                Choice("고개 들고 뒤로 젖히기", false, "턱을 들면 더 위험해요. 턱은 당기고 가드는 올려요."),
            ),
        ),
        Scenario(
            "jab_feint_hold", "잽 속임 → 참기", "상대가 잽을 내려는 것 같습니다", ScenarioKind.FEINT, "jab_feint",
            emptyList(), emptyList(),
            listOf(
                Choice("가드 유지하고 지켜보기", true, "속임 동작에 움찔하면 상대가 진짜 공격을 넣을 틈이 생겨요. 가드를 지키고 끝까지 봐요."),
                Choice("→ 슬립", false, "주먹이 안 나왔는데 먼저 움직이면, 상대는 내가 움직인 쪽으로 진짜 주먹을 넣어요."),
                Choice("눈 감기", false, "눈을 감으면 진짜 공격이 와도 못 봐요."),
            ),
        ),
        Scenario(
            "onetwo_slip_slip_hook", "원투 → 슬립·슬립·훅", "상대가 원투를 냅니다", ScenarioKind.ATTACK, "onetwo",
            listOf(SLIP_RIGHT, SLIP_LEFT), listOf(HOOK),
            listOf(
                Choice("→ 슬립, ← 슬립 하고 훅", true, "잽은 바깥으로, 투는 반대쪽으로 빠지면 두 주먹이 모두 지나가고 훅을 돌려줄 수 있어요."),
                Choice("같은 쪽으로 두 번 슬립", false, "같은 쪽으로 두 번 빠지면 두 번째 주먹이 그쪽으로 따라와요."),
                Choice("뒤로 크게 물러나기만", false, "물러나기만 하면 상대가 계속 밀고 들어와요. 피하면서 돌려줄 기회를 봐요."),
            ),
        ),
    )
}
```

`RoundPlanner.kt`:

```kotlin
package com.unboundapex.octalink.data.sparring.script

import kotlin.random.Random

/**
 * 연습 라운드에서 다음 상황 고르기. 성공률이 낮은 상황을 더 자주 낸다.
 * 가중치 = 1 + 2 × 실패율(시도 없으면 실패율 0.5). 상황이 둘 이상이면 직전 상황은 바로 다시 내지 않는다.
 */
class RoundPlanner(private val deck: List<Scenario>, private val random: Random) {
    init {
        require(deck.isNotEmpty()) { "상황이 하나 이상 있어야 합니다" }
    }

    private val tries = mutableMapOf<String, Int>()
    private val wins = mutableMapOf<String, Int>()
    private var last: String? = null

    fun record(id: String, success: Boolean) {
        tries[id] = (tries[id] ?: 0) + 1
        if (success) wins[id] = (wins[id] ?: 0) + 1
    }

    fun weight(id: String): Double {
        val t = tries[id] ?: 0
        val fail = if (t == 0) 0.5 else 1.0 - (wins[id] ?: 0).toDouble() / t
        return 1.0 + 2.0 * fail
    }

    fun next(): Scenario {
        val pool = if (deck.size > 1) deck.filter { it.id != last } else deck
        var r = random.nextDouble() * pool.sumOf { weight(it.id) }
        for (s in pool) {
            r -= weight(s.id)
            if (r < 0) {
                last = s.id
                return s
            }
        }
        return pool.last().also { last = it.id }
    }
}
```

- [ ] **Step 4: 통과 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.data.sparring.script.*"`
Expected: `BUILD SUCCESSFUL`, 시험 8개 통과.

- [ ] **Step 5: 커밋**

```bash
git add app/src/main/java/com/unboundapex/octalink/data/sparring/script app/src/test/java/com/unboundapex/octalink/data/sparring/script
git commit -m "가상 스파링: 키 9개, 첫 상황 8개(코치 감수 전 초안), 라운드 짜기

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 5: 판정기

**Files:**
- Create: `app/src/main/java/com/unboundapex/octalink/data/sparring/judge/JudgeTypes.kt`
- Create: `app/src/main/java/com/unboundapex/octalink/data/sparring/judge/ResponseJudge.kt`
- Test: `app/src/test/java/com/unboundapex/octalink/data/sparring/judge/ResponseJudgeTest.kt`

**Interfaces:**
- Consumes: `Action`, `Scenario`, `ScenarioKind`, `MotionClip`.
- Produces: `InputEvent(action, atMs, source)`, `enum Verdict(label, success, hurt)` = `PERFECT, GOOD, DODGED, PARTIAL, HURT_LATE, HURT_WRONG, HURT_EARLY, RESISTED, FLINCHED, MISSED`, `ScenarioResult(scenarioId, verdict, reactionMs, score, wasted)`, `sealed JudgeEvent` = `Dodged(hitIndex, reactionMs)`, `Hurt(hitIndex, reason)`, `CounterLanded(index, action, last)`, `CounterBlocked`, `Flinched`, `Resisted`, `Missed`, `Wasted`, `Finished(result)`, `JudgeTiming`, `Points`, `HitWindow(tellMs, impactMs)`, `JudgePlan(…)`·`JudgePlan.of(scenario, clip, clipStartMs, scale)`, `ResponseJudge(plan)`(`press(InputEvent)`, `tick(nowMs)`, `finished`, `result()`).

판정 규칙(설계 문서 4장, 모든 시간 × 속도 배수):
- 방어 판정 시간 = 예비 동작 시작 ~ 타격 순간 + 60ms. 그 안의 처음 키 하나만 센다. 정답 방향이면 피함(누른 순간 알림), 틀린 키(공격 키 포함)면 맞음 — 맞음은 **타격 순간**에 알린다.
- 예비 동작 시작 전 250ms 안의 방어 키 = 빨라요(맞음). 그보다 이르면 헛손질(−10점).
- 반격: 마지막 주먹을 피한 뒤 타격 순간 + 900ms 안에 첫 키, 다음 키는 앞 키 + 450ms 안. 다른 키가 끼면 막힘. 시간이 지나면 거기서 끝(ATTACK 은 DODGED).
- 빈틈: 빈틈 시작 ~ +700ms 안에 첫 공격 키. 방어 키면 기회 놓침. 일부만 넣으면 PARTIAL.
- 속임: 예비 동작 시작 ~ 타격 순간 + 60ms 동안 아무 키도 안 누르면 RESISTED(+30), 누르면 FLINCHED.
- 퍼펙트 = 끝까지 성공 + 가장 느린 반응 ≤ 350ms → 점수 1.5배(반올림). 점수: 피함 +30, 반격 한 대 +20, 헛손질 −10.

- [ ] **Step 1: 실패하는 시험 쓰기**

```kotlin
package com.unboundapex.octalink.data.sparring.judge

import com.unboundapex.octalink.data.sparring.motion.Hand
import com.unboundapex.octalink.data.sparring.motion.HitMark
import com.unboundapex.octalink.data.sparring.motion.MotionClip
import com.unboundapex.octalink.data.sparring.motion.MotionKey
import com.unboundapex.octalink.data.sparring.motion.MotionMarks
import com.unboundapex.octalink.data.sparring.motion.Pose
import com.unboundapex.octalink.data.sparring.motion.Vec3
import com.unboundapex.octalink.data.sparring.script.Action
import com.unboundapex.octalink.data.sparring.script.Action.CROSS
import com.unboundapex.octalink.data.sparring.script.Action.GUARD
import com.unboundapex.octalink.data.sparring.script.Action.HOOK
import com.unboundapex.octalink.data.sparring.script.Action.JAB
import com.unboundapex.octalink.data.sparring.script.Action.SLIP_LEFT
import com.unboundapex.octalink.data.sparring.script.Action.SLIP_RIGHT
import com.unboundapex.octalink.data.sparring.script.Scenario
import com.unboundapex.octalink.data.sparring.script.ScenarioKind
import org.junit.Assert.assertEquals
import org.junit.Test

class ResponseJudgeTest {
    private fun attack(
        defenses: List<Action> = listOf(SLIP_RIGHT),
        counter: List<Action> = listOf(CROSS),
        hits: List<HitWindow> = listOf(HitWindow(1000, 1520)),
        scale: Float = 1f,
    ) = ResponseJudge(JudgePlan("s", ScenarioKind.ATTACK, hits, null, defenses, counter, scale))

    private fun opening() = ResponseJudge(JudgePlan("o", ScenarioKind.OPENING, emptyList(), 1000, emptyList(), listOf(JAB, CROSS), 1f))
    private fun feint() = ResponseJudge(JudgePlan("f", ScenarioKind.FEINT, listOf(HitWindow(1000, 1520)), null, emptyList(), emptyList(), 1f))
    private fun ResponseJudge.key(a: Action, t: Long) = press(InputEvent(a, t))
    private fun List<JudgeEvent>.finished() = filterIsInstance<JudgeEvent.Finished>().single().result
    private val none = emptyList<JudgeEvent>()

    @Test fun fastDodgeAndCounter_isPerfect() {
        val j = attack()
        assertEquals(listOf(JudgeEvent.Dodged(0, 200)), j.key(SLIP_RIGHT, 1200))
        assertEquals(none, j.tick(1520))
        val ev = j.key(CROSS, 1700)
        assertEquals(JudgeEvent.CounterLanded(0, CROSS, true), ev[0])
        val r = ev.finished()
        assertEquals(Verdict.PERFECT, r.verdict)
        assertEquals(200L, r.reactionMs)
        assertEquals(75, r.score)   // (30 + 20) × 1.5
    }

    @Test fun slowDodge_isGood() {
        val j = attack()
        j.key(SLIP_RIGHT, 1400)   // 반응 400ms > 350
        val r = j.key(CROSS, 1600).finished()
        assertEquals(Verdict.GOOD, r.verdict)
        assertEquals(50, r.score)
    }

    @Test fun noKey_hurtLateAfterGrace() {
        val j = attack()
        assertEquals(none, j.tick(1580))   // 타격 순간 + 60ms 까지는 기다린다
        val ev = j.tick(1581)
        assertEquals(JudgeEvent.Hurt(0, Verdict.HURT_LATE), ev[0])
        assertEquals(Verdict.HURT_LATE, ev.finished().verdict)
    }

    @Test fun wrongDirection_hurtArrivesAtImpact() {
        val j = attack()
        assertEquals(none, j.key(SLIP_LEFT, 1200))
        assertEquals(none, j.tick(1519))
        val ev = j.tick(1520)
        assertEquals(JudgeEvent.Hurt(0, Verdict.HURT_WRONG), ev[0])
        assertEquals(Verdict.HURT_WRONG, ev.finished().verdict)
    }

    @Test fun attackKeyBeforeDefending_isWrong() {
        val j = attack()
        j.key(CROSS, 1200)
        assertEquals(Verdict.HURT_WRONG, j.tick(1520).finished().verdict)
    }

    @Test fun earlyGuess_isHurtEarly_butFarEarlyIsWasted() {
        val far = attack()
        assertEquals(listOf(JudgeEvent.Wasted), far.key(SLIP_RIGHT, 749))
        val near = attack()
        near.key(SLIP_RIGHT, 750)
        assertEquals(Verdict.HURT_EARLY, near.tick(1520).finished().verdict)
    }

    @Test fun onlyFirstDefenseCounts_secondKeyBreaksCounter() {
        val j = attack()
        j.key(SLIP_RIGHT, 1200)
        val ev = j.key(SLIP_LEFT, 1250)
        assertEquals(JudgeEvent.CounterBlocked, ev[0])
        assertEquals(Verdict.DODGED, ev.finished().verdict)
        assertEquals(30, ev.finished().score)
    }

    @Test fun counterWindowAndGap() {
        val late = attack()
        late.key(SLIP_RIGHT, 1200)
        assertEquals(Verdict.DODGED, late.tick(2421).finished().verdict)   // 1520 + 900 지남
        val gap = attack(counter = listOf(JAB, CROSS))
        gap.key(SLIP_RIGHT, 1200); gap.key(JAB, 1600)
        assertEquals(Verdict.DODGED, gap.tick(2051).finished().verdict)    // 1600 + 450 지남
        val ok = attack(counter = listOf(JAB, CROSS))
        ok.key(SLIP_RIGHT, 1200); ok.key(JAB, 1600)
        assertEquals(Verdict.PERFECT, ok.key(CROSS, 2050).finished().verdict)
    }

    @Test fun twoPunches_eachJudged() {
        val hits = listOf(HitWindow(1000, 1520), HitWindow(1600, 1820))
        val j = attack(defenses = listOf(SLIP_RIGHT, SLIP_LEFT), counter = listOf(HOOK), hits = hits)
        j.key(SLIP_RIGHT, 1100); j.key(SLIP_LEFT, 1700)
        val r = j.key(HOOK, 1900).finished()
        assertEquals(Verdict.PERFECT, r.verdict)
        assertEquals(120, r.score)   // (30 + 30 + 20) × 1.5
        val hurt = attack(defenses = listOf(SLIP_RIGHT, SLIP_LEFT), counter = listOf(HOOK), hits = hits)
        hurt.key(SLIP_RIGHT, 1100)
        val ev = hurt.tick(1881)
        assertEquals(JudgeEvent.Hurt(1, Verdict.HURT_LATE), ev[0])
        assertEquals(30, ev.finished().score)
    }

    @Test fun guardOnly_noCounterNeeded() {
        val j = attack(defenses = listOf(GUARD), counter = emptyList())
        assertEquals(Verdict.PERFECT, j.key(GUARD, 1200).finished().verdict)
    }

    @Test fun openingRules() {
        val good = opening()
        good.key(JAB, 1100)
        assertEquals(Verdict.PERFECT, good.key(CROSS, 1400).finished().verdict)
        val guard = opening()
        val ev = guard.key(GUARD, 1100)
        assertEquals(JudgeEvent.Missed, ev[0])
        assertEquals(Verdict.MISSED, ev.finished().verdict)
        assertEquals(Verdict.MISSED, opening().tick(1701).finished().verdict)
        val half = opening()
        half.key(JAB, 1100)
        assertEquals(Verdict.PARTIAL, half.tick(1551).finished().verdict)
        assertEquals(listOf(JudgeEvent.Wasted), opening().key(JAB, 999))
    }

    @Test fun feintRules() {
        val ev = feint().tick(1581)
        assertEquals(JudgeEvent.Resisted, ev[0])
        assertEquals(Verdict.RESISTED, ev.finished().verdict)
        assertEquals(30, ev.finished().score)
        val ev2 = feint().key(GUARD, 1200)
        assertEquals(JudgeEvent.Flinched, ev2[0])
        assertEquals(Verdict.FLINCHED, ev2.finished().verdict)
        assertEquals(listOf(JudgeEvent.Wasted), feint().key(GUARD, 900))
    }

    @Test fun slowSpeed_stretchesGrace() {
        val j = attack(hits = listOf(HitWindow(2000, 3040)), scale = 2f)
        assertEquals(none, j.tick(3160))   // 60ms × 2
        assertEquals(Verdict.HURT_LATE, j.tick(3161).finished().verdict)
    }

    @Test fun wastedKeysCostPoints_andKeysAfterFinishAreIgnored() {
        val j = attack()
        j.key(JAB, 100); j.key(SLIP_RIGHT, 1200)
        val r = j.key(CROSS, 1600).finished()
        assertEquals(65, r.score)   // 75 − 10
        assertEquals(1, r.wasted)
        assertEquals(none, j.key(CROSS, 1700))
    }

    @Test fun planFromClip_scalesTimes() {
        val pose = Pose(List(14) { Vec3(0f, 0f, 0f) })
        val clip = MotionClip("jab", listOf(MotionKey(0, pose), MotionKey(850, pose)), MotionMarks(listOf(HitMark(0, 520, Hand.LEFT)), null, 850))
        val s = Scenario("s", "t", "", ScenarioKind.ATTACK, "jab", listOf(SLIP_RIGHT), listOf(CROSS), emptyList())
        assertEquals(listOf(HitWindow(1000, 2040)), JudgePlan.of(s, clip, 1000, 2f).hits)
    }
}
```

- [ ] **Step 2: 실패 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.data.sparring.judge.*"`
Expected: 컴파일 실패(`Unresolved reference: ResponseJudge`).

- [ ] **Step 3: 구현**

`JudgeTypes.kt`:

```kotlin
package com.unboundapex.octalink.data.sparring.judge

import com.unboundapex.octalink.data.sparring.motion.MotionClip
import com.unboundapex.octalink.data.sparring.script.Action
import com.unboundapex.octalink.data.sparring.script.Scenario
import com.unboundapex.octalink.data.sparring.script.ScenarioKind

/** "어떤 키를 언제" — 엄지 키와 (3단계) 카메라 인식이 같은 형태로 넘긴다. 시각은 상황 시작 기준 ms. */
data class InputEvent(val action: Action, val atMs: Long, val source: Source = Source.TAP) {
    enum class Source { TAP, CAMERA }
}

enum class Verdict(val label: String, val success: Boolean, val hurt: Boolean) {
    PERFECT("퍼펙트", true, false),
    GOOD("좋아요", true, false),
    DODGED("피함", false, false),
    PARTIAL("조금 아까워요", false, false),
    HURT_LATE("늦었어요", false, true),
    HURT_WRONG("틀렸어요", false, true),
    HURT_EARLY("빨라요", false, true),
    RESISTED("잘 참았어요", true, false),
    FLINCHED("움찔했어요", false, false),
    MISSED("기회를 놓쳤어요", false, false),
}

data class ScenarioResult(
    val scenarioId: String,
    val verdict: Verdict,
    /** 가장 느린 방어(빈틈은 첫 공격 키)의 반응 시간. 속임·배우기는 null. */
    val reactionMs: Long?,
    val score: Int,
    val wasted: Int,
)

sealed interface JudgeEvent {
    data class Dodged(val hitIndex: Int, val reactionMs: Long) : JudgeEvent
    data class Hurt(val hitIndex: Int, val reason: Verdict) : JudgeEvent
    data class CounterLanded(val index: Int, val action: Action, val last: Boolean) : JudgeEvent
    data object CounterBlocked : JudgeEvent
    data object Flinched : JudgeEvent
    data object Resisted : JudgeEvent
    data object Missed : JudgeEvent
    data object Wasted : JudgeEvent
    data class Finished(val result: ScenarioResult) : JudgeEvent
}

/** 보통 속도 기준 시간(ms) — 속도 배수를 곱해 쓴다. 실기기에서 조정할 첫 값. */
object JudgeTiming {
    const val EARLY_MS = 250L
    const val GRACE_MS = 60L
    const val COUNTER_WINDOW_MS = 900L
    const val COUNTER_GAP_MS = 450L
    const val OPEN_WINDOW_MS = 700L
    const val PERFECT_MS = 350L
}

object Points {
    const val DODGE = 30
    const val COUNTER_HIT = 20
    const val RESIST = 30
    const val WASTED = -10
    const val STREAK_EVERY = 5
    const val STREAK_BONUS = 50
}

data class HitWindow(val tellMs: Long, val impactMs: Long)

/** 상황 하나의 판정표. 시각은 상황 시작(대기 포함) 기준 실제 ms — 속도 배수가 이미 반영돼 있다. */
data class JudgePlan(
    val scenarioId: String,
    val kind: ScenarioKind,
    val hits: List<HitWindow>,
    val openMs: Long?,
    val defenses: List<Action>,
    val counter: List<Action>,
    val scale: Float,
) {
    companion object {
        /** @param clipStartMs 상황 시작부터 상대 동작이 시작되기까지(대기 시간). */
        fun of(s: Scenario, clip: MotionClip, clipStartMs: Long, scale: Float) = JudgePlan(
            scenarioId = s.id,
            kind = s.kind,
            hits = clip.marks.hits.map {
                HitWindow(clipStartMs + (it.tellMs * scale).toLong(), clipStartMs + (it.impactMs * scale).toLong())
            },
            openMs = clip.marks.openMs?.let { clipStartMs + (it * scale).toLong() },
            defenses = s.defenses,
            counter = s.counter,
            scale = scale,
        )
    }
}
```

`ResponseJudge.kt`:

```kotlin
package com.unboundapex.octalink.data.sparring.judge

import com.unboundapex.octalink.data.sparring.script.ScenarioKind
import kotlin.math.roundToInt

/**
 * 상황 하나의 판정기 — 설계 문서 4장. 순수 코드(시계는 밖에서 넣어 준다).
 * [press] 는 키를 누른 순간, [tick] 은 매 프레임 부른다. 둘 다 그 시각까지 생긴 일을 [JudgeEvent] 로 돌려준다.
 * 피함·반격 적중은 누른 순간, 맞음은 상대 주먹이 닿는 순간에 알린다.
 */
class ResponseJudge(private val plan: JudgePlan) {
    private fun scaled(ms: Long) = (ms * plan.scale).toLong()
    private val early = scaled(JudgeTiming.EARLY_MS)
    private val grace = scaled(JudgeTiming.GRACE_MS)
    private val counterWindow = scaled(JudgeTiming.COUNTER_WINDOW_MS)
    private val counterGap = scaled(JudgeTiming.COUNTER_GAP_MS)
    private val openWindow = scaled(JudgeTiming.OPEN_WINDOW_MS)
    private val perfect = scaled(JudgeTiming.PERFECT_MS)

    private enum class Phase { DEFENSE, COUNTER, DONE }

    private var phase = Phase.DEFENSE
    private var hitIdx = 0
    private val reactions = mutableListOf<Long>()
    private var pendingHurt: Pair<Int, Verdict>? = null
    private var counterIdx = 0
    private var counterDeadline = Long.MAX_VALUE
    private var score = 0
    private var wasted = 0
    private var verdict: Verdict? = null
    private var finishedSent = false

    /** [JudgeEvent.Finished] 를 이미 보냈는지. */
    val finished: Boolean get() = finishedSent

    fun press(e: InputEvent): List<JudgeEvent> {
        val out = mutableListOf<JudgeEvent>()
        advance(e.atMs, out)
        if (phase != Phase.DONE) {
            when (plan.kind) {
                ScenarioKind.ATTACK -> pressAttack(e, out)
                ScenarioKind.OPENING -> pressOpening(e, out)
                ScenarioKind.FEINT -> pressFeint(e, out)
            }
        }
        advance(e.atMs, out)   // 타격 순간이 이미 지났으면 맞음을 바로 알린다
        maybeFinish(out)
        return out
    }

    fun tick(nowMs: Long): List<JudgeEvent> {
        val out = mutableListOf<JudgeEvent>()
        advance(nowMs, out)
        maybeFinish(out)
        return out
    }

    fun result(): ScenarioResult {
        val v = checkNotNull(verdict) { "아직 판정이 끝나지 않았습니다" }
        val base = if (v == Verdict.PERFECT) (score * 1.5f).roundToInt() else score
        return ScenarioResult(plan.scenarioId, v, reactions.maxOrNull(), base + wasted * Points.WASTED, wasted)
    }

    private fun advance(now: Long, out: MutableList<JudgeEvent>) {
        pendingHurt?.let { (i, reason) ->
            if (now >= plan.hits[i].impactMs) {
                out += JudgeEvent.Hurt(i, reason)
                pendingHurt = null
            }
        }
        when (phase) {
            Phase.DEFENSE -> when (plan.kind) {
                ScenarioKind.ATTACK -> if (now > plan.hits[hitIdx].impactMs + grace) {
                    out += JudgeEvent.Hurt(hitIdx, Verdict.HURT_LATE)
                    end(Verdict.HURT_LATE)
                }
                ScenarioKind.OPENING -> if (now > plan.openMs!! + openWindow) {
                    out += JudgeEvent.Missed
                    end(Verdict.MISSED)
                }
                ScenarioKind.FEINT -> if (now > plan.hits[0].impactMs + grace) {
                    score += Points.RESIST
                    out += JudgeEvent.Resisted
                    end(Verdict.RESISTED)
                }
            }
            Phase.COUNTER -> if (now > counterDeadline) end(partialVerdict())
            Phase.DONE -> Unit
        }
    }

    private fun pressAttack(e: InputEvent, out: MutableList<JudgeEvent>) {
        if (phase == Phase.COUNTER) return counterKey(e, out)
        val t = e.atMs
        val h = plan.hits[hitIdx]
        when {
            t < h.tellMs - early -> wasteKey(out)
            t < h.tellMs -> if (e.action.isDefense) hurtLater(Verdict.HURT_EARLY) else wasteKey(out)
            e.action == plan.defenses[hitIdx] -> {
                val r = t - h.tellMs
                reactions += r
                score += Points.DODGE
                out += JudgeEvent.Dodged(hitIdx, r)
                hitIdx++
                if (hitIdx == plan.hits.size) {
                    if (plan.counter.isEmpty()) {
                        end(fullVerdict())
                    } else {
                        phase = Phase.COUNTER
                        counterDeadline = plan.hits.last().impactMs + counterWindow
                    }
                }
            }
            else -> hurtLater(Verdict.HURT_WRONG)
        }
    }

    private fun pressOpening(e: InputEvent, out: MutableList<JudgeEvent>) {
        if (phase == Phase.COUNTER) return counterKey(e, out)
        val open = plan.openMs!!
        when {
            e.atMs < open -> wasteKey(out)
            e.action.isDefense -> {
                out += JudgeEvent.Missed
                end(Verdict.MISSED)
            }
            else -> {
                reactions += e.atMs - open
                phase = Phase.COUNTER
                counterKey(e, out)
            }
        }
    }

    private fun pressFeint(e: InputEvent, out: MutableList<JudgeEvent>) {
        if (e.atMs < plan.hits[0].tellMs) return wasteKey(out)
        out += JudgeEvent.Flinched
        end(Verdict.FLINCHED)
    }

    private fun counterKey(e: InputEvent, out: MutableList<JudgeEvent>) {
        if (e.action == plan.counter[counterIdx]) {
            score += Points.COUNTER_HIT
            counterIdx++
            val last = counterIdx == plan.counter.size
            out += JudgeEvent.CounterLanded(counterIdx - 1, e.action, last)
            if (last) end(fullVerdict()) else counterDeadline = e.atMs + counterGap
        } else {
            out += JudgeEvent.CounterBlocked
            end(partialVerdict())
        }
    }

    private fun fullVerdict(): Verdict =
        if ((reactions.maxOrNull() ?: Long.MAX_VALUE) <= perfect) Verdict.PERFECT else Verdict.GOOD

    /** 반격을 끝까지 못 했을 때. */
    private fun partialVerdict(): Verdict = when {
        plan.kind == ScenarioKind.ATTACK -> Verdict.DODGED
        counterIdx == 0 -> Verdict.MISSED
        else -> Verdict.PARTIAL
    }

    private fun hurtLater(reason: Verdict) {
        pendingHurt = hitIdx to reason
        end(reason)
    }

    private fun wasteKey(out: MutableList<JudgeEvent>) {
        wasted++
        out += JudgeEvent.Wasted
    }

    private fun end(v: Verdict) {
        verdict = v
        phase = Phase.DONE
    }

    private fun maybeFinish(out: MutableList<JudgeEvent>) {
        if (phase == Phase.DONE && pendingHurt == null && !finishedSent) {
            finishedSent = true
            out += JudgeEvent.Finished(result())
        }
    }
}
```

- [ ] **Step 4: 통과 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.data.sparring.judge.*"`
Expected: `BUILD SUCCESSFUL`, 시험 15개 통과.

- [ ] **Step 5: 커밋**

```bash
git add app/src/main/java/com/unboundapex/octalink/data/sparring/judge app/src/test/java/com/unboundapex/octalink/data/sparring/judge
git commit -m "가상 스파링: 판정기(방어·반격·빈틈·속임 동작, 점수)

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 6: 라운드 누적(점수·연속·보조 표시·통계)

**Files:**
- Create: `app/src/main/java/com/unboundapex/octalink/data/sparring/play/SessionTally.kt`
- Test: `app/src/test/java/com/unboundapex/octalink/data/sparring/play/SessionTallyTest.kt`

**Interfaces:**
- Consumes: `ScenarioResult`, `Verdict`, `Points`.
- Produces: `ScenarioStat(scenarioId, tries, successes, reactionSumMs, reactionCount)`(`successRate`, `avgReactionMs`), `RoundSummary(score, tries, successes, hurt, avgReactionMs, stats)`(`weakestId`), `SessionTally`(`score`, `streak`, `tries`, `successes`, `hurt`, `showAssist(id)`, `add(result): Int`(연속 보너스), `summary()`).

- [ ] **Step 1: 실패하는 시험 쓰기**

```kotlin
package com.unboundapex.octalink.data.sparring.play

import com.unboundapex.octalink.data.sparring.judge.ScenarioResult
import com.unboundapex.octalink.data.sparring.judge.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionTallyTest {
    private fun r(id: String, v: Verdict, ms: Long? = 300, score: Int = 50) = ScenarioResult(id, v, ms, score, 0)

    @Test fun streakBonusEveryFifthSuccess() {
        val t = SessionTally()
        repeat(4) { assertEquals(0, t.add(r("a", Verdict.GOOD))) }
        assertEquals(50, t.add(r("a", Verdict.GOOD)))
        assertEquals(5 * 50 + 50, t.score)
    }

    @Test fun failureResetsStreak() {
        val t = SessionTally()
        repeat(4) { t.add(r("a", Verdict.GOOD)) }
        t.add(r("a", Verdict.HURT_LATE, null, 0))
        assertEquals(0, t.streak)
        assertEquals(1, t.hurt)
        repeat(4) { t.add(r("a", Verdict.GOOD)) }
        assertEquals(4, t.streak)
    }

    @Test fun assistTurnsOffAfterThreeAndBackOnAfterMiss() {
        val t = SessionTally()
        assertTrue(t.showAssist("a"))
        repeat(3) { t.add(r("a", Verdict.GOOD)) }
        assertFalse(t.showAssist("a"))
        assertTrue(t.showAssist("b"))
        t.add(r("a", Verdict.FLINCHED, null, 0))
        assertTrue(t.showAssist("a"))
    }

    @Test fun summaryStatsAndWeakest() {
        val t = SessionTally()
        t.add(r("a", Verdict.GOOD, 200))
        t.add(r("a", Verdict.GOOD, 400))
        t.add(r("b", Verdict.HURT_WRONG, 300, 0))
        t.add(r("c", Verdict.RESISTED, null, 30))
        val s = t.summary()
        assertEquals(4, s.tries)
        assertEquals(3, s.successes)
        assertEquals(300L, s.avgReactionMs)   // (200 + 400 + 300) / 3
        assertEquals(listOf("a", "b", "c"), s.stats.map { it.scenarioId })
        assertEquals(300L, s.stats[0].avgReactionMs)
        assertEquals("b", s.weakestId)
    }
}
```

- [ ] **Step 2: 실패 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.data.sparring.play.SessionTallyTest"`
Expected: 컴파일 실패(`Unresolved reference: SessionTally`).

- [ ] **Step 3: 구현**

```kotlin
package com.unboundapex.octalink.data.sparring.play

import com.unboundapex.octalink.data.sparring.judge.Points
import com.unboundapex.octalink.data.sparring.judge.ScenarioResult

data class ScenarioStat(
    val scenarioId: String,
    val tries: Int,
    val successes: Int,
    val reactionSumMs: Long,
    val reactionCount: Int,
) {
    val successRate: Float get() = if (tries == 0) 0f else successes.toFloat() / tries
    val avgReactionMs: Long? get() = if (reactionCount == 0) null else reactionSumMs / reactionCount
}

data class RoundSummary(
    val score: Int,
    val tries: Int,
    val successes: Int,
    val hurt: Int,
    val avgReactionMs: Long?,
    val stats: List<ScenarioStat>,
) {
    /** 한 번 이상 해 본 상황 중 성공률이 가장 낮은 것(같으면 먼저 나온 것). */
    val weakestId: String? get() = stats.filter { it.tries > 0 }.minByOrNull { it.successRate }?.scenarioId
}

/** 한 라운드(또는 배우기 한 바퀴)의 누적 — 점수·연속·보조 표시·상황별 통계. */
class SessionTally {
    var score = 0
        private set
    var streak = 0
        private set
    var tries = 0
        private set
    var successes = 0
        private set
    var hurt = 0
        private set

    private val stats = linkedMapOf<String, ScenarioStat>()
    private val assistRun = mutableMapOf<String, Int>()

    /** 연습 보조 표시 — 같은 상황을 3번 연속 성공하면 끈다. 한 번 틀리면 다시 켠다. */
    fun showAssist(scenarioId: String): Boolean = (assistRun[scenarioId] ?: 0) < 3

    /** 결과 하나를 더하고, 이번에 받은 연속 보너스 점수를 돌려준다. */
    fun add(r: ScenarioResult): Int {
        tries++
        score += r.score
        if (r.verdict.hurt) hurt++
        var bonus = 0
        if (r.verdict.success) {
            successes++
            streak++
            if (streak % Points.STREAK_EVERY == 0) {
                bonus = Points.STREAK_BONUS
                score += bonus
            }
            assistRun[r.scenarioId] = (assistRun[r.scenarioId] ?: 0) + 1
        } else {
            streak = 0
            assistRun[r.scenarioId] = 0
        }
        val s = stats[r.scenarioId] ?: ScenarioStat(r.scenarioId, 0, 0, 0, 0)
        stats[r.scenarioId] = s.copy(
            tries = s.tries + 1,
            successes = s.successes + if (r.verdict.success) 1 else 0,
            reactionSumMs = s.reactionSumMs + (r.reactionMs ?: 0),
            reactionCount = s.reactionCount + if (r.reactionMs != null) 1 else 0,
        )
        return bonus
    }

    fun summary(): RoundSummary {
        val all = stats.values.toList()
        val n = all.sumOf { it.reactionCount }
        return RoundSummary(score, tries, successes, hurt, if (n == 0) null else all.sumOf { it.reactionSumMs } / n, all)
    }
}
```

- [ ] **Step 4: 통과 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.data.sparring.play.SessionTallyTest"`
Expected: `BUILD SUCCESSFUL`, 시험 4개 통과.

- [ ] **Step 5: 커밋**

```bash
git add app/src/main/java/com/unboundapex/octalink/data/sparring/play/SessionTally.kt app/src/test/java/com/unboundapex/octalink/data/sparring/play/SessionTallyTest.kt
git commit -m "가상 스파링: 라운드 누적(점수·연속 보너스·보조 표시·상황별 통계)

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 7: 연습 라운드 엔진

**Files:**
- Create: `app/src/main/java/com/unboundapex/octalink/data/sparring/play/PracticeEngine.kt`
- Test: `app/src/test/java/com/unboundapex/octalink/data/sparring/play/PracticeEngineTest.kt`

**Interfaces:**
- Consumes: `MotionLibrary`, `MotionClip.telegraph`, `Scenario`, `RoundPlanner`, `ResponseJudge`, `JudgePlan.of`, `SessionTally`.
- Produces: `enum Speed(scale, label)` = `SLOW(2.0,"느리게")`, `NORMAL(1.0,"보통")`, `FAST(0.7,"빠르게")`; `OpponentFrame(clipId, clipTimeMs, glow, glowHand)`; `sealed EngineEvent` = `Judge(event)`, `ScenarioDone(result, streakBonus)`, `RoundOver`; `PracticeEngine(deck, library, speed, roundMs, random)`(`tally`, `scenario`, `clipStartMs`, `over`, `start(now)`, `remainingMs(now)`, `showAssist()`, `press(action, now)`, `tick(now)`, `frame(now)`).

흐름: 상황 시작 → 대기(600~1500ms × 배수, guard 숨쉬기) → 상대 동작(속도 배수로 재생) → 판정 끝 → `max(동작 끝, 끝난 순간 + 400ms)` 에 다음 상황. 남은 시간이 0 이면 지금 상황이 끝난 뒤 `RoundOver`. 반격 적중 때 `hit_react`, 막힘 때 `block` 동작을 실제 속도로 끼워 그린다. 예비 동작 경고 빛은 보조 표시가 켜진 상황에서만.

- [ ] **Step 1: 실패하는 시험 쓰기**

```kotlin
package com.unboundapex.octalink.data.sparring.play

import com.unboundapex.octalink.data.sparring.judge.JudgeEvent
import com.unboundapex.octalink.data.sparring.judge.Verdict
import com.unboundapex.octalink.data.sparring.motion.TestClips
import com.unboundapex.octalink.data.sparring.script.Action
import com.unboundapex.octalink.data.sparring.script.ScenarioDeck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PracticeEngineTest {
    private val lib = TestClips.realLibrary()
    private val jab = ScenarioDeck.all.first { it.id == "jab_slip_cross" }
    private fun engine(round: Long = 60_000) =
        PracticeEngine(listOf(jab), lib, Speed.NORMAL, round, Random(5)).also { it.start(0) }

    @Test fun perfectRun_thenNextScenarioAfterClipEnds() {
        val e = engine()
        val tell = e.clipStartMs
        assertEquals("guard", e.frame(tell - 1).clipId)
        assertEquals("jab", e.frame(tell + 100).clipId)
        e.press(Action.SLIP_RIGHT, tell + 150)
        val done = e.press(Action.CROSS, tell + 600).filterIsInstance<EngineEvent.ScenarioDone>().single()
        assertEquals(Verdict.PERFECT, done.result.verdict)
        assertEquals("hit_react", e.frame(tell + 650).clipId)
        val first = e.clipStartMs
        e.tick(tell + 849)            // 동작(850ms)이 아직 안 끝났다
        assertEquals(first, e.clipStartMs)
        e.tick(tell + 1100)           // 끝난 순간(600) + 400ms 도 지났다 → 다음 상황
        assertTrue(e.clipStartMs > first)
    }

    @Test fun noInput_countsHurt() {
        val e = engine()
        val ev = e.tick(e.clipStartMs + 600)   // 타격 520 + 60 지남
        assertTrue(ev.contains(EngineEvent.Judge(JudgeEvent.Hurt(0, Verdict.HURT_LATE))))
        assertEquals(1, e.tally.hurt)
    }

    @Test fun roundOver_onlyAfterCurrentScenarioFinishes() {
        val e = engine(round = 1_000)
        val tell = e.clipStartMs
        val all = e.tick(tell + 2000) + e.tick(tell + 2500)
        assertEquals(1, all.count { it == EngineEvent.RoundOver })
        assertTrue(e.over)
        assertEquals(emptyList<EngineEvent>(), e.press(Action.GUARD, tell + 2600))
    }

    @Test fun assistGlowFadesOutAfterThreeSuccesses() {
        val e = engine()
        repeat(3) {
            val tell = e.clipStartMs
            assertTrue(e.frame(tell + 200).glow > 0f)
            e.press(Action.SLIP_RIGHT, tell + 150)
            e.press(Action.CROSS, tell + 600)
            e.tick(tell + 1100)
        }
        assertEquals(0f, e.frame(e.clipStartMs + 200).glow)
    }
}
```

- [ ] **Step 2: 실패 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.data.sparring.play.PracticeEngineTest"`
Expected: 컴파일 실패(`Unresolved reference: PracticeEngine`).

- [ ] **Step 3: 구현**

```kotlin
package com.unboundapex.octalink.data.sparring.play

import com.unboundapex.octalink.data.sparring.judge.InputEvent
import com.unboundapex.octalink.data.sparring.judge.JudgeEvent
import com.unboundapex.octalink.data.sparring.judge.JudgePlan
import com.unboundapex.octalink.data.sparring.judge.ResponseJudge
import com.unboundapex.octalink.data.sparring.judge.ScenarioResult
import com.unboundapex.octalink.data.sparring.motion.Hand
import com.unboundapex.octalink.data.sparring.motion.MotionClip
import com.unboundapex.octalink.data.sparring.motion.MotionLibrary
import com.unboundapex.octalink.data.sparring.motion.telegraph
import com.unboundapex.octalink.data.sparring.script.Action
import com.unboundapex.octalink.data.sparring.script.RoundPlanner
import com.unboundapex.octalink.data.sparring.script.Scenario
import kotlin.random.Random

/** 상대 속도 — 모든 시간(동작·판정)에 곱하는 배수. */
enum class Speed(val scale: Float, val label: String) {
    SLOW(2.0f, "느리게"),
    NORMAL(1.0f, "보통"),
    FAST(0.7f, "빠르게"),
}

/** 화면이 그릴 상대 — 어떤 동작의 몇 ms 지점인지, 예비 동작 경고 빛(0~1)을 어느 손에. */
data class OpponentFrame(val clipId: String, val clipTimeMs: Float, val glow: Float = 0f, val glowHand: Hand? = null)

sealed interface EngineEvent {
    data class Judge(val event: JudgeEvent) : EngineEvent
    data class ScenarioDone(val result: ScenarioResult, val streakBonus: Int) : EngineEvent
    data object RoundOver : EngineEvent
}

/** 연습 라운드 — 설계 문서 2·4장. 시각은 모두 같은 게임 시계(ms). */
class PracticeEngine(
    deck: List<Scenario>,
    private val library: MotionLibrary,
    private val speed: Speed,
    private val roundMs: Long,
    private val random: Random,
) {
    val tally = SessionTally()
    private val planner = RoundPlanner(deck, random)
    private val guard = requireNotNull(library["guard"]) { "guard 동작이 없습니다" }
    private var roundStart = 0L
    private var clip: MotionClip? = null
    private var scenarioStart = 0L
    private var judge: ResponseJudge? = null
    private var nextAt = Long.MAX_VALUE
    private var reaction: Pair<MotionClip, Long>? = null

    var scenario: Scenario? = null
        private set

    /** 지금 상황에서 상대 동작이 시작되는 시각. */
    var clipStartMs = 0L
        private set

    var over = false
        private set

    fun start(nowMs: Long) {
        roundStart = nowMs
        begin(nowMs)
    }

    fun remainingMs(nowMs: Long): Long = (roundMs - (nowMs - roundStart)).coerceAtLeast(0)

    /** 지금 상황의 보조 표시(정답 키·경고 빛)를 켤지. */
    fun showAssist(): Boolean = scenario?.let { tally.showAssist(it.id) } ?: false

    private fun begin(now: Long) {
        val s = planner.next()
        val c = requireNotNull(library[s.clipId]) { "${s.clipId} 동작이 없습니다" }
        scenario = s
        clip = c
        scenarioStart = now
        val idle = ((600 + random.nextInt(901)) * speed.scale).toLong()
        clipStartMs = now + idle
        judge = ResponseJudge(JudgePlan.of(s, c, idle, speed.scale))
        nextAt = Long.MAX_VALUE
    }

    fun press(action: Action, nowMs: Long): List<EngineEvent> {
        if (over) return emptyList()
        val j = judge ?: return emptyList()
        return handle(j.press(InputEvent(action, nowMs - scenarioStart)), nowMs)
    }

    fun tick(nowMs: Long): List<EngineEvent> {
        if (over) return emptyList()
        val j = judge ?: return emptyList()
        val out = handle(j.tick(nowMs - scenarioStart), nowMs).toMutableList()
        if (j.finished && nowMs >= nextAt) {
            if (remainingMs(nowMs) == 0L) {
                over = true
                out += EngineEvent.RoundOver
            } else {
                begin(nowMs)
            }
        }
        return out
    }

    private fun handle(events: List<JudgeEvent>, now: Long): List<EngineEvent> {
        val out = mutableListOf<EngineEvent>()
        for (e in events) {
            out += EngineEvent.Judge(e)
            when (e) {
                is JudgeEvent.CounterLanded -> library["hit_react"]?.let { reaction = it to now }
                JudgeEvent.CounterBlocked -> library["block"]?.let { reaction = it to now }
                is JudgeEvent.Finished -> {
                    val clipEnd = clipStartMs + ((clip?.durationMs ?: 0) * speed.scale).toLong()
                    nextAt = maxOf(clipEnd, now + GAP_MS)
                    val bonus = tally.add(e.result)
                    planner.record(e.result.scenarioId, e.result.verdict.success)
                    out += EngineEvent.ScenarioDone(e.result, bonus)
                }
                else -> Unit
            }
        }
        return out
    }

    fun frame(nowMs: Long): OpponentFrame {
        reaction?.let { (c, at) ->
            val t = (nowMs - at).toFloat()
            if (t < c.durationMs) return OpponentFrame(c.id, t)
            reaction = null
        }
        val c = clip
        if (c != null && nowMs >= clipStartMs) {
            val t = (nowMs - clipStartMs) / speed.scale
            if (t < c.durationMs) {
                val (glow, hand) = if (showAssist()) c.telegraph(t) else 0f to null
                return OpponentFrame(c.id, t, glow, hand)
            }
        }
        return OpponentFrame(guard.id, ((nowMs - roundStart) % guard.durationMs).toFloat())
    }

    companion object {
        const val GAP_MS = 400L
    }
}
```

- [ ] **Step 4: 통과 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.data.sparring.play.PracticeEngineTest"`
Expected: `BUILD SUCCESSFUL`, 시험 4개 통과.

- [ ] **Step 5: 커밋**

```bash
git add app/src/main/java/com/unboundapex/octalink/data/sparring/play/PracticeEngine.kt app/src/test/java/com/unboundapex/octalink/data/sparring/play/PracticeEngineTest.kt
git commit -m "가상 스파링: 연습 라운드 엔진(대기·동작 재생·판정·다음 상황·라운드 끝)

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 8: 배우기 엔진

**Files:**
- Create: `app/src/main/java/com/unboundapex/octalink/data/sparring/play/LearnEngine.kt`
- Test: `app/src/test/java/com/unboundapex/octalink/data/sparring/play/LearnEngineTest.kt`

**Interfaces:**
- Consumes: `MotionLibrary`, `telegraph`, `Scenario`, `Choice`, `ScenarioKind`, `JudgeEvent`, `Verdict`, `ScenarioResult`, `SessionTally`, `Speed`, `OpponentFrame`.
- Produces: `enum LearnStage { INTRO, CHOOSING, OUTCOME, EXPLAIN, DONE }`, `LearnEngine(deck, library, speed, random)`(`tally`, `index`, `stage`, `scenario`, `choices`, `chosen`, `start(now)`, `tick(now): List<JudgeEvent>`, `choose(i, now)`, `next(now)`, `frame(now)`).

흐름: 상황마다 대기 500ms × 배수 → 상대 동작 → 멈출 지점(첫 주먹 예비 동작의 80% = `tell + 0.8 × min(300, impact − tell)`, 빈틈은 `open + 100`)에서 `CHOOSING` → 보기 고르면 `OUTCOME`(결과 장면을 효과 이벤트로 재생) → `EXPLAIN`(해설·다음) → 마지막 다음 뒤 `DONE`. 보기 순서는 상황마다 섞는다.

결과 장면(이벤트 시각은 멈춘 지점부터 동작 시간 × 배수):
- ATTACK 정답: 주먹마다 타격 순간 `Dodged(i, 0)`, 마지막 타격 + 150ms 부터 250ms 간격으로 `CounterLanded`. 오답: 첫 타격 순간 `Hurt(0, HURT_WRONG)`.
- OPENING 정답: 고른 뒤 150ms 부터 250ms 간격 `CounterLanded`. 오답: 300ms 뒤 `Missed`.
- FEINT 정답: 가짜 타격 순간 `Resisted`. 오답: 바로 `Flinched`.
- 해설은 `max(동작 끝, 마지막 이벤트 + 600ms)` 에 띄운다. 기록 판정: 정답 → GOOD(속임은 RESISTED), 오답 → ATTACK HURT_WRONG / OPENING MISSED / FEINT FLINCHED.

- [ ] **Step 1: 실패하는 시험 쓰기**

```kotlin
package com.unboundapex.octalink.data.sparring.play

import com.unboundapex.octalink.data.sparring.judge.JudgeEvent
import com.unboundapex.octalink.data.sparring.judge.Verdict
import com.unboundapex.octalink.data.sparring.motion.TestClips
import com.unboundapex.octalink.data.sparring.script.Action
import com.unboundapex.octalink.data.sparring.script.ScenarioDeck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LearnEngineTest {
    private val lib = TestClips.realLibrary()
    private fun learn(vararg ids: String) =
        LearnEngine(ids.map { id -> ScenarioDeck.all.first { it.id == id } }, lib, Speed.NORMAL, Random(2)).also { it.start(0) }

    /** [from]~[to] 를 10ms 간격으로 흘려보낸다. */
    private fun LearnEngine.flow(from: Long, to: Long): List<JudgeEvent> = (from..to step 10).flatMap { tick(it) }

    @Test fun pausesThenCorrectChoicePlaysDodgeAndCounter() {
        val e = learn("jab_slip_cross")
        e.flow(0, 2000)
        assertEquals(LearnStage.CHOOSING, e.stage)
        assertEquals(240f, e.frame(2000).clipTimeMs, 0.01f)   // 예비 동작 300ms 의 80%
        e.choose(e.choices.indexOfFirst { it.correct }, 2000)
        val ev = e.flow(2000, 4000)
        assertTrue(ev.first() is JudgeEvent.Dodged)
        assertEquals(JudgeEvent.CounterLanded(0, Action.CROSS, true), ev.last())
        assertEquals(LearnStage.EXPLAIN, e.stage)
        assertEquals(1, e.tally.successes)
    }

    @Test fun wrongChoiceShowsHurt() {
        val e = learn("jab_slip_cross")
        e.flow(0, 2000)
        e.choose(e.choices.indexOfFirst { !it.correct }, 2000)
        assertEquals(listOf(JudgeEvent.Hurt(0, Verdict.HURT_WRONG)), e.flow(2000, 4000))
        assertEquals(0, e.tally.successes)
    }

    @Test fun feintCorrect_isResisted() {
        val e = learn("jab_feint_hold")
        e.flow(0, 2000)
        e.choose(e.choices.indexOfFirst { it.correct }, 2000)
        assertEquals(listOf(JudgeEvent.Resisted), e.flow(2000, 4000))
    }

    @Test fun nextGoesThroughDeckThenDone() {
        val e = learn("jab_slip_cross", "uppercut_guard")
        e.flow(0, 2000); e.choose(0, 2000); e.flow(2000, 4000); e.next(4000)
        assertEquals(1, e.index)
        assertEquals(LearnStage.INTRO, e.stage)
        e.flow(4000, 6000); e.choose(0, 6000); e.flow(6000, 8000); e.next(8000)
        assertEquals(LearnStage.DONE, e.stage)
    }

    @Test fun choicesKeepExactlyOneCorrect() {
        val e = learn("jab_slip_cross")
        assertEquals(3, e.choices.size)
        assertEquals(1, e.choices.count { it.correct })
    }
}
```

- [ ] **Step 2: 실패 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.data.sparring.play.LearnEngineTest"`
Expected: 컴파일 실패(`Unresolved reference: LearnEngine`).

- [ ] **Step 3: 구현**

```kotlin
package com.unboundapex.octalink.data.sparring.play

import com.unboundapex.octalink.data.sparring.judge.JudgeEvent
import com.unboundapex.octalink.data.sparring.judge.ScenarioResult
import com.unboundapex.octalink.data.sparring.judge.Verdict
import com.unboundapex.octalink.data.sparring.motion.MotionClip
import com.unboundapex.octalink.data.sparring.motion.MotionLibrary
import com.unboundapex.octalink.data.sparring.motion.telegraph
import com.unboundapex.octalink.data.sparring.script.Choice
import com.unboundapex.octalink.data.sparring.script.Scenario
import com.unboundapex.octalink.data.sparring.script.ScenarioKind
import kotlin.random.Random

enum class LearnStage { INTRO, CHOOSING, OUTCOME, EXPLAIN, DONE }

/** 배우기 — 상황마다 멈추고 셋 중 고르기. 시간 판정 없음(설계 문서 2장). */
class LearnEngine(
    private val deck: List<Scenario>,
    private val library: MotionLibrary,
    private val speed: Speed,
    private val random: Random,
) {
    init {
        require(deck.isNotEmpty()) { "상황이 하나 이상 있어야 합니다" }
    }

    val tally = SessionTally()
    private val guard = requireNotNull(library["guard"]) { "guard 동작이 없습니다" }

    var index = 0
        private set
    var stage = LearnStage.INTRO
        private set

    /** 화면에 보이는 순서의 보기(상황마다 섞는다). */
    var choices: List<Choice> = emptyList()
        private set
    var chosen: Choice? = null
        private set

    val scenario: Scenario get() = deck[index]
    private val clip: MotionClip get() = requireNotNull(library[scenario.clipId]) { "${scenario.clipId} 동작이 없습니다" }

    private var startMs = 0L
    private var clipStart = 0L
    private var pauseT = 0f
    private var resumeAt = 0L
    private var explainAt = Long.MAX_VALUE
    private val scheduled = ArrayDeque<Pair<Long, JudgeEvent>>()
    private var reaction: Pair<MotionClip, Long>? = null

    fun start(nowMs: Long) {
        startMs = nowMs
        enter(nowMs)
    }

    private fun enter(now: Long) {
        stage = LearnStage.INTRO
        chosen = null
        choices = scenario.choices.shuffled(random)
        clipStart = now + (500 * speed.scale).toLong()
        pauseT = pausePoint(scenario, clip)
        scheduled.clear()
        explainAt = Long.MAX_VALUE
        reaction = null
    }

    /** 멈출 동작 시각 — 첫 주먹 예비 동작의 80%, 빈틈은 가드가 내려가기 시작한 뒤 100ms. */
    private fun pausePoint(s: Scenario, c: MotionClip): Float = when (s.kind) {
        ScenarioKind.OPENING -> (c.marks.openMs ?: 0) + 100f
        else -> c.marks.hits.first().let { it.tellMs + 0.8f * minOf(300, it.impactMs - it.tellMs) }
    }

    private fun clipTime(now: Long) = (now - clipStart) / speed.scale

    fun tick(nowMs: Long): List<JudgeEvent> {
        val out = mutableListOf<JudgeEvent>()
        when (stage) {
            LearnStage.INTRO -> if (clipTime(nowMs) >= pauseT) stage = LearnStage.CHOOSING
            LearnStage.OUTCOME -> {
                while (scheduled.isNotEmpty() && scheduled.first().first <= nowMs) {
                    val e = scheduled.removeFirst().second
                    if (e is JudgeEvent.CounterLanded) library["hit_react"]?.let { reaction = it to nowMs }
                    out += e
                }
                if (nowMs >= explainAt) stage = LearnStage.EXPLAIN
            }
            else -> Unit
        }
        return out
    }

    fun choose(i: Int, nowMs: Long) {
        if (stage != LearnStage.CHOOSING) return
        val c = choices[i]
        chosen = c
        stage = LearnStage.OUTCOME
        resumeAt = nowMs
        val s = scenario
        val k = clip
        fun at(clipMs: Int) = resumeAt + ((clipMs - pauseT) * speed.scale).toLong().coerceAtLeast(0)
        val events = mutableListOf<Pair<Long, JudgeEvent>>()
        val verdict = when (s.kind) {
            ScenarioKind.ATTACK -> if (c.correct) {
                k.marks.hits.forEachIndexed { n, h -> events += at(h.impactMs) to JudgeEvent.Dodged(n, 0) }
                val base = at(k.marks.hits.last().impactMs) + 150
                s.counter.forEachIndexed { n, a -> events += (base + n * 250L) to JudgeEvent.CounterLanded(n, a, n == s.counter.lastIndex) }
                Verdict.GOOD
            } else {
                events += at(k.marks.hits.first().impactMs) to JudgeEvent.Hurt(0, Verdict.HURT_WRONG)
                Verdict.HURT_WRONG
            }
            ScenarioKind.OPENING -> if (c.correct) {
                s.counter.forEachIndexed { n, a -> events += (resumeAt + 150 + n * 250L) to JudgeEvent.CounterLanded(n, a, n == s.counter.lastIndex) }
                Verdict.GOOD
            } else {
                events += (resumeAt + 300) to JudgeEvent.Missed
                Verdict.MISSED
            }
            ScenarioKind.FEINT -> if (c.correct) {
                events += at(k.marks.hits.first().impactMs) to JudgeEvent.Resisted
                Verdict.RESISTED
            } else {
                events += resumeAt to JudgeEvent.Flinched
                Verdict.FLINCHED
            }
        }
        events.sortBy { it.first }
        scheduled.addAll(events)
        explainAt = maxOf(at(k.durationMs), events.maxOf { it.first } + 600)
        tally.add(ScenarioResult(s.id, verdict, null, 0, 0))
    }

    /** 해설을 본 뒤 "다음". 마지막 상황이면 끝. */
    fun next(nowMs: Long) {
        if (stage != LearnStage.EXPLAIN) return
        if (index == deck.lastIndex) {
            stage = LearnStage.DONE
        } else {
            index++
            enter(nowMs)
        }
    }

    fun frame(nowMs: Long): OpponentFrame {
        reaction?.let { (c, at) ->
            val t = (nowMs - at).toFloat()
            if (t < c.durationMs) return OpponentFrame(c.id, t)
            reaction = null
        }
        val k = clip
        return when (stage) {
            LearnStage.INTRO -> if (nowMs < clipStart) idle(nowMs) else frameAt(k, clipTime(nowMs).coerceAtMost(pauseT))
            LearnStage.CHOOSING -> frameAt(k, pauseT)
            LearnStage.OUTCOME -> {
                val t = pauseT + (nowMs - resumeAt) / speed.scale
                if (t < k.durationMs) frameAt(k, t) else idle(nowMs)
            }
            LearnStage.EXPLAIN, LearnStage.DONE -> idle(nowMs)
        }
    }

    private fun frameAt(k: MotionClip, t: Float): OpponentFrame {
        val (g, h) = k.telegraph(t)
        return OpponentFrame(k.id, t, g, h)
    }

    private fun idle(now: Long) = OpponentFrame(guard.id, ((now - startMs) % guard.durationMs).toFloat())
}
```

- [ ] **Step 4: 통과 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.data.sparring.play.*"`
Expected: `BUILD SUCCESSFUL`, play 패키지 시험 13개 통과.

- [ ] **Step 5: 커밋**

```bash
git add app/src/main/java/com/unboundapex/octalink/data/sparring/play/LearnEngine.kt app/src/test/java/com/unboundapex/octalink/data/sparring/play/LearnEngineTest.kt
git commit -m "가상 스파링: 배우기 엔진(멈추고 셋 중 고르기, 결과 장면, 해설)

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 9: 기록 저장(휴대폰 안)

**Files:**
- Create: `app/src/main/java/com/unboundapex/octalink/data/sparring/record/RecordCodec.kt`
- Create: `app/src/main/java/com/unboundapex/octalink/data/sparring/record/SparringStore.kt`
- Test: `app/src/test/java/com/unboundapex/octalink/data/sparring/record/RecordCodecTest.kt`

**Interfaces:**
- Consumes: `RoundSummary`, `ScenarioStat`.
- Produces: `SparringRecord(atMs, mode, speed, fearBefore, fearAfter, summary)`, `RecordCodec`(`MAX = 30`, `encode`, `decode(String?)`, `append(list, record)`), `SparringStore(context)`(`records()`, `add(record)`, `soundOn`, `vibrationOn`, `noticeSeen`).

- [ ] **Step 1: 실패하는 시험 쓰기**

```kotlin
package com.unboundapex.octalink.data.sparring.record

import com.unboundapex.octalink.data.sparring.play.RoundSummary
import com.unboundapex.octalink.data.sparring.play.ScenarioStat
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordCodecTest {
    private fun rec(at: Long) = SparringRecord(
        at, "practice", "normal", 6, 3,
        RoundSummary(120, 4, 3, 1, 410, listOf(ScenarioStat("jab_slip_cross", 2, 2, 600, 2), ScenarioStat("hook_duck_hook", 2, 1, 900, 2))),
    )

    @Test fun roundTrip() {
        val list = listOf(rec(2), rec(1))
        assertEquals(list, RecordCodec.decode(RecordCodec.encode(list)))
    }

    @Test fun nullFearAndReaction() {
        val r = rec(1).copy(fearBefore = null, fearAfter = null, summary = rec(1).summary.copy(avgReactionMs = null))
        assertEquals(listOf(r), RecordCodec.decode(RecordCodec.encode(listOf(r))))
    }

    @Test fun keepsNewest30() {
        var list = emptyList<SparringRecord>()
        for (i in 1..35) list = RecordCodec.append(list, rec(i.toLong()))
        assertEquals(30, list.size)
        assertEquals(35L, list.first().atMs)
        assertEquals(6L, list.last().atMs)
    }

    @Test fun skipsBrokenEntries() {
        val mixed = RecordCodec.encode(listOf(rec(1))).dropLast(1) + ",{\"at\":5}]"
        assertEquals(listOf(rec(1)), RecordCodec.decode(mixed))
        assertEquals(emptyList<SparringRecord>(), RecordCodec.decode("not json"))
        assertEquals(emptyList<SparringRecord>(), RecordCodec.decode(null))
    }
}
```

- [ ] **Step 2: 실패 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.data.sparring.record.*"`
Expected: 컴파일 실패(`Unresolved reference: RecordCodec`).

- [ ] **Step 3: 구현**

`RecordCodec.kt`:

```kotlin
package com.unboundapex.octalink.data.sparring.record

import com.unboundapex.octalink.data.sparring.play.RoundSummary
import com.unboundapex.octalink.data.sparring.play.ScenarioStat
import org.json.JSONArray
import org.json.JSONObject

/** 한 번 한 기록 — 휴대폰 안에만 저장한다. [mode] = "learn"|"practice", [speed] = "slow"|"normal"|"fast". */
data class SparringRecord(
    val atMs: Long,
    val mode: String,
    val speed: String,
    val fearBefore: Int?,
    val fearAfter: Int?,
    val summary: RoundSummary,
)

object RecordCodec {
    const val MAX = 30

    fun encode(list: List<SparringRecord>): String = JSONArray().apply { list.forEach { put(toJson(it)) } }.toString()

    /** 깨진 항목은 건너뛰고, 아예 읽을 수 없으면 빈 목록. */
    fun decode(text: String?): List<SparringRecord> {
        if (text.isNullOrBlank()) return emptyList()
        val arr = runCatching { JSONArray(text) }.getOrElse { return emptyList() }
        return (0 until arr.length()).mapNotNull { i -> runCatching { fromJson(arr.getJSONObject(i)) }.getOrNull() }
    }

    /** 새 기록을 앞에 붙이고 최근 [MAX] 개만 남긴다. */
    fun append(list: List<SparringRecord>, r: SparringRecord): List<SparringRecord> = (listOf(r) + list).take(MAX)

    private fun toJson(r: SparringRecord) = JSONObject().apply {
        put("at", r.atMs)
        put("mode", r.mode)
        put("speed", r.speed)
        put("fearBefore", r.fearBefore ?: JSONObject.NULL)
        put("fearAfter", r.fearAfter ?: JSONObject.NULL)
        val s = r.summary
        put("score", s.score)
        put("tries", s.tries)
        put("successes", s.successes)
        put("hurt", s.hurt)
        put("avgReactionMs", s.avgReactionMs ?: JSONObject.NULL)
        put("stats", JSONArray().apply {
            s.stats.forEach { st ->
                put(JSONObject().apply {
                    put("id", st.scenarioId)
                    put("tries", st.tries)
                    put("successes", st.successes)
                    put("rSum", st.reactionSumMs)
                    put("rCount", st.reactionCount)
                })
            }
        })
    }

    private fun fromJson(o: JSONObject): SparringRecord {
        val a = o.getJSONArray("stats")
        val stats = List(a.length()) { i ->
            val st = a.getJSONObject(i)
            ScenarioStat(st.getString("id"), st.getInt("tries"), st.getInt("successes"), st.getLong("rSum"), st.getInt("rCount"))
        }
        return SparringRecord(
            atMs = o.getLong("at"),
            mode = o.getString("mode"),
            speed = o.getString("speed"),
            fearBefore = o.intOrNull("fearBefore"),
            fearAfter = o.intOrNull("fearAfter"),
            summary = RoundSummary(
                o.getInt("score"), o.getInt("tries"), o.getInt("successes"), o.getInt("hurt"),
                if (o.isNull("avgReactionMs")) null else o.getLong("avgReactionMs"), stats,
            ),
        )
    }

    private fun JSONObject.intOrNull(k: String): Int? = if (isNull(k)) null else getInt(k)
}
```

`SparringStore.kt`:

```kotlin
package com.unboundapex.octalink.data.sparring.record

import android.content.Context

/** 가상 스파링 기록·설정 — 휴대폰 안(SharedPreferences "sparring")에만. 서버로 보내지 않는다. */
class SparringStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("sparring", Context.MODE_PRIVATE)

    fun records(): List<SparringRecord> = RecordCodec.decode(prefs.getString(KEY_RECORDS, null))

    fun add(r: SparringRecord) {
        prefs.edit().putString(KEY_RECORDS, RecordCodec.encode(RecordCodec.append(records(), r))).apply()
    }

    var soundOn: Boolean
        get() = prefs.getBoolean("sound", true)
        set(v) { prefs.edit().putBoolean("sound", v).apply() }

    var vibrationOn: Boolean
        get() = prefs.getBoolean("vibration", true)
        set(v) { prefs.edit().putBoolean("vibration", v).apply() }

    /** 첫 실행 안내("실제 스파링은 체육관 규칙과 코치님 지시가 먼저")를 봤는지. */
    var noticeSeen: Boolean
        get() = prefs.getBoolean("notice_seen", false)
        set(v) { prefs.edit().putBoolean("notice_seen", v).apply() }

    private companion object {
        const val KEY_RECORDS = "records"
    }
}
```

- [ ] **Step 4: 통과 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.data.sparring.record.*"`
Expected: `BUILD SUCCESSFUL`, 시험 4개 통과.

- [ ] **Step 5: 커밋**

```bash
git add app/src/main/java/com/unboundapex/octalink/data/sparring/record app/src/test/java/com/unboundapex/octalink/data/sparring/record
git commit -m "가상 스파링: 기록 저장(휴대폰 안, 최근 30회)과 설정

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 10: 효과 규칙, 효과음, 진동

**Files:**
- Create: `scripts/sparring-motion/make_sounds.py`
- Create(생성물): `app/src/main/res/raw/sparring_{hurt,whoosh,hit,block,tick,bell}.wav`
- Create: `app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/Feedback.kt`
- Create: `app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/SparringSounds.kt`
- Create: `app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/SparringHaptics.kt`
- Modify: `app/src/main/AndroidManifest.xml` (다른 `<uses-permission>` 줄들 옆)
- Test: `app/src/test/java/com/unboundapex/octalink/ui/screens/sparring/FeedbackTest.kt`

**Interfaces:**
- Consumes: `JudgeEvent`, `Verdict`, `ScenarioResult`, `Action`.
- Produces: `enum Sfx { HURT, WHOOSH, HIT, BLOCK, TICK, BELL }`, `enum Haptic { HURT, DODGE, HIT, PERFECT, ROUND_END }`, `enum Visual(durationMs)` = `HURT(250), PASS(220), SPARK(180), SPARK_BIG(280), BOUNCE(200)`, `enum Tone { GOOD, BAD, NEUTRAL }`, `Feedback(sfx, rate, haptic, visual, text, sub, tone)`, `ActiveEffect(visual, startMs)`(`progress(now)`), `FeedbackMap.of(JudgeEvent): Feedback?`, `FeedbackMap.pitch(Action)`, `SparringSounds(context)`(`play(Sfx, rate)`, `release()`), `SparringHaptics(context)`(`play(Haptic)`).

- [ ] **Step 1: 실패하는 시험 쓰기**

```kotlin
package com.unboundapex.octalink.ui.screens.sparring

import com.unboundapex.octalink.data.sparring.judge.JudgeEvent
import com.unboundapex.octalink.data.sparring.judge.ScenarioResult
import com.unboundapex.octalink.data.sparring.judge.Verdict
import com.unboundapex.octalink.data.sparring.script.Action
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackTest {
    @Test fun hurtIsStrong() {
        val f = FeedbackMap.of(JudgeEvent.Hurt(0, Verdict.HURT_LATE))!!
        assertEquals(Sfx.HURT, f.sfx)
        assertEquals(Haptic.HURT, f.haptic)
        assertEquals(Visual.HURT, f.visual)
        assertEquals("맞았어요", f.text)
        assertEquals("늦었어요", f.sub)
        assertEquals(Tone.BAD, f.tone)
    }

    @Test fun counterPitchDiffersByPunch() {
        val jab = FeedbackMap.of(JudgeEvent.CounterLanded(0, Action.JAB, false))!!
        val hook = FeedbackMap.of(JudgeEvent.CounterLanded(0, Action.HOOK, true))!!
        assertEquals(Visual.SPARK, jab.visual)
        assertTrue(jab.rate > hook.rate)
        assertNull(jab.text)
    }

    @Test fun perfectIsBigger() {
        val f = FeedbackMap.of(JudgeEvent.Finished(ScenarioResult("s", Verdict.PERFECT, 290, 75, 0)))!!
        assertEquals(Visual.SPARK_BIG, f.visual)
        assertEquals(Haptic.PERFECT, f.haptic)
        assertEquals("퍼펙트", f.text)
        assertEquals("+75점 · 반응 0.29초", f.sub)   // 점수가 판정 글자 밑에 떠오른다
    }

    @Test fun quietEvents() {
        assertNull(FeedbackMap.of(JudgeEvent.Wasted))
        assertNull(FeedbackMap.of(JudgeEvent.Finished(ScenarioResult("s", Verdict.HURT_LATE, null, 0, 0))))
        assertNull(FeedbackMap.of(JudgeEvent.Flinched)!!.haptic)
        assertEquals("잘 참았어요", FeedbackMap.of(JudgeEvent.Resisted)!!.text)
    }

    @Test fun learnDodgeHasNoReactionText() {
        assertNull(FeedbackMap.of(JudgeEvent.Dodged(0, 0))!!.sub)
        assertEquals("반응 0.20초", FeedbackMap.of(JudgeEvent.Dodged(0, 200))!!.sub)
    }

    @Test fun effectProgress() {
        val e = ActiveEffect(Visual.SPARK, 1000)
        assertEquals(0.5f, e.progress(1090), 1e-4f)
        assertEquals(1f, e.progress(5000), 0f)
    }
}
```

- [ ] **Step 2: 실패 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.ui.screens.sparring.FeedbackTest"`
Expected: 컴파일 실패(`Unresolved reference: FeedbackMap`).

- [ ] **Step 3: 효과 규칙 구현** — `Feedback.kt`(Compose 를 쓰지 않는 순수 코드)

```kotlin
package com.unboundapex.octalink.ui.screens.sparring

import com.unboundapex.octalink.data.sparring.judge.JudgeEvent
import com.unboundapex.octalink.data.sparring.judge.ScenarioResult
import com.unboundapex.octalink.data.sparring.judge.Verdict
import com.unboundapex.octalink.data.sparring.script.Action
import java.util.Locale

enum class Sfx { HURT, WHOOSH, HIT, BLOCK, TICK, BELL }
enum class Haptic { HURT, DODGE, HIT, PERFECT, ROUND_END }

/** 그래픽 효과와 길이(ms). HURT = 흔들림 + 붉은 가장자리, PASS = 스쳐 가는 잔상, SPARK = 불꽃, BOUNCE = 가드에 튕김. */
enum class Visual(val durationMs: Long) { HURT(250), PASS(220), SPARK(180), SPARK_BIG(280), BOUNCE(200) }

enum class Tone { GOOD, BAD, NEUTRAL }

data class Feedback(
    val sfx: Sfx? = null,
    val rate: Float = 1f,
    val haptic: Haptic? = null,
    val visual: Visual? = null,
    val text: String? = null,
    val sub: String? = null,
    val tone: Tone = Tone.NEUTRAL,
)

data class ActiveEffect(val visual: Visual, val startMs: Long) {
    fun progress(now: Long): Float = ((now - startMs).toFloat() / visual.durationMs).coerceIn(0f, 1f)
}

/** 판정 → 소리·진동·그래픽·글자(설계 문서 5장 표). null = 아무것도 안 함. */
object FeedbackMap {
    fun of(e: JudgeEvent): Feedback? = when (e) {
        is JudgeEvent.Dodged -> Feedback(Sfx.WHOOSH, 1f, Haptic.DODGE, Visual.PASS, "피함", if (e.reactionMs > 0) "반응 ${seconds(e.reactionMs)}" else null, Tone.GOOD)
        is JudgeEvent.Hurt -> Feedback(Sfx.HURT, 1f, Haptic.HURT, Visual.HURT, "맞았어요", e.reason.label, Tone.BAD)
        is JudgeEvent.CounterLanded -> Feedback(Sfx.HIT, pitch(e.action), Haptic.HIT, Visual.SPARK)
        JudgeEvent.CounterBlocked -> Feedback(Sfx.BLOCK, 1f, null, Visual.BOUNCE, "막혔어요", null, Tone.NEUTRAL)
        JudgeEvent.Flinched -> Feedback(Sfx.TICK, 1f, null, null, Verdict.FLINCHED.label, null, Tone.BAD)
        JudgeEvent.Resisted -> Feedback(text = Verdict.RESISTED.label, tone = Tone.GOOD)
        JudgeEvent.Missed -> Feedback(text = Verdict.MISSED.label, tone = Tone.NEUTRAL)
        JudgeEvent.Wasted -> null
        is JudgeEvent.Finished -> when (e.result.verdict) {
            Verdict.PERFECT -> Feedback(Sfx.HIT, 0.85f, Haptic.PERFECT, Visual.SPARK_BIG, "퍼펙트", resultSub(e.result), Tone.GOOD)
            Verdict.GOOD -> Feedback(text = "좋아요", sub = resultSub(e.result), tone = Tone.GOOD)
            else -> null
        }
    }

    /** 반격 효과음 높낮이 — 펀치마다 조금씩 다르게. */
    fun pitch(a: Action): Float = when (a) {
        Action.JAB -> 1.25f
        Action.CROSS -> 1f
        Action.HOOK -> 0.9f
        Action.UPPERCUT -> 1.1f
        else -> 1f
    }

    private fun seconds(ms: Long) = String.format(Locale.ROOT, "%.2f초", ms / 1000f)

    /** 성공 판정 밑 작은 글씨 — "+75점 · 반응 0.29초"(점수 떠오름). */
    private fun resultSub(r: ScenarioResult) =
        listOfNotNull("+${r.score}점", r.reactionMs?.let { "반응 ${seconds(it)}" }).joinToString(" · ")
}
```

- [ ] **Step 4: 통과 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.ui.screens.sparring.FeedbackTest"`
Expected: `BUILD SUCCESSFUL`, 시험 6개 통과.

- [ ] **Step 5: 효과음 합성 스크립트 쓰고 실행** — `scripts/sparring-motion/make_sounds.py`

```python
"""가상 스파링 효과음 6개를 합성해 app/src/main/res/raw/sparring_*.wav 로 쓴다(직접 만든 소리라 저작권 걱정 없음).
실행(저장소 루트): python scripts/sparring-motion/make_sounds.py   — numpy 필요."""
import pathlib
import wave

import numpy as np

SR = 22050
OUT = pathlib.Path(__file__).resolve().parents[2] / "app/src/main/res/raw"
rng = np.random.default_rng(7)


def t(sec):
    return np.arange(int(SR * sec)) / SR


def env(n, attack, decay):
    """빠르게 올라가 지수로 사라지는 포락선."""
    x = np.arange(n) / SR
    return np.clip(x / max(attack, 1e-4), 0, 1) * np.exp(-x / decay)


def lowpass(x, cutoff):
    a = np.exp(-2 * np.pi * cutoff / SR)
    y = np.zeros_like(x)
    acc = 0.0
    for i, v in enumerate(x):
        acc = (1 - a) * v + a * acc
        y[i] = acc
    return y


def highpass(x, cutoff):
    return x - lowpass(x, cutoff)


def sweep(f0, f1, sec):
    x = t(sec)
    f = f0 * (f1 / f0) ** (x / sec)
    return np.sin(2 * np.pi * np.cumsum(f) / SR)


def noise(sec):
    return rng.uniform(-1, 1, int(SR * sec))


def norm(x, peak=0.9):
    return x / (np.max(np.abs(x)) + 1e-9) * peak


def save(name, x):
    OUT.mkdir(parents=True, exist_ok=True)
    data = (np.clip(x, -1, 1) * 32767).astype("<i2")
    with wave.open(str(OUT / f"sparring_{name}.wav"), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(data.tobytes())
    print(name, f"{len(x) / SR:.2f}초")


def hurt():  # 둔탁한 "퍽"
    n = int(SR * 0.22)
    body = sweep(120, 50, 0.22) * env(n, 0.003, 0.07)
    thump = lowpass(noise(0.22), 400) * env(n, 0.001, 0.03) * 1.5
    return norm(body + thump)


def whoosh():  # "휙"
    sec = 0.28
    x = highpass(lowpass(noise(sec), 2500), 500)
    shape = np.sin(np.pi * np.clip(t(sec) / sec, 0, 1)) ** 2
    return norm(x * shape, 0.6)


def hit():  # 선명한 "팍"
    n = int(SR * 0.12)
    crack = highpass(noise(0.12), 1500) * env(n, 0.0005, 0.012)
    body = sweep(260, 110, 0.12) * env(n, 0.001, 0.04)
    return norm(crack * 1.2 + body)


def block():  # 가죽 부딪히는 "탁"
    n = int(SR * 0.09)
    click = highpass(lowpass(noise(0.09), 3000), 800) * env(n, 0.0005, 0.01)
    tone = np.sin(2 * np.pi * 420 * t(0.09)) * env(n, 0.001, 0.025)
    return norm(click + tone * 0.6, 0.7)


def tick():  # 작은 "틱"
    return norm(np.sin(2 * np.pi * 2000 * t(0.04)) * env(int(SR * 0.04), 0.001, 0.008), 0.5)


def bell():  # 공 소리 "땡"
    x = t(1.4)
    tone = sum(a * np.sin(2 * np.pi * 880 * r * x) for r, a in [(1, 1), (2.76, 0.5), (5.4, 0.25), (8.93, 0.12)])
    return norm(tone * env(len(x), 0.002, 0.45), 0.8)


if __name__ == "__main__":
    for name, fn in [("hurt", hurt), ("whoosh", whoosh), ("hit", hit), ("block", block), ("tick", tick), ("bell", bell)]:
        save(name, fn())
```

Run: `python scripts/sparring-motion/make_sounds.py`
Expected: `hurt 0.22초` … `bell 1.40초` 여섯 줄, `app/src/main/res/raw/` 에 wav 6개. 하나씩 재생해 들어 보고(윈도우 기본 재생기), 너무 거칠면 숫자만 고쳐 다시 실행한다.

- [ ] **Step 6: 효과음·진동 구현**

`SparringSounds.kt`:

```kotlin
package com.unboundapex.octalink.ui.screens.sparring

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.unboundapex.octalink.R

/** 짧은 효과음 — 미디어 음량을 따른다. 재생 속도(rate)로 높낮이를 바꾼다. */
class SparringSounds(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val ids: Map<Sfx, Int> = mapOf(
        Sfx.HURT to R.raw.sparring_hurt,
        Sfx.WHOOSH to R.raw.sparring_whoosh,
        Sfx.HIT to R.raw.sparring_hit,
        Sfx.BLOCK to R.raw.sparring_block,
        Sfx.TICK to R.raw.sparring_tick,
        Sfx.BELL to R.raw.sparring_bell,
    ).mapValues { (_, res) -> pool.load(context, res, 1) }

    fun play(s: Sfx, rate: Float = 1f) {
        ids[s]?.let { pool.play(it, 1f, 1f, 1, 0, rate.coerceIn(0.5f, 2f)) }
    }

    fun release() = pool.release()
}
```

`SparringHaptics.kt`:

```kotlin
package com.unboundapex.octalink.ui.screens.sparring

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** 진동 — 진동이 없는 기기는 조용히 건너뛴다. */
class SparringHaptics(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    fun play(h: Haptic) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val effect = when (h) {
            Haptic.HURT -> VibrationEffect.createOneShot(60, 255)
            Haptic.DODGE -> VibrationEffect.createOneShot(12, 80)
            Haptic.HIT -> VibrationEffect.createOneShot(25, 200)
            Haptic.PERFECT -> VibrationEffect.createWaveform(longArrayOf(0, 25, 60, 25), intArrayOf(0, 220, 0, 220), -1)
            Haptic.ROUND_END -> VibrationEffect.createOneShot(300, 160)
        }
        v.vibrate(effect)
    }
}
```

`AndroidManifest.xml` — 다른 `<uses-permission … />` 줄들 사이에 추가(일반 권한이라 사용자에게 묻지 않는다):

```xml
    <!-- 가상 스파링 타격 효과 진동 -->
    <uses-permission android:name="android.permission.VIBRATE" />
```

- [ ] **Step 7: 컴파일 확인**

Run: `./gradlew :app:compileDebugKotlin`
Expected: `BUILD SUCCESSFUL`(`R.raw.sparring_*` 가 잡힌다).

- [ ] **Step 8: 커밋**

```bash
git add scripts/sparring-motion/make_sounds.py app/src/main/res/raw/sparring_hurt.wav app/src/main/res/raw/sparring_whoosh.wav app/src/main/res/raw/sparring_hit.wav app/src/main/res/raw/sparring_block.wav app/src/main/res/raw/sparring_tick.wav app/src/main/res/raw/sparring_bell.wav app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/Feedback.kt app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/SparringSounds.kt app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/SparringHaptics.kt app/src/main/AndroidManifest.xml app/src/test/java/com/unboundapex/octalink/ui/screens/sparring/FeedbackTest.kt
git commit -m "가상 스파링: 타격 효과 규칙, 직접 합성한 효과음 6개, 진동

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 11: 상대 그리기

**Files:**
- Create: `app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/SparringCamera.kt`
- Create: `app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/SparringColors.kt`
- Create: `app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/OpponentCanvas.kt`
- Test: `app/src/test/java/com/unboundapex/octalink/ui/screens/sparring/SparringCameraTest.kt`

**Interfaces:**
- Consumes: `Pose`, `Joint`, `Vec3`, `Hand`, `ActiveEffect`, `Visual`.
- Produces: `SparringCamera(focalPx, cx, cy, distanceM = 2.6f, eyeM = 1.45f)`(`project(Vec3): P(x, y, scale)`, `forSize(w, h)`), 색 상수 `SpInk, SpBone, SpMist, SpTell, SpGood, SpHurt, SpBlood`, `@Composable OpponentCanvas(pose, glow, glowHand, effects, nowMs, modifier)`.

- [ ] **Step 1: 실패하는 시험 쓰기**

```kotlin
package com.unboundapex.octalink.ui.screens.sparring

import com.unboundapex.octalink.data.sparring.motion.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SparringCameraTest {
    private val cam = SparringCamera(focalPx = 260f, cx = 400f, cy = 130f)

    @Test fun eyeLevelCenterLandsOnCenter() {
        val p = cam.project(Vec3(0f, 1.45f, 0f))
        assertEquals(400f, p.x, 1e-3f)
        assertEquals(130f, p.y, 1e-3f)
        assertEquals(100f, p.scale, 1e-3f)   // 260 / 2.6
    }

    @Test fun closerLooksBigger() {
        assertTrue(cam.project(Vec3(0f, 1.45f, 0.9f)).scale > cam.project(Vec3(0f, 1.45f, 0f)).scale)
    }

    @Test fun rightAndDownMapToScreen() {
        val p = cam.project(Vec3(0.26f, 0.45f, 0f))
        assertEquals(426f, p.x, 1e-3f)
        assertEquals(230f, p.y, 1e-3f)
    }

    @Test fun neverDividesByZero() {
        assertTrue(cam.project(Vec3(0f, 0f, 2.6f)).scale.isFinite())
    }
}
```

- [ ] **Step 2: 실패 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.ui.screens.sparring.SparringCameraTest"`
Expected: 컴파일 실패(`Unresolved reference: SparringCamera`).

- [ ] **Step 3: 구현**

`SparringCamera.kt`:

```kotlin
package com.unboundapex.octalink.ui.screens.sparring

import com.unboundapex.octalink.data.sparring.motion.Vec3

/** 상대를 화면에 원근 투영하는 카메라 — 나는 상대에게서 [distanceM] 떨어져 눈높이 [eyeM] 에서 본다. */
data class SparringCamera(
    val focalPx: Float,
    val cx: Float,
    val cy: Float,
    val distanceM: Float = 2.6f,
    val eyeM: Float = 1.45f,
) {
    data class P(val x: Float, val y: Float, val scale: Float)

    fun project(v: Vec3): P {
        val s = focalPx / (distanceM - v.z).coerceAtLeast(0.3f)
        return P(cx + v.x * s, cy + (eyeM - v.y) * s, s)
    }

    companion object {
        /** 화면 크기에 맞춘 기본 카메라(초안 mockup.html 과 같은 비율). */
        fun forSize(w: Float, h: Float) = SparringCamera(focalPx = h * 0.92f, cx = w * 0.5f, cy = h * 0.36f)
    }
}
```

`SparringColors.kt`:

```kotlin
package com.unboundapex.octalink.ui.screens.sparring

import androidx.compose.ui.graphics.Color

// 게임 화면은 앱 테마와 상관없이 어두운 링 한 가지(설계 초안). 앱 색(ui/theme/Color.kt)에서 가져온 값.
internal val SpInk = Color(0xFF0B0B0F)
internal val SpBone = Color(0xFFF5F2EC)
internal val SpMist = Color(0xFF8A8A93)
internal val SpTell = Color(0xFFFFB020)   // 상대 예비 동작 경고·다음 키
internal val SpGood = Color(0xFF3DDC97)   // 성공
internal val SpHurt = Color(0xFFFF8A98)   // 맞음 글자
internal val SpBlood = Color(0xFFC8102E)  // 브랜드 빨강·글러브
```

`OpponentCanvas.kt`:

```kotlin
package com.unboundapex.octalink.ui.screens.sparring

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import com.unboundapex.octalink.data.sparring.motion.Hand
import com.unboundapex.octalink.data.sparring.motion.Joint
import com.unboundapex.octalink.data.sparring.motion.Pose
import com.unboundapex.octalink.data.sparring.motion.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private val Limb = Color(0xFF30333F)
private val Leg = Color(0xFF22242C)
private val Outline = Color(0xFF0A0A0D)
private val GloveHi = Color(0xFFFF5A6E)
private val Headgear = Color(0xFF3A0E16)
private val Face = Color(0xFF121318)

/** 링과 상대(관절 좌표를 원근 투영한 캡슐 실루엣), 타격 효과를 그린다. 픽셀 값은 높이 360 기준 비율(k). */
@Composable
fun OpponentCanvas(
    pose: Pose,
    glow: Float,
    glowHand: Hand?,
    effects: List<ActiveEffect>,
    nowMs: Long,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val k = size.height / 360f
        val cam = SparringCamera.forSize(size.width, size.height)
        val shake = effects.firstOrNull { it.visual == Visual.HURT }?.let { 1f - it.progress(nowMs) } ?: 0f
        translate(left = -7f * k * shake * sin(nowMs / 18f), top = 4f * k * shake) {
            drawArena(cam, k)
            drawFighter(cam, pose, glow, glowHand, k)
        }
        effects.forEach { drawEffect(it, cam, pose, nowMs, k) }
    }
}

private fun DrawScope.drawArena(cam: SparringCamera, k: Float) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF1B1C24), SpInk)))
    val f = listOf(Vec3(-3.2f, 0f, -1.8f), Vec3(3.2f, 0f, -1.8f), Vec3(3.2f, 0f, 1.6f), Vec3(-3.2f, 0f, 1.6f)).map { cam.project(it) }
    val floor = Path().apply {
        moveTo(f[0].x, f[0].y)
        f.drop(1).forEach { lineTo(it.x, it.y) }
        close()
    }
    drawPath(floor, Color(0xFF17181F))
    for (y in listOf(0.45f, 0.85f, 1.25f)) {
        val a = cam.project(Vec3(-3.2f, y, -1.8f))
        val b = cam.project(Vec3(3.2f, y, -1.8f))
        drawLine(SpBlood.copy(alpha = 0.55f), Offset(a.x, a.y), Offset(b.x, b.y), strokeWidth = 2.2f * k)
    }
    drawRect(
        Brush.radialGradient(
            listOf(SpBone.copy(alpha = 0.10f), Color.Transparent),
            center = Offset(cam.cx, cam.cy - 40f * k),
            radius = size.width * 0.55f,
        ),
    )
}

private fun DrawScope.drawFighter(cam: SparringCamera, pose: Pose, glow: Float, glowHand: Hand?, k: Float) {
    val j = Joint.entries.associateWith { cam.project(pose[it]) }
    fun pt(x: Joint) = Offset(j.getValue(x).x, j.getValue(x).y)

    // 발 그림자
    val la = j.getValue(Joint.L_AN)
    val ra = j.getValue(Joint.R_AN)
    val half = abs(la.x - ra.x) * 0.9f + 24f * k
    drawOval(Color(0x8C000000), Offset((la.x + ra.x) / 2 - half, (la.y + ra.y) / 2 - 6f * k), Size(half * 2, 20f * k))

    val items = mutableListOf<Pair<Float, () -> Unit>>()
    fun seg(a: Joint, b: Joint, th: Float, col: Color) {
        items += (pose[a].z + pose[b].z) / 2 to {
            val w = th * (j.getValue(a).scale + j.getValue(b).scale) / 2
            drawLine(Outline, pt(a), pt(b), w + 3f * k, StrokeCap.Round)
            drawLine(col, pt(a), pt(b), w, StrokeCap.Round)
        }
    }
    seg(Joint.L_HIP, Joint.L_KN, 0.15f, Leg); seg(Joint.L_KN, Joint.L_AN, 0.11f, Leg)
    seg(Joint.R_HIP, Joint.R_KN, 0.15f, Leg); seg(Joint.R_KN, Joint.R_AN, 0.11f, Leg)
    items += 0f to {
        val a = pt(Joint.L_SH); val b = pt(Joint.R_SH); val c = pt(Joint.R_HIP); val d = pt(Joint.L_HIP)
        val torso = Path().apply {
            moveTo(a.x + 6f * k, a.y); lineTo(b.x - 6f * k, b.y); lineTo(c.x - 2f * k, c.y); lineTo(d.x + 2f * k, d.y); close()
        }
        drawPath(torso, Outline, style = Stroke(3f * k, join = StrokeJoin.Round))
        drawPath(torso, Brush.linearGradient(listOf(Color(0xFF363A48), Color(0xFF25272F)), b, d))
        drawLine(SpBlood, c, d, 5f * k)
    }
    seg(Joint.NECK, Joint.HEAD, 0.09f, Limb)
    seg(Joint.R_SH, Joint.R_EL, 0.095f, Limb); seg(Joint.R_EL, Joint.R_GL, 0.085f, Limb)
    seg(Joint.L_SH, Joint.L_EL, 0.095f, Limb); seg(Joint.L_EL, Joint.L_GL, 0.085f, Limb)
    items += pose[Joint.HEAD].z to {
        val h = j.getValue(Joint.HEAD)
        val r = 0.118f * h.scale
        val c = Offset(h.x, h.y)
        drawCircle(Outline, r + 1.5f * k, c)
        drawCircle(Headgear, r, c)
        drawOval(Face, Offset(h.x - r * 0.55f, h.y - r * 0.44f), Size(r * 1.1f, r * 1.24f))
        drawRect(SpBone.copy(alpha = 0.55f), Offset(h.x - r * 0.34f, h.y + r * 0.02f), Size(r * 0.2f, r * 0.07f))
        drawRect(SpBone.copy(alpha = 0.55f), Offset(h.x + r * 0.14f, h.y + r * 0.02f), Size(r * 0.2f, r * 0.07f))
    }
    fun glove(x: Joint, tell: Boolean) {
        items += pose[x].z + 0.01f to {
            val g = j.getValue(x)
            val r = 0.088f * g.scale
            val c = Offset(g.x, g.y)
            if (tell && glow > 0f) {
                drawCircle(Brush.radialGradient(listOf(SpTell.copy(alpha = 0.55f * glow), Color.Transparent), c, r * 2.6f), r * 2.6f, c)
            }
            drawCircle(SpBlood, r, c)
            drawCircle(if (tell && glow > 0.3f) SpTell.copy(alpha = glow) else Outline, r, c, style = Stroke(3f * k))
            drawArc(
                GloveHi, 189f, 90f, false, Offset(c.x - r * 0.7f, c.y - r * 0.7f), Size(r * 1.1f, r * 1.1f),
                style = Stroke(max(1.5f * k, r * 0.18f), cap = StrokeCap.Round),
            )
        }
    }
    glove(Joint.R_GL, glowHand == Hand.RIGHT)
    glove(Joint.L_GL, glowHand == Hand.LEFT)
    items.sortedBy { it.first }.forEach { it.second() }
}

private fun DrawScope.drawEffect(e: ActiveEffect, cam: SparringCamera, pose: Pose, now: Long, k: Float) {
    val p = e.progress(now)
    if (p >= 1f) return
    val a = 1f - p
    when (e.visual) {
        Visual.HURT -> drawRect(
            Brush.radialGradient(
                listOf(Color.Transparent, SpBlood.copy(alpha = 0.55f * a)),
                center = center,
                radius = size.maxDimension * 0.62f,
            ),
        )
        Visual.PASS -> {
            val g = cam.project(pose[Joint.L_GL])
            drawCircle(SpBone.copy(alpha = 0.35f * a), 0.1f * g.scale, Offset(g.x + size.width * 0.25f * p, g.y))
        }
        Visual.SPARK, Visual.SPARK_BIG -> {
            val big = e.visual == Visual.SPARK_BIG
            val h = cam.project(pose[Joint.HEAD])
            val c = Offset(h.x - 16f * k, h.y + 4f * k)
            val r = (if (big) 70f else 52f) * k * (0.6f + 0.4f * p)
            drawCircle(
                Brush.radialGradient(listOf(Color.White.copy(alpha = 0.95f * a), Color(0xFFFFE7A8).copy(alpha = 0.7f * a), Color.Transparent), c, r),
                r, c,
            )
            val rays = if (big) 16 else 12
            repeat(rays) { i ->
                val ang = i / rays.toFloat() * 2f * PI.toFloat() + 0.2f
                val r1 = (18f + (i % 2) * 5f) * k
                val r2 = (40f + (i % 3) * 9f) * k * (if (big) 1.4f else 1f) * (0.7f + 0.3f * p)
                drawLine(
                    Color(0xFFFFF6DC).copy(alpha = a),
                    Offset(c.x + cos(ang) * r1, c.y + sin(ang) * r1),
                    Offset(c.x + cos(ang) * r2, c.y + sin(ang) * r2),
                    (if (i % 2 == 0) 3.5f else 2f) * k,
                    StrokeCap.Round,
                )
            }
        }
        Visual.BOUNCE -> {
            val l = cam.project(pose[Joint.L_GL])
            val r = cam.project(pose[Joint.R_GL])
            drawCircle(SpBone.copy(alpha = 0.35f * a), (30f + 30f * p) * k, Offset((l.x + r.x) / 2, (l.y + r.y) / 2), style = Stroke(3f * k))
        }
    }
}
```

- [ ] **Step 4: 통과·컴파일 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.ui.screens.sparring.*"`
Expected: `BUILD SUCCESSFUL`, 시험 10개 통과(Feedback 6 + Camera 4).

- [ ] **Step 5: 커밋**

```bash
git add app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/SparringCamera.kt app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/SparringColors.kt app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/OpponentCanvas.kt app/src/test/java/com/unboundapex/octalink/ui/screens/sparring/SparringCameraTest.kt
git commit -m "가상 스파링: 상대 그리기(원근 실루엣, 링, 타격 효과)

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 12: 키 패드

**Files:**
- Create: `app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/PadLayout.kt`
- Create: `app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/TapPad.kt`
- Test: `app/src/test/java/com/unboundapex/octalink/ui/screens/sparring/PadLayoutTest.kt`

**Interfaces:**
- Consumes: `Action`, 색 상수.
- Produces: `PadKey(action, fx, fy)`, `PadLayout.defense`, `PadLayout.attack`, `@Composable TapPad(keys, glowing: Action?, onKey: (Action) -> Unit, modifier)`.

- [ ] **Step 1: 실패하는 시험 쓰기**

```kotlin
package com.unboundapex.octalink.ui.screens.sparring

import com.unboundapex.octalink.data.sparring.script.Action
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PadLayoutTest {
    @Test fun everyActionHasExactlyOneKey() {
        val all = PadLayout.defense + PadLayout.attack
        assertEquals(Action.entries.size, all.size)
        assertEquals(Action.entries.toSet(), all.map { it.action }.toSet())
    }

    @Test fun leftPadDefends_rightPadAttacks() {
        assertTrue(PadLayout.defense.all { it.action.isDefense })
        assertTrue(PadLayout.attack.none { it.action.isDefense })
        assertTrue((PadLayout.defense + PadLayout.attack).all { it.fx in 0f..1f && it.fy in 0f..1f })
    }
}
```

- [ ] **Step 2: 실패 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.ui.screens.sparring.PadLayoutTest"`
Expected: 컴파일 실패(`Unresolved reference: PadLayout`).

- [ ] **Step 3: 구현**

`PadLayout.kt`:

```kotlin
package com.unboundapex.octalink.ui.screens.sparring

import com.unboundapex.octalink.data.sparring.script.Action

/** 키 하나의 자리 — 패드 안 비율(0~1). */
data class PadKey(val action: Action, val fx: Float, val fy: Float)

/** 키 배치 — 2단계에서 킥·체크·스프롤 키를 더할 때 여기만 고친다. 왼손 = 방어 5방향, 오른손 = 공격 4개. */
object PadLayout {
    val defense = listOf(
        PadKey(Action.GUARD, 0.5f, 0f),
        PadKey(Action.SLIP_LEFT, 0f, 0.38f),
        PadKey(Action.SLIP_RIGHT, 1f, 0.38f),
        PadKey(Action.DUCK_LEFT, 0.2f, 1f),
        PadKey(Action.DUCK_RIGHT, 0.8f, 1f),
    )
    val attack = listOf(
        PadKey(Action.JAB, 0.5f, 0f),
        PadKey(Action.HOOK, 0f, 0.5f),
        PadKey(Action.CROSS, 1f, 0.5f),
        PadKey(Action.UPPERCUT, 0.5f, 1f),
    )
}
```

`TapPad.kt`:

```kotlin
package com.unboundapex.octalink.ui.screens.sparring

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unboundapex.octalink.data.sparring.script.Action

/**
 * 엄지 키 패드. 손가락이 닿는 순간(누름 시작)에 [onKey] 를 불러 판정 지연을 줄인다.
 * 두 엄지로 왼쪽·오른쪽 패드를 동시에 눌러도 따로 잡힌다.
 */
@Composable
fun TapPad(
    keys: List<PadKey>,
    glowing: Action?,
    onKey: (Action) -> Unit,
    modifier: Modifier = Modifier,
    keySize: Dp = 58.dp,
) {
    BoxWithConstraints(modifier) {
        val w = maxWidth - keySize
        val h = maxHeight - keySize
        keys.forEach { k ->
            val glow = k.action == glowing
            val shape = if (k.action.isDefense) RoundedCornerShape(16.dp) else CircleShape
            val color = if (glow) SpTell else SpBone
            Box(
                Modifier
                    .offset(x = w * k.fx, y = h * k.fy)
                    .size(keySize)
                    .clip(shape)
                    .background(Color(0xE01E212B))
                    .border(if (glow) 2.dp else 1.5.dp, if (glow) SpTell else Color(0xFF3A3E4E), shape)
                    .pointerInput(k.action) { detectTapGestures(onPress = { onKey(k.action) }) }
                    .semantics {
                        contentDescription = k.action.chip
                        role = Role.Button
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    k.action.arrow?.let { Text(it, color = color, fontSize = 16.sp, fontWeight = FontWeight.Black) }
                    Text(k.action.label, color = color, fontSize = 12.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}
```

- [ ] **Step 4: 통과·컴파일 확인**

Run: `./gradlew :app:testDebugUnitTest --tests "com.unboundapex.octalink.ui.screens.sparring.*"`
Expected: `BUILD SUCCESSFUL`, 시험 12개 통과.

- [ ] **Step 5: 커밋**

```bash
git add app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/PadLayout.kt app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/TapPad.kt app/src/test/java/com/unboundapex/octalink/ui/screens/sparring/PadLayoutTest.kt
git commit -m "가상 스파링: 키 배치 데이터와 엄지 키 패드

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 13: 화면 상태 관리자

**Files:**
- Create: `app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/SparringViewModel.kt`

**Interfaces:**
- Consumes: Task 2~12 전부.
- Produces: `enum SparringMode { LEARN, PRACTICE }`, `enum SparringStep { SETUP, PLAY, FEAR_AFTER, RESULT }`, `SparringSettings(mode, speed, roundMs, sound, vibration, fearBefore)`, `PlayUi(…)`, `SparringViewModel`(`step`, `settings`, `noticeSeen`, `play`, `summary`, `fearAfter`, `roundMode`, `deck`, `loadFailed`, `originalOrientation`, `updateSettings`, `acceptNotice`, `start(only)`, `onFrame(real)`, `press(action)`, `choose(i)`, `nextLearn()`, `pause()`, `resume()`, `quit()`, `submitFearAfter(v)`, `retryWeakest()`, `again()`, `backToSetup()`).

게임 시계 = `SystemClock.uptimeMillis()` − 멈춘 시간. 멈춘 동안 엔진을 돌리지 않고 화면만 그린다. 반격 적중 불꽃 때 상대 그림을 70ms 멈춘다(판정 시계는 그대로). 휴대폰 "애니메이션 줄이기"(애니메이터 배율 0)면 그래픽 효과를 빼고 글자만.

- [ ] **Step 1: 구현**

```kotlin
package com.unboundapex.octalink.ui.screens.sparring

import android.app.Application
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.unboundapex.octalink.data.sparring.judge.JudgeEvent
import com.unboundapex.octalink.data.sparring.motion.Hand
import com.unboundapex.octalink.data.sparring.motion.MotionLibrary
import com.unboundapex.octalink.data.sparring.motion.Pose
import com.unboundapex.octalink.data.sparring.play.EngineEvent
import com.unboundapex.octalink.data.sparring.play.LearnEngine
import com.unboundapex.octalink.data.sparring.play.LearnStage
import com.unboundapex.octalink.data.sparring.play.OpponentFrame
import com.unboundapex.octalink.data.sparring.play.PracticeEngine
import com.unboundapex.octalink.data.sparring.play.RoundSummary
import com.unboundapex.octalink.data.sparring.play.Speed
import com.unboundapex.octalink.data.sparring.record.SparringRecord
import com.unboundapex.octalink.data.sparring.record.SparringStore
import com.unboundapex.octalink.data.sparring.script.Action
import com.unboundapex.octalink.data.sparring.script.Choice
import com.unboundapex.octalink.data.sparring.script.Scenario
import com.unboundapex.octalink.data.sparring.script.ScenarioDeck
import kotlin.random.Random

enum class SparringMode { LEARN, PRACTICE }
enum class SparringStep { SETUP, PLAY, FEAR_AFTER, RESULT }

data class SparringSettings(
    val mode: SparringMode = SparringMode.LEARN,
    val speed: Speed = Speed.SLOW,
    val roundMs: Long = 60_000,
    val sound: Boolean = true,
    val vibration: Boolean = true,
    /** 시작 전 두려움 점수(0~10). null = 건너뜀. */
    val fearBefore: Int? = 5,
)

/** 플레이 화면 한 장면. */
data class PlayUi(
    val pose: Pose,
    val glow: Float,
    val glowHand: Hand?,
    val effects: List<ActiveEffect>,
    val nowMs: Long,
    val topLeft: String,
    val topRight: String,
    /** 연습 보조 표시 — 정답 키 칩. 보조 표시가 꺼졌거나 배우기면 빈 목록. */
    val cue: List<String>,
    val cueDone: Int,
    val glowKey: Action?,
    val banner: Feedback?,
    val learnStage: LearnStage?,
    val situation: String?,
    val choices: List<Choice>,
    val chosen: Choice?,
    val isLastScenario: Boolean,
    val paused: Boolean,
)

class SparringViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SparringStore(app)
    val library: MotionLibrary = MotionLibrary.fromAssets(app.assets)

    /** 좌표 파일이 있는 상황만 쓴다(깨진 파일이 있으면 그 상황만 빠진다). */
    val deck: List<Scenario> = ScenarioDeck.all.filter { library[it.clipId] != null }
    val loadFailed: Boolean get() = deck.isEmpty() || library["guard"] == null

    private val sounds = SparringSounds(app)
    private val haptics = SparringHaptics(app)
    private val reduceMotion =
        Settings.Global.getFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

    var step by mutableStateOf(SparringStep.SETUP)
        private set
    var settings by mutableStateOf(SparringSettings(sound = store.soundOn, vibration = store.vibrationOn))
        private set
    var noticeSeen by mutableStateOf(store.noticeSeen)
        private set
    var play by mutableStateOf<PlayUi?>(null)
        private set
    var summary by mutableStateOf<RoundSummary?>(null)
        private set
    var fearAfter by mutableStateOf<Int?>(null)
        private set
    var roundMode by mutableStateOf(SparringMode.LEARN)
        private set

    /** 플레이 화면에 들어오기 전 화면 방향 — 나갈 때 되돌린다(화면 회전으로 다시 만들어져도 유지). */
    var originalOrientation: Int? = null

    private var practice: PracticeEngine? = null
    private var learn: LearnEngine? = null
    private var roundDeck: List<Scenario> = deck
    private var pausedTotal = 0L
    private var pausedAt: Long? = null
    private val effects = mutableListOf<ActiveEffect>()
    private var banner: Feedback? = null
    private var bannerUntil = 0L
    private var freezeUntil = 0L
    private var frozen: OpponentFrame? = null
    private var cueDone = 0
    private var cueKey: Pair<String?, Long>? = null

    private fun gameNow(real: Long) = real - pausedTotal - (pausedAt?.let { real - it } ?: 0L)

    fun updateSettings(s: SparringSettings) {
        settings = s
        store.soundOn = s.sound
        store.vibrationOn = s.vibration
    }

    fun acceptNotice() {
        noticeSeen = true
        store.noticeSeen = true
    }

    /** [only] 가 있으면(가장 약한 상황만 다시) 그 상황들로 연습 라운드를 한다. */
    fun start(only: List<Scenario>? = null, real: Long = SystemClock.uptimeMillis()) {
        roundDeck = only ?: deck
        pausedTotal = 0
        pausedAt = null
        effects.clear()
        banner = null
        freezeUntil = 0
        frozen = null
        cueDone = 0
        cueKey = null
        summary = null
        fearAfter = null
        val now = gameNow(real)
        val random = Random(real)
        if (settings.mode == SparringMode.LEARN && only == null) {
            roundMode = SparringMode.LEARN
            practice = null
            learn = LearnEngine(roundDeck, library, settings.speed, random).also { it.start(now) }
        } else {
            roundMode = SparringMode.PRACTICE
            learn = null
            practice = PracticeEngine(roundDeck, library, settings.speed, settings.roundMs, random).also { it.start(now) }
        }
        if (settings.sound) sounds.play(Sfx.BELL)
        step = SparringStep.PLAY
        onFrame(real)
    }

    /** 매 화면 프레임마다 부른다. */
    fun onFrame(real: Long = SystemClock.uptimeMillis()) {
        if (step != SparringStep.PLAY) return
        val now = gameNow(real)
        if (pausedAt == null) {
            practice?.let { e -> handlePractice(e.tick(now), now) }
            learn?.let { e -> handleJudge(e.tick(now), now, e.scenario) }
        }
        if (step != SparringStep.PLAY) return   // 라운드가 방금 끝났으면 화면이 바뀐다
        play = buildUi(now)
    }

    fun press(action: Action, real: Long = SystemClock.uptimeMillis()) {
        val e = practice ?: return
        if (pausedAt != null || step != SparringStep.PLAY) return
        val now = gameNow(real)
        handlePractice(e.press(action, now), now)
    }

    fun choose(i: Int, real: Long = SystemClock.uptimeMillis()) {
        if (pausedAt != null) return
        learn?.choose(i, gameNow(real))
    }

    fun nextLearn(real: Long = SystemClock.uptimeMillis()) {
        val e = learn ?: return
        e.next(gameNow(real))
        if (e.stage == LearnStage.DONE) finishRound(e.tally.summary())
    }

    fun pause(real: Long = SystemClock.uptimeMillis()) {
        if (step == SparringStep.PLAY && pausedAt == null) pausedAt = real
    }

    fun resume(real: Long = SystemClock.uptimeMillis()) {
        pausedAt?.let { pausedTotal += real - it }
        pausedAt = null
    }

    fun quit() {
        practice = null
        learn = null
        pausedAt = null
        step = SparringStep.SETUP
    }

    fun submitFearAfter(v: Int?) {
        fearAfter = v
        saveRecord()
        step = SparringStep.RESULT
    }

    fun retryWeakest() {
        val id = summary?.weakestId ?: return
        start(only = deck.filter { it.id == id })
    }

    fun again() = start()

    fun backToSetup() {
        step = SparringStep.SETUP
    }

    private fun handlePractice(events: List<EngineEvent>, now: Long) {
        val e = practice ?: return
        for (ev in events) {
            when (ev) {
                is EngineEvent.Judge -> handleJudge(listOf(ev.event), now, e.scenario)
                is EngineEvent.ScenarioDone -> if (ev.streakBonus > 0) {
                    banner = Feedback(text = "연속 ${e.tally.streak}번 성공", sub = "+${ev.streakBonus}점", tone = Tone.GOOD)
                    bannerUntil = now + BANNER_MS
                }
                EngineEvent.RoundOver -> {
                    if (settings.sound) sounds.play(Sfx.BELL)
                    if (settings.vibration) haptics.play(Haptic.ROUND_END)
                    finishRound(e.tally.summary())
                    return
                }
            }
        }
    }

    private fun handleJudge(events: List<JudgeEvent>, now: Long, scenario: Scenario?) {
        for (e in events) {
            if (e is JudgeEvent.Dodged || e is JudgeEvent.CounterLanded) cueDone++
            val base = FeedbackMap.of(e) ?: continue
            val f = if (e is JudgeEvent.Hurt && scenario != null) {
                base.copy(sub = "${base.sub} · 정답 ${scenario.answerChips.joinToString(" › ")}")
            } else {
                base
            }
            if (settings.sound) f.sfx?.let { sounds.play(it, f.rate) }
            if (settings.vibration) f.haptic?.let { haptics.play(it) }
            if (!reduceMotion) {
                f.visual?.let { v ->
                    effects += ActiveEffect(v, now)
                    if (v == Visual.SPARK || v == Visual.SPARK_BIG) freezeUntil = now + HIT_STOP_MS
                }
            }
            if (f.text != null) {
                banner = f
                bannerUntil = now + BANNER_MS
            }
        }
    }

    private fun finishRound(s: RoundSummary) {
        summary = s
        practice = null
        learn = null
        if (settings.fearBefore != null) {
            step = SparringStep.FEAR_AFTER
        } else {
            saveRecord()
            step = SparringStep.RESULT
        }
    }

    private fun saveRecord() {
        val s = summary ?: return
        runCatching {   // 저장에 실패해도 결과 화면은 보여 준다
            store.add(
                SparringRecord(
                    System.currentTimeMillis(), roundMode.name.lowercase(), settings.speed.name.lowercase(),
                    settings.fearBefore, fearAfter, s,
                ),
            )
        }
    }

    private fun buildUi(now: Long): PlayUi {
        effects.removeAll { now - it.startMs > it.visual.durationMs }
        if (banner != null && now > bannerUntil) banner = null
        val p = practice
        val l = learn
        val live = p?.frame(now) ?: l?.frame(now) ?: OpponentFrame("guard", 0f)
        val fr = if (now < freezeUntil) frozen ?: live else live.also { frozen = it }
        val clip = library[fr.clipId] ?: library["guard"]!!
        val pose = clip.poseAt(fr.clipTimeMs)
        val paused = pausedAt != null
        if (p != null) {
            val s = p.scenario
            val key = s?.id to p.clipStartMs
            if (key != cueKey) {
                cueKey = key
                cueDone = 0
            }
            val assist = p.showAssist()
            val answer = s?.let { it.defenses + it.counter }.orEmpty()
            return PlayUi(
                pose, fr.glow, fr.glowHand, effects.toList(), now,
                topLeft = "연습 · ${clock(p.remainingMs(now))}",
                topRight = "연속 ${p.tally.streak} · ${p.tally.score}점",
                cue = if (assist) s?.answerChips.orEmpty() else emptyList(),
                cueDone = cueDone,
                glowKey = if (assist) answer.getOrNull(cueDone) else null,
                banner = banner,
                learnStage = null, situation = null, choices = emptyList(), chosen = null,
                isLastScenario = false, paused = paused,
            )
        }
        val e = l!!
        return PlayUi(
            pose, fr.glow, fr.glowHand, effects.toList(), now,
            topLeft = "배우기 · 상황 ${e.index + 1} / ${roundDeck.size}",
            topRight = "속도 ${settings.speed.label}",
            cue = emptyList(), cueDone = 0, glowKey = null,
            banner = banner,
            learnStage = e.stage, situation = e.scenario.situation, choices = e.choices, chosen = e.chosen,
            isLastScenario = e.index == roundDeck.lastIndex, paused = paused,
        )
    }

    override fun onCleared() {
        sounds.release()
    }

    companion object {
        const val HIT_STOP_MS = 70L
        const val BANNER_MS = 900L

        fun clock(ms: Long): String {
            val s = (ms + 999) / 1000
            return "%d:%02d".format(s / 60, s % 60)
        }
    }
}
```

- [ ] **Step 2: 컴파일 확인**

Run: `./gradlew :app:compileDebugKotlin`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 3: 커밋**

```bash
git add app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/SparringViewModel.kt
git commit -m "가상 스파링: 화면 상태 관리자(게임 시계·멈춤·효과·기록)

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 14: 화면과 진입(홈 카드·경로·하단 탭 숨김)

**Files:**
- Create: `app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/VirtualSparringScreen.kt`
- Create: `app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/SparringSetup.kt`
- Create: `app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/SparringPlay.kt`
- Create: `app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/SparringResult.kt`
- Modify: `app/src/main/java/com/unboundapex/octalink/navigation/PosseApp.kt` (`Route` 에 경로 추가, `bottomBar` 조건, `HomeScreen(...)` 인자, `composable` 추가)
- Modify: `app/src/main/java/com/unboundapex/octalink/ui/screens/home/HomeScreen.kt` (인자·카드)

**Interfaces:**
- Consumes: `SparringViewModel` 와 Task 10~12 화면 부품.
- Produces: `@Composable VirtualSparringScreen(onBack, vm)`, 경로 `Route.VirtualSparring("virtual_sparring")`, 홈 카드 `VirtualSparringCard`.

- [ ] **Step 1: 진입점** — `VirtualSparringScreen.kt`

```kotlin
package com.unboundapex.octalink.ui.screens.sparring

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel

/** 가상 스파링 — 한 경로 안에서 시작 → 플레이(가로 고정) → 끝난 뒤 두려움 점수 → 결과. */
@Composable
fun VirtualSparringScreen(onBack: () -> Unit, vm: SparringViewModel = viewModel()) {
    val activity = LocalContext.current.findActivity()
    val view = LocalView.current
    val playing = vm.step == SparringStep.PLAY

    // 플레이 중에만 가로 고정 + 상태·내비게이션 막대 숨김 + 화면 꺼짐 방지. 회전으로 다시 만들어질 때는 되돌리지 않는다.
    DisposableEffect(playing) {
        if (playing && activity != null) {
            if (vm.originalOrientation == null) vm.originalOrientation = activity.requestedOrientation
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            WindowCompat.getInsetsController(activity.window, view).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
            view.keepScreenOn = true
        }
        onDispose {
            if (activity != null && !activity.isChangingConfigurations) {
                WindowCompat.getInsetsController(activity.window, view).show(WindowInsetsCompat.Type.systemBars())
                view.keepScreenOn = false
                vm.originalOrientation?.let { activity.requestedOrientation = it }
                vm.originalOrientation = null
            }
        }
    }

    // 다른 앱으로 가거나 전화가 오면 멈춘다(회전으로 인한 일시 정지는 제외).
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, ev ->
            if (ev == Lifecycle.Event.ON_PAUSE && activity?.isChangingConfigurations != true) vm.pause()
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    BackHandler(enabled = vm.step != SparringStep.SETUP) {
        if (vm.step == SparringStep.PLAY) vm.pause() else vm.backToSetup()
    }

    if (vm.loadFailed) {
        LoadFailed(onBack)
        return
    }
    when (vm.step) {
        SparringStep.SETUP -> SparringSetup(vm, onBack)
        SparringStep.PLAY -> SparringPlay(vm)
        SparringStep.FEAR_AFTER -> FearAfter(vm)
        SparringStep.RESULT -> SparringResult(vm, onBack)
    }
}

@Composable
private fun LoadFailed(onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("자료를 불러오지 못했어요", style = MaterialTheme.typography.titleLarge)
        Text("앱을 다시 설치하거나 업데이트해 주세요.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onBack) { Text("돌아가기") }
    }
}

private fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
```

- [ ] **Step 2: 시작 화면** — `SparringSetup.kt`

```kotlin
package com.unboundapex.octalink.ui.screens.sparring

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.unboundapex.octalink.data.sparring.play.Speed
import kotlin.math.roundToInt

@Composable
internal fun SparringSetup(vm: SparringViewModel, onBack: () -> Unit) {
    val s = vm.settings
    if (!vm.noticeSeen) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = { TextButton(onClick = vm::acceptNotice) { Text("알겠어요") } },
            title = { Text("시작하기 전에") },
            text = { Text("실제 스파링은 체육관 규칙과 코치님 지시가 먼저입니다.\n가상 스파링은 상대의 움직임을 보고 피하고 반격하는 감각을 미리 익히는 연습이에요.") },
        )
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "뒤로") }
            Text("가상 스파링", style = MaterialTheme.typography.headlineMedium)
        }
        Text(
            "화면 속 상대의 움직임을 보고 피하고 반격해 보세요. 상황별 반응을 게임처럼 익혀요.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SectionLabel("모드")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ModeCard("배우기", "상황마다 멈추고 셋 중 골라요", s.mode == SparringMode.LEARN, Modifier.weight(1f)) {
                vm.updateSettings(s.copy(mode = SparringMode.LEARN))
            }
            ModeCard("연습", "실시간으로 키를 눌러 반응해요", s.mode == SparringMode.PRACTICE, Modifier.weight(1f)) {
                vm.updateSettings(s.copy(mode = SparringMode.PRACTICE))
            }
        }
        SectionLabel("상대 속도")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Speed.entries.forEach { sp ->
                FilterChip(selected = s.speed == sp, onClick = { vm.updateSettings(s.copy(speed = sp)) }, label = { Text(sp.label) })
            }
        }
        if (s.mode == SparringMode.PRACTICE) {
            SectionLabel("라운드 길이")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(60_000L to "1분", 120_000L to "2분").forEach { (ms, t) ->
                    FilterChip(selected = s.roundMs == ms, onClick = { vm.updateSettings(s.copy(roundMs = ms)) }, label = { Text(t) })
                }
            }
        }
        SwitchRow("효과음", s.sound) { vm.updateSettings(s.copy(sound = it)) }
        SwitchRow("진동", s.vibration) { vm.updateSettings(s.copy(vibration = it)) }
        SectionLabel("지금 스파링이 얼마나 두려운가요?")
        FearPicker(s.fearBefore) { vm.updateSettings(s.copy(fearBefore = it)) }
        Button(onClick = { vm.start() }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text("시작", style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** 두려움 점수 0~10 — 건너뛸 수 있다. 휴대폰 안에만 저장. */
@Composable
internal fun FearPicker(value: Int?, onChange: (Int?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(if (value == null) "점수를 남기지 않아요" else "$value / 10", style = MaterialTheme.typography.titleLarge)
        Slider(
            value = (value ?: 5).toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = 0f..10f,
            steps = 9,
            enabled = value != null,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0 전혀 안 두려워요", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("10 매우 두려워요", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = value == null, onCheckedChange = { skip -> onChange(if (skip) null else 5) })
            Text("건너뛰기 · 점수는 휴대폰 안에만 저장돼요", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ModeCard(title: String, desc: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .clip(shape)
            .border(
                if (selected) 2.dp else 1.dp,
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape,
            )
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
```

- [ ] **Step 3: 플레이 화면** — `SparringPlay.kt`

```kotlin
package com.unboundapex.octalink.ui.screens.sparring

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unboundapex.octalink.data.sparring.play.LearnStage
import com.unboundapex.octalink.data.sparring.script.Choice

@Composable
internal fun SparringPlay(vm: SparringViewModel) {
    LaunchedEffect(Unit) {
        while (true) withFrameMillis { vm.onFrame() }
    }
    val ui = vm.play ?: return
    Box(Modifier.fillMaxSize().background(SpInk)) {
        OpponentCanvas(ui.pose, ui.glow, ui.glowHand, ui.effects, ui.nowMs, Modifier.fillMaxSize())
        Row(Modifier.align(Alignment.TopStart).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HudChip(ui.topLeft)
            HudChip("Ⅱ 멈춤", onClick = { vm.pause() })
        }
        HudChip(ui.topRight, Modifier.align(Alignment.TopEnd).padding(16.dp))
        if (ui.learnStage == null) PracticeLayer(ui, vm) else LearnLayer(ui, vm)
        ui.banner?.let { Banner(it, Modifier.align(Alignment.CenterStart).padding(start = 40.dp, top = 40.dp)) }
        if (ui.paused) PausedOverlay(onResume = { vm.resume() }, onQuit = vm::quit)
    }
}

@Composable
private fun BoxScope.PracticeLayer(ui: PlayUi, vm: SparringViewModel) {
    if (ui.cue.isNotEmpty()) {
        Row(
            Modifier.align(Alignment.TopCenter).padding(top = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ui.cue.forEachIndexed { i, c ->
                CueChip(c, done = i < ui.cueDone, next = i == ui.cueDone)
                if (i < ui.cue.lastIndex) Text("›", color = SpMist, fontWeight = FontWeight.Black)
            }
        }
    }
    TapPad(PadLayout.defense, ui.glowKey, { vm.press(it) }, Modifier.align(Alignment.BottomStart).padding(16.dp).size(180.dp))
    TapPad(PadLayout.attack, ui.glowKey, { vm.press(it) }, Modifier.align(Alignment.BottomEnd).padding(16.dp).size(180.dp))
}

@Composable
private fun BoxScope.LearnLayer(ui: PlayUi, vm: SparringViewModel) {
    Column(Modifier.align(Alignment.TopStart).padding(start = 24.dp, top = 64.dp).width(240.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ui.situation?.let { Text(it, color = SpTell, fontSize = 13.sp, fontWeight = FontWeight.Black) }
        if (ui.learnStage == LearnStage.CHOOSING) {
            Text("어떻게 할까요?", color = SpBone, fontSize = 24.sp, fontWeight = FontWeight.Black)
            HudChip("Ⅱ 잠깐 멈춤")
        }
    }
    if (ui.learnStage == LearnStage.INTRO) return
    Column(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ui.choices.forEachIndexed { i, c -> ChoiceButton(c, i, ui, Modifier.weight(1f)) { vm.choose(i) } }
        }
        val chosen = ui.chosen
        if (chosen != null && ui.learnStage == LearnStage.EXPLAIN) {
            val correct = ui.choices.first { it.correct }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = if (chosen.correct) SpGood else SpHurt, fontWeight = FontWeight.Black)) {
                            append(if (chosen.correct) "맞아요. " else "아쉬워요. ")
                        }
                        append(chosen.why)
                        if (!chosen.correct) append(" 정답은 '${correct.label}'이에요.")
                    },
                    color = SpBone,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { vm.nextLearn() }) { Text(if (ui.isLastScenario) "결과 보기" else "다음") }
            }
        }
    }
}

@Composable
private fun ChoiceButton(c: Choice, i: Int, ui: PlayUi, modifier: Modifier, onClick: () -> Unit) {
    val choosing = ui.learnStage == LearnStage.CHOOSING
    val reveal = ui.learnStage == LearnStage.EXPLAIN
    val border = when {
        reveal && c.correct -> SpGood
        ui.chosen == c && !c.correct -> SpHurt
        else -> Color(0xFF343745)
    }
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier
            .alpha(if (choosing || ui.chosen == c || (reveal && c.correct)) 1f else 0.45f)
            .clip(shape)
            .background(Color(0xEB1E212B))
            .border(1.5.dp, border, shape)
            .clickable(enabled = choosing, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("${i + 1}", color = SpMist, fontSize = 12.sp, fontWeight = FontWeight.Black)
        Text(c.label, color = SpBone, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Banner(f: Feedback, modifier: Modifier) {
    val color = when (f.tone) {
        Tone.GOOD -> SpGood
        Tone.BAD -> SpHurt
        Tone.NEUTRAL -> SpBone
    }
    Column(modifier) {
        f.text?.let { Text(it, color = color, fontSize = 32.sp, fontWeight = FontWeight.Black) }
        f.sub?.let { Text(it, color = SpBone, fontSize = 13.sp) }
    }
}

@Composable
private fun HudChip(text: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(50)
    Text(
        text,
        color = SpBone,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier
            .clip(shape)
            .background(Color(0xD115161B))
            .border(1.dp, SpBone.copy(alpha = 0.1f), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun CueChip(text: String, done: Boolean, next: Boolean) {
    val c = when {
        done -> SpGood
        next -> SpTell
        else -> SpBone
    }
    val shape = RoundedCornerShape(9.dp)
    Text(
        text,
        color = c,
        fontSize = 15.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier
            .clip(shape)
            .background(Color(0xEB1E212B))
            .border(1.5.dp, if (done || next) c else Color(0xFF3A3E4E), shape)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

@Composable
private fun PausedOverlay(onResume: () -> Unit, onQuit: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color(0xB30B0B0F)).pointerInput(Unit) { detectTapGestures {} },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("잠깐 멈췄어요", color = SpBone, fontSize = 22.sp, fontWeight = FontWeight.Black)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onResume) { Text("이어 하기") }
                OutlinedButton(onClick = onQuit) { Text("그만하기") }
            }
        }
    }
}
```

- [ ] **Step 4: 끝난 뒤 두려움 점수와 결과 화면** — `SparringResult.kt`

```kotlin
package com.unboundapex.octalink.ui.screens.sparring

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import java.util.Locale

@Composable
internal fun FearAfter(vm: SparringViewModel) {
    var v by remember { mutableStateOf(vm.settings.fearBefore) }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text("수고했어요!", style = MaterialTheme.typography.headlineMedium)
        Text("끝난 지금, 스파링이 얼마나 두려운가요?", style = MaterialTheme.typography.titleMedium)
        FearPicker(v) { v = it }
        Button(onClick = { vm.submitFearAfter(v) }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("결과 보기") }
    }
}

@Composable
internal fun SparringResult(vm: SparringViewModel, onBack: () -> Unit) {
    val s = vm.summary ?: return
    val titles = vm.deck.associate { it.id to it.title }
    val practice = vm.roundMode == SparringMode.PRACTICE
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(if (practice) "라운드 끝" else "배우기 끝", style = MaterialTheme.typography.headlineMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Stat("${s.successes} / ${s.tries}", "제대로 반응한 상황")
            s.avgReactionMs?.let { Stat(String.format(Locale.ROOT, "%.2f초", it / 1000f), "평균 반응 속도") }
            if (practice) Stat("${s.score}", "점수")
        }
        Text("상황별 성공률", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val weakest = s.weakestId?.takeIf { id -> s.stats.any { it.scenarioId == id && it.successRate < 1f } }
        s.stats.forEach { st -> StatBar(titles[st.scenarioId] ?: st.scenarioId, st.successRate, st.scenarioId == weakest) }
        val before = vm.settings.fearBefore
        val after = vm.fearAfter
        if (before != null && after != null) {
            Text("스파링이 얼마나 두려운가요", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("시작 전 $before → 끝난 뒤 $after (10점 만점)", style = MaterialTheme.typography.titleLarge)
        }
        if (weakest != null) {
            OutlinedButton(onClick = vm::retryWeakest, modifier = Modifier.fillMaxWidth()) { Text("가장 약한 상황만 다시 하기") }
        }
        Button(onClick = { vm.again() }, modifier = Modifier.fillMaxWidth()) { Text("한 번 더") }
        TextButton(onClick = vm::backToSetup, modifier = Modifier.fillMaxWidth()) { Text("처음으로") }
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("홈으로") }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column {
        Text(value, style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 성공률 막대 — 가장 약한 상황은 색과 글자("가장 약함") 둘 다로 알린다. */
@Composable
private fun StatBar(title: String, rate: Float, weakest: Boolean) {
    val color = if (weakest) SpTell else MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.width(150.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (weakest) Text("가장 약함", style = MaterialTheme.typography.labelMedium, color = SpTell)
        }
        Box(
            Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(rate.coerceIn(0f, 1f)).background(color))
        }
        Text("${(rate * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), color = color)
    }
}
```

- [ ] **Step 5: 경로·하단 탭·홈 카드 연결**

`PosseApp.kt` — `Route` 안 `ShadowCoach` 줄 바로 아래:

```kotlin
    data object VirtualSparring : Route("virtual_sparring", "가상 스파링", Icons.Outlined.SportsMma)
```

`PosseApp.kt` — `Scaffold(bottomBar = { Row(...) { ... } })` 의 `Row(...) { ... }` 전체를 조건으로 감싼다(가상 스파링은 가로 게임 화면이라 하단 탭을 숨긴다):

```kotlin
        bottomBar = {
            if (currentRoute != Route.VirtualSparring.path) {
                Row(
                    // … 기존 Row 내용 그대로 …
                )
            }
        },
```

`PosseApp.kt` — `HomeScreen(` 호출 인자에 `onOpenShadowCoach = …` 다음 줄로:

```kotlin
                    onOpenVirtualSparring = { navController.navigate(Route.VirtualSparring.path) },
```

`PosseApp.kt` — `composable(Route.ShadowCoach.path) { … }` 블록 바로 아래:

```kotlin
            composable(Route.VirtualSparring.path) {
                com.unboundapex.octalink.ui.screens.sparring.VirtualSparringScreen(onBack = { navController.popBackStack() })
            }
```

`HomeScreen.kt` — 인자 목록의 `onOpenShadowCoach: () -> Unit = {},` 다음 줄:

```kotlin
    onOpenVirtualSparring: () -> Unit = {},
```

`HomeScreen.kt` — `item { ShadowCoachCard(onClick = onOpenShadowCoach) }` 다음 줄:

```kotlin
            // 가상 스파링 — 화면 속 상대에 엄지 키로 반응(온디바이스, 비용 없음). 비공개 테스트 동안 전 회원 무료.
            item { VirtualSparringCard(onClick = onOpenVirtualSparring) }
```

`HomeScreen.kt` — `private fun ShadowCoachCard(…)` 함수 바로 아래:

```kotlin
@Composable
private fun VirtualSparringCard(onClick: () -> Unit) {
    PosseCard(modifier = Modifier.clickable { onClick() }) {
        Text(
            "🎯 가상 스파링",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "화면 속 상대의 움직임을 보고 피하고 반격하며, 상황별 반응을 게임처럼 익혀요.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
```

- [ ] **Step 6: 전체 컴파일과 시험**

Run: `./gradlew :app:compileDebugKotlin`
Expected: `BUILD SUCCESSFUL`(쓰지 않는 import 경고는 정리).

Run: `./gradlew :app:testDebugUnitTest`
Expected: `BUILD SUCCESSFUL` — 기존 시험과 가상 스파링 시험 모두 통과.

- [ ] **Step 7: 커밋**

```bash
git add app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/VirtualSparringScreen.kt app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/SparringSetup.kt app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/SparringPlay.kt app/src/main/java/com/unboundapex/octalink/ui/screens/sparring/SparringResult.kt app/src/main/java/com/unboundapex/octalink/navigation/PosseApp.kt app/src/main/java/com/unboundapex/octalink/ui/screens/home/HomeScreen.kt
git commit -m "가상 스파링: 시작·플레이·결과 화면, 홈 카드, 플레이 중 가로 고정·하단 탭 숨김

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
```

---

### Task 15: 폰 설치와 직접 확인

**Files:**
- Modify: `docs/superpowers/specs/2026-12-21-virtual-sparring-design.md` (맨 위 `상태:` 줄)

- [ ] **Step 1: 폰에 설치**

연결된 폰(Galaxy A34, 시리얼 `RFCW41APZ1X`)에는 릴리스 서명 앱이 깔려 있으므로, 이 저장소에서 늘 하던 대로 릴리스 빌드를 덮어 설치한다(판 번호는 올리지 않는다 — Play 배포는 코치 감수 뒤 따로). 설치가 거부되면 **앱을 지우지 말고**(체육관 로그인·데이터가 사라진다) 오류를 사용자에게 보여 준다.

Run: `./gradlew :app:assembleRelease && adb -s RFCW41APZ1X install -r app/build/outputs/apk/release/app-release.apk`
Expected: 마지막 줄 `Success`.

- [ ] **Step 2: 직접 확인 목록** (모두 폰에서, 결과를 표로 사용자에게 보고)

1. 홈의 "AI 쉐도우 코치" 카드 아래 "🎯 가상 스파링" 카드가 보이고 누르면 시작 화면이 열린다. 처음 한 번 "시작하기 전에" 안내가 뜬다.
2. 배우기 · 느리게 시작 → 가로로 바뀌고 하단 탭·상태 표시줄이 사라진다. 상대가 잽 예비 동작에서 멈추고 보기 3개가 뜬다.
3. 정답을 고르면 "휙"·불꽃·"팍"·진동, 오답이면 화면 흔들림·붉은 가장자리·"퍽"·강한 진동, 해설과 "다음". 8개를 마치면 끝난 뒤 두려움 점수 → 결과(세로로 돌아옴).
4. 연습 · 보통 · 1분 → 키 패드 두 개, 정답 키가 노랗게 빛난다. 같은 상황 3번 성공 뒤 지시가 사라진다. 일부러 늦게·반대로·미리 눌러 늦었어요/틀렸어요/빨라요가 각각 나온다.
5. 연습 중 홈 버튼 → 돌아오면 "잠깐 멈췄어요". 이어 하기 후 남은 시간이 그대로다. 폰을 돌려도 멈추지 않는다.
6. 시작 화면에서 효과음·진동을 끄면 실제로 꺼진다. 개발자 옵션의 "애니메이터 길이 배율 0"이면 흔들림·번쩍임 없이 글자만.
7. 결과의 "가장 약한 상황만 다시 하기"가 그 상황만으로 연습을 시작한다. 앱을 껐다 켜도 설정(소리·진동)이 남아 있다.
8. 판정 시간이 너무 빡빡하거나 느슨하면 `JudgeTiming` 값만 조정 기록(바로 고치지 말고 사용자와 정한다).

- [ ] **Step 3: 설계 문서 상태 갱신과 커밋**

`docs/superpowers/specs/2026-12-21-virtual-sparring-design.md` 의 `- 상태:` 줄을 다음으로 바꾼다:

```markdown
- 상태: 1단계 구현·폰 확인 완료(2026-MM-DD) → 코치님 상황 감수 → 비공개 테스트 배포
```

(`MM-DD` 는 확인한 날짜로 채운다.)

```bash
git add docs/superpowers/specs/2026-12-21-virtual-sparring-design.md
git commit -m "가상 스파링 1단계 폰 확인 완료 — 설계 문서 상태 갱신

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>"
git push origin main
```
