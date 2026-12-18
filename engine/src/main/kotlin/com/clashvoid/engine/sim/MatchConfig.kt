package com.clashvoid.engine.sim

import com.clashvoid.engine.content.CardDefinition
import com.clashvoid.engine.content.CombatStats
import com.clashvoid.engine.content.Roster

/**
 * Everything needed to start a match. Together with the commands sent on each tick, this
 * fully determines what happens — no hidden inputs.
 *
 * Kotlin note: parameters with default values (`= Roster.cards`) can be left out, and
 * callers can name the ones they set: `MatchConfig(seed = 7, withCores = false)`.
 */
data class MatchConfig(
    val seed: Long,
    val blueDeck: List<CardDefinition> = Roster.cards,
    val redDeck: List<CardDefinition> = Roster.cards,
    val sideCore: CombatStats = Roster.SIDE_CORE,
    val voidCore: CombatStats = Roster.VOID_CORE,
    /** false = an empty sandbox with no cores (used by tests; later, a practice range). */
    val withCores: Boolean = true,
    /** false = keep the deck order as given (handy in tests); true = seeded shuffle. */
    val shuffleDecks: Boolean = true,
)
