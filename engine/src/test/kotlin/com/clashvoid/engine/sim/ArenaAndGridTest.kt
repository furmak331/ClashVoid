package com.clashvoid.engine.sim

import com.clashvoid.engine.content.Roster
import com.clashvoid.engine.math.DeterministicRandom
import com.clashvoid.engine.math.Vec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PathingTest {

    /** Walks a point toward [goal] using the arena's waypoint rule; returns every position visited. */
    private fun walk(from: Vec, goal: Vec, speed: Int = 90, maxSteps: Int = 5_000): List<Vec> {
        val path = mutableListOf(from)
        var position = from
        repeat(maxSteps) {
            if (position == goal) return path
            position = position.stepToward(Arena.nextWaypoint(position, goal), speed)
            path += position
        }
        return path
    }

    private fun assertOnlyCrossesOnBridges(path: List<Vec>) {
        for (point in path.filter { Arena.isInRiver(it) }) {
            val bridgeX = Arena.nearestBridgeX(point.x)
            assertTrue("walked on water at $point", abs(point.x - bridgeX) <= Arena.BRIDGE_HALF_WIDTH)
        }
    }

    @Test
    fun `units cross the river only on a bridge, in both directions and both lanes`() {
        val trips = listOf(
            Vec(1_000, 30_000) to Vec(9_000, 2_500), // BLUE, left lane, to the RED Void Core
            Vec(17_000, 18_000) to Vec(14_500, 6_500), // BLUE, right lane, hugging the bank
            Vec(8_000, 1_000) to Vec(3_500, 25_500), // RED, left lane, to a BLUE side core
            Vec(9_500, 14_000) to Vec(16_000, 31_000), // RED, starting right at the bank
        )
        for ((from, goal) in trips) {
            val path = walk(from, goal)
            assertEquals("never arrived from $from to $goal", goal, path.last())
            assertOnlyCrossesOnBridges(path)
        }
    }

    @Test
    fun `units on the same side walk straight to their goal`() {
        assertEquals(Vec(5_000, 25_000), Arena.nextWaypoint(Vec(1_000, 20_000), Vec(5_000, 25_000)))
    }

    @Test
    fun `a troop in a real match marches across its own lane's bridge`() {
        val world = sandbox()
        val kestrel = world.placeOne(Team.BLUE, Roster.KESTREL, Vec(2_000, 24_000))
        repeat(200) {
            world.step()
            val position = world.snapshot().entity(kestrel)!!.position
            if (Arena.isInRiver(position)) {
                assertTrue(abs(position.x - Arena.LEFT_BRIDGE_X) <= Arena.BRIDGE_HALF_WIDTH)
            }
        }
        assertTrue(world.snapshot().entity(kestrel)!!.position.y < Arena.RIVER_NORTH_EDGE) // it got across
    }
}

class SpatialGridTest {

    @Test
    fun `grid search finds exactly what a brute-force search finds`() {
        val random = DeterministicRandom(seed = 3)
        val entities = (1..300).map { id ->
            Entity(
                id = id,
                team = Team.BLUE,
                kind = EntityKind.TROOP,
                cardId = null,
                stats = Roster.KESTREL.stats(), // any troop's stats will do here
                position = Vec(random.nextInt(Arena.WIDTH + 1), random.nextInt(Arena.HEIGHT + 1)),
            )
        }
        val grid = SpatialGrid(cellSize = 3_000, width = Arena.WIDTH, height = Arena.HEIGHT)
        grid.rebuild(entities)

        repeat(500) {
            val center = Vec(random.nextInt(Arena.WIDTH + 1), random.nextInt(Arena.HEIGHT + 1))
            val radius = 500 + random.nextInt(8_000)
            val limit = radius.toLong() * radius
            val inCircle = { e: Entity -> center.distanceSquaredTo(e.position) <= limit }

            val fromGrid = grid.candidatesNear(center, radius).filter(inCircle).map { it.id }.toSet()
            val bruteForce = entities.filter(inCircle).map { it.id }.toSet()
            assertEquals(bruteForce, fromGrid)
        }
    }
}
