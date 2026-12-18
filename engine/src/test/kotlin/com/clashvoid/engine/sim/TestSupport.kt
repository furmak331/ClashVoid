package com.clashvoid.engine.sim

import com.clashvoid.engine.content.CardDefinition
import com.clashvoid.engine.content.Roster
import com.clashvoid.engine.math.Vec

/**
 * Small helpers shared by the engine tests.
 *
 * Kotlin note: `fun World.runTicks(...)` is an *extension function*: it adds a method to World
 * for this file's callers without touching the World class itself.
 */

/** An empty arena (no cores) with decks kept in the given order. Perfect for 1-on-1 fights. */
internal fun sandbox(
    blueDeck: List<CardDefinition> = Roster.cards,
    redDeck: List<CardDefinition> = Roster.cards,
): World = World(
    MatchConfig(seed = 1, blueDeck = blueDeck, redDeck = redDeck, withCores = false, shuffleDecks = false),
)

/** Steps the world [count] times with no commands. */
internal fun World.runTicks(count: Int) = repeat(count) { step() }

/** Places a single-entity card and returns its id. */
internal fun World.placeOne(team: Team, card: CardDefinition, at: Vec, skipLanding: Boolean = true): Int =
    debugPlace(team, card, at, skipLanding).single()

/** Current HP of [id], or 0 once it has been destroyed. */
internal fun World.hpOf(id: Int): Int = snapshot().entity(id)?.hp ?: 0

/** A deck with [first] cards at the front, so (without shuffling) they start in hand. */
internal fun deckStartingWith(vararg first: CardDefinition): List<CardDefinition> =
    first.toList() + Roster.cards.filterNot { it in first }
