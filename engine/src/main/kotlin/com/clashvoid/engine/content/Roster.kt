package com.clashvoid.engine.content

import com.clashvoid.engine.Rules

/**
 * The 8 launch cards, plus the stats of the two core types.
 *
 * These are the bundled defaults. In Milestone 3 the agents.json balance feed can override
 * the same numbers, which is why everything here is plain data and not behaviour.
 *
 * Reading the numbers: 1_000 = 1 tile. `ticks(millis = 1_500)` = 1.5 seconds.
 * `perTick(milliTilesPerSecond = 1_000)` = a speed of 1 tile per second.
 */
object Roster {

    // ---- Cores (the towers each side starts with) -------------------------------------

    /** Two per side, one per lane. Losing one gives the enemy a crown. */
    val SIDE_CORE = CombatStats(
        maxHp = 3_000,
        damage = 100,
        hitSpeedTicks = ticks(millis = 800),
        range = 6_500,
        sightRange = 6_500,
        speedPerTick = 0,
        radius = 1_500,
        targets = TargetFilter.TROOPS_ONLY,
    )

    /** The main core. Sleeps until it's hit or one of its side cores falls. Losing it = 3 crowns. */
    val VOID_CORE = CombatStats(
        maxHp = 4_800,
        damage = 110,
        hitSpeedTicks = ticks(millis = 1_000),
        range = 6_000,
        sightRange = 6_000,
        speedPerTick = 0,
        radius = 2_000,
        targets = TargetFilter.TROOPS_ONLY,
    )

    // ---- Cards -------------------------------------------------------------------------

    val RAMPART = CardDefinition(
        id = CardId("rampart"),
        name = "Rampart",
        role = Role.BREAKER,
        cost = 5,
        kind = TroopCard(
            CombatStats(
                maxHp = 3_400,
                damage = 210,
                hitSpeedTicks = ticks(millis = 1_500),
                range = 1_200,
                sightRange = 7_000,
                speedPerTick = perTick(milliTilesPerSecond = 700),
                radius = 750,
                targets = TargetFilter.STRUCTURES_ONLY,
            ),
        ),
        description = "Slow armored breaker. Ignores troops and walks straight at structures.",
    )

    val KESTREL = CardDefinition(
        id = CardId("kestrel"),
        name = "Kestrel",
        role = Role.STRIKER,
        cost = 3,
        kind = TroopCard(
            CombatStats(
                maxHp = 850,
                damage = 170,
                hitSpeedTicks = ticks(millis = 1_100),
                range = 900,
                sightRange = 5_500,
                speedPerTick = perTick(milliTilesPerSecond = 1_800),
                radius = 450,
                targets = TargetFilter.ANY,
            ),
        ),
        description = "Very fast blade fighter. Punishes ranged units left unguarded.",
    )

    val WASP_DRONES = CardDefinition(
        id = CardId("wasp_drones"),
        name = "Wasp Drones",
        role = Role.STRIKER,
        cost = 3,
        kind = TroopCard(
            CombatStats(
                maxHp = 190,
                damage = 55,
                hitSpeedTicks = ticks(millis = 1_000),
                range = 700,
                sightRange = 5_500,
                speedPerTick = perTick(milliTilesPerSecond = 1_400),
                radius = 300,
                targets = TargetFilter.ANY,
            ),
            count = 4,
        ),
        description = "Four fast drones. Shred breakers, but melt to splash.",
    )

    val LARK = CardDefinition(
        id = CardId("lark"),
        name = "Lark",
        role = Role.RECON,
        cost = 4,
        kind = TroopCard(
            CombatStats(
                maxHp = 620,
                damage = 175,
                hitSpeedTicks = ticks(millis = 1_300),
                range = 5_500,
                sightRange = 6_000,
                speedPerTick = perTick(milliTilesPerSecond = 1_000),
                radius = 450,
                targets = TargetFilter.ANY,
            ),
        ),
        description = "Long-range marksman. Needs a clear line of sight: smoke shuts her down.",
    )

    val EMBER = CardDefinition(
        id = CardId("ember"),
        name = "Ember",
        role = Role.RECON,
        cost = 4,
        kind = TroopCard(
            CombatStats(
                maxHp = 700,
                damage = 120,
                hitSpeedTicks = ticks(millis = 1_600),
                range = 4_500,
                sightRange = 5_500,
                speedPerTick = perTick(milliTilesPerSecond = 1_000),
                radius = 450,
                targets = TargetFilter.ANY,
                splashRadius = 1_200,
            ),
        ),
        description = "Lobs incendiary rounds that hit everything around the target.",
    )

    val SPIRE = CardDefinition(
        id = CardId("spire"),
        name = "Spire",
        role = Role.ANCHOR,
        cost = 4,
        kind = BuildingCard(
            CombatStats(
                maxHp = 1_100,
                damage = 95,
                hitSpeedTicks = ticks(millis = 900),
                range = 5_500,
                sightRange = 5_500,
                speedPerTick = 0,
                radius = 900,
                targets = TargetFilter.TROOPS_ONLY,
            ),
            lifetimeTicks = ticks(millis = 30_000),
        ),
        description = "Defensive turret for 30 s. Pulls breakers off course. Blind in smoke.",
    )

    val VEIL = CardDefinition(
        id = CardId("veil"),
        name = "Veil",
        role = Role.CONTROL,
        cost = 2,
        kind = SmokeCard(radius = 2_500, durationTicks = ticks(millis = 8_000)),
        description = "Smoke cloud for 8 s. Nothing sees through it beyond arm's reach.",
    )

    val VOID_STRIKE = CardDefinition(
        id = CardId("void_strike"),
        name = "Void Strike",
        role = Role.CONTROL,
        cost = 4,
        kind = StrikeCard(
            radius = 2_500,
            damage = 420,
            structureDamagePercent = 30,
            delayTicks = ticks(millis = 600),
        ),
        description = "Blasts an area after a short warning. Hits whatever hides in smoke.",
    )

    /** The default deck: all 8 cards. Average cost 3.6. */
    val cards: List<CardDefinition> = listOf(
        RAMPART, KESTREL, WASP_DRONES, LARK, EMBER, SPIRE, VEIL, VOID_STRIKE,
    )

    /** Looks a card up by id, or returns null if there's no such card. */
    fun byId(id: CardId): CardDefinition? = cards.firstOrNull { it.id == id }
}

/** Milliseconds → ticks. Fails fast if the value isn't a whole number of 50 ms ticks. */
internal fun ticks(millis: Int): Int {
    require(millis % Rules.TICK_MILLIS == 0) {
        "$millis ms is not a whole number of ${Rules.TICK_MILLIS} ms ticks"
    }
    return millis / Rules.TICK_MILLIS
}

/** A speed in milli-tiles per second → milli-tiles per tick. */
internal fun perTick(milliTilesPerSecond: Int): Int {
    require(milliTilesPerSecond % Rules.TICKS_PER_SECOND == 0) {
        "$milliTilesPerSecond is not a whole number of milli-tiles per tick"
    }
    return milliTilesPerSecond / Rules.TICKS_PER_SECOND
}
