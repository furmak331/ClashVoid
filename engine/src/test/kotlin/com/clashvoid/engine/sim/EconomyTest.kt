package com.clashvoid.engine.sim

import com.clashvoid.engine.Rules
import com.clashvoid.engine.content.CardId
import com.clashvoid.engine.content.Roster
import com.clashvoid.engine.math.Vec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChargeTest {

    @Test
    fun `a match starts with 5 charge`() {
        assertEquals(5, sandbox().snapshot().blue.charge)
    }

    @Test
    fun `one charge point arrives every 56 ticks (2,8 seconds)`() {
        val world = sandbox()
        world.runTicks(55)
        assertEquals(5, world.snapshot().blue.charge)
        world.runTicks(1)
        assertEquals(6, world.snapshot().blue.charge)
    }

    @Test
    fun `charge stops at 10 and a full bar banks nothing`() {
        val world = sandbox()
        world.runTicks(Rules.TICKS_PER_CHARGE * 5 + 200)
        val blue = world.snapshot().blue
        assertEquals(10, blue.charge)
        assertEquals(0, blue.regenProgress)
    }

    @Test
    fun `charge fills twice as fast in the final minute`() {
        val world = sandbox()
        world.runTicks(Rules.DOUBLE_CHARGE_FROM_TICK)
        world.debugSetCharge(Team.BLUE, 0)
        world.runTicks(Rules.TICKS_PER_CHARGE / 2 - 1)
        assertEquals(0, world.snapshot().blue.charge)
        world.runTicks(1)
        assertEquals(1, world.snapshot().blue.charge)
    }

    @Test
    fun `double charge is announced exactly once, at 2 minutes`() {
        val world = sandbox()
        val announcements = (1..Rules.MATCH_TICKS)
            .map { world.step() }
            .withIndex()
            .filter { (_, events) -> GameEvent.DoubleChargeStarted in events }
            .map { it.index }
        assertEquals(listOf(Rules.DOUBLE_CHARGE_FROM_TICK), announcements)
    }
}

class CardCycleTest {

    @Test
    fun `without shuffling, the hand is the first four cards of the deck`() {
        val blue = sandbox().snapshot().blue
        assertEquals(listOf(Roster.RAMPART, Roster.KESTREL, Roster.WASP_DRONES, Roster.LARK).map { it.id }, blue.hand)
        assertEquals(Roster.EMBER.id, blue.nextCard)
    }

    @Test
    fun `a played card is replaced by the next card and goes to the back of the queue`() {
        val world = sandbox()
        world.step(listOf(Deploy(Team.BLUE, Roster.KESTREL.id, Vec(3_500, 20_000))))
        val blue = world.snapshot().blue
        // Kestrel's slot (index 1) is refilled by Ember; the next card is now Spire.
        assertEquals(listOf(Roster.RAMPART, Roster.EMBER, Roster.WASP_DRONES, Roster.LARK).map { it.id }, blue.hand)
        assertEquals(Roster.SPIRE.id, blue.nextCard)
    }

    @Test
    fun `a card comes back to the hand after four other plays`() {
        val world = sandbox()
        world.debugSetCharge(Team.BLUE, 10)
        val spot = Vec(9_000, 30_000)
        val plays = listOf(Roster.WASP_DRONES, Roster.EMBER, Roster.SPIRE, Roster.VEIL, Roster.VOID_STRIKE)
        for (card in plays) {
            world.debugSetCharge(Team.BLUE, 10)
            world.step(listOf(Deploy(Team.BLUE, card.id, spot)))
        }
        // Wasp Drones went to the back of the queue first; after 4 more plays it's in hand again.
        assertTrue(Roster.WASP_DRONES.id in world.snapshot().blue.hand)
    }

    @Test
    fun `the same seed deals the same opening hand, different seeds usually don't`() {
        fun openingHand(seed: Long): List<CardId> = World(MatchConfig(seed = seed)).snapshot().blue.hand
        assertEquals(openingHand(7), openingHand(7))
        assertNotEquals(openingHand(7), openingHand(8))
    }
}

class CommandValidationTest {

    private val blueSpot = Vec(3_500, 20_000)

    @Test
    fun `a card that isn't in hand is rejected`() {
        val events = sandbox().step(listOf(Deploy(Team.BLUE, Roster.VEIL.id, blueSpot)))
        assertRejected(events, RejectReason.NOT_IN_HAND)
    }

    @Test
    fun `a card you can't afford is rejected and nothing changes`() {
        val world = sandbox()
        world.debugSetCharge(Team.BLUE, 2)
        val before = world.snapshot().blue
        val events = world.step(listOf(Deploy(Team.BLUE, Roster.RAMPART.id, blueSpot)))
        assertRejected(events, RejectReason.NOT_ENOUGH_CHARGE)
        assertEquals(before.hand, world.snapshot().blue.hand)
        assertTrue(world.snapshot().entities.isEmpty())
    }

    @Test
    fun `troops can't be dropped on the enemy side of the river`() {
        val events = sandbox().step(listOf(Deploy(Team.BLUE, Roster.KESTREL.id, Vec(3_500, 10_000))))
        assertRejected(events, RejectReason.OUTSIDE_DEPLOY_ZONE)
    }

    @Test
    fun `nothing can be dropped outside the arena`() {
        val events = sandbox().step(listOf(Deploy(Team.BLUE, Roster.KESTREL.id, Vec(-1, 20_000))))
        assertRejected(events, RejectReason.OUT_OF_BOUNDS)
    }

    @Test
    fun `abilities like smoke can land anywhere, even deep on the enemy side`() {
        val world = sandbox(blueDeck = deckStartingWith(Roster.VEIL))
        val events = world.step(listOf(Deploy(Team.BLUE, Roster.VEIL.id, Vec(9_000, 4_000))))
        assertTrue(events.any { it is GameEvent.CardPlayed })
        assertEquals(1, world.snapshot().smokes.size)
        assertEquals(5 - Roster.VEIL.cost, world.snapshot().blue.charge)
    }

    @Test
    fun `a swarm dropped at the river bank stays on its own side`() {
        val world = sandbox(blueDeck = deckStartingWith(Roster.WASP_DRONES))
        world.step(listOf(Deploy(Team.BLUE, Roster.WASP_DRONES.id, Vec(3_500, 17_000))))
        val drones = world.snapshot().entities
        assertEquals(4, drones.size)
        assertTrue(drones.all { Arena.isInDeployZone(Team.BLUE, it.position) })
    }

    private fun assertRejected(events: List<GameEvent>, reason: RejectReason) {
        val rejection = events.filterIsInstance<GameEvent.CommandRejected>().single()
        assertEquals(reason, rejection.reason)
    }
}
