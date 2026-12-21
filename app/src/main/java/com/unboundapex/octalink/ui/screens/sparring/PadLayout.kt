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
