package com.clashvoid.engine.sim

/**
 * Folds numbers into one 64-bit fingerprint using FNV-1a (a simple, well-known hash).
 *
 * Two worlds with the same fingerprint are, for all practical purposes, in the same state.
 * The determinism tests compare fingerprints tick by tick; V2 replays will store them as
 * checkpoints to prove a replay hasn't drifted.
 *
 * We don't use Kotlin's hashCode() because its exact values aren't a promise across
 * versions; this algorithm is fixed forever.
 */
internal class StateHasher {

    var value: Long = OFFSET_BASIS
        private set

    fun add(number: Int) {
        var remaining = number
        // Feed the 4 bytes of the Int one at a time.
        repeat(4) {
            value = (value xor (remaining and 0xFF).toLong()) * PRIME
            remaining = remaining ushr 8
        }
    }

    fun add(number: Long) {
        add((number ushr 32).toInt()) // high 32 bits
        add(number.toInt()) // low 32 bits
    }

    fun add(flag: Boolean) = add(if (flag) 1 else 0)

    fun add(text: String) {
        add(text.length)
        for (char in text) add(char.code)
    }

    private companion object {
        val OFFSET_BASIS = 0xCBF29CE484222325uL.toLong()
        const val PRIME = 0x100000001B3L
    }
}
