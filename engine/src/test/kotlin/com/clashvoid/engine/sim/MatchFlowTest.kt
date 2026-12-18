package com.clashvoid.engine.sim

import com.clashvoid.engine.Rules
import com.clashvoid.engine.content.Roster
import com.clashvoid.engine.demo.DemoMatch
import com.clashvoid.engine.demo.DemoScript
import com.clashvoid.engine.math.Vec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WinConditionTest {

    /** A full arena whose cores fall to a single hit, so tests can focus on the scoring rules. */
    private fun fragileCores(): World = World(
        MatchConfig(
            seed = 1,
            sideCore = Roster.SIDE_CORE.copy(maxHp = 1),
            voidCore = Roster.VOID_CORE.copy(maxHp = 1),
        ),
    )

    private val redLeftSideCore = Arena.sideCorePositions(Team.RED).first()

    @Test
    fun `a match starts with three cores per side and both Void Cores asleep`() {
        val cores = World(MatchConfig(seed = 1)).snapshot().entities
        assertEquals(6, cores.size)
        assertEquals(2, cores.count { it.kind == EntityKind.VOID_CORE && !it.isActive })
    }

    @Test
    fun `destroying a side core scores a crown and wakes that side's Void Core`() {
        val world = fragileCores()
        world.debugPlace(Team.BLUE, Roster.VOID_STRIKE, redLeftSideCore)
        val events = (1..Roster.VOID_STRIKE.strike().delayTicks).flatMap { world.step() }

        assertTrue(GameEvent.CrownScored(Team.BLUE, 1) in events)
        assertTrue(GameEvent.VoidCoreActivated(Team.RED) in events)
        assertEquals(1, world.snapshot().blue.crowns)
        assertFalse(world.isOver)
    }

    @Test
    fun `destroying a Void Core is a three-crown knockout`() {
        val world = fragileCores()
        world.debugPlace(Team.BLUE, Roster.VOID_STRIKE, Arena.voidCorePosition(Team.RED))
        world.runTicks(Roster.VOID_STRIKE.strike().delayTicks)

        val result = world.result!!
        assertEquals(Team.BLUE, result.winner)
        assertEquals(3, result.blueCrowns)
        assertEquals(EndReason.VOID_CORE_DESTROYED, result.reason)
    }

    @Test
    fun `knocking out both Void Cores on the same tick is a draw`() {
        val world = fragileCores()
        world.debugPlace(Team.BLUE, Roster.VOID_STRIKE, Arena.voidCorePosition(Team.RED))
        world.debugPlace(Team.RED, Roster.VOID_STRIKE, Arena.voidCorePosition(Team.BLUE))
        world.runTicks(Roster.VOID_STRIKE.strike().delayTicks)

        val result = world.result!!
        assertNull(result.winner)
        assertEquals(3, result.blueCrowns)
        assertEquals(3, result.redCrowns)
    }

    @Test
    fun `at time up, more crowns wins`() {
        val world = fragileCores()
        world.debugPlace(Team.BLUE, Roster.VOID_STRIKE, redLeftSideCore)
        world.runTicks(Rules.MATCH_TICKS)
        assertEquals(MatchResult(Team.BLUE, blueCrowns = 1, redCrowns = 0, reason = EndReason.TIME_UP), world.result)
    }

    @Test
    fun `at time up, equal crowns is a draw and the clock stops at exactly 3 minutes`() {
        val world = World(MatchConfig(seed = 1))
        world.runTicks(Rules.MATCH_TICKS + 50) // extra steps after the end change nothing
        assertEquals(MatchResult(null, 0, 0, EndReason.TIME_UP), world.result)
        assertEquals(Rules.MATCH_TICKS, world.tick)
    }

    @Test
    fun `commands after the end are rejected`() {
        val world = World(MatchConfig(seed = 1))
        world.runTicks(Rules.MATCH_TICKS)
        val card = world.snapshot().blue.hand.first()
        val events = world.step(listOf(Deploy(Team.BLUE, card, Vec(9_000, 20_000))))
        assertEquals(RejectReason.MATCH_OVER, (events.single() as GameEvent.CommandRejected).reason)
    }
}

class DeterminismTest {

    /** Plays a scripted match and records the state fingerprint after every tick. */
    private fun fingerprints(seed: Long): List<Long> {
        val world = World(MatchConfig(seed = seed))
        val blue = DemoScript(Team.BLUE, Roster.cards)
        val red = DemoScript(Team.RED, Roster.cards)
        val hashes = mutableListOf<Long>()
        while (!world.isOver) {
            val snapshot = world.snapshot()
            world.step(blue.commandsFor(snapshot) + red.commandsFor(snapshot))
            hashes += world.stateHash()
        }
        return hashes
    }

    @Test
    fun `same seed and same commands produce the same world on every single tick`() {
        assertEquals(fingerprints(seed = 42), fingerprints(seed = 42))
    }

    @Test
    fun `a different seed plays a different match`() {
        assertNotEquals(fingerprints(seed = 42).last(), fingerprints(seed = 43).last())
    }

    @Test
    fun `the demo match is a real fight, not an empty arena`() {
        val outcome = DemoMatch.play(seed = 42)
        assertTrue("cards played: ${outcome.cardsPlayed}", outcome.cardsPlayed >= 30)
        assertTrue("destroyed: ${outcome.entitiesDestroyed}", outcome.entitiesDestroyed >= 20)
        assertTrue(outcome.ticks <= Rules.MATCH_TICKS)
        assertEquals(outcome, DemoMatch.play(seed = 42))
    }

    @Test
    fun `snapshots are copies - stepping the world doesn't change an old snapshot`() {
        val world = World(MatchConfig(seed = 5))
        val before = world.snapshot()
        world.runTicks(100)
        assertEquals(0, before.tick)
        assertEquals(5, before.blue.charge)
        assertNotEquals(before, world.snapshot())
    }
}
