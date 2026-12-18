package com.clashvoid.engine.sim

import com.clashvoid.engine.Rules
import com.clashvoid.engine.content.CardId
import com.clashvoid.engine.math.Vec

/**
 * A read-only picture of the whole match at one moment. Safe to hand to the renderer, the
 * HUD, the AI or a test: nothing in here can change the engine.
 *
 * In Milestone 2 the renderer keeps the previous and the current snapshot and blends between
 * them, so a 20-steps-per-second simulation still animates smoothly at 60+ fps.
 */
data class WorldSnapshot(
    val tick: Int,
    val entities: List<EntityView>,
    val smokes: List<SmokeView>,
    val strikes: List<StrikeView>,
    val blue: PlayerView,
    val red: PlayerView,
    val result: MatchResult?,
) {
    val ticksLeft: Int
        get() = (Rules.MATCH_TICKS - tick).coerceAtLeast(0)

    val isDoubleCharge: Boolean
        get() = tick >= Rules.DOUBLE_CHARGE_FROM_TICK

    fun player(team: Team): PlayerView = if (team == Team.BLUE) blue else red

    /** The entity with [id], or null if it doesn't exist (or was destroyed). */
    fun entity(id: Int): EntityView? = entities.firstOrNull { it.id == id }
}

data class EntityView(
    val id: Int,
    val team: Team,
    val kind: EntityKind,
    val cardId: CardId?,
    val position: Vec,
    val hp: Int,
    val maxHp: Int,
    val radius: Int,
    val targetId: Int?,
    val isDeploying: Boolean,
    val isActive: Boolean,
)

data class SmokeView(val id: Int, val team: Team, val center: Vec, val radius: Int, val ticksLeft: Int)

data class StrikeView(val id: Int, val team: Team, val center: Vec, val radius: Int, val ticksLeft: Int)

data class PlayerView(
    val team: Team,
    val charge: Int,
    /** Ticks banked toward the next charge point (0..55). */
    val regenProgress: Int,
    val hand: List<CardId>,
    val nextCard: CardId,
    val crowns: Int,
)
