package com.unboundapex.octalink.data.sparring.record

import com.unboundapex.octalink.data.sparring.play.RoundSummary
import com.unboundapex.octalink.data.sparring.play.ScenarioStat
import org.json.JSONArray
import org.json.JSONObject

/** 한 번 한 기록 — 휴대폰 안에만 저장한다. [mode] = "learn"|"practice", [speed] = "slow"|"normal"|"fast". */
data class SparringRecord(
    val atMs: Long,
    val mode: String,
    val speed: String,
    val fearBefore: Int?,
    val fearAfter: Int?,
    val summary: RoundSummary,
)

object RecordCodec {
    const val MAX = 30

    fun encode(list: List<SparringRecord>): String = JSONArray().apply { list.forEach { put(toJson(it)) } }.toString()

    /** 깨진 항목은 건너뛰고, 아예 읽을 수 없으면 빈 목록. */
    fun decode(text: String?): List<SparringRecord> {
        if (text.isNullOrBlank()) return emptyList()
        val arr = runCatching { JSONArray(text) }.getOrElse { return emptyList() }
        return (0 until arr.length()).mapNotNull { i -> runCatching { fromJson(arr.getJSONObject(i)) }.getOrNull() }
    }

    /** 새 기록을 앞에 붙이고 최근 [MAX] 개만 남긴다. */
    fun append(list: List<SparringRecord>, r: SparringRecord): List<SparringRecord> = (listOf(r) + list).take(MAX)

    /** 맨 앞(가장 최근) 기록의 두려움 점수(후)만 [v] 로 바꾼다. 빈 목록이면 그대로. */
    fun withLatestFearAfter(list: List<SparringRecord>, v: Int?): List<SparringRecord> =
        if (list.isEmpty()) list else listOf(list.first().copy(fearAfter = v)) + list.drop(1)

    private fun toJson(r: SparringRecord) = JSONObject().apply {
        put("at", r.atMs)
        put("mode", r.mode)
        put("speed", r.speed)
        put("fearBefore", r.fearBefore ?: JSONObject.NULL)
        put("fearAfter", r.fearAfter ?: JSONObject.NULL)
        val s = r.summary
        put("score", s.score)
        put("tries", s.tries)
        put("successes", s.successes)
        put("hurt", s.hurt)
        put("avgReactionMs", s.avgReactionMs ?: JSONObject.NULL)
        put("stats", JSONArray().apply {
            s.stats.forEach { st ->
                put(JSONObject().apply {
                    put("id", st.scenarioId)
                    put("tries", st.tries)
                    put("successes", st.successes)
                    put("rSum", st.reactionSumMs)
                    put("rCount", st.reactionCount)
                })
            }
        })
    }

    private fun fromJson(o: JSONObject): SparringRecord {
        val a = o.getJSONArray("stats")
        val stats = List(a.length()) { i ->
            val st = a.getJSONObject(i)
            ScenarioStat(st.getString("id"), st.getInt("tries"), st.getInt("successes"), st.getLong("rSum"), st.getInt("rCount"))
        }
        return SparringRecord(
            atMs = o.getLong("at"),
            mode = o.getString("mode"),
            speed = o.getString("speed"),
            fearBefore = o.intOrNull("fearBefore"),
            fearAfter = o.intOrNull("fearAfter"),
            summary = RoundSummary(
                o.getInt("score"), o.getInt("tries"), o.getInt("successes"), o.getInt("hurt"),
                if (o.isNull("avgReactionMs")) null else o.getLong("avgReactionMs"), stats,
            ),
        )
    }

    private fun JSONObject.intOrNull(k: String): Int? = if (isNull(k)) null else getInt(k)
}
