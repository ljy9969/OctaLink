package com.unboundapex.octalink.data.repo.firestore

import com.google.firebase.Firebase
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import com.unboundapex.octalink.data.SkillSet
import com.unboundapex.octalink.data.repo.SkillScoreRepository
import com.unboundapex.octalink.data.repo.mergePendingScores
import com.unboundapex.octalink.data.schema.Collections
import com.unboundapex.octalink.data.schema.SkillScoreDoc
import com.unboundapex.octalink.data.schema.SkillScoreStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await

/**
 * Firestore 기반 [SkillScoreRepository].
 *
 * 경로: `members/{memberId}/skillScores/{scoreId}` — Firestore 자동 doc ID.
 * 관장 리뷰 큐는 내 체육관 회원마다 `members/{id}/skillScores` 의 PROPOSED 를 듣고 합친다
 * ([observePendingFor]). collectionGroup 은 쓰지 않는다 — 규칙에서 닫힘 (2026-12-23).
 */
class FirestoreSkillScoreRepository : SkillScoreRepository {
    private val db = Firebase.firestore
    private val membersCol = db.collection(Collections.MEMBERS)

    private fun memberScores(memberId: String) =
        membersCol.document(memberId).collection(Collections.SKILL_SCORES)

    /**
     * 6축 점수 저장 정밀도 — 슬라이더 raw float (예: 0.5086712837219238) 을 0.01 단위로 양자화.
     * UI 의 `(value * 100).roundToInt()` 표시(0~100 정수) 와 1:1 매칭.
     *
     * round (not floor) 인 이유: Float 0.7f → Double 0.69999998807... → ×100 = 69.9999... 인데
     * floor 쓰면 69 로 떨어져 0.69 가 저장됨 (슬라이더 "70" 위치 → DB 에 0.69 라는 실명 버그).
     * round 면 70.0 로 올라가 0.7 저장 → UI 의 roundToInt 표시(70) 와 정확히 일치.
     */
    private fun Float.toFirestoreScore(): Double =
        kotlin.math.round(this.toDouble() * 100) / 100

    override fun observeByMember(memberId: String): Flow<List<SkillScoreDoc>> = callbackFlow {
        val sub = memberScores(memberId)
            .orderBy("evaluatedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    android.util.Log.e("OctaLink.SkillScore", "observeByMember error: $memberId", err)
                    close()
                    return@addSnapshotListener
                }
                trySend(snap?.documents?.mapNotNull { it.toSkillScoreDoc() }.orEmpty())
            }
        awaitClose { sub.remove() }
    }

    /** APPROVED + evaluatedAt DESC 의 첫 doc 이 곧 canonical. 단순 최신 우선. */
    override fun observeCanonicalApproved(memberId: String): Flow<SkillScoreDoc?> = callbackFlow {
        val sub = memberScores(memberId)
            .whereEqualTo("status", SkillScoreStatus.APPROVED.name)
            .orderBy("evaluatedAt", Query.Direction.DESCENDING)
            .limit(1)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    android.util.Log.e("OctaLink.SkillScore", "observeCanonicalApproved error: $memberId", err)
                    close()
                    return@addSnapshotListener
                }
                trySend(snap?.documents?.firstOrNull()?.toSkillScoreDoc())
            }
        awaitClose { sub.remove() }
    }

    override suspend fun getCanonicalApproved(memberId: String): SkillScoreDoc? {
        val snap = memberScores(memberId)
            .whereEqualTo("status", SkillScoreStatus.APPROVED.name)
            .orderBy("evaluatedAt", Query.Direction.DESCENDING)
            .limit(1)
            .get()
            .await()
        return snap.documents.firstOrNull()?.toSkillScoreDoc()
    }

    override fun observePendingFor(memberIds: Collection<String>): Flow<List<SkillScoreDoc>> {
        val ids = memberIds.distinct()
        if (ids.isEmpty()) return flowOf(emptyList())
        return combine(ids.map { pendingOf(it) }) { lists -> mergePendingScores(lists.toList()) }
    }

    /**
     * 한 회원의 PROPOSED 점수. 정렬은 [mergePendingScores] 가 하므로 status 단일 조건만
     * (자동 단일 필드 색인). 오류 때도 빈 목록을 한 번 보내야 combine 이 멈추지 않는다.
     */
    private fun pendingOf(memberId: String): Flow<List<SkillScoreDoc>> = callbackFlow {
        val sub = memberScores(memberId)
            .whereEqualTo("status", SkillScoreStatus.PROPOSED.name)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    android.util.Log.e("OctaLink.SkillScore", "pendingOf error", err)
                    trySend(emptyList())
                    close()
                    return@addSnapshotListener
                }
                trySend(snap?.documents?.mapNotNull { it.toSkillScoreDoc() }.orEmpty())
            }
        awaitClose { sub.remove() }
    }

    override suspend fun propose(
        memberId: String,
        byUserId: String,
        skills: SkillSet,
    ): SkillScoreDoc {
        val ref = memberScores(memberId).document()
        val data = mapOf(
            "id" to ref.id,
            "memberId" to memberId,
            "byUserId" to byUserId,
            "striking" to skills.striking.toFirestoreScore(),
            "grappling" to skills.grappling.toFirestoreScore(),
            "stamina" to skills.stamina.toFirestoreScore(),
            "technique" to skills.technique.toFirestoreScore(),
            "mental" to skills.mental.toFirestoreScore(),
            "speed" to skills.speed.toFirestoreScore(),
            "evaluatedAt" to FieldValue.serverTimestamp(),
            "status" to SkillScoreStatus.PROPOSED.name,
            "reviewedByMasterId" to null,
            "reviewedAt" to null,
        )
        ref.set(data).await()
        val snap = ref.get().await()
        return snap.toSkillScoreDoc()
            ?: error("propose 후 members/$memberId/skillScores/${ref.id} 조회 실패")
    }

    override suspend fun directApprove(
        memberId: String,
        byUserId: String,
        skills: SkillSet,
    ): SkillScoreDoc {
        val ref = memberScores(memberId).document()
        // evaluatedAt == reviewedAt (단일 트랜잭션 시점). Firestore 서버 timestamp.
        val data = mapOf(
            "id" to ref.id,
            "memberId" to memberId,
            "byUserId" to byUserId,
            "striking" to skills.striking.toFirestoreScore(),
            "grappling" to skills.grappling.toFirestoreScore(),
            "stamina" to skills.stamina.toFirestoreScore(),
            "technique" to skills.technique.toFirestoreScore(),
            "mental" to skills.mental.toFirestoreScore(),
            "speed" to skills.speed.toFirestoreScore(),
            "evaluatedAt" to FieldValue.serverTimestamp(),
            "status" to SkillScoreStatus.APPROVED.name,
            "reviewedByMasterId" to byUserId,
            "reviewedAt" to FieldValue.serverTimestamp(),
        )
        ref.set(data).await()
        val snap = ref.get().await()
        return snap.toSkillScoreDoc()
            ?: error("directApprove 후 members/$memberId/skillScores/${ref.id} 조회 실패")
    }

    override suspend fun setStatus(
        memberId: String,
        scoreId: String,
        reviewedByMasterId: String,
        newStatus: SkillScoreStatus,
    ) {
        require(newStatus != SkillScoreStatus.PROPOSED) {
            "setStatus 는 APPROVED/REJECTED 로의 전이만 허용"
        }
        memberScores(memberId).document(scoreId).update(
            mapOf(
                "status" to newStatus.name,
                "reviewedByMasterId" to reviewedByMasterId,
                "reviewedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    override suspend fun delete(memberId: String, scoreId: String) {
        memberScores(memberId).document(scoreId).delete().await()
    }

    override suspend fun rejectAllPending(memberId: String, byMasterId: String) {
        val pending = memberScores(memberId)
            .whereEqualTo("status", SkillScoreStatus.PROPOSED.name)
            .get()
            .await()
        if (pending.isEmpty) return
        val batch = db.batch()
        val updates = mapOf(
            "status" to SkillScoreStatus.REJECTED.name,
            "reviewedByMasterId" to byMasterId,
            "reviewedAt" to FieldValue.serverTimestamp(),
        )
        pending.documents.forEach { batch.update(it.reference, updates) }
        batch.commit().await()
    }
}
