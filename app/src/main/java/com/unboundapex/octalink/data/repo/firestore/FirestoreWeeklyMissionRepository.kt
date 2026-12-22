package com.unboundapex.octalink.data.repo.firestore

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.firestore
import com.unboundapex.octalink.data.SessionGym
import com.unboundapex.octalink.data.repo.WeeklyMissionRepository
import com.unboundapex.octalink.data.schema.Collections
import com.unboundapex.octalink.data.schema.WeeklyMissionDoc
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.Instant

/**
 * Firestore 기반 [WeeklyMissionRepository].
 * 경로: `gyms/{gymId}/settings/weeklyMission` — 체육관마다 doc 하나.
 *
 * 미설정 상태(doc 없음)·체육관 없는 회원도 정상 — observe 가 null 방출 → UI placeholder.
 */
class FirestoreWeeklyMissionRepository : WeeklyMissionRepository {
    private val db = Firebase.firestore

    /**
     * 체육관별 주간 미션 doc 참조 `gyms/{gymId}/settings/weeklyMission` — 호출 시점의 [SessionGym.gymId].
     * gymId 가 비어 있으면(체육관 없이 가입한 회원) null. 예전에는 옛 전역 경로 `gymSettings/weeklyMission`
     * 으로 넘어갔는데, 그 자료가 팀파시 강남점 미션이라 체육관 없는 회원에게 남의 체육관 미션이 보였다.
     * 기존 회원은 2026-08 에 gymId 를 모두 채웠으므로 전역 경로는 더 쓰지 않는다.
     */
    private fun ref() = SessionGym.gymId?.takeIf { it.isNotBlank() }?.let { gid ->
        db.collection(Collections.GYMS).document(gid)
            .collection(Collections.GYM_SETTINGS_SUB)
            .document(Collections.WEEKLY_MISSION_DOC_ID)
    }

    override fun observe(): Flow<WeeklyMissionDoc?> = callbackFlow {
        val ref = ref()
        if (ref == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        val sub = ref.addSnapshotListener { snap, err ->
            if (err != null) {
                android.util.Log.e("OctaLink.WeeklyMission", "observe error", err)
                close()
                return@addSnapshotListener
            }
            trySend(snap?.toWeeklyMissionDoc())
        }
        awaitClose { sub.remove() }
    }

    override suspend fun update(text: String, byMemberName: String) {
        val data = mapOf(
            "text" to text,
            "updatedAt" to FieldValue.serverTimestamp(),
            "updatedByName" to byMemberName,
        )
        // upsert. 첫 호출 시 doc 생성, 이후 호출은 동일 doc 갱신.
        val ref = ref() ?: error("소속 체육관이 없어 주간 미션을 저장할 수 없어요")
        ref.set(data).await()
    }
}

private fun DocumentSnapshot.toWeeklyMissionDoc(): WeeklyMissionDoc? {
    if (!exists()) return null
    val text = getString("text") ?: return null
    val ts = get("updatedAt") as? Timestamp
    return WeeklyMissionDoc(
        text = text,
        updatedAt = ts?.let { Instant.ofEpochSecond(it.seconds, it.nanoseconds.toLong()) }
            ?: Instant.EPOCH,
        updatedByName = getString("updatedByName").orEmpty(),
    )
}
