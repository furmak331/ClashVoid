package com.clashvoid.engine.math

/**
 * A point on the arena, measured in **milli-tiles**: 1 tile = 1000 units.
 * So `Vec(3_500, 25_500)` means "3.5 tiles from the left, 25.5 tiles from the top".
 *
 * Why whole numbers instead of Float? Floating-point results can differ by a rounding
 * error between devices and compilers. Integer math can't. Whole numbers are what make the
 * engine deterministic (same inputs → same match), which replays and tests depend on.
 *
 * Kotlin note: a `data class` gets equals(), hashCode(), toString() and copy() generated
 * from its constructor properties. `val` means read-only: a Vec can never change after it's
 * created (it's immutable), so it's safe to share.
 */
data class Vec(val x: Int, val y: Int) {

    // Kotlin note: `operator fun plus` lets us write `a + b` instead of `a.plus(b)`.
    operator fun plus(other: Vec): Vec = Vec(x + other.x, y + other.y)

    operator fun minus(other: Vec): Vec = Vec(x - other.x, y - other.y)

    /**
     * The squared distance to [other].
     *
     * Comparing squared distances avoids a square root, which is the slow part of a
     * distance check. It's a `Long` (64-bit) because 18_000² + 32_000² ≈ 1.35 billion,
     * uncomfortably close to Int's ~2.1 billion limit; with Long, overflow can't happen.
     */
    fun distanceSquaredTo(other: Vec): Long {
        val dx = (other.x - x).toLong()
        val dy = (other.y - y).toLong()
        return dx * dx + dy * dy
    }

    /** The distance to [other], rounded down. Uses an integer square root (no floats). */
    fun distanceTo(other: Vec): Int = isqrt(distanceSquaredTo(other)).toInt()

    /**
     * The point you reach by walking from here toward [target] by at most [step] units.
     * Never overshoots: if the target is closer than [step], you land exactly on it.
     */
    fun stepToward(target: Vec, step: Int): Vec {
        val distance = distanceTo(target)
        if (distance <= step) return target
        // Scale the direction (dx, dy) so its length becomes `step`. Integer division rounds
        // toward zero, so we may fall a hair short of `step` — but never past the target.
        val dx = (target.x - x).toLong() * step / distance
        val dy = (target.y - y).toLong() * step / distance
        return Vec(x + dx.toInt(), y + dy.toInt())
    }

    override fun toString(): String = "($x, $y)"
}

/**
 * Integer square root: the largest `r` such that `r * r <= n`.
 *
 * Newton's method on whole numbers: start with a guess that's too big and keep averaging
 * `x` with `n / x`; the guess shrinks toward the answer in a handful of steps.
 * Works for every non-negative Long without overflowing.
 */
fun isqrt(n: Long): Long {
    // Kotlin note: require(...) throws IllegalArgumentException with this message if false.
    require(n >= 0) { "isqrt needs a non-negative number, got $n" }
    if (n < 2) return n
    var x = n
    var y = x / 2 + x % 2 // the same as (x + 1) / 2, written so it can't overflow
    while (y < x) {
        x = y
        y = (x + n / x) / 2
    }
    return x
}
