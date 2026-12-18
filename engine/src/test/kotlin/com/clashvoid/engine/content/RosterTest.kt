package com.clashvoid.engine.content

import com.clashvoid.engine.Rules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RosterTest {

    @Test
    fun `the launch deck has 8 different cards`() {
        assertEquals(Rules.DECK_SIZE, Roster.cards.size)
        assertEquals(Roster.cards.size, Roster.cards.map { it.id }.toSet().size)
    }

    @Test
    fun `average cost stays in the healthy 3 to 4 range`() {
        val average = Roster.cards.sumOf { it.cost } / Roster.cards.size.toDouble()
        assertTrue("average cost was $average", average in 3.0..4.0)
    }

    @Test
    fun `every role is represented`() {
        assertEquals(Role.entries.toSet(), Roster.cards.map { it.role }.toSet())
    }

    @Test
    fun `cores outrange every troop, so towers punish slow approaches`() {
        val troopRanges = Roster.cards.mapNotNull { (it.kind as? TroopCard)?.stats?.range }
        assertTrue(troopRanges.all { it < Roster.SIDE_CORE.range })
    }

    @Test
    fun `cards can be looked up by id`() {
        assertEquals(Roster.LARK, Roster.byId(CardId("lark")))
        assertEquals(null, Roster.byId(CardId("no_such_card")))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a time that isn't a whole number of ticks is rejected`() {
        ticks(millis = 1_234)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `impossible stats are rejected when the card is built`() {
        Roster.SIDE_CORE.copy(sightRange = 100, range = 6_500) // can't shoot farther than it sees
    }
}
