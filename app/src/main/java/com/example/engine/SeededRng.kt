package com.example.engine

/**
 * Deterministic, cross-run reproducible seeded PRNG (SplitMix64) that tracks step count
 * so saving/loading GameState resumes exact deterministic sequences.
 */
class SeededRng(
    val seed: Long,
    initialStep: Long = 0L
) {
    var step: Long = initialStep
        private set

    private var state: Long = seed

    init {
        // Fast-forward deterministically to initialStep
        var s = seed
        repeat(initialStep.coerceAtLeast(0L).toInt()) {
            s += -7046029254386353131L // 0x9E3779B97F4A7C15
        }
        state = s
    }

    fun nextLong(): Long {
        step++
        state += -7046029254386353131L
        var z = state
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return z xor (z ushr 31)
    }

    fun nextDouble(): Double {
        return ((nextLong() ushr 11) * 1.1102230246251565E-16)
    }

    fun nextInt(bound: Int): Int {
        require(bound > 0) { "Bound must be positive" }
        return ((nextLong() ushr 1) % bound).toInt()
    }

    fun nextInt(from: Int, until: Int): Int {
        if (until <= from) return from
        return from + nextInt(until - from)
    }

    fun nextBoolean(probability: Double = 0.5): Boolean {
        return nextDouble() < probability.coerceIn(0.0, 1.0)
    }

    fun <T> pick(list: List<T>): T {
        require(list.isNotEmpty()) { "Cannot pick from an empty list" }
        return list[nextInt(list.size)]
    }

    fun <T> pickWeighted(items: List<T>, weightOf: (T) -> Int): T? {
        val eligible = items.filter { weightOf(it) > 0 }
        if (eligible.isEmpty()) return null
        val total = eligible.sumOf { weightOf(it) }
        var roll = nextInt(total)
        for (item in eligible) {
            roll -= weightOf(item)
            if (roll < 0) return item
        }
        return eligible.last()
    }
}
