package com.clashvoid.engine.sim

import com.clashvoid.engine.Rules
import com.clashvoid.engine.content.CardDefinition
import com.clashvoid.engine.content.CardId
import com.clashvoid.engine.math.DeterministicRandom

/**
 * A deck held as "hand + queue", the classic lane-battler card cycle:
 * you hold 4 cards; when you play one, the front of the queue fills its slot and the played
 * card goes to the back of the queue. Every card comes back around after 4 more plays.
 *
 * ```
 *  hand  [A][B][C][D]   queue → E F G H        play B (slot 1)
 *  hand  [A][E][C][D]   queue → F G H B
 * ```
 *
 * Kotlin note: `ArrayDeque` is the standard library's double-ended queue. Taking from the
 * front and adding to the back are both O(1).
 */
internal class CardCycle(deck: List<CardDefinition>, random: DeterministicRandom, shuffle: Boolean) {

    private val hand: MutableList<CardDefinition>
    private val queue = ArrayDeque<CardDefinition>()

    init {
        require(deck.size == Rules.DECK_SIZE) { "A deck needs ${Rules.DECK_SIZE} cards, got ${deck.size}" }
        require(deck.map { it.id }.toSet().size == deck.size) { "A deck can't hold the same card twice" }
        val order = deck.toMutableList()
        if (shuffle) random.shuffle(order)
        hand = order.subList(0, Rules.HAND_SIZE).toMutableList()
        queue.addAll(order.subList(Rules.HAND_SIZE, order.size))
    }

    /** A copy of the hand, so callers can't change our internal list. */
    val handCards: List<CardDefinition>
        get() = hand.toList()

    val nextCard: CardDefinition
        get() = queue.first()

    val queueCards: List<CardDefinition>
        get() = queue.toList()

    /** The hand slot holding [id], or -1 if that card isn't in hand right now. O(4). */
    fun slotOf(id: CardId): Int = hand.indexOfFirst { it.id == id }

    fun cardAt(slot: Int): CardDefinition = hand[slot]

    /** Plays the card in [slot] and refills the slot from the queue. O(1). */
    fun play(slot: Int): CardDefinition {
        val played = hand[slot]
        hand[slot] = queue.removeFirst() // ArrayDeque's own removeFirst: safe on every Android version
        queue.addLast(played)
        return played
    }
}

/** One player's resources: charge (the card currency), the card cycle and crowns scored. */
internal class PlayerState(
    val team: Team,
    deck: List<CardDefinition>,
    random: DeterministicRandom,
    shuffle: Boolean,
) {
    val cards = CardCycle(deck, random, shuffle)

    /** Whole charge points, 0..10. */
    var charge: Int = Rules.STARTING_CHARGE

    /**
     * Progress toward the next charge point, from 0 up to [Rules.TICKS_PER_CHARGE].
     * Whole numbers again: no fractional charge, just "how many ticks have we banked".
     * The HUD shows `charge + regenProgress / TICKS_PER_CHARGE` as a smooth bar.
     */
    var regenProgress: Int = 0

    var crowns: Int = 0

    /** Called once per tick. [rate] is 1 normally and 2 during double charge. */
    fun regenerate(rate: Int) {
        if (charge >= Rules.MAX_CHARGE) {
            regenProgress = 0 // a full bar doesn't bank progress (that's "leaking" charge)
            return
        }
        regenProgress += rate
        if (regenProgress >= Rules.TICKS_PER_CHARGE) {
            charge += 1
            regenProgress -= Rules.TICKS_PER_CHARGE
            if (charge == Rules.MAX_CHARGE) regenProgress = 0
        }
    }
}
