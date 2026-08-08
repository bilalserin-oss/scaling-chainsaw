package com.racingdemon.engine

import com.racingdemon.engine.ai.AiDifficulty
import com.racingdemon.engine.ai.AiPlayer
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AiPlayerTest {

    @Test
    fun `the AI banks a foundation play from the demon before anything else`() {
        val state = testState(
            testPlayer(
                demon = cards("9C", "2S"),
                work = listOf(cards("3H"), cards("KC"), emptyList(), emptyList()),
                stock = cards("5D", "6D", "7D"),
            ),
            foundations = listOf(foundation(0, "AS")),
        )
        val move = AiPlayer.chooseMove(state, 0, Random(1), AiDifficulty.FAST)

        val play = assertIs<Move.PlayToFoundation>(move)
        assertEquals(CardSource.Demon, play.source)
        assertEquals(0, play.foundationId)
    }

    @Test
    fun `the AI prefers the demon card for an empty slot`() {
        val state = testState(
            testPlayer(
                demon = cards("9C", "KD"),
                work = listOf(emptyList(), cards("2S"), cards("2H"), cards("2D")),
                waste = cards("KS"),
            ),
        )
        val move = AiPlayer.chooseMove(state, 0, Random(1), AiDifficulty.FAST)

        val play = assertIs<Move.MoveToWork>(move)
        assertEquals(CardSource.Demon, play.source)
        assertEquals(0, play.targetPile)
    }

    @Test
    fun `the AI only flips the stock when there is nothing better`() {
        val state = testState(
            testPlayer(
                demon = cards("KD"),
                work = listOf(cards("2S"), cards("2H"), cards("2D"), cards("2C")),
                stock = cards("5D", "6D", "7D"),
            ),
        )
        assertIs<Move.FlipStock>(AiPlayer.chooseMove(state, 0, Random(1), AiDifficulty.FAST))
    }

    @Test
    fun `the AI never proposes an illegal move`() {
        var state = Dealer.deal(99L, listOf("A", "B"))
        val random = Random(5)
        repeat(400) {
            if (state.isOver) return@repeat
            val move = AiPlayer.chooseMove(state, 0, random, AiDifficulty.MEDIUM) ?: return@repeat
            state = GameEngine.applyMove(state, move).applied().state
        }
    }

    @Test
    fun `slower settings really do make mistakes`() {
        // Same position, many rolls: SLOW should diverge from the greedy pick far
        // more often than FAST does.
        val state = testState(
            testPlayer(
                demon = cards("9C", "2S"),
                work = listOf(cards("3H"), cards("KC"), emptyList(), emptyList()),
                stock = cards("5D", "6D", "7D"),
            ),
            foundations = listOf(foundation(0, "AS")),
        )
        val best = AiPlayer.chooseMove(state, 0, Random(0), AiDifficulty.FAST)

        fun offMoves(difficulty: AiDifficulty) = (1..400)
            .count { AiPlayer.chooseMove(state, 0, Random(it), difficulty) != best }

        assertTrue(offMoves(AiDifficulty.SLOW) > offMoves(AiDifficulty.FAST) + 40)
    }

    @Test
    fun `two AI players always finish a round`() {
        // The real guard against a move loop: play whole rounds out and require
        // each of them to actually reach an end state.
        repeat(15) { round ->
            var state = Dealer.deal(round.toLong(), listOf("A", "B"))
            val random = Random(round.toLong())
            var moves = 0
            while (!state.isOver && moves < 8000) {
                var progressed = false
                for (player in state.players.map { it.id }) {
                    if (state.isOver) break
                    val move = AiPlayer.chooseMove(state, player, random, AiDifficulty.FAST) ?: continue
                    val result = GameEngine.applyMove(state, move)
                    if (result is MoveResult.Applied) {
                        state = result.state
                        progressed = true
                    }
                    moves++
                }
                if (!progressed) break
            }
            assertTrue(state.isOver, "round $round did not finish after $moves moves")
        }
    }

    @Test
    fun `tap to play prefers a foundation over a work pile`() {
        val state = testState(
            testPlayer(
                demon = cards("2S"),
                work = listOf(cards("3H"), emptyList(), emptyList(), emptyList()),
            ),
            foundations = listOf(foundation(0, "AS")),
        )
        val move = assertNotNull(Rules.bestMoveFor(state, 0, CardSource.Demon))
        assertIs<Move.PlayToFoundation>(move)
    }

    @Test
    fun `tap to play carries the whole sequenced run`() {
        val state = testState(
            testPlayer(work = listOf(cards("KC", "9H", "8S", "7D"), cards("10S"), emptyList(), emptyList())),
        )
        val move = assertIs<Move.MoveWorkStack>(Rules.bestMoveFor(state, 0, CardSource.Work(0)))
        assertEquals(1, move.fromIndex)
        assertEquals(1, move.toPile)
    }

    @Test
    fun `tap to play gives up when a card has nowhere to go`() {
        val state = testState(
            testPlayer(waste = cards("KS"), work = listOf(cards("2S"), cards("2H"), cards("2D"), cards("2C"))),
        )
        assertEquals(null, Rules.bestMoveFor(state, 0, CardSource.Waste))
    }
}
