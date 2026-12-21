package com.unboundapex.octalink.ui.screens.sparring

import com.unboundapex.octalink.data.sparring.motion.Vec3

/** 상대를 화면에 원근 투영하는 카메라 — 나는 상대에게서 [distanceM] 떨어져 눈높이 [eyeM] 에서 본다. */
data class SparringCamera(
    val focalPx: Float,
    val cx: Float,
    val cy: Float,
    val distanceM: Float = 2.6f,
    val eyeM: Float = 1.45f,
) {
    data class P(val x: Float, val y: Float, val scale: Float)

    fun project(v: Vec3): P {
        val s = focalPx / (distanceM - v.z).coerceAtLeast(0.3f)
        return P(cx + v.x * s, cy + (eyeM - v.y) * s, s)
    }

    companion object {
        /** 화면 크기에 맞춘 기본 카메라(초안 mockup.html 과 같은 비율). */
        fun forSize(w: Float, h: Float) = SparringCamera(focalPx = h * 0.92f, cx = w * 0.5f, cy = h * 0.36f)
    }
}
