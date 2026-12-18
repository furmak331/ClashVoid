package com.clashvoid.engine.math

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.floor
import kotlin.math.sqrt

class IntegerSqrtTest {

    @Test
    fun `matches floor of the real square root for small numbers`() {
        for (n in 0L..100_000L) {
            assertEquals("isqrt($n)", floor(sqrt(n.toDouble())).toLong(), isqrt(n))
        }
    }

    @Test
    fun `is exact at and around perfect squares up to arena size`() {
        // 36_715 ≈ the arena's diagonal in milli-tiles: the largest distance we ever measure.
        for (root in 1L..36_715L step 37) {
            val square = root * root
            assertEquals(root, isqrt(square))
            assertEquals(root - 1, isqrt(square - 1))
            assertEquals(root, isqrt(square + 1))
        }
    }

    @Test
    fun `handles the largest Long without overflowing`() {
        assertEquals(3_037_000_499L, isqrt(Long.MAX_VALUE))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects negative numbers`() {
        isqrt(-1)
    }
}

class VecTest {

    @Test
    fun `stepToward moves by the step and never overshoots`() {
        val start = Vec(0, 0)
        assertEquals(Vec(0, 50), start.stepToward(Vec(0, 1_000), step = 50))
        assertEquals(Vec(30, 40), start.stepToward(Vec(300, 400), step = 50)) // a 3-4-5 triangle
        assertEquals(Vec(10, 10), start.stepToward(Vec(10, 10), step = 50)) // close enough: land on it
    }

    @Test
    fun `distances use squared math without overflow across the whole arena`() {
        val corner = Vec(0, 0)
        val opposite = Vec(18_000, 32_000)
        assertEquals(18_000L * 18_000 + 32_000L * 32_000, corner.distanceSquaredTo(opposite))
        assertEquals(36_715, corner.distanceTo(opposite))
    }
}

class LineOfSightTest {

    private val shooter = Vec(0, 0)
    private val target = Vec(10_000, 0)

    @Test
    fun `a smoke sitting on the line blocks it`() {
        assertTrue(segmentIntersectsCircle(shooter, target, center = Vec(5_000, 0), radius = 1_000))
    }

    @Test
    fun `a smoke beside the line does not block it`() {
        assertFalse(segmentIntersectsCircle(shooter, target, center = Vec(5_000, 2_000), radius = 1_000))
    }

    @Test
    fun `a smoke that exactly touches the line counts as blocking`() {
        assertTrue(segmentIntersectsCircle(shooter, target, center = Vec(5_000, 1_000), radius = 1_000))
    }

    @Test
    fun `a smoke behind the target does not block, even on the same infinite line`() {
        assertFalse(segmentIntersectsCircle(shooter, target, center = Vec(13_000, 0), radius = 1_000))
    }

    @Test
    fun `a smoke behind the shooter does not block`() {
        assertFalse(segmentIntersectsCircle(shooter, target, center = Vec(-3_000, 0), radius = 1_000))
    }

    @Test
    fun `standing inside a smoke blocks your view out of it`() {
        assertTrue(segmentIntersectsCircle(shooter, target, center = Vec(300, 300), radius = 1_000))
    }

    @Test
    fun `diagonal lines work too`() {
        val from = Vec(1_000, 1_000)
        val to = Vec(9_000, 9_000)
        assertTrue(segmentIntersectsCircle(from, to, center = Vec(5_500, 4_500), radius = 800)) // ~707 off the line
        assertFalse(segmentIntersectsCircle(from, to, center = Vec(6_000, 4_000), radius = 1_000)) // ~1_414 off
    }

    @Test
    fun `corner to corner of the arena has no overflow`() {
        val from = Vec(0, 0)
        val to = Vec(18_000, 32_000)
        assertTrue(segmentIntersectsCircle(from, to, center = Vec(9_000, 16_000), radius = 2_500))
        assertFalse(segmentIntersectsCircle(from, to, center = Vec(18_000, 0), radius = 2_500))
    }

    @Test
    fun `a zero-length line is just a point`() {
        assertTrue(segmentIntersectsCircle(Vec(0, 0), Vec(0, 0), center = Vec(500, 0), radius = 500))
        assertFalse(segmentIntersectsCircle(Vec(0, 0), Vec(0, 0), center = Vec(501, 0), radius = 500))
    }
}

class DeterministicRandomTest {

    @Test
    fun `matches the published SplitMix64 reference values`() {
        val random = DeterministicRandom(seed = 0)
        assertEquals(0xE220A8397B1DCDAFuL.toLong(), random.nextLong())
        assertEquals(0x6E789E6AA1B965F4uL.toLong(), random.nextLong())

        val other = DeterministicRandom(seed = 1_234_567)
        assertEquals(0x599ED017FB08FC85uL.toLong(), other.nextLong())
    }

    @Test
    fun `the same seed gives the same sequence`() {
        val a = DeterministicRandom(seed = 99)
        val b = DeterministicRandom(seed = 99)
        repeat(1_000) { assertEquals(a.nextLong(), b.nextLong()) }
    }

    @Test
    fun `different seeds give different sequences`() {
        assertNotEquals(DeterministicRandom(1).nextLong(), DeterministicRandom(2).nextLong())
    }

    @Test
    fun `nextInt stays inside its bound`() {
        val random = DeterministicRandom(seed = 5)
        repeat(10_000) {
            val value = random.nextInt(8)
            assertTrue(value in 0 until 8)
        }
    }

    @Test
    fun `shuffle is a permutation`() {
        val items = (1..8).toMutableList()
        DeterministicRandom(seed = 42).shuffle(items)
        assertEquals((1..8).toList(), items.sorted())
    }
}
