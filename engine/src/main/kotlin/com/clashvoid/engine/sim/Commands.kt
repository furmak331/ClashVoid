package com.clashvoid.engine.sim

import com.clashvoid.engine.content.CardId
import com.clashvoid.engine.math.Vec

/**
 * Something a player asks the engine to do. Commands are the ONLY way a player can change
 * the match, so "seed + the list of commands per tick" fully describes a game — that's
 * what a replay file will store in V2.
 */
sealed interface Command {
    val team: Team
}

/** Play [cardId] from [team]'s hand at [position]. */
data class Deploy(
    override val team: Team,
    val cardId: CardId,
    val position: Vec,
) : Command

/** Why the engine refused a command. Nothing in the match changes when a command is rejected. */
enum class RejectReason {
    MATCH_OVER,
    NOT_IN_HAND,
    NOT_ENOUGH_CHARGE,
    OUT_OF_BOUNDS,
    OUTSIDE_DEPLOY_ZONE,
}

/** How a match ended. */
enum class EndReason { VOID_CORE_DESTROYED, TIME_UP }

/** The final score. [winner] is null for a draw. */
data class MatchResult(
    val winner: Team?,
    val blueCrowns: Int,
    val redCrowns: Int,
    val reason: EndReason,
)

/**
 * Things that happened during one tick, in the order they happened. The engine reports
 * them; it never acts on them. The UI will turn them into sounds, haptics, tracer lines and
 * TalkBack announcements, and V2 will turn them into replay timeline markers.
 *
 * Kotlin note: nesting the event classes inside the sealed interface lets callers write
 * `GameEvent.Hit` — it reads well and keeps the names grouped.
 */
sealed interface GameEvent {
    data class CardPlayed(val team: Team, val cardId: CardId, val position: Vec) : GameEvent

    data class CommandRejected(val command: Command, val reason: RejectReason) : GameEvent

    /** A direct hit (instant, like a hitscan shot). Splash damage on bystanders isn't listed. */
    data class Hit(val attackerId: Int, val targetId: Int, val damage: Int) : GameEvent

    data class StrikeLanded(val team: Team, val center: Vec, val radius: Int) : GameEvent

    data class EntityDestroyed(
        val entityId: Int,
        val team: Team,
        val kind: EntityKind,
        val cardId: CardId?,
    ) : GameEvent

    /** [team] now has [crowns] crowns. */
    data class CrownScored(val team: Team, val crowns: Int) : GameEvent

    data class VoidCoreActivated(val team: Team) : GameEvent

    // Kotlin note: a `data object` is a singleton with a nice toString(). This event carries
    // no data, so one shared instance is enough.
    data object DoubleChargeStarted : GameEvent

    data class MatchEnded(val result: MatchResult) : GameEvent
}
