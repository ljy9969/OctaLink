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
