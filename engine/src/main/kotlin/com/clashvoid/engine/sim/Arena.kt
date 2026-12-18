package com.clashvoid.engine.sim

import com.clashvoid.engine.math.Vec
import kotlin.math.abs

/**
 * The battlefield: 18 × 32 tiles, a river across the middle, two bridges (the two lanes).
 *
 * ```
 *  y = 0       ┌───────────────────┐   RED base (north)
 *              │  RED deploy zone  │
 *  y = 15_000  ├══╪═════════════╪══┤   river; bridges at x = 3_500 and x = 14_500
 *  y = 17_000  ├───────────────────┤
 *              │  BLUE deploy zone │
 *  y = 32_000  └───────────────────┘   BLUE base (south)
 * ```
 *
 * The y axis points down, like a phone screen, so BLUE units advance by *decreasing* y.
 * All values are milli-tiles (1_000 = 1 tile).
 */
object Arena {
    const val WIDTH = 18_000
    const val HEIGHT = 32_000
    const val CENTER_X = WIDTH / 2

    const val RIVER_NORTH_EDGE = 15_000
    const val RIVER_SOUTH_EDGE = 17_000
    const val RIVER_MIDDLE = (RIVER_NORTH_EDGE + RIVER_SOUTH_EDGE) / 2

    const val LEFT_BRIDGE_X = 3_500
    const val RIGHT_BRIDGE_X = 14_500
    const val BRIDGE_HALF_WIDTH = 1_000

    /** BLUE's starting structures. RED's are the same points mirrored top-to-bottom. */
    private val BLUE_SIDE_CORES = listOf(Vec(LEFT_BRIDGE_X, 25_500), Vec(RIGHT_BRIDGE_X, 25_500))
    private val BLUE_VOID_CORE = Vec(CENTER_X, 29_500)

    fun isInBounds(p: Vec): Boolean = p.x in 0..WIDTH && p.y in 0..HEIGHT

    /** Strictly between the two banks. Standing exactly on a bank line counts as dry land. */
    fun isInRiver(p: Vec): Boolean = p.y > RIVER_NORTH_EDGE && p.y < RIVER_SOUTH_EDGE

    fun isNorthHalf(y: Int): Boolean = y < RIVER_MIDDLE

    fun nearestBridgeX(x: Int): Int = if (x < CENTER_X) LEFT_BRIDGE_X else RIGHT_BRIDGE_X

    /** Troops and buildings may only be dropped on your own side of the river. */
    fun isInDeployZone(team: Team, p: Vec): Boolean =
        isInBounds(p) && when (team) {
            Team.BLUE -> p.y >= RIVER_SOUTH_EDGE
            Team.RED -> p.y <= RIVER_NORTH_EDGE
        }

    /** Pulls [p] back inside [team]'s deploy zone (keeps swarm formations legal near the river). */
    fun clampToDeployZone(team: Team, p: Vec): Vec {
        // Kotlin note: coerceIn(min, max) clamps a number into a range.
        val x = p.x.coerceIn(0, WIDTH)
        val y = when (team) {
            Team.BLUE -> p.y.coerceIn(RIVER_SOUTH_EDGE, HEIGHT)
            Team.RED -> p.y.coerceIn(0, RIVER_NORTH_EDGE)
        }
        return Vec(x, y)
    }

    /** Keeps [p] inside the arena walls. */
    fun clampToBounds(p: Vec): Vec = Vec(p.x.coerceIn(0, WIDTH), p.y.coerceIn(0, HEIGHT))

    /** Mirrors a point top-to-bottom: turns a BLUE-side position into the matching RED one. */
    fun mirror(p: Vec): Vec = Vec(p.x, HEIGHT - p.y)

    fun sideCorePositions(team: Team): List<Vec> =
        if (team == Team.BLUE) BLUE_SIDE_CORES else BLUE_SIDE_CORES.map { mirror(it) }

    fun voidCorePosition(team: Team): Vec =
        if (team == Team.BLUE) BLUE_VOID_CORE else mirror(BLUE_VOID_CORE)

    /**
     * Where a ground unit standing at [from] should walk next on its way to [goal].
     *
     * The river can only be crossed on a bridge, so this is a tiny state machine:
     *  1. Same side as the goal → walk straight at it.
     *  2. On a bridge → keep going until you step off on the goal's side.
     *  3. Lined up with a bridge → step onto it.
     *  4. Otherwise → walk along your bank to the nearest bridge.
     *
     * The bank targets sit 1 unit *past* each edge, so reaching one always changes which
     * rule applies next — a unit can never get stuck standing on its own waypoint.
     * (V2 replaces this with a flow field that routes around buildings.)
     */
    fun nextWaypoint(from: Vec, goal: Vec): Vec {
        val goalIsNorth = isNorthHalf(goal.y)
        if (!isInRiver(from) && isNorthHalf(from.y) == goalIsNorth) return goal

        val bridgeX = nearestBridgeX(from.x)
        val farBankY = if (goalIsNorth) RIVER_NORTH_EDGE - 1 else RIVER_SOUTH_EDGE + 1
        val nearBankY = if (goalIsNorth) RIVER_SOUTH_EDGE + 1 else RIVER_NORTH_EDGE - 1

        return when {
            isInRiver(from) -> Vec(bridgeX, farBankY)
            abs(from.x - bridgeX) <= BRIDGE_HALF_WIDTH -> Vec(bridgeX, RIVER_MIDDLE)
            else -> Vec(bridgeX, nearBankY)
        }
    }
}
