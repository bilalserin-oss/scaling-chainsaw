package com.racingdemon.engine.ai

import com.racingdemon.engine.CardSource
import com.racingdemon.engine.GameState
import com.racingdemon.engine.Move
import com.racingdemon.engine.Rules
import kotlin.random.Random

/**
 * Difficulty is speed plus fallibility. A slow opponent that always plays
 * perfectly just feels like a fast one on a delay, so the slower settings also
 * fumble a fraction of their moves.
 */
enum class AiDifficulty(val tickMillis: Long, val mistakeRate: Double) {
    SLOW(1400L, 0.35),
    MEDIUM(850L, 0.15),
    FAST(420L, 0.02),
}

/**
 * A greedy opponent, deliberately pure: it picks a move from a state and has no
 * timer, no coroutines and no Android types. The ViewModel owns the clock.
 */
object AiPlayer {

    fun chooseMove(state: GameState, playerId: Int, random: Random, difficulty: AiDifficulty): Move? {
        val moves = Rules.legalMoves(state, playerId)
        if (moves.isEmpty()) return null

        if (random.nextDouble() < difficulty.mistakeRate) {
            // Fumble: take any move at all. Stack shuffles are excluded because two
            // of them in a row can undo each other and spin on the spot.
            val fumbles = moves.filter { it !is Move.MoveWorkStack }
            if (fumbles.isNotEmpty()) return fumbles[random.nextInt(fumbles.size)]
        }

        return moves.map { it to score(state, playerId, it) }
            .filter { it.second > Int.MIN_VALUE }
            .maxByOrNull { it.second }
            ?.first
    }

    private fun score(state: GameState, playerId: Int, move: Move): Int {
        val player = state.player(playerId) ?: return Int.MIN_VALUE
        return when (move) {
            // Foundation plays are permanent points, and demon-sourced ones also
            // shrink the pile that decides the round.
            is Move.PlayToFoundation -> when (move.source) {
                is CardSource.Demon -> 100
                is CardSource.Work -> 90
                is CardSource.Waste -> 85
            }

            is Move.MoveToWork -> {
                val targetEmpty = player.work[move.targetPile].isEmpty()
                when (move.source) {
                    // Anything that moves the demon along is worth doing.
                    is CardSource.Demon -> if (targetEmpty) 80 else 82
                    is CardSource.Waste ->
                        // Don't burn an empty slot the demon card wants.
                        if (targetEmpty && player.demon.isNotEmpty()) 10 else 45
                    is CardSource.Work -> 20
                }
            }

            is Move.MoveWorkStack -> {
                val emptiesSource = move.fromIndex == 0
                val uncovered = player.work[move.fromPile].getOrNull(move.fromIndex - 1)
                when {
                    // Freeing a slot is valuable exactly when there's a demon card
                    // waiting to drop into it.
                    emptiesSource && player.demon.isNotEmpty() -> 70
                    emptiesSource -> 30
                    // Otherwise only bother if it reveals a card we can bank now.
                    uncovered != null && Rules.foundationsAccepting(state, uncovered).isNotEmpty() -> 60
                    // Every other shuffle just moves face-up cards around; skip it.
                    else -> Int.MIN_VALUE
                }
            }

            is Move.FlipStock -> 5
        }
    }
}
