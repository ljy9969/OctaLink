package com.unboundapex.octalink.data.repo

import com.unboundapex.octalink.data.schema.SkillScoreDoc
import com.unboundapex.octalink.data.schema.SkillScoreStatus

/**
 * 회원별로 읽은 스킬 점수를 관장 검토 큐 하나로 합친다 — PROPOSED 만, 평가일 오래된 것부터.
 *
 * 예전엔 `collectionGroup("skillScores")` 로 전 체육관 PROPOSED 를 한꺼번에 읽었는데,
 * 다른 체육관 회원 점수까지 읽히는 구멍이라 2026-12-23 내 체육관 회원별 경로 읽기로 바꿨다.
 */
internal fun mergePendingScores(perMember: List<List<SkillScoreDoc>>): List<SkillScoreDoc> =
    perMember.flatten()
        .filter { it.status == SkillScoreStatus.PROPOSED }
        .sortedBy { it.evaluatedAt }
