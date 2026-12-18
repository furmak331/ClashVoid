package com.clashvoid.app.lab

import com.clashvoid.engine.Rules
import com.clashvoid.engine.content.BuildingCard
import com.clashvoid.engine.content.CardDefinition
import com.clashvoid.engine.content.CombatStats
import com.clashvoid.engine.content.SmokeCard
import com.clashvoid.engine.content.StrikeCard
import com.clashvoid.engine.content.TroopCard

/**
 * Turns the engine's raw numbers (milli-tiles, ticks) into words for the screen and TalkBack.
 *
 * Deliberately plain Kotlin with no Android imports, so it's covered by fast JVM unit tests.
 */
object CardText {

    /** Short type label shown on the card, e.g. "Troop ×4" or "Building". */
    fun typeLabel(card: CardDefinition): String = when (val kind = card.kind) {
        is TroopCard -> if (kind.count > 1) "Troop ×${kind.count}" else "Troop"
        is BuildingCard -> "Building"
        is SmokeCard -> "Smoke"
        is StrikeCard -> "Strike"
    }

    /** The key numbers on one line, e.g. "HP 850 · DMG 170 every 1.1 s · Range 0.9 tiles · Speed 1.8 tiles/s". */
    fun statsLine(card: CardDefinition): String = when (val kind = card.kind) {
        is TroopCard -> unitStats(kind.stats) + " · Speed ${tiles(kind.stats.speedPerTick * Rules.TICKS_PER_SECOND)}/s"
        is BuildingCard -> unitStats(kind.stats) + " · Lasts ${seconds(kind.lifetimeTicks)}"
        is SmokeCard -> "Radius ${tiles(kind.radius)} · Lasts ${seconds(kind.durationTicks)}"
        is StrikeCard ->
            "DMG ${kind.damage} (${kind.structureDamagePercent}% to structures) · " +
                "Radius ${tiles(kind.radius)} · Lands after ${seconds(kind.delayTicks)}"
    }

    /**
     * Everything TalkBack should say about a card, as one natural sentence.
     * Symbols like "×" and "·" read badly aloud, so this version uses words only.
     */
    fun spokenSummary(card: CardDefinition): String {
        val type = when (val kind = card.kind) {
            is TroopCard -> if (kind.count > 1) "squad of ${kind.count} troops" else "troop"
            is BuildingCard -> "building"
            is SmokeCard -> "smoke ability"
            is StrikeCard -> "strike ability"
        }
        return "${card.name}. ${card.role.label}, $type. Costs ${card.cost} charge. ${card.description}"
    }

    /** 5_500 milli-tiles → "5.5 tiles". */
    fun tiles(milliTiles: Int): String = "${oneDecimal(milliTiles, per = 1_000)} tiles"

    /** 26 ticks → "1.3 s". */
    fun seconds(ticks: Int): String = "${oneDecimal(ticks * Rules.TICK_MILLIS, per = 1_000)} s"

    private fun unitStats(stats: CombatStats): String =
        "HP ${stats.maxHp} · DMG ${stats.damage} every ${seconds(stats.hitSpeedTicks)} · Range ${tiles(stats.range)}"

    /**
     * value ÷ per, with at most one decimal: (5_500, 1_000) → "5.5", (3_000, 1_000) → "3".
     * Whole-number math, so the output never depends on the phone's language settings.
     */
    private fun oneDecimal(value: Int, per: Int): String {
        val whole = value / per
        val tenth = value % per * 10 / per
        return if (tenth == 0) "$whole" else "$whole.$tenth"
    }
}
