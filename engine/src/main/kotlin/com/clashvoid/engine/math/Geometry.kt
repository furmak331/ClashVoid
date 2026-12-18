package com.clashvoid.engine.math

/**
 * Does the straight segment from [from] to [to] pass within [radius] of [center]?
 *
 * In ClashVoid this answers the signature question: "does this smoke cloud block the line
 * of sight between a shooter and its target?"
 *
 * How it works — exact integer math, no square roots, no floats:
 *  1. Project the circle's center onto the segment using a dot product. The result says
 *     whether the closest point of the segment is the start, the end, or somewhere between.
 *  2. Start or end: compare that endpoint's squared distance to the center with radius².
 *  3. Between: the perpendicular distance is |cross| / |segment| (the cross product is twice
 *     the area of the triangle, and area = base × height / 2). Instead of dividing, square
 *     both sides and compare: cross² <= radius² × |segment|².
 *
 * Every product fits in a Long for arena-sized numbers (the largest is about 1.9 × 10^18,
 * and a Long holds up to 9.2 × 10^18). A cloud that exactly touches the line counts as blocking.
 *
 * Cost: O(1) — a dozen multiplications.
 */
fun segmentIntersectsCircle(from: Vec, to: Vec, center: Vec, radius: Int): Boolean {
    val radiusSquared = radius.toLong() * radius
    val segmentX = (to.x - from.x).toLong()
    val segmentY = (to.y - from.y).toLong()
    val toCenterX = (center.x - from.x).toLong()
    val toCenterY = (center.y - from.y).toLong()

    val segmentLengthSquared = segmentX * segmentX + segmentY * segmentY
    val dot = toCenterX * segmentX + toCenterY * segmentY

    // Kotlin note: `when` with no argument works like a tidy if / else-if chain,
    // and it's an expression, so its result can be returned directly.
    return when {
        // The closest point is the start (this also covers a zero-length segment).
        segmentLengthSquared == 0L || dot <= 0L -> from.distanceSquaredTo(center) <= radiusSquared
        // The closest point is the end.
        dot >= segmentLengthSquared -> to.distanceSquaredTo(center) <= radiusSquared
        // The closest point is somewhere in the middle.
        else -> {
            val cross = segmentX * toCenterY - segmentY * toCenterX
            cross * cross <= radiusSquared * segmentLengthSquared
        }
    }
}
