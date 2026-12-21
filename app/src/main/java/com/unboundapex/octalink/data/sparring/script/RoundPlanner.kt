package com.unboundapex.octalink.data.sparring.script

import kotlin.random.Random

/**
 * 연습 라운드에서 다음 상황 고르기. 성공률이 낮은 상황을 더 자주 낸다.
 * 가중치 = 1 + 2 × 실패율(시도 없으면 실패율 0.5). 상황이 둘 이상이면 직전 상황은 바로 다시 내지 않는다.
 */
class RoundPlanner(private val deck: List<Scenario>, private val random: Random) {
    init {
        require(deck.isNotEmpty()) { "상황이 하나 이상 있어야 합니다" }
    }

    private val tries = mutableMapOf<String, Int>()
    private val wins = mutableMapOf<String, Int>()
    private var last: String? = null

    fun record(id: String, success: Boolean) {
        tries[id] = (tries[id] ?: 0) + 1
        if (success) wins[id] = (wins[id] ?: 0) + 1
    }

    fun weight(id: String): Double {
        val t = tries[id] ?: 0
        val fail = if (t == 0) 0.5 else 1.0 - (wins[id] ?: 0).toDouble() / t
        return 1.0 + 2.0 * fail
    }

    fun next(): Scenario {
        val pool = if (deck.size > 1) deck.filter { it.id != last } else deck
        var r = random.nextDouble() * pool.sumOf { weight(it.id) }
        for (s in pool) {
            r -= weight(s.id)
            if (r < 0) {
                last = s.id
                return s
            }
        }
        return pool.last().also { last = it.id }
    }
}
