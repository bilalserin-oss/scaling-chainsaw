package com.racingdemon.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WorkPileTest {

    @Test
    fun `work piles build down in alternating colours`() {
        val state = testState(
            testPlayer(
                demon = cards("6H"),
                work = listOf(cards("7S"), emptyList(), emptyList(), emptyList()),
            ),
        )
        val result = GameEngine
            .applyMove(state, Move.MoveToWork(0, CardSource.Demon, 0))
            .applied()

        assertEquals(cards("7S", "6H"), result.state.players[0].work[0])
        assertTrue(result.state.players[0].demon.isEmpty())
    }

    @Test
    fun `same colour is rejected`() {
        val state = testState(
            testPlayer(
                demon = cards("6S"),
                work = listOf(cards("7S"), emptyList(), emptyList(), emptyList()),
            ),
        )
        GameEngine.applyMove(state, Move.MoveToWork(0, CardSource.Demon, 0))
            .assertRejected(RejectReason.SAME_COLOR)
    }

    @Test
    fun `wrong rank is rejected`() {
        val state = testState(
            testPlayer(
                demon = cards("5H"),
                work = listOf(cards("7S"), emptyList(), emptyList(), emptyList()),
            ),
        )
        GameEngine.applyMove(state, Move.MoveToWork(0, CardSource.Demon, 0))
            .assertRejected(RejectReason.WRONG_RANK)
    }

    @Test
    fun `any card may fill an empty work slot`() {
        val state = testState(
            testPlayer(
                waste = cards("9C"),
                work = listOf(emptyList(), cards("2H"), cards("2D"), cards("2C")),
            ),
        )
        val result = GameEngine
            .applyMove(state, Move.MoveToWork(0, CardSource.Waste, 0))
            .applied()

        assertEquals(cards("9C"), result.state.players[0].work[0])
    }

    @Test
    fun `a sequenced run moves as a group`() {
        val state = testState(
            testPlayer(
                work = listOf(
                    cards("KC", "9H", "8S", "7D"),
                    cards("10S"),
                    emptyList(),
                    emptyList(),
                ),
            ),
        )
        val result = GameEngine
            .applyMove(state, Move.MoveWorkStack(0, fromPile = 0, fromIndex = 1, toPile = 1))
            .applied()

        assertEquals(cards("KC"), result.state.players[0].work[0])
        assertEquals(cards("10S", "9H", "8S", "7D"), result.state.players[0].work[1])
    }

    @Test
    fun `an unsequenced run cannot be moved`() {
        val state = testState(
            testPlayer(
                work = listOf(
                    cards("KC", "9H", "3S"), // 9H -> 3S is not a sequence
                    cards("10S"),
                    emptyList(),
                    emptyList(),
                ),
            ),
        )
        GameEngine.applyMove(state, Move.MoveWorkStack(0, fromPile = 0, fromIndex = 1, toPile = 1))
            .assertRejected(RejectReason.NOT_SEQUENCED)
    }

    @Test
    fun `a run that does not fit the target is rejected`() {
        val state = testState(
            testPlayer(
                work = listOf(cards("9H", "8S"), cards("10H"), emptyList(), emptyList()),
            ),
        )
        // 9H onto 10H is the same colour.
        GameEngine.applyMove(state, Move.MoveWorkStack(0, fromPile = 0, fromIndex = 0, toPile = 1))
            .assertRejected(RejectReason.SAME_COLOR)
    }

    @Test
    fun `shuffling a whole pile into an empty slot is a no-op`() {
        val state = testState(
            testPlayer(work = listOf(cards("9H", "8S"), emptyList(), emptyList(), emptyList())),
        )
        GameEngine.applyMove(state, Move.MoveWorkStack(0, fromPile = 0, fromIndex = 0, toPile = 1))
            .assertRejected(RejectReason.NO_OP)

        GameEngine.applyMove(
            testState(testPlayer(work = listOf(cards("9H"), emptyList(), emptyList(), emptyList()))),
            Move.MoveToWork(0, CardSource.Work(0), 1),
        ).assertRejected(RejectReason.NO_OP)
    }

    @Test
    fun `a partial run may be moved into an empty slot`() {
        val state = testState(
            testPlayer(work = listOf(cards("9H", "8S"), emptyList(), emptyList(), emptyList())),
        )
        val result = GameEngine
            .applyMove(state, Move.MoveWorkStack(0, fromPile = 0, fromIndex = 1, toPile = 1))
            .applied()

        assertEquals(cards("9H"), result.state.players[0].work[0])
        assertEquals(cards("8S"), result.state.players[0].work[1])
    }

    @Test
    fun `moving a pile onto itself is rejected`() {
        val state = testState(
            testPlayer(work = listOf(cards("9H", "8S"), emptyList(), emptyList(), emptyList())),
        )
        GameEngine.applyMove(state, Move.MoveWorkStack(0, fromPile = 0, fromIndex = 1, toPile = 0))
            .assertRejected(RejectReason.SOURCE_EQUALS_TARGET)
    }

    @Test
    fun `run detection finds the longest movable group`() {
        val player = testPlayer(
            work = listOf(cards("KC", "5S", "9H", "8S", "7D"), emptyList(), emptyList(), emptyList()),
        )
        assertEquals(2, Rules.runStartIndex(player, 0))
        assertTrue(Rules.isSequencedRun(cards("9H", "8S", "7D")))
        assertTrue(!Rules.isSequencedRun(cards("9H", "8D")))
    }

    @Test
    fun `an out of range pile is rejected`() {
        val state = testState(testPlayer(demon = cards("6H")))
        GameEngine.applyMove(state, Move.MoveToWork(0, CardSource.Demon, 9))
            .assertRejected(RejectReason.NO_SUCH_PILE)
    }
}
