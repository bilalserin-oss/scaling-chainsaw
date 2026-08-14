package com.racingdemon.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class RoundLifecycleTest {

    @Test
    fun `emptying the demon wins the round immediately`() {
        val state = testState(
            testPlayer(id = 0, demon = cards("AS")),
            testPlayer(id = 1, demon = cards("2H", "3H", "4H")),
        )
        val result = GameEngine
            .applyMove(state, Move.PlayToFoundation(0, CardSource.Demon, null))
            .applied()

        val phase = assertIs<Phase.RoundOver>(result.state.phase)
        assertEquals(0, phase.winnerId)
        assertEquals(RoundEndReason.DEMON_EMPTIED, phase.reason)
        assertTrue(result.events.any { it is GameEvent.RoundEnded })
    }

    @Test
    fun `the round stops dead for everyone once it is won`() {
        val won = GameEngine.applyMove(
            testState(
                testPlayer(id = 0, demon = cards("AS")),
                testPlayer(id = 1, demon = cards("AH")),
            ),
            Move.PlayToFoundation(0, CardSource.Demon, null),
        ).applied().state

        // The opponent had a perfectly legal ace waiting; it no longer counts.
        GameEngine.applyMove(won, Move.PlayToFoundation(1, CardSource.Demon, null))
            .assertRejected(RejectReason.ROUND_OVER)
        assertTrue(Rules.legalMoves(won, 1).isEmpty())
    }

    @Test
    fun `a wedged table ends the round instead of locking up`() {
        // Neither player can play anything, and cycling the stock only ever
        // re-exposes the same useless card.
        fun wedged(id: Int) = testPlayer(
            id = id,
            demon = cards("KS"),
            work = listOf(cards("2H"), cards("2D"), cards("2C"), cards("2S")),
            stock = cards("3H"),
        )
        val state = testState(wedged(0), wedged(1))
        assertTrue(Rules.productiveMoves(state, 0).isEmpty())

        val result = GameEngine.applyMove(state, Move.FlipStock(0)).applied()
        val phase = assertIs<Phase.RoundOver>(result.state.phase)
        assertEquals(RoundEndReason.DEADLOCK, phase.reason)
        assertEquals(null, phase.winnerId)
    }

    @Test
    fun `a player who can still move keeps the round alive`() {
        val state = testState(
            testPlayer(
                id = 0,
                demon = cards("KS"),
                work = listOf(cards("2H"), cards("2D"), cards("2C"), cards("2S")),
                stock = cards("3H"),
            ),
            // This one has an ace coming, so the table is not wedged.
            testPlayer(
                id = 1,
                demon = cards("AH"),
                work = listOf(cards("2H"), cards("2D"), cards("2C"), cards("2S")),
                stock = cards("3H"),
            ),
        )
        val result = GameEngine.applyMove(state, Move.FlipStock(0)).applied()
        assertEquals(Phase.Playing, result.state.phase)
    }

    @Test
    fun `applying a move never mutates the state it was given`() {
        fun build() = testState(
            testPlayer(demon = cards("2H", "6H"), work = listOf(cards("7S"), emptyList(), emptyList(), emptyList())),
        )
        val state = build()
        GameEngine.applyMove(state, Move.MoveToWork(0, CardSource.Demon, 0)).applied()
        // Compared against an independently built copy, so an in-place mutation
        // of any nested list would show up here.
        assertEquals(build(), state)
    }

    @Test
    fun `the move counter advances only on applied moves`() {
        // Two demon cards, so emptying the pile doesn't end the round mid-test.
        val state = testState(
            testPlayer(demon = cards("KS", "6H"), work = listOf(cards("7S"), emptyList(), emptyList(), emptyList())),
        )
        val applied = GameEngine.applyMove(state, Move.MoveToWork(0, CardSource.Demon, 0)).applied()
        assertEquals(1L, applied.state.moveCounter)

        // KS has nowhere legal to go on the 6H now sitting on the 7S.
        val rejected = GameEngine.applyMove(applied.state, Move.MoveToWork(0, CardSource.Demon, 0))
            .assertRejected(RejectReason.WRONG_RANK)
        assertEquals(1L, rejected.state.moveCounter)
    }

    @Test
    fun `moves from an unknown player are rejected`() {
        GameEngine.applyMove(testState(testPlayer()), Move.FlipStock(7))
            .assertRejected(RejectReason.NO_SUCH_PLAYER)
    }
}
