package com.unboundapex.octalink.ui.screens.routine

/**
 * 체육관 점수 없는 회원의 루틴 화면 그래프 값.
 * 지금 화면에서 고른 값이 있으면 그것을, 없으면(루틴을 받은 뒤 화면에 다시 들어온 경우)
 * 이번 주 루틴 doc 에 저장된 자가 점수를 쓴다. 고르지 않은 축은 맵에 없다(그래프에선 0).
 */
internal fun selfRatedChartValues(
    local: Map<String, Float>,
    saved: Map<String, Float>?,
): Map<String, Float> = local.ifEmpty { saved.orEmpty() }
