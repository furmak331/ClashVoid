package com.clashvoid.engine.content

import com.clashvoid.engine.Rules

/**
 * A card's stable id, like "rampart". Used in commands, saved decks and the balance feed.
 *
 * Kotlin note: a `value class` is a zero-cost wrapper. At runtime it's just the String, but
 * the compiler won't let you pass any old String (say, a card's *display name*) where an id
 * is expected. `@JvmInline` is required for value classes that run on the JVM.
 */
@JvmInline
value class CardId(val value: String) {
    override fun toString(): String = value
}

/**
 * Tactical roles. Four come from tactical shooters (entry, recon/initiation, control,
 * anchor); BREAKER is the lane-battler "win condition" that actually knocks down cores.
 *
 * Kotlin note: an `enum class` is a fixed set of named values; each value here also
 * carries a display [label].
 */
enum class Role(val label: String) {
    BREAKER("Breaker"), // walks to structures and breaks them
    STRIKER("Striker"), // fast entry damage
    RECON("Recon"), // ranged pressure; gets reveal and flash kits in V2
    CONTROL("Control"), // smokes and area denial
    ANCHOR("Anchor"), // holds ground: turrets now, traps in V2
}

/** Which enemies an attacker is allowed to pick as its target. */
enum class TargetFilter { ANY, TROOPS_ONLY, STRUCTURES_ONLY }

/**
 * The combat numbers shared by troops, buildings and cores.
 *
 * Units: distances in milli-tiles (1000 = 1 tile), times in ticks (1 tick = 50 ms).
 * Ranges are **gaps**, measured edge to edge between the two bodies, so a big core and a
 * small troop use the same rule.
 */
data class CombatStats(
    val maxHp: Int,
    val damage: Int,
    /** Ticks between attacks. */
    val hitSpeedTicks: Int,
    /** Attack range (gap). */
    val range: Int,
    /** How far it looks for something to attack (gap). */
    val sightRange: Int,
    /** Movement per tick; 0 for anything that can't walk. */
    val speedPerTick: Int,
    /** Body size. */
    val radius: Int,
    val targets: TargetFilter,
    /** 0 = single target; otherwise every enemy this close to the target is hit too. */
    val splashRadius: Int = 0,
) {
    // Kotlin note: an `init` block runs right after the constructor — a good place to reject
    // impossible data (from a typo or a bad balance file) before it can break a match.
    init {
        require(maxHp > 0) { "maxHp must be positive" }
        require(damage >= 0) { "damage can't be negative" }
        require(hitSpeedTicks > 0) { "hitSpeedTicks must be positive" }
        require(range >= 0 && sightRange >= range) { "sightRange must be at least range" }
        require(speedPerTick >= 0) { "speedPerTick can't be negative" }
        require(radius in 1..Rules.MAX_BODY_RADIUS) { "radius must be 1..${Rules.MAX_BODY_RADIUS}" }
        require(splashRadius >= 0) { "splashRadius can't be negative" }
    }
}

/**
 * What happens when a card is played.
 *
 * Kotlin note: a `sealed interface` has a fixed set of implementations, all known to the
 * compiler. A `when` over a CardKind must handle every one of them, so adding a new kind
 * later makes the compiler point at every place that needs updating.
 */
sealed interface CardKind

/** Spawns [count] copies of a unit at the drop point. */
data class TroopCard(val stats: CombatStats, val count: Int = 1) : CardKind {
    init {
        require(count in 1..MAX_SWARM_SIZE) { "count must be 1..$MAX_SWARM_SIZE" }
    }

    companion object {
        const val MAX_SWARM_SIZE = 5
    }
}

/** Places a structure that stands still and crumbles after [lifetimeTicks]. */
data class BuildingCard(val stats: CombatStats, val lifetimeTicks: Int) : CardKind {
    init {
        require(stats.speedPerTick == 0) { "buildings can't move" }
        require(lifetimeTicks > 0) { "lifetimeTicks must be positive" }
    }
}

/** Drops a smoke cloud that blocks line of sight for [durationTicks]. */
data class SmokeCard(val radius: Int, val durationTicks: Int) : CardKind

/**
 * After a [delayTicks] warning, damages every enemy in [radius].
 * Structures only take [structureDamagePercent]% of the [damage].
 */
data class StrikeCard(
    val radius: Int,
    val damage: Int,
    val structureDamagePercent: Int,
    val delayTicks: Int,
) : CardKind

/** Everything the game needs to know about one card. Plain data: no behaviour lives here. */
data class CardDefinition(
    val id: CardId,
    val name: String,
    val role: Role,
    val cost: Int,
    val kind: CardKind,
    val description: String,
) {
    init {
        require(cost in 1..Rules.MAX_CHARGE) { "cost must be 1..${Rules.MAX_CHARGE}" }
    }

    /** Abilities (smoke, strike) can land anywhere; troops and buildings only on your side. */
    val canDeployAnywhere: Boolean
        get() = kind is SmokeCard || kind is StrikeCard
}
