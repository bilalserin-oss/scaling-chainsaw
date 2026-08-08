package com.racingdemon.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FoundationTest {

    @Test
    fun `an ace starts a new foundation`() {
        val state = testState(testPlayer(demon = cards("7D", "AS")))
        val result = GameEngine
            .applyMove(state, Move.PlayToFoundation(0, CardSource.Demon, null))
            .applied()

        assertEquals(1, result.state.foundations.size)
        assertEquals(Suit.SPADES, result.state.foundations[0].suit)
        assertEquals(cards("AS"), result.state.foundations[0].cards)
        assertTrue(result.events.any { it is GameEvent.FoundationStarted })
    }

    @Test
    fun `a non-ace cannot start a foundation`() {
        val state = testState(testPlayer(demon = cards("2S")))
        GameEngine.applyMove(state, Move.PlayToFoundation(0, CardSource.Demon, null))
            .assertRejected(RejectReason.NOT_AN_ACE)
    }

    @Test
    fun `foundations build up by suit`() {
        val state = testState(
            testPlayer(work = listOf(cards("2S"), emptyList(), emptyList(), emptyList())),
            foundations = listOf(foundation(0, "AS")),
        )
        val result = GameEngine
            .applyMove(state, Move.PlayToFoundation(0, CardSource.Work(0), 0))
            .applied()

        assertEquals(cards("AS", "2S"), result.state.foundations[0].cards)
        assertEquals(1, result.state.players[0].foundationCardsPlayed)
    }

    @Test
    fun `wrong suit is rejected`() {
        val state = testState(
            testPlayer(work = listOf(cards("2H"), emptyList(), emptyList(), emptyList())),
            foundations = listOf(foundation(0, "AS")),
        )
        GameEngine.applyMove(state, Move.PlayToFoundation(0, CardSource.Work(0), 0))
            .assertRejected(RejectReason.WRONG_SUIT)
    }

    @Test
    fun `skipping a rank is rejected`() {
        val state = testState(
            testPlayer(work = listOf(cards("4S"), emptyList(), emptyList(), emptyList())),
            foundations = listOf(foundation(0, "AS", "2S")),
        )
        GameEngine.applyMove(state, Move.PlayToFoundation(0, CardSource.Work(0), 0))
            .assertRejected(RejectReason.WRONG_RANK)
    }

    @Test
    fun `a completed foundation takes nothing more`() {
        val state = testState(
            testPlayer(work = listOf(cards("2S"), emptyList(), emptyList(), emptyList())),
            foundations = listOf(foundation(0, "AS", "2S", "3S", "4S", "5S", "6S", "7S", "8S", "9S", "10S", "JS", "QS", "KS")),
        )
        GameEngine.applyMove(state, Move.PlayToFoundation(0, CardSource.Work(0), 0))
            .assertRejected(RejectReason.FOUNDATION_COMPLETE)
    }

    @Test
    fun `losing a race to a foundation reports FOUNDATION_OCCUPIED`() {
        // Both players hold the three of spades and the foundation is on the two.
        // Whoever the engine sees first wins; the other must be told they lost the
        // race rather than that they made an illegal move.
        val state = testState(
            testPlayer(id = 0, work = listOf(cards("3S"), emptyList(), emptyList(), emptyList())),
            testPlayer(id = 1, work = listOf(cards("3S"), emptyList(), emptyList(), emptyList())),
            foundations = listOf(foundation(0, "AS", "2S")),
        )

        val first = GameEngine
            .applyMove(state, Move.PlayToFoundation(0, CardSource.Work(0), 0))
            .applied()
        assertEquals(cards("AS", "2S", "3S"), first.state.foundations[0].cards)

        GameEngine.applyMove(first.state, Move.PlayToFoundation(1, CardSource.Work(0), 0))
            .assertRejected(RejectReason.FOUNDATION_OCCUPIED)

        // The loser's card is untouched — the UI can animate it straight back.
        assertEquals(cards("3S"), first.state.players[1].work[0])
    }

    @Test
    fun `a rejected move leaves the state completely untouched`() {
        val state = testState(
            testPlayer(work = listOf(cards("2H"), emptyList(), emptyList(), emptyList())),
            foundations = listOf(foundation(0, "AS")),
        )
        val result = GameEngine.applyMove(state, Move.PlayToFoundation(0, CardSource.Work(0), 0))
        val rejected = result.assertRejected(RejectReason.WRONG_SUIT)
        assertEquals(state, rejected.state)
    }

    @Test
    fun `two aces of the same suit can each start a foundation`() {
        // Two decks are in play, so a second ace of spades is legal, not a duplicate.
        val state = testState(
            testPlayer(id = 0, demon = cards("9C", "AS")),
            testPlayer(id = 1, demon = cards("9C", "AS")),
        )
        val first = GameEngine
            .applyMove(state, Move.PlayToFoundation(0, CardSource.Demon, null)).applied()
        val second = GameEngine
            .applyMove(first.state, Move.PlayToFoundation(1, CardSource.Demon, null)).applied()

        assertEquals(2, second.state.foundations.size)
        assertEquals(listOf(0, 1), second.state.foundations.map { it.id })
    }

    @Test
    fun `playing from an empty source is rejected`() {
        val state = testState(testPlayer())
        GameEngine.applyMove(state, Move.PlayToFoundation(0, CardSource.Waste, null))
            .assertRejected(RejectReason.EMPTY_SOURCE)
    }
}
