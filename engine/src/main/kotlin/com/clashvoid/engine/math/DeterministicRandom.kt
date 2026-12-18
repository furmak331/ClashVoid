package com.clashvoid.engine.math

/**
 * A tiny pseudo-random number generator (the well-known SplitMix64 algorithm) that we own.
 *
 * Same seed → same sequence of numbers, on every device, forever. That's the property
 * replays need. Kotlin's built-in `Random(seed)` only promises a repeatable sequence within
 * the same Kotlin version, so a library upgrade could silently break old replays.
 *
 * In Milestone 1 it's only used to shuffle the decks at the start of a match.
 */
class DeterministicRandom(seed: Long) {

    /** The generator's whole internal state. Exposed so a match can be fingerprinted or saved. */
    var state: Long = seed
        private set // Kotlin note: anyone can read `state`, only this class can change it.

    /** The next 64 pseudo-random bits. */
    fun nextLong(): Long {
        state += GOLDEN_GAMMA
        var z = state
        // Kotlin note: `xor` and `ushr` (unsigned shift right) are bit operators written as words.
        z = (z xor (z ushr 30)) * MIX_1
        z = (z xor (z ushr 27)) * MIX_2
        return z xor (z ushr 31)
    }

    /** A number from 0 up to, but not including, [bound]. */
    fun nextInt(bound: Int): Int {
        require(bound > 0) { "bound must be positive, got $bound" }
        // `ushr 1` drops the sign bit so the value is never negative.
        // (The modulo adds a bias far too small to matter for shuffling 8 cards.)
        return ((nextLong() ushr 1) % bound).toInt()
    }

    /** Shuffles [items] in place: Fisher–Yates, O(n), every order equally likely. */
    fun <T> shuffle(items: MutableList<T>) {
        for (i in items.lastIndex downTo 1) {
            val j = nextInt(i + 1)
            val temp = items[i]
            items[i] = items[j]
            items[j] = temp
        }
    }

    // Kotlin note: a `companion object` holds members that belong to the class itself,
    // like Java's `static` fields. These constants don't fit in a signed Long literal, so we
    // write them as unsigned (`uL`) and convert: the bits are identical.
    private companion object {
        val GOLDEN_GAMMA = 0x9E3779B97F4A7C15uL.toLong()
        val MIX_1 = 0xBF58476D1CE4E5B9uL.toLong()
        val MIX_2 = 0x94D049BB133111EBuL.toLong()
    }
}
