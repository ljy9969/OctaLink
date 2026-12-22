package com.unboundapex.octalink.data.sparring.motion

import org.json.JSONArray
import org.json.JSONObject

/** 좌표 파일(assets/sparring/motions 안의 .json 파일) 읽기 — 형식은 설계 문서 3장. */
object MotionJson {
    fun parse(text: String): MotionClip {
        val o = JSONObject(text)
        val id = o.getString("id")
        val names = o.getJSONArray("joints").let { a -> List(a.length()) { a.getString(it) } }
        require(names == Joint.entries.map { it.key }) { "$id: 관절 이름·순서가 다릅니다: $names" }
        val keysArr = o.getJSONArray("keys")
        val keys = List(keysArr.length()) { i ->
            val k = keysArr.getJSONObject(i)
            val p = k.getJSONArray("pose")
            MotionKey(k.getInt("t"), Pose(List(p.length()) { j -> vec(p.getJSONArray(j)) }))
        }
        val m = o.getJSONObject("marks")
        val hitsArr = m.optJSONArray("hits") ?: JSONArray()
        val hits = List(hitsArr.length()) { i ->
            val h = hitsArr.getJSONObject(i)
            val hand = when (h.getString("hand")) {
                "l" -> Hand.LEFT
                "r" -> Hand.RIGHT
                else -> throw IllegalArgumentException("$id: hand 는 l 또는 r 이어야 합니다")
            }
            HitMark(h.getInt("tell"), h.getInt("impact"), hand)
        }
        val open = if (m.has("open")) m.getInt("open") else null
        val pull = if (m.has("pull")) m.getInt("pull") else null
        val clip = MotionClip(id, keys, MotionMarks(hits, open, m.getInt("end"), pull))
        require(clip.marks.endMs <= clip.durationMs) { "$id: end 가 동작 길이를 넘습니다" }
        require(hits.all { it.tellMs < it.impactMs && it.impactMs <= clip.durationMs }) { "$id: 주먹 표시가 동작 범위 밖입니다" }
        require(open == null || open in 0..clip.durationMs) { "$id: open 이 동작 범위 밖입니다" }
        require(pull == null || hits.any { pull in it.tellMs..it.impactMs }) { "$id: pull 이 주먹 표시 밖입니다" }
        return clip
    }

    private fun vec(a: JSONArray) = Vec3(a.getDouble(0).toFloat(), a.getDouble(1).toFloat(), a.getDouble(2).toFloat())
}
