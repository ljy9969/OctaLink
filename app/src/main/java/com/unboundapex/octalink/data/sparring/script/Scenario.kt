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
