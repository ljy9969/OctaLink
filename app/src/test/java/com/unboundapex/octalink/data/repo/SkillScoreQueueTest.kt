package com.unboundapex.octalink.data.repo

import com.unboundapex.octalink.data.repo.inmemory.InMemorySkillScoreRepository
import com.unboundapex.octalink.data.schema.SkillScoreDoc
import com.unboundapex.octalink.data.schema.SkillScoreStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

/** 관장 스킬 점수 검토 큐 — 내 체육관 회원별로 읽어 합친다(2026-12-23). */
class SkillScoreQueueTest {
    private fun score(id: String, member: String, at: Long, status: SkillScoreStatus = SkillScoreStatus.PROPOSED) =
        SkillScoreDoc(
            id = id, memberId = member, byUserId = "coach",
            striking = 0.5f, grappling = 0.5f, stamina = 0.5f,
            technique = 0.5f, mental = 0.5f, speed = 0.5f,
            evaluatedAt = Instant.ofEpochSecond(at), status = status,
        )

    @Test
    fun mergesMembers_oldestFirst_onlyProposed() {
        val merged = mergePendingScores(
            listOf(
                listOf(score("a2", "a", 30), score("a1", "a", 10, SkillScoreStatus.APPROVED)),
                listOf(score("b1", "b", 20)),
                emptyList(),
            ),
        )
        assertEquals(listOf("b1", "a2"), merged.map { it.id })
    }

    @Test
    fun inMemory_readsOnlyGivenMembers() = runBlocking {
        val repo = InMemorySkillScoreRepository(
            seed = listOf(score("mine", "a", 10), score("other-gym", "x", 5)),
        )
        assertEquals(listOf("mine"), repo.observePendingFor(listOf("a")).first().map { it.id })
        assertEquals(emptyList<String>(), repo.observePendingFor(emptyList()).first().map { it.id })
    }
}
