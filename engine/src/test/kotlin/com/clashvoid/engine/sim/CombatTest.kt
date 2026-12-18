package com.clashvoid.engine.sim

import com.clashvoid.engine.Rules
import com.clashvoid.engine.content.Roster
import com.clashvoid.engine.content.SmokeCard
import com.clashvoid.engine.content.TroopCard
import com.clashvoid.engine.math.Vec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Targeting, line of sight and damage, tested one rule at a time in an empty sandbox. */
class CombatTest {

    private val larkDamage = (Roster.LARK.kind as TroopCard).stats.damage
    private val emberDamage = (Roster.EMBER.kind as TroopCard).stats.damage

    @Test
    fun `a ranged unit fires on the first tick an enemy is in range`() {
        val world = sandbox()
        world.placeOne(Team.BLUE, Roster.LARK, Vec(9_000, 22_000))
        val rampart = world.placeOne(Team.RED, Roster.RAMPART, Vec(9_000, 18_000))
        world.step()
        assertEquals(Roster.RAMPART.stats().maxHp - larkDamage, world.hpOf(rampart))
    }

    @Test
    fun `units pick the closest enemy they can see`() {
        val world = sandbox()
        val lark = world.placeOne(Team.BLUE, Roster.LARK, Vec(9_000, 24_000))
        world.placeOne(Team.RED, Roster.KESTREL, Vec(9_000, 19_500), skipLanding = false)
        val near = world.placeOne(Team.RED, Roster.KESTREL, Vec(9_000, 21_000), skipLanding = false)
        world.step()
        assertEquals(near, world.snapshot().entity(lark)?.targetId)
    }

    @Test
    fun `a breaker ignores troops and goes for the nearest structure`() {
        val world = sandbox()
        val rampart = world.placeOne(Team.RED, Roster.RAMPART, Vec(9_000, 18_000))
        val kestrel = world.placeOne(Team.BLUE, Roster.KESTREL, Vec(9_000, 19_000), skipLanding = false)
        val spire = world.placeOne(Team.BLUE, Roster.SPIRE, Vec(12_000, 21_000))
        world.runTicks(5)
        assertEquals(spire, world.snapshot().entity(rampart)?.targetId)
        assertEquals(Roster.KESTREL.stats().maxHp, world.hpOf(kestrel)) // the Rampart never swung at it
    }

    @Test
    fun `units still landing can't act for one second`() {
        val world = sandbox()
        world.placeOne(Team.BLUE, Roster.LARK, Vec(9_000, 22_000), skipLanding = false)
        val rampart = world.placeOne(Team.RED, Roster.RAMPART, Vec(9_000, 18_000), skipLanding = false)
        world.runTicks(Rules.DEPLOY_TICKS - 1)
        assertEquals(Roster.RAMPART.stats().maxHp, world.hpOf(rampart))
        world.runTicks(1)
        assertEquals(Roster.RAMPART.stats().maxHp - larkDamage, world.hpOf(rampart))
    }

    @Test
    fun `weapons respect their hit speed`() {
        val world = sandbox()
        world.placeOne(Team.BLUE, Roster.LARK, Vec(9_000, 22_000))
        val target = world.placeOne(Team.RED, Roster.RAMPART, Vec(9_000, 18_000), skipLanding = false)
        val hitSpeed = Roster.LARK.stats().hitSpeedTicks // 26 ticks = 1.3 s
        world.runTicks(hitSpeed) // shots on tick 0 only
        assertEquals(Roster.RAMPART.stats().maxHp - larkDamage, world.hpOf(target))
        world.runTicks(1) // second shot on tick 26
        assertEquals(Roster.RAMPART.stats().maxHp - 2 * larkDamage, world.hpOf(target))
    }

    // ---- Smoke: the signature mechanic -------------------------------------------------------

    @Test
    fun `without smoke, a turret shoots a troop in range`() {
        val world = sandbox()
        world.placeOne(Team.BLUE, Roster.SPIRE, Vec(9_000, 24_000))
        val kestrel = world.placeOne(Team.RED, Roster.KESTREL, Vec(9_000, 19_500), skipLanding = false)
        world.step()
        assertTrue(world.hpOf(kestrel) < Roster.KESTREL.stats().maxHp)
    }

    @Test
    fun `smoke between a turret and a troop blinds the turret`() {
        val world = sandbox()
        val spire = world.placeOne(Team.BLUE, Roster.SPIRE, Vec(9_000, 24_000))
        val kestrel = world.placeOne(Team.RED, Roster.KESTREL, Vec(9_000, 19_500), skipLanding = false)
        world.debugPlace(Team.RED, Roster.VEIL, Vec(9_000, 21_750))
        world.runTicks(10)
        assertEquals(Roster.KESTREL.stats().maxHp, world.hpOf(kestrel))
        assertNull(world.snapshot().entity(spire)?.targetId)
    }

    @Test
    fun `once the smoke fades, the turret opens fire`() {
        val world = sandbox()
        world.placeOne(Team.BLUE, Roster.SPIRE, Vec(9_000, 24_000))
        // The Kestrel is still landing (it can't move for 20 ticks), so it stays put while we
        // watch a short custom smoke expire after 10 ticks.
        val kestrel = world.placeOne(Team.RED, Roster.KESTREL, Vec(9_000, 19_500), skipLanding = false)
        val shortSmoke = Roster.VEIL.copy(kind = SmokeCard(radius = 2_500, durationTicks = 10))
        world.debugPlace(Team.RED, shortSmoke, Vec(9_000, 21_750))
        world.runTicks(9)
        assertEquals(Roster.KESTREL.stats().maxHp, world.hpOf(kestrel)) // still hidden
        world.runTicks(1)
        assertTrue(world.hpOf(kestrel) < Roster.KESTREL.stats().maxHp) // smoke gone: hit
    }

    @Test
    fun `smoke hides you at range, not point-blank`() {
        val world = sandbox()
        world.placeOne(Team.BLUE, Roster.SPIRE, Vec(9_000, 24_000))
        // Gap between bodies: 2_700 - 900 - 450 = 1_350, inside the 1_500 close-sight distance.
        val kestrel = world.placeOne(Team.RED, Roster.KESTREL, Vec(9_000, 21_300), skipLanding = false)
        world.debugPlace(Team.RED, Roster.VEIL, Vec(9_000, 22_500))
        world.step()
        assertTrue(world.hpOf(kestrel) < Roster.KESTREL.stats().maxHp)
    }

    // ---- Area damage --------------------------------------------------------------------------

    @Test
    fun `a strike lands after its warning and hits units hiding in smoke`() {
        val world = sandbox()
        val kestrel = world.placeOne(Team.BLUE, Roster.KESTREL, Vec(9_000, 24_000), skipLanding = false)
        val spire = world.placeOne(Team.BLUE, Roster.SPIRE, Vec(9_500, 24_000), skipLanding = false)
        world.debugPlace(Team.BLUE, Roster.VEIL, Vec(9_000, 24_000))
        world.debugPlace(Team.RED, Roster.VOID_STRIKE, Vec(9_000, 24_000))

        val delay = Roster.VOID_STRIKE.strike().delayTicks
        world.runTicks(delay - 1)
        assertEquals(Roster.KESTREL.stats().maxHp, world.hpOf(kestrel)) // still the warning circle
        world.runTicks(1)
        val strike = Roster.VOID_STRIKE.strike()
        assertEquals(Roster.KESTREL.stats().maxHp - strike.damage, world.hpOf(kestrel))
        // Structures only take 30%: 420 × 30 / 100 = 126.
        assertEquals(Roster.SPIRE.stats().maxHp - 126, world.hpOf(spire))
    }

    @Test
    fun `splash damage hits every enemy around the target`() {
        val world = sandbox()
        world.placeOne(Team.BLUE, Roster.EMBER, Vec(9_000, 24_000))
        val drones = world.debugPlace(Team.RED, Roster.WASP_DRONES, Vec(9_000, 20_500), skipLanding = false)
        world.step()
        val droneMaxHp = Roster.WASP_DRONES.stats().maxHp
        for (drone in drones) assertEquals(droneMaxHp - emberDamage, world.hpOf(drone))
    }

    @Test
    fun `buildings crumble when their lifetime runs out`() {
        val world = sandbox()
        val spire = world.placeOne(Team.BLUE, Roster.SPIRE, Vec(9_000, 24_000))
        val lifetime = Roster.SPIRE.lifetime()
        world.runTicks(lifetime - 1)
        assertTrue(world.hpOf(spire) > 0)
        val events = world.step()
        assertEquals(0, world.hpOf(spire))
        assertTrue(events.any { it is GameEvent.EntityDestroyed && it.entityId == spire })
    }

    @Test
    fun `two units that kill each other on the same tick both die`() {
        // Simultaneous resolution: neither gets to "shoot first" because of its position in a list.
        val world = sandbox()
        val blue = world.placeOne(Team.BLUE, Roster.LARK, Vec(9_000, 22_000))
        val red = world.placeOne(Team.RED, Roster.LARK, Vec(9_000, 18_500))
        world.runTicks(Roster.LARK.stats().hitSpeedTicks * 3 + 1) // 4 shots each: 4 × 175 ≥ 620
        assertEquals(0, world.hpOf(blue))
        assertEquals(0, world.hpOf(red))
    }
}
