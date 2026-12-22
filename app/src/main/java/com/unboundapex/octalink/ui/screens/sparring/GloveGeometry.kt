package com.unboundapex.octalink.ui.screens.sparring

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * 화면에 그릴 글러브 하나의 방향.
 * @param angleDeg 모양의 기본 아래(0, 1) 방향 = 손목(커프)을 팔꿈치 쪽으로 돌리는 각도(화면 시계 방향 +).
 * @param thumbSign 모양의 +x 쪽에 그린 엄지가 몸 가운데를 보도록 곱할 부호(1 또는 -1).
 * @param cuff 손목 길이 배율 — 팔이 나를 향할수록(화면에서 아래팔이 짧아질수록) 짧게, 0.25~1.
 */
internal data class GlovePose(val angleDeg: Float, val thumbSign: Float, val cuff: Float)

/**
 * @param glove 장갑 화면 위치, @param elbow 같은 팔 팔꿈치 화면 위치, @param center 몸 가운데(목) 화면 위치,
 * @param forearmPx 아래팔이 화면과 나란할 때의 길이(픽셀) — 이것과 화면상 길이의 비로 손목을 줄인다.
 */
internal fun glovePose(glove: Offset, elbow: Offset, center: Offset, forearmPx: Float): GlovePose {
    val d = elbow - glove
    val len = d.getDistance()
    val angleRad = if (len < 1e-3f) 0.0 else atan2(d.y.toDouble(), d.x.toDouble()) - PI / 2
    // 모양의 +x 축이 화면에서 가리키는 방향
    val xAxis = Offset(cos(angleRad).toFloat(), sin(angleRad).toFloat())
    val toCenter = center - glove
    val thumbSign = if (xAxis.x * toCenter.x + xAxis.y * toCenter.y >= 0f) 1f else -1f
    val cuff = if (forearmPx <= 0f) 1f else (len / forearmPx).coerceIn(0.25f, 1f)
    return GlovePose(Math.toDegrees(angleRad).toFloat(), thumbSign, cuff)
}
