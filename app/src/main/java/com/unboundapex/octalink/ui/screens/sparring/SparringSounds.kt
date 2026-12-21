package com.unboundapex.octalink.ui.screens.sparring

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.unboundapex.octalink.R

/** 짧은 효과음 — 미디어 음량을 따른다. 재생 속도(rate)로 높낮이를 바꾼다. */
class SparringSounds(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val ids: Map<Sfx, Int> = mapOf(
        Sfx.HURT to R.raw.sparring_hurt,
        Sfx.WHOOSH to R.raw.sparring_whoosh,
        Sfx.HIT to R.raw.sparring_hit,
        Sfx.BLOCK to R.raw.sparring_block,
        Sfx.TICK to R.raw.sparring_tick,
        Sfx.BELL to R.raw.sparring_bell,
    ).mapValues { (_, res) -> pool.load(context, res, 1) }

    fun play(s: Sfx, rate: Float = 1f) {
        ids[s]?.let { pool.play(it, 1f, 1f, 1, 0, rate.coerceIn(0.5f, 2f)) }
    }

    fun release() = pool.release()
}
