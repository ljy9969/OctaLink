package com.unboundapex.octalink.ui.screens.sparring

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** 진동 — 진동이 없는 기기는 조용히 건너뛴다. */
class SparringHaptics(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    fun play(h: Haptic) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        val effect = when (h) {
            Haptic.HURT -> VibrationEffect.createOneShot(60, 255)
            Haptic.DODGE -> VibrationEffect.createOneShot(12, 80)
            Haptic.HIT -> VibrationEffect.createOneShot(25, 200)
            Haptic.PERFECT -> VibrationEffect.createWaveform(longArrayOf(0, 25, 60, 25), intArrayOf(0, 220, 0, 220), -1)
            Haptic.ROUND_END -> VibrationEffect.createOneShot(300, 160)
        }
        v.vibrate(effect)
    }
}
