package com.clashvoid.engine.sim

/** BLUE plays from the bottom (south) of the arena, RED from the top (north). */
enum class Team {
    BLUE,
    RED,
    ;

    /** The other team. Kotlin note: a property with a custom getter, computed on every read. */
    val opponent: Team
        get() = if (this == BLUE) RED else BLUE
}
