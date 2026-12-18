package com.clashvoid.engine

/**
 * Every timing rule of a ClashVoid match, in one place.
 *
 * The engine never reads a clock. Time only moves when someone calls `World.step()`,
 * and each step is one **tick** = 50 ms. So 20 ticks = 1 second.
 *
 * Kotlin note: `object` declares a singleton (exactly one `Rules` exists).
 * `const val` is a compile-time constant: the compiler pastes the number wherever it's used.
 */
object Rules {
    const val TICK_MILLIS = 50
    const val TICKS_PER_SECOND = 1_000 / TICK_MILLIS // 20

    /** A match lasts 3:00. */
    const val MATCH_TICKS = 180 * TICKS_PER_SECOND // 3,600 ticks

    /** Charge regenerates twice as fast in the final minute. */
    const val DOUBLE_CHARGE_FROM_TICK = 120 * TICKS_PER_SECOND // 2:00 into the match

    const val STARTING_CHARGE = 5
    const val MAX_CHARGE = 10

    /** +1 charge every 2.8 seconds = 56 ticks. */
    const val TICKS_PER_CHARGE = 2_800 / TICK_MILLIS

    const val DECK_SIZE = 8
    const val HAND_SIZE = 4

    /** Troops and buildings need 1 second after landing before they can move or attack. */
    const val DEPLOY_TICKS = TICKS_PER_SECOND

    /**
     * Bodies closer than this gap (edge to edge, in milli-tiles) always see each other,
     * even inside smoke. In other words: smoke hides you at range, not point-blank.
     */
    const val CLOSE_SIGHT = 1_500

    /** The largest body radius in the game. Spatial searches are padded by this much. */
    const val MAX_BODY_RADIUS = 2_000
}
