package com.unboundapex.octalink.data.repo.firestore

import com.google.firebase.Firebase
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import com.unboundapex.octalink.data.Belt
import com.unboundapex.octalink.data.repo.PostCommentRepository
import com.unboundapex.octalink.data.schema.Collections
import com.unboundapex.octalink.data.schema.PostCommentDoc
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Firestore 기반 [PostCommentRepository].
 *
 * 경로: `posts/{postId}/postComments/{commentId}` 서브컬렉션.
 * 댓글 수도 글 단위 listener — collectionGroup 은 쓰지 않는다(규칙에서 닫힘).
 */
class FirestorePostCommentRepository : PostCommentRepository {
    private val db = Firebase.firestore
    private fun commentsCol(postId: String) =
        db.collection(Collections.POSTS).document(postId).collection(Collections.POST_COMMENTS)

    override fun observeForPost(postId: String): Flow<List<PostCommentDoc>> = callbackFlow {
        val sub = commentsCol(postId)
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    android.util.Log.e("OctaLink.PostComments", "observeForPost error postId=$postId", err)
                    close()
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { it.toPostCommentDoc() }.orEmpty()
                trySend(list)
            }
        awaitClose { sub.remove() }
    }

    override fun observeCommentCount(postId: String): Flow<Int> = callbackFlow {
        // 펼친 댓글 목록(observeForPost)과 같은 경로라 SDK 캐시를 함께 쓴다.
        val sub = commentsCol(postId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    android.util.Log.e("OctaLink.PostComments", "observeCommentCount error postId=$postId", err)
                    close()
                    return@addSnapshotListener
                }
                trySend(snap?.size() ?: 0)
            }
        awaitClose { sub.remove() }
    }

    override suspend fun create(
        postId: String,
        authorId: String,
        authorName: String,
        authorBelt: Belt,
        body: String,
    ): PostCommentDoc {
        val ref = commentsCol(postId).document()
        val data = mapOf(
            "id" to ref.id,
            "postId" to postId,
            "authorId" to authorId,
            "authorName" to authorName,
            "authorBelt" to authorBelt.name,
            "body" to body,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        ref.set(data).await()
        val snap = ref.get().await()
        return snap.toPostCommentDoc()
            ?: error("create 후 posts/$postId/comments/${ref.id} 조회 실패")
    }

    override suspend fun update(postId: String, commentId: String, body: String) {
        commentsCol(postId).document(commentId).update(
            mapOf(
                "body" to body,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    override suspend fun toggleLike(postId: String, commentId: String, memberId: String) {
        val ref = commentsCol(postId).document(commentId)
        val snap = ref.get().await()
        val current = (snap.get("likedBy") as? List<*>)?.filterIsInstance<String>().orEmpty()
        val update = if (memberId in current) {
            mapOf("likedBy" to FieldValue.arrayRemove(memberId))
        } else {
            mapOf("likedBy" to FieldValue.arrayUnion(memberId))
        }
        ref.update(update).await()
    }

    override suspend fun delete(postId: String, commentId: String) {
        commentsCol(postId).document(commentId).delete().await()
    }
}
