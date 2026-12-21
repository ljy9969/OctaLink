package com.unboundapex.octalink.data.sparring.record

import com.unboundapex.octalink.data.sparring.play.RoundSummary
import com.unboundapex.octalink.data.sparring.play.ScenarioStat
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordCodecTest {
    private fun rec(at: Long) = SparringRecord(
        at, "practice", "normal", 6, 3,
        RoundSummary(120, 4, 3, 1, 410, listOf(ScenarioStat("jab_slip_cross", 2, 2, 600, 2), ScenarioStat("hook_duck_hook", 2, 1, 900, 2))),
    )

    @Test fun roundTrip() {
        val list = listOf(rec(2), rec(1))
        assertEquals(list, RecordCodec.decode(RecordCodec.encode(list)))
    }

    @Test fun nullFearAndReaction() {
        val r = rec(1).copy(fearBefore = null, fearAfter = null, summary = rec(1).summary.copy(avgReactionMs = null))
        assertEquals(listOf(r), RecordCodec.decode(RecordCodec.encode(listOf(r))))
    }

    @Test fun keepsNewest30() {
        var list = emptyList<SparringRecord>()
        for (i in 1..35) list = RecordCodec.append(list, rec(i.toLong()))
        assertEquals(30, list.size)
        assertEquals(35L, list.first().atMs)
        assertEquals(6L, list.last().atMs)
    }

    @Test fun withLatestFearAfterEmptyStaysEmpty() {
        assertEquals(emptyList<SparringRecord>(), RecordCodec.withLatestFearAfter(emptyList(), 4))
    }

    @Test fun withLatestFearAfterChangesOnlyFirst() {
        val list = listOf(rec(2).copy(fearAfter = null), rec(1))
        val out = RecordCodec.withLatestFearAfter(list, 7)
        assertEquals(listOf(rec(2).copy(fearAfter = 7), rec(1)), out)
        assertEquals(null, RecordCodec.withLatestFearAfter(list, null).first().fearAfter)
    }

    @Test fun skipsBrokenEntries() {
        val mixed = RecordCodec.encode(listOf(rec(1))).dropLast(1) + ",{\"at\":5}]"
        assertEquals(listOf(rec(1)), RecordCodec.decode(mixed))
        assertEquals(emptyList<SparringRecord>(), RecordCodec.decode("not json"))
        assertEquals(emptyList<SparringRecord>(), RecordCodec.decode(null))
    }
}
