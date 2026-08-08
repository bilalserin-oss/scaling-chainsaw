package com.racingdemon.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StockAndDemonTest {

    @Test
    fun `flipping deals three and exposes the deepest of them`() {
        // stock last() is the top of the face-down pile, so turning three over as
        // a group leaves the third one face up.
        val state = testState(testPlayer(stock = cards("2C", "3C", "4C", "5C")))
        val result = GameEngine.applyMove(state, Move.FlipStock(0)).applied()

        val player = result.state.players[0]
        assertEquals(cards("2C"), player.stock)
        assertEquals(cards("5C", "4C", "3C"), player.waste)
        assertEquals(card("3C"), player.wasteTop)
    }

    @Test
    fun `only the top of the flipped three is playable`() {
        val state = testState(
            testPlayer(
                stock = cards("2C", "3C", "4C", "5C"),
                work = listOf(cards("4H"), cards("5H"), cards("6H"), cards("KS")),
            ),
        )
        val flipped = GameEngine.applyMove(state, Move.FlipStock(0)).applied().state

        // 3C is on top and fits under 4H. 4C is visible underneath but unreachable.
        val moves = Rules.legalMoves(flipped, 0).filterIsInstance<Move.MoveToWork>()
            .filter { it.source is CardSource.Waste }
        assertEquals(listOf(0), moves.map { it.targetPile })
    }

    @Test
    fun `a short stock deals whatever is left`() {
        val state = testState(testPlayer(stock = cards("2C", "3C")))
        val result = GameEngine.applyMove(state, Move.FlipStock(0)).applied()

        assertTrue(result.state.players[0].stock.isEmpty())
        assertEquals(cards("3C", "2C"), result.state.players[0].waste)
    }

    @Test
    fun `an exhausted stock is picked up and cycled without shuffling`() {
        var state = testState(testPlayer(stock = cards("2C", "3C", "4C", "5C", "6C")))

        val tops = mutableListOf<Card>()
        repeat(6) {
            state = GameEngine.applyMove(state, Move.FlipStock(0)).applied().state
            tops += state.players[0].wasteTop!!
        }

        // Five cards take two flips per pass, and because the pile is never
        // shuffled every pass exposes the same two cards in the same order.
        assertEquals(cards("4C", "2C", "4C", "2C", "4C", "2C"), tops)
    }

    @Test
    fun `recycling preserves order exactly`() {
        val state = testState(testPlayer(stock = emptyList(), waste = cards("2C", "3C", "4C")))
        val result = GameEngine.applyMove(state, Move.FlipStock(0)).applied()

        // The bottom of the waste becomes the top of the new stock, so turning the
        // next three over reproduces the original waste.
        assertEquals(cards("2C", "3C", "4C"), result.state.players[0].waste)
        assertTrue(result.events.any { it is GameEvent.StockRecycled })
    }

    @Test
    fun `flipping with nothing to flip is rejected`() {
        GameEngine.applyMove(testState(testPlayer()), Move.FlipStock(0))
            .assertRejected(RejectReason.EMPTY_SOURCE)
    }

    @Test
    fun `playing the demon top exposes the next card`() {
        val state = testState(
            testPlayer(
                demon = cards("2H", "3H", "AS"),
                work = listOf(cards("KC"), emptyList(), emptyList(), emptyList()),
            ),
        )
        val result = GameEngine
            .applyMove(state, Move.PlayToFoundation(0, CardSource.Demon, null))
            .applied()

        assertEquals(card("3H"), result.state.players[0].demonTop)
        assertEquals(2, result.state.players[0].demonRemaining)
        val flip = result.events.filterIsInstance<GameEvent.DemonFlipped>().single()
        assertEquals(card("3H"), flip.newTop)
        assertEquals(2, flip.remaining)
    }

    @Test
    fun `the demon also flips when its card goes to a work pile`() {
        val state = testState(
            testPlayer(
                demon = cards("2H", "6H"),
                work = listOf(cards("7S"), emptyList(), emptyList(), emptyList()),
            ),
        )
        val result = GameEngine.applyMove(state, Move.MoveToWork(0, CardSource.Demon, 0)).applied()

        assertEquals(card("2H"), result.state.players[0].demonTop)
        assertTrue(result.events.any { it is GameEvent.DemonFlipped })
    }
}
