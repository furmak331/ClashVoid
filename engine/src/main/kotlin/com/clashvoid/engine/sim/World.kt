package com.clashvoid.engine.sim

import com.clashvoid.engine.Rules
import com.clashvoid.engine.content.BuildingCard
import com.clashvoid.engine.content.CardDefinition
import com.clashvoid.engine.content.CardId
import com.clashvoid.engine.content.CombatStats
import com.clashvoid.engine.content.SmokeCard
import com.clashvoid.engine.content.StrikeCard
import com.clashvoid.engine.content.TargetFilter
import com.clashvoid.engine.content.TroopCard
import com.clashvoid.engine.math.DeterministicRandom
import com.clashvoid.engine.math.Vec

/**
 * The ClashVoid simulation. It owns the whole match and advances it one 50 ms tick at a time.
 *
 * **Determinism contract**: the same [MatchConfig] plus the same commands on the same ticks
 * always produce exactly the same match, on any device. Four rules make that true:
 *  1. Time only moves when [step] is called. There's no clock in here.
 *  2. All randomness comes from one seeded [DeterministicRandom].
 *  3. All math uses whole numbers.
 *  4. Every loop runs in a fixed order (entity id order) and every tie is broken by id.
 *
 * The class knows nothing about Android, Compose or the screen. It's plain Kotlin, so the
 * whole game can be unit-tested on a laptop in milliseconds.
 */
class World(private val config: MatchConfig) {

    /** Ticks completed so far (20 per second). */
    var tick: Int = 0
        private set // Kotlin note: anyone can read `tick`; only World can change it.

    /** Null while the match is running. */
    var result: MatchResult? = null
        private set

    val isOver: Boolean
        get() = result != null

    private val random = DeterministicRandom(config.seed)

    // Built in a fixed order (BLUE, then RED) so both shuffles always use the same random numbers.
    // Kotlin note: `A to B` builds a Pair; mapOf keeps entries in the order they're given.
    private val players: Map<Team, PlayerState> = mapOf(
        Team.BLUE to PlayerState(Team.BLUE, config.blueDeck, random, config.shuffleDecks),
        Team.RED to PlayerState(Team.RED, config.redDeck, random, config.shuffleDecks),
    )

    /**
     * Every living entity, keyed by id. A LinkedHashMap gives O(1) lookup by id AND iterates in
     * insertion order, which is id order because ids only ever go up. A stable iteration order
     * is one of the pillars of determinism (a plain HashMap promises no order at all).
     */
    private val entities = LinkedHashMap<Int, Entity>()

    /** The six starting structures. Destroyed ones stay in this list; we skip them. */
    private val cores = mutableListOf<Entity>()

    private val smokes = mutableListOf<Smoke>()
    private val strikes = mutableListOf<PendingStrike>()
    private val grid = SpatialGrid(cellSize = GRID_CELL_SIZE, width = Arena.WIDTH, height = Arena.HEIGHT)
    private var nextId = 1

    init {
        if (config.withCores) {
            for (team in Team.entries) spawnCores(team)
        }
    }

    // -----------------------------------------------------------------------------------------
    // The step: one tick of the game loop
    // -----------------------------------------------------------------------------------------

    /**
     * Advances the match by one tick (50 ms) and returns what happened during it.
     *
     * [commands] are the cards played this tick. They're applied in list order, so callers
     * must always build the list the same way (the game screen adds BLUE's, then RED's).
     */
    fun step(commands: List<Command> = emptyList()): List<GameEvent> {
        val events = mutableListOf<GameEvent>()
        if (isOver) {
            for (command in commands) events += GameEvent.CommandRejected(command, RejectReason.MATCH_OVER)
            return events
        }
        if (tick == Rules.DOUBLE_CHARGE_FROM_TICK) events += GameEvent.DoubleChargeStarted

        // 1. Clocks: landing timers, weapon cooldowns, building lifetimes, smoke and strike timers.
        val landingStrikes = advanceTimers()

        // 2. Charge trickles in (twice as fast in the last minute).
        val regenRate = if (tick >= Rules.DOUBLE_CHARGE_FROM_TICK) 2 else 1
        for (player in players.values) player.regenerate(regenRate)

        // 3. The players' commands: cards are paid for and their effects appear.
        for (command in commands) applyCommand(command, events)

        // 4. File everyone into the grid so "who's near me?" questions are fast.
        grid.rebuild(entities.values)

        // 5. Decide: everyone looks at the SAME frozen state and picks one action.
        //    Kotlin note: mapNotNull runs the lambda on every item and drops the null results.
        val decisions = entities.values.mapNotNull { decide(it) }

        // 6. Resolve as if everything happened at the same instant: attacks and landing strikes
        //    deal damage first (against start-of-tick positions), then the movers move.
        //    A unit killed this tick still lands the shot it already decided on, so who wins a
        //    trade never depends on which unit happens to be processed first.
        for (attack in decisions.filterIsInstance<Decision.Attack>()) resolveAttack(attack, events)
        for (strike in landingStrikes) resolveStrike(strike, events)
        for (move in decisions.filterIsInstance<Decision.Move>()) {
            if (move.entity.isAlive) move.entity.position = move.to
        }

        // 7. Remove the destroyed, award crowns, check for a knockout.
        removeDestroyed(events)

        // 8. The tick is complete.
        tick += 1
        if (!isOver && tick >= Rules.MATCH_TICKS) finishOnTime(events)
        return events
    }

    // -----------------------------------------------------------------------------------------
    // Read-only views
    // -----------------------------------------------------------------------------------------

    /** An immutable copy of the current state, for the UI, the AI and tests. O(n). */
    fun snapshot(): WorldSnapshot = WorldSnapshot(
        tick = tick,
        entities = entities.values.map { it.toView() },
        smokes = smokes.map { SmokeView(it.id, it.team, it.center, it.radius, it.ticksLeft) },
        strikes = strikes.map { StrikeView(it.id, it.team, it.center, it.radius, it.ticksLeft) },
        blue = playerView(Team.BLUE),
        red = playerView(Team.RED),
        result = result,
    )

    /**
     * A 64-bit fingerprint of everything that can influence the rest of the match.
     * If two worlds have equal hashes on every tick, they played the same game.
     */
    fun stateHash(): Long {
        val hash = StateHasher()
        hash.add(tick)
        hash.add(nextId)
        hash.add(random.state)
        for (entity in entities.values) {
            hash.add(entity.id)
            hash.add(entity.team.ordinal)
            hash.add(entity.kind.ordinal)
            hash.add(entity.position.x)
            hash.add(entity.position.y)
            hash.add(entity.hp)
            hash.add(entity.targetId ?: -1)
            hash.add(entity.cooldownTicks)
            hash.add(entity.deployTicksLeft)
            hash.add(entity.lifetimeTicksLeft ?: -1)
            hash.add(entity.isActive)
        }
        for (smoke in smokes) {
            hash.add(smoke.id)
            hash.add(smoke.center.x)
            hash.add(smoke.center.y)
            hash.add(smoke.ticksLeft)
        }
        for (strike in strikes) {
            hash.add(strike.id)
            hash.add(strike.center.x)
            hash.add(strike.center.y)
            hash.add(strike.ticksLeft)
        }
        for (team in Team.entries) {
            val player = players.getValue(team)
            hash.add(player.charge)
            hash.add(player.regenProgress)
            hash.add(player.crowns)
            for (card in player.cards.handCards) hash.add(card.id.value)
            for (card in player.cards.queueCards) hash.add(card.id.value)
        }
        hash.add(result?.winner?.ordinal ?: -1)
        hash.add(isOver)
        return hash.value
    }

    // -----------------------------------------------------------------------------------------
    // Commands and spawning
    // -----------------------------------------------------------------------------------------

    private fun applyCommand(command: Command, events: MutableList<GameEvent>) {
        // Kotlin note: a `when` over a sealed interface must handle every case. Today there's
        // only Deploy; when V2 adds an "activate ult" command, the compiler sends us back here.
        when (command) {
            is Deploy -> deploy(command, events)
        }
    }

    /** Checks a card play, then pays for it and puts it on the field. */
    private fun deploy(command: Deploy, events: MutableList<GameEvent>) {
        val player = players.getValue(command.team)
        val slot = player.cards.slotOf(command.cardId)
        if (slot < 0) {
            events += GameEvent.CommandRejected(command, RejectReason.NOT_IN_HAND)
            return
        }
        val card = player.cards.cardAt(slot)
        val problem: RejectReason? = when {
            player.charge < card.cost -> RejectReason.NOT_ENOUGH_CHARGE
            !Arena.isInBounds(command.position) -> RejectReason.OUT_OF_BOUNDS
            !card.canDeployAnywhere && !Arena.isInDeployZone(command.team, command.position) ->
                RejectReason.OUTSIDE_DEPLOY_ZONE
            else -> null
        }
        if (problem != null) {
            events += GameEvent.CommandRejected(command, problem)
            return
        }
        player.charge -= card.cost
        player.cards.play(slot)
        place(command.team, card, command.position, keepInDeployZone = true)
        events += GameEvent.CardPlayed(command.team, card.id, command.position)
    }

    /**
     * Puts a card's effect on the field and returns the ids of whatever it created.
     * No hand, charge or zone checks in here: [deploy] already did them.
     */
    private fun place(team: Team, card: CardDefinition, at: Vec, keepInDeployZone: Boolean): List<Int> =
        // Kotlin note: `when (val kind = card.kind)` names the value, and inside each branch
        // the compiler already knows its exact type (a "smart cast"), so `kind.stats` works.
        when (val kind = card.kind) {
            is TroopCard -> formation(kind.count).map { offset ->
                val spot = if (keepInDeployZone) {
                    Arena.clampToDeployZone(team, at + offset)
                } else {
                    Arena.clampToBounds(at + offset)
                }
                spawn(team, EntityKind.TROOP, card.id, kind.stats, spot).id
            }
            is BuildingCard -> {
                val building = spawn(team, EntityKind.BUILDING, card.id, kind.stats, at)
                building.lifetimeTicksLeft = kind.lifetimeTicks
                listOf(building.id)
            }
            is SmokeCard -> {
                val smoke = Smoke(nextId++, team, at, kind.radius, kind.durationTicks)
                smokes += smoke
                listOf(smoke.id)
            }
            is StrikeCard -> {
                val strike = PendingStrike(
                    id = nextId++,
                    team = team,
                    center = at,
                    radius = kind.radius,
                    damage = kind.damage,
                    structureDamagePercent = kind.structureDamagePercent,
                    ticksLeft = kind.delayTicks,
                )
                strikes += strike
                listOf(strike.id)
            }
        }

    /** Where each copy of a troop card lands, relative to the drop point. */
    private fun formation(count: Int): List<Vec> =
        if (count == 1) listOf(Vec(0, 0)) else SWARM_FORMATION.take(count)

    private fun spawn(team: Team, kind: EntityKind, cardId: CardId?, stats: CombatStats, at: Vec): Entity {
        // Kotlin note: `nextId++` uses the current value, then increases it by one.
        val entity = Entity(id = nextId++, team = team, kind = kind, cardId = cardId, stats = stats, position = at)
        if (kind == EntityKind.TROOP || kind == EntityKind.BUILDING) entity.deployTicksLeft = Rules.DEPLOY_TICKS
        entities[entity.id] = entity
        return entity
    }

    private fun spawnCores(team: Team) {
        for (position in Arena.sideCorePositions(team)) {
            cores += spawn(team, EntityKind.SIDE_CORE, cardId = null, stats = config.sideCore, at = position)
        }
        val voidCorePosition = Arena.voidCorePosition(team)
        cores += spawn(team, EntityKind.VOID_CORE, cardId = null, stats = config.voidCore, at = voidCorePosition)
    }

    // -----------------------------------------------------------------------------------------
    // Timers
    // -----------------------------------------------------------------------------------------

    /** Counts every timer down by one tick. Returns the strikes that land this tick. */
    private fun advanceTimers(): List<PendingStrike> {
        for (entity in entities.values) {
            if (entity.deployTicksLeft > 0) entity.deployTicksLeft -= 1
            if (entity.cooldownTicks > 0) entity.cooldownTicks -= 1
            // Kotlin note: copying the nullable property into a local `val` lets the compiler
            // smart-cast it to a plain Int after the null check. It can't do that for a `var`
            // property directly, because the value could change between the check and the use.
            val lifetime = entity.lifetimeTicksLeft
            if (lifetime != null) {
                entity.lifetimeTicksLeft = lifetime - 1
                if (lifetime - 1 <= 0) entity.hp = 0 // the building crumbles
            }
        }
        for (smoke in smokes) smoke.ticksLeft -= 1
        smokes.removeAll { it.ticksLeft <= 0 }

        for (strike in strikes) strike.ticksLeft -= 1
        val landing = strikes.filter { it.ticksLeft <= 0 }
        strikes.removeAll { it.ticksLeft <= 0 }
        return landing
    }

    // -----------------------------------------------------------------------------------------
    // Decisions: targeting and movement
    // -----------------------------------------------------------------------------------------

    /**
     * What [entity] wants to do this tick, judged only on the frozen start-of-tick state.
     * The only thing it may change is its own bookkeeping (which target it's tracking).
     */
    private fun decide(entity: Entity): Decision? {
        if (!entity.isAlive || !entity.isActive || entity.deployTicksLeft > 0) return null

        val target = chooseTarget(entity)
        entity.targetId = target?.id

        if (target != null && entity.isWithinGap(target, entity.stats.range)) {
            // In range: fire if the weapon is ready, otherwise hold position and wait.
            return if (entity.cooldownTicks == 0) Decision.Attack(entity, target) else null
        }
        if (!entity.canMove) return null

        // Kotlin note: `?:` (the "Elvis operator") means "if the left side is null, use the right".
        val goal = target?.position ?: defaultGoal(entity)
        val waypoint = Arena.nextWaypoint(entity.position, goal)
        return Decision.Move(entity, entity.position.stepToward(waypoint, entity.stats.speedPerTick))
    }

    /**
     * Targeting in two rules:
     *  1. Lock-on: if you're already in range of your current target, keep hitting it.
     *  2. Otherwise pick the closest legal enemy you can see within sight range.
     *     Ties go to the lowest id, so the choice never depends on list order.
     *
     * Cost: one grid query, then O(k) candidates, each with an O(S) smoke check.
     */
    private fun chooseTarget(entity: Entity): Entity? {
        // Kotlin note: `?.let { }` runs the block only when the value isn't null.
        val current = entity.targetId?.let { entities[it] }
        if (current != null &&
            isLegalTarget(entity, current) &&
            entity.isWithinGap(current, entity.stats.range) &&
            canSee(entity, current, smokes)
        ) {
            return current
        }

        val searchRadius = entity.stats.sightRange + entity.stats.radius + Rules.MAX_BODY_RADIUS
        return grid.candidatesNear(entity.position, searchRadius)
            .filter { candidate ->
                isLegalTarget(entity, candidate) &&
                    entity.isWithinGap(candidate, entity.stats.sightRange) &&
                    canSee(entity, candidate, smokes)
            }
            .minWithOrNull(compareBy<Entity>({ entity.position.distanceSquaredTo(it.position) }, { it.id }))
    }

    /** Alive, on the other team, and allowed by the attacker's [TargetFilter]. */
    private fun isLegalTarget(attacker: Entity, candidate: Entity): Boolean {
        if (!candidate.isAlive || candidate.team == attacker.team) return false
        return when (attacker.stats.targets) {
            TargetFilter.ANY -> true
            TargetFilter.TROOPS_ONLY -> !candidate.kind.isStructure
            TargetFilter.STRUCTURES_ONLY -> candidate.kind.isStructure
        }
    }

    /** Where a unit walks when it has nothing to fight: the enemy core in its lane, then the Void Core. */
    private fun defaultGoal(entity: Entity): Vec {
        val enemy = entity.team.opponent
        val onLeftLane = entity.position.x < Arena.CENTER_X
        val laneCore = cores.firstOrNull {
            it.isAlive && it.team == enemy && it.kind == EntityKind.SIDE_CORE &&
                (it.position.x < Arena.CENTER_X) == onLeftLane
        }
        // In a sandbox with no cores, just head for where the enemy Void Core would be.
        return (laneCore ?: voidCoreOf(enemy))?.position ?: Arena.voidCorePosition(enemy)
    }

    // -----------------------------------------------------------------------------------------
    // Damage
    // -----------------------------------------------------------------------------------------

    private fun resolveAttack(attack: Decision.Attack, events: MutableList<GameEvent>) {
        val attacker = attack.entity
        val target = attack.target
        val stats = attacker.stats
        attacker.cooldownTicks = stats.hitSpeedTicks
        events += GameEvent.Hit(attacker.id, target.id, stats.damage)
        if (stats.splashRadius == 0) {
            dealDamage(target, stats.damage, events)
        } else {
            for (victim in enemiesInBlast(attacker.team, target.position, stats.splashRadius)) {
                dealDamage(victim, stats.damage, events)
            }
        }
    }

    private fun resolveStrike(strike: PendingStrike, events: MutableList<GameEvent>) {
        events += GameEvent.StrikeLanded(strike.team, strike.center, strike.radius)
        for (victim in enemiesInBlast(strike.team, strike.center, strike.radius)) {
            val damage = if (victim.kind.isStructure) {
                strike.damage * strike.structureDamagePercent / 100
            } else {
                strike.damage
            }
            dealDamage(victim, damage, events)
        }
    }

    /** Enemies of [team] whose bodies overlap the circle of [radius] around [center]. */
    private fun enemiesInBlast(team: Team, center: Vec, radius: Int): List<Entity> =
        grid.candidatesNear(center, radius + Rules.MAX_BODY_RADIUS).filter { candidate ->
            val reach = (radius + candidate.stats.radius).toLong()
            candidate.team != team && center.distanceSquaredTo(candidate.position) <= reach * reach
        }

    private fun dealDamage(target: Entity, amount: Int, events: MutableList<GameEvent>) {
        target.hp = (target.hp - amount).coerceAtLeast(0)
        if (target.kind == EntityKind.VOID_CORE) wake(target, events)
    }

    private fun wake(voidCore: Entity, events: MutableList<GameEvent>) {
        if (voidCore.isActive) return
        voidCore.isActive = true
        events += GameEvent.VoidCoreActivated(voidCore.team)
    }

    private fun voidCoreOf(team: Team): Entity? =
        cores.firstOrNull { it.isAlive && it.team == team && it.kind == EntityKind.VOID_CORE }

    // -----------------------------------------------------------------------------------------
    // Destruction, crowns and the end of the match
    // -----------------------------------------------------------------------------------------

    private fun removeDestroyed(events: MutableList<GameEvent>) {
        val destroyed = entities.values.filter { !it.isAlive }
        for (entity in destroyed) {
            entities.remove(entity.id)
            events += GameEvent.EntityDestroyed(entity.id, entity.team, entity.kind, entity.cardId)
            if (entity.kind == EntityKind.SIDE_CORE) {
                val scorer = players.getValue(entity.team.opponent)
                scorer.crowns += 1
                events += GameEvent.CrownScored(entity.team.opponent, scorer.crowns)
                voidCoreOf(entity.team)?.let { wake(it, events) } // losing a side core wakes the Void Core
            }
        }
        // A destroyed Void Core is a knockout: 3 crowns and the match ends. Both at once = draw.
        val knockedOut = destroyed.filter { it.kind == EntityKind.VOID_CORE }.map { it.team }
        if (knockedOut.isNotEmpty()) {
            for (loser in knockedOut) players.getValue(loser.opponent).crowns = 3
            val winner = if (knockedOut.size == 1) knockedOut.single().opponent else null
            finish(winner, EndReason.VOID_CORE_DESTROYED, events)
        }
    }

    private fun finishOnTime(events: MutableList<GameEvent>) {
        val blueCrowns = players.getValue(Team.BLUE).crowns
        val redCrowns = players.getValue(Team.RED).crowns
        val winner = when {
            blueCrowns > redCrowns -> Team.BLUE
            redCrowns > blueCrowns -> Team.RED
            else -> null // equal crowns: a draw (V2 adds overtime)
        }
        finish(winner, EndReason.TIME_UP, events)
    }

    private fun finish(winner: Team?, reason: EndReason, events: MutableList<GameEvent>) {
        val outcome = MatchResult(
            winner = winner,
            blueCrowns = players.getValue(Team.BLUE).crowns,
            redCrowns = players.getValue(Team.RED).crowns,
            reason = reason,
        )
        result = outcome
        events += GameEvent.MatchEnded(outcome)
    }

    private fun playerView(team: Team): PlayerView {
        val player = players.getValue(team)
        return PlayerView(
            team = team,
            charge = player.charge,
            regenProgress = player.regenProgress,
            hand = player.cards.handCards.map { it.id },
            nextCard = player.cards.nextCard.id,
            crowns = player.crowns,
        )
    }

    // -----------------------------------------------------------------------------------------
    // Test hooks. `internal` = usable by this module's tests, invisible to the app.
    // -----------------------------------------------------------------------------------------

    /** Puts [card]'s effect on the field for [team], skipping the hand, charge and zone rules. */
    internal fun debugPlace(team: Team, card: CardDefinition, at: Vec, skipLanding: Boolean = true): List<Int> {
        val ids = place(team, card, at, keepInDeployZone = false)
        if (skipLanding) {
            for (id in ids) entities[id]?.deployTicksLeft = 0
        }
        return ids
    }

    internal fun debugSetCharge(team: Team, charge: Int) {
        players.getValue(team).charge = charge
    }

    // -----------------------------------------------------------------------------------------

    /** The one action an entity chose this tick. */
    private sealed interface Decision {
        val entity: Entity

        data class Move(override val entity: Entity, val to: Vec) : Decision

        data class Attack(override val entity: Entity, val target: Entity) : Decision
    }

    private companion object {
        /** 3 × 3 tiles per cell: a 6 × 11 grid over the arena. */
        const val GRID_CELL_SIZE = 3_000

        /** Where the copies of a swarm card land, relative to the drop point. */
        val SWARM_FORMATION = listOf(Vec(-500, -500), Vec(500, -500), Vec(-500, 500), Vec(500, 500), Vec(0, 0))
    }
}
