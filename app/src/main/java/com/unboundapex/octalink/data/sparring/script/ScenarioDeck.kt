package com.unboundapex.octalink.data.sparring.script

import com.unboundapex.octalink.data.sparring.script.Action.CROSS
import com.unboundapex.octalink.data.sparring.script.Action.DUCK_RIGHT
import com.unboundapex.octalink.data.sparring.script.Action.GUARD
import com.unboundapex.octalink.data.sparring.script.Action.HOOK
import com.unboundapex.octalink.data.sparring.script.Action.JAB
import com.unboundapex.octalink.data.sparring.script.Action.SLIP_LEFT
import com.unboundapex.octalink.data.sparring.script.Action.SLIP_RIGHT

/**
 * 첫 상황 8개 — 코치 감수 없이 공개했다(2026-12-22 사장님 결정). 정답·더킹 방향에 이의가 들어오면 여기서 고친다.
 * 오답 보기에는 실제로 흔한 실수를 쓴다(첫 스파링 체크리스트의 "등 돌리지 않기" 등).
 */
object ScenarioDeck {
    val all: List<Scenario> = listOf(
        Scenario(
            "jab_slip_cross", "잽 → 슬립·투", "상대가 잽을 내요", ScenarioKind.ATTACK, "jab",
            listOf(SLIP_RIGHT), listOf(CROSS),
            listOf(
                Choice("→ 슬립하고 투", true, "바깥쪽으로 빠지면 상대 왼손이 어깨 위로 지나가고, 비어 있는 얼굴에 투가 들어가요."),
                Choice("눈 감고 등 돌리기", false, "등을 돌리면 더 위험해요. 가드를 올리고 상대를 보면서 피해야 해요."),
                Choice("제자리에서 같이 잽", false, "피하지 않고 같이 내면 상대 잽을 그대로 맞아요. 먼저 머리를 빼야 해요."),
            ),
        ),
        Scenario(
            "onetwo_guard_return", "원투 → 가드·원투", "상대가 원투를 내요", ScenarioKind.ATTACK, "onetwo",
            listOf(GUARD, GUARD), listOf(JAB, CROSS),
            listOf(
                Choice("가드로 두 번 막고 원투", true, "두 주먹을 가드로 받고 바로 원투로 돌려주면, 상대가 손을 거두는 순간이 빈틈이 돼요."),
                Choice("뒤돌아 물러나기", false, "등을 보이면 다음 주먹을 볼 수 없어요. 막고 바로 돌려줘야 해요."),
                Choice("손을 내리고 고개 숙이기", false, "손을 내리면 두 번째 주먹이 그대로 들어와요. 가드는 얼굴 앞에 둬요."),
            ),
        ),
        Scenario(
            "hook_duck_hook", "왼훅 → 더킹·훅", "상대가 왼훅을 내요", ScenarioKind.ATTACK, "lead_hook",
            listOf(DUCK_RIGHT), listOf(HOOK),
            listOf(
                Choice("↘ 더킹하고 훅", true, "무릎을 굽혀 훅 아래로 빠지면 주먹이 머리 위로 지나가고, 일어서며 훅을 돌려줄 수 있어요."),
                Choice("옆으로 슬립", false, "훅은 옆에서 휘어 들어와서, 옆으로 머리만 빼면 따라와 맞기 쉬워요. 아래로 빠지는 게 안전해요."),
                Choice("뒤로 젖히며 버티기", false, "몸을 뒤로 젖히면 중심이 무너지고 다음 주먹을 못 봐요."),
            ),
        ),
        Scenario(
            "cross_slip_hook", "투 → 슬립·훅", "상대가 오른손 스트레이트를 내요", ScenarioKind.ATTACK, "cross",
            listOf(SLIP_LEFT), listOf(HOOK),
            listOf(
                Choice("← 슬립하고 훅", true, "왼쪽으로 빠지면 상대 오른손이 바깥으로 흘러가고, 열린 옆얼굴에 훅이 들어가요."),
                Choice("눈 감고 버티기", false, "눈을 감으면 피할 수도 막을 수도 없어요. 끝까지 상대를 봐요."),
                Choice("→ 슬립하고 투", false, "안쪽으로 빠지면 상대 왼손이 바로 따라올 수 있어요. 처음엔 바깥쪽으로 빠지는 걸 익혀요."),
            ),
        ),
        Scenario(
            "opening_onetwo", "빈틈 → 원투", "상대 가드가 내려가요", ScenarioKind.OPENING, "guard_drop",
            emptyList(), listOf(JAB, CROSS),
            listOf(
                Choice("바로 원투", true, "가드가 내려간 순간이 기회예요. 가장 빠른 원투로 바로 들어가요."),
                Choice("가드 올리고 기다리기", false, "기다리면 상대가 가드를 다시 올려요. 빈틈은 짧아요."),
                Choice("크게 훅 한 방", false, "크게 휘두르면 늦어서 상대가 다시 막아요. 빈틈엔 곧고 빠른 주먹이 먼저예요."),
            ),
        ),
        Scenario(
            "uppercut_guard", "어퍼 → 가드", "상대가 어퍼를 내요", ScenarioKind.ATTACK, "uppercut",
            listOf(GUARD), emptyList(),
            listOf(
                Choice("가드로 막기", true, "어퍼는 아래에서 올라와요. 팔꿈치를 붙이고 가드를 단단히 하면 막을 수 있어요."),
                Choice("↘ 더킹", false, "아래에서 올라오는 주먹이라, 고개를 숙이면 오히려 얼굴이 주먹 쪽으로 가요."),
                Choice("고개 들고 뒤로 젖히기", false, "턱을 들면 더 위험해요. 턱은 당기고 가드는 올려요."),
            ),
        ),
        Scenario(
            "jab_feint_hold", "잽 속임 → 참기", "상대가 잽을 내려는 것 같아요", ScenarioKind.FEINT, "jab_feint",
            emptyList(), emptyList(),
            listOf(
                Choice("가드 유지하고 지켜보기", true, "앞손만 툭 나오고 어깨·머리는 그대로면 속임이에요. 움찔하지 말고 가드를 지킨 채 끝까지 봐요."),
                Choice("→ 슬립", false, "주먹이 안 나왔는데 먼저 움직이면, 상대는 내가 움직인 쪽으로 진짜 주먹을 넣어요."),
                Choice("눈 감기", false, "눈을 감으면 진짜 공격이 와도 못 봐요."),
            ),
        ),
        Scenario(
            "onetwo_slip_slip_hook", "원투 → 슬립·슬립·훅", "상대가 원투를 내요", ScenarioKind.ATTACK, "onetwo",
            listOf(SLIP_RIGHT, SLIP_LEFT), listOf(HOOK),
            listOf(
                Choice("→ 슬립, ← 슬립하고 훅", true, "잽은 바깥으로, 투는 반대쪽으로 빠지면 두 주먹이 모두 지나가고 훅을 돌려줄 수 있어요."),
                Choice("같은 쪽으로 두 번 슬립", false, "같은 쪽으로 두 번 빠지면 두 번째 주먹이 그쪽으로 따라와요."),
                Choice("뒤로 크게 물러나기만", false, "물러나기만 하면 상대가 계속 밀고 들어와요. 피하면서 돌려줄 기회를 봐요."),
            ),
        ),
    )
}
