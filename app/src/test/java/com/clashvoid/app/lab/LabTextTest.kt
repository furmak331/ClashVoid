package com.clashvoid.app.lab

import com.clashvoid.engine.content.Roster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardTextTest {

    @Test
    fun `numbers are shown in tiles and seconds`() {
        assertEquals("5.5 tiles", CardText.tiles(5_500))
        assertEquals("3 tiles", CardText.tiles(3_000))
        assertEquals("1.3 s", CardText.seconds(26))
        assertEquals("30 s", CardText.seconds(600))
    }

    @Test
    fun `stats lines read naturally for every kind of card`() {
        assertEquals(
            "HP 850 · DMG 170 every 1.1 s · Range 0.9 tiles · Speed 1.8 tiles/s",
            CardText.statsLine(Roster.KESTREL),
        )
        assertEquals("Radius 2.5 tiles · Lasts 8 s", CardText.statsLine(Roster.VEIL))
        assertEquals("Troop ×4", CardText.typeLabel(Roster.WASP_DRONES))
    }

    @Test
    fun `the TalkBack summary is one sentence with no symbols`() {
        val spoken = CardText.spokenSummary(Roster.WASP_DRONES)
        assertTrue(spoken.startsWith("Wasp Drones. Striker, squad of 4 troops. Costs 3 charge."))
        assertFalse(spoken.contains("×") || spoken.contains("·"))
    }
}

class EngineBenchmarkTest {

    @Test
    fun `the benchmark confirms determinism and reports readable lines`() {
        val report = EngineBenchmark.run(seed = 42)
        assertTrue(report.isDeterministic)
        val lines = report.summaryLines()
        assertEquals(5, lines.size)
        assertTrue(lines[0].startsWith("Result: "))
        assertTrue(lines[4].startsWith("Deterministic: yes"))
    }
}
