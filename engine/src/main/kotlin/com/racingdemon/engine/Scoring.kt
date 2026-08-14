package com.racingdemon.engine

import kotlinx.serialization.Serializable

const val POINTS_PER_FOUNDATION_CARD = 1
const val PENALTY_PER_DEMON_CARD = -2

@Serializable
data class RoundScore(
    val playerId: Int,
    val playerName: String,
    val foundationCards: Int,
    val demonRemaining: Int,
    val isWinner: Boolean,
) {
    val foundationPoints: Int get() = foundationCards * POINTS_PER_FOUNDATION_CARD
    val demonPenalty: Int get() = demonRemaining * PENALTY_PER_DEMON_CARD
    val total: Int get() = foundationPoints + demonPenalty
}

object Scoring {

    fun scoreRound(state: GameState): List<RoundScore> {
        val winnerId = (state.phase as? Phase.RoundOver)?.winnerId
        return state.players.map { player ->
            RoundScore(
                playerId = player.id,
                playerName = player.name,
                foundationCards = player.foundationCardsPlayed,
                demonRemaining = player.demonRemaining,
                isWinner = player.id == winnerId,
            )
        }
    }
}

/** Running totals across rounds, kept here so Phase 2 can serialize a match. */
@Serializable
data class MatchScore(
    val totals: Map<Int, Int> = emptyMap(),
    val roundsPlayed: Int = 0,
) {
    fun plus(round: List<RoundScore>): MatchScore = MatchScore(
        totals = round.associate { it.playerId to (totals[it.playerId] ?: 0) + it.total },
        roundsPlayed = roundsPlayed + 1,
    )

    fun totalFor(playerId: Int): Int = totals[playerId] ?: 0
}
