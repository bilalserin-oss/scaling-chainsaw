package com.racingdemon.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScoringTest {

    @Test
    fun `foundation cards score one each and demon cards cost two each`() {
        val state = testState(
            testPlayer(id = 0, demon = emptyList(), foundationCardsPlayed = 18),
            testPlayer(id = 1, demon = cards("2H", "3H", "4H", "5H", "6H"), foundationCardsPlayed = 7),
        ).copy(phase = Phase.RoundOver(0, RoundEndReason.DEMON_EMPTIED))

        val scores = Scoring.scoreRound(state)

        assertEquals(18, scores[0].total)
        assertTrue(scores[0].isWinner)

        assertEquals(7, scores[1].foundationPoints)
        assertEquals(-10, scores[1].demonPenalty)
        assertEquals(-3, scores[1].total)
        assertFalse(scores[1].isWinner)
    }

    @Test
    fun `a losing round can still be a positive score`() {
        val state = testState(
            testPlayer(id = 0, demon = cards("2H"), foundationCardsPlayed = 9),
        ).copy(phase = Phase.RoundOver(1, RoundEndReason.DEMON_EMPTIED))

        assertEquals(7, Scoring.scoreRound(state).single().total)
    }

    @Test
    fun `a deadlocked round has no winner`() {
        val state = testState(
            testPlayer(id = 0, demon = cards("2H"), foundationCardsPlayed = 3),
            testPlayer(id = 1, demon = cards("2S"), foundationCardsPlayed = 4),
        ).copy(phase = Phase.RoundOver(null, RoundEndReason.DEADLOCK))

        assertTrue(Scoring.scoreRound(state).none { it.isWinner })
    }

    @Test
    fun `match totals accumulate across rounds`() {
        val round1 = listOf(
            RoundScore(0, "You", foundationCards = 20, demonRemaining = 0, isWinner = true),
            RoundScore(1, "Demon", foundationCards = 5, demonRemaining = 8, isWinner = false),
        )
        val round2 = listOf(
            RoundScore(0, "You", foundationCards = 4, demonRemaining = 6, isWinner = false),
            RoundScore(1, "Demon", foundationCards = 15, demonRemaining = 0, isWinner = true),
        )

        val match = MatchScore().plus(round1).plus(round2)

        assertEquals(2, match.roundsPlayed)
        assertEquals(12, match.totalFor(0)) // 20 + (4 - 12)
        assertEquals(4, match.totalFor(1)) // (5 - 16) + 15
    }
}
