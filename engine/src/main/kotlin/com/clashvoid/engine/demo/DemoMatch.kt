package com.clashvoid.engine.demo

import com.clashvoid.engine.Rules
import com.clashvoid.engine.content.BuildingCard
import com.clashvoid.engine.content.CardDefinition
import com.clashvoid.engine.content.Roster
import com.clashvoid.engine.content.SmokeCard
import com.clashvoid.engine.content.StrikeCard
import com.clashvoid.engine.content.TroopCard
import com.clashvoid.engine.math.Vec
import com.clashvoid.engine.sim.Arena
import com.clashvoid.engine.sim.Command
import com.clashvoid.engine.sim.Deploy
import com.clashvoid.engine.sim.EntityKind
import com.clashvoid.engine.sim.EntityView
import com.clashvoid.engine.sim.GameEvent
import com.clashvoid.engine.sim.MatchConfig
import com.clashvoid.engine.sim.MatchResult
import com.clashvoid.engine.sim.Team
import com.clashvoid.engine.sim.World
import com.clashvoid.engine.sim.WorldSnapshot

/**
 * A deliberately simple, deterministic "player" for the determinism tests and the Engine Lab
 * benchmark. It is NOT the game's AI — Milestone 2 replaces it with a real opponent.
 *
 * Its whole strategy: once per second, if it has at least [minChargeToPlay], play the first
 * affordable card in hand, aimed at the enemy side core with the least HP left.
 */
class DemoScript(
    private val team: Team,
    deck: List<CardDefinition>,
    private val minChargeToPlay: Int = 7,
) {
    // Kotlin note: associateBy builds a Map from each card's id to the card: O(1) lookups later.
    private val cardsById = deck.associateBy { it.id }

    /** The commands this player sends on the tick shown in [snapshot] (often none). */
    fun commandsFor(snapshot: WorldSnapshot): List<Command> {
        if (snapshot.tick % Rules.TICKS_PER_SECOND != 0) return emptyList()
        val me = snapshot.player(team)
        if (me.charge < minChargeToPlay) return emptyList()
        val card = me.hand
            .mapNotNull { cardsById[it] }
            .firstOrNull { it.cost <= me.charge }
            ?: return emptyList() // Kotlin note: `?: return` exits early when the left side is null
        val target = weakestEnemyCore(snapshot)
        return listOf(Deploy(team, card.id, dropPoint(card, target)))
    }

    /** The enemy side core with the least HP (ties → lowest id), or the Void Core once both fall. */
    private fun weakestEnemyCore(snapshot: WorldSnapshot): Vec {
        val enemyCores = snapshot.entities.filter { it.team == team.opponent && it.kind.isStructure && it.cardId == null }
        val sideCore = enemyCores
            .filter { it.kind == EntityKind.SIDE_CORE }
            .minWithOrNull(compareBy<EntityView>({ it.hp }, { it.id }))
        return (sideCore ?: enemyCores.firstOrNull { it.kind == EntityKind.VOID_CORE })?.position
            ?: Arena.voidCorePosition(team.opponent)
    }

    private fun dropPoint(card: CardDefinition, target: Vec): Vec {
        // "Toward my side" is +y for BLUE (who lives at the bottom) and -y for RED.
        val towardMe = if (team == Team.BLUE) 1 else -1
        // Kotlin note: `when (card.kind)` must cover every CardKind — the sealed interface makes
        // the compiler check that for us.
        return when (card.kind) {
            is TroopCard -> mine(Vec(Arena.nearestBridgeX(target.x), 18_000)) // just behind my bridge
            is BuildingCard -> mine(Vec(Arena.CENTER_X, 21_000)) // the middle of my half
            is SmokeCard -> Vec(target.x, target.y + towardMe * 3_500) // between their core and my push
            is StrikeCard -> target // right on top of their core
        }
    }

    /** Positions are written from BLUE's point of view; RED uses the mirror image. */
    private fun mine(p: Vec): Vec = if (team == Team.BLUE) p else Arena.mirror(p)
}

/** What happened in one demo match. */
data class DemoOutcome(
    val result: MatchResult,
    val ticks: Int,
    val finalHash: Long,
    val cardsPlayed: Int,
    val entitiesDestroyed: Int,
)

/** Plays a full ClashVoid match between two [DemoScript]s, as fast as the CPU allows. */
object DemoMatch {
    fun play(seed: Long, deck: List<CardDefinition> = Roster.cards): DemoOutcome {
        val world = World(MatchConfig(seed = seed, blueDeck = deck, redDeck = deck))
        val blue = DemoScript(Team.BLUE, deck)
        val red = DemoScript(Team.RED, deck)
        var cardsPlayed = 0
        var destroyed = 0
        while (!world.isOver) {
            val snapshot = world.snapshot()
            val events = world.step(blue.commandsFor(snapshot) + red.commandsFor(snapshot))
            cardsPlayed += events.count { it is GameEvent.CardPlayed }
            destroyed += events.count { it is GameEvent.EntityDestroyed }
        }
        return DemoOutcome(
            // Kotlin note: checkNotNull throws if the value is null, and otherwise returns it as
            // a non-null type. (It's a readable alternative to the `!!` operator.)
            result = checkNotNull(world.result),
            ticks = world.tick,
            finalHash = world.stateHash(),
            cardsPlayed = cardsPlayed,
            entitiesDestroyed = destroyed,
        )
    }
}
