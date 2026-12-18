package com.clashvoid.engine.sim

import com.clashvoid.engine.content.BuildingCard
import com.clashvoid.engine.content.CardDefinition
import com.clashvoid.engine.content.CombatStats
import com.clashvoid.engine.content.StrikeCard
import com.clashvoid.engine.content.TroopCard

// Test-only shortcuts for reading a card's numbers, so tests stay correct when balance changes.

internal fun CardDefinition.stats(): CombatStats = when (val kind = kind) {
    is TroopCard -> kind.stats
    is BuildingCard -> kind.stats
    else -> error("$name has no combat stats")
}

internal fun CardDefinition.strike(): StrikeCard = kind as StrikeCard

internal fun CardDefinition.lifetime(): Int = (kind as BuildingCard).lifetimeTicks
