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

/**
 * Firestore 기반 [CurriculumRepository].
 * 경로 `gyms/{gymId}/settings/curriculum` — 호출 시점의 [SessionGym.gymId] (주간 미션과 같은 방식).
 */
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
