package com.unboundapex.octalink.data.sparring.motion

import android.content.res.AssetManager

/** 이름으로 동작 찾기. 깨진 파일은 빼고 [errors] 에 "파일 이름: 이유" 로 남긴다. */
class MotionLibrary(clips: List<MotionClip>, val errors: List<String> = emptyList()) {
    private val byId = clips.associateBy { it.id }

    operator fun get(id: String): MotionClip? = byId[id]

    val ids: Set<String> get() = byId.keys

    companion object {
        /** [files] = (파일 이름, 내용) 목록. */
        fun fromTexts(files: List<Pair<String, String>>): MotionLibrary {
            val ok = mutableListOf<MotionClip>()
            val bad = mutableListOf<String>()
            for ((name, text) in files) {
                runCatching { MotionJson.parse(text) }
                    .onSuccess { ok += it }
                    .onFailure { bad += "$name: ${it.message}" }
            }
            return MotionLibrary(ok, bad)
        }

        /** 앱 assets/sparring/motions 에서 읽는다. */
        fun fromAssets(assets: AssetManager): MotionLibrary {
            val dir = "sparring/motions"
            val names = assets.list(dir).orEmpty().filter { it.endsWith(".json") }.sorted()
            return fromTexts(names.map { n -> n to assets.open("$dir/$n").bufferedReader().use { it.readText() } })
        }
    }
}
