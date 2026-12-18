package com.clashvoid.engine.sim

import com.clashvoid.engine.content.CardId
import com.clashvoid.engine.content.CombatStats
import com.clashvoid.engine.math.Vec

/** What kind of body something is. BUILDING = placed by a card; cores are the starting towers. */
enum class EntityKind {
    TROOP,
    BUILDING,
    SIDE_CORE,
    VOID_CORE,
    ;

    /** Buildings and cores are "structures": breakers hunt them, turrets ignore them. */
    val isStructure: Boolean
        get() = this != TROOP
}

/**
 * Something alive on the arena: a troop, a placed building, or a core.
 *
 * This class is **mutable on purpose**. The engine changes positions, HP and timers many
 * times per second, and copying immutable objects every tick would be wasteful. The mutation
 * is contained: the class is `internal` (only the :engine module can see it), and everything
 * outside the engine only ever gets the read-only [EntityView] copies inside a [WorldSnapshot].
 *
 * Kotlin note: `internal` = visible anywhere inside this Gradle module, invisible to :app.
 */
internal class Entity(
    val id: Int,
    val team: Team,
    val kind: EntityKind,
    /** The card that spawned it; null for cores. */
    val cardId: CardId?,
    val stats: CombatStats,
    var position: Vec,
) {
    var hp: Int = stats.maxHp

    /** Who it's currently aiming at (an entity id), or null. */
    var targetId: Int? = null

    /** Ticks until the weapon is ready again. 0 = ready. */
    var cooldownTicks: Int = 0

    /** Ticks until it finishes landing; it can't move or attack before that. */
    var deployTicksLeft: Int = 0

    /** Only card-placed buildings expire; null means "lives until destroyed". */
    var lifetimeTicksLeft: Int? = null

    /** Void Cores start asleep (false) and wake up when provoked. Everything else starts awake. */
    var isActive: Boolean = kind != EntityKind.VOID_CORE

    val isAlive: Boolean
        get() = hp > 0

    val canMove: Boolean
        get() = stats.speedPerTick > 0

    /**
     * True if the gap between the two bodies (edge to edge) is at most [gap].
     * Same squared-distance trick as everywhere else: no square root needed.
     */
    fun isWithinGap(other: Entity, gap: Int): Boolean {
        val reach = (gap + stats.radius + other.stats.radius).toLong()
        return position.distanceSquaredTo(other.position) <= reach * reach
    }

    fun toView(): EntityView = EntityView(
        id = id,
        team = team,
        kind = kind,
        cardId = cardId,
        position = position,
        hp = hp,
        maxHp = stats.maxHp,
        radius = stats.radius,
        targetId = targetId,
        isDeploying = deployTicksLeft > 0,
        isActive = isActive,
    )
}

/** A smoke cloud on the field. Like a real smoke, it blocks sight for BOTH teams. */
internal class Smoke(
    val id: Int,
    val team: Team,
    val center: Vec,
    val radius: Int,
    var ticksLeft: Int,
)

/** A strike that has been called in but hasn't landed yet (the red warning circle). */
internal class PendingStrike(
    val id: Int,
    val team: Team,
    val center: Vec,
    val radius: Int,
    val damage: Int,
    val structureDamagePercent: Int,
    var ticksLeft: Int,
)
