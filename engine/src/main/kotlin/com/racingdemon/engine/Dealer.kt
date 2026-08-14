package com.racingdemon.engine

import kotlin.random.Random

/**
 * Deals a round. Every deal is a pure function of [seed], so a round is exactly
 * reproducible — which is what lets tests be deterministic and, in Phase 2, lets
 * the host send a single seed instead of 104 cards.
 */
object Dealer {

    fun deal(seed: Long, playerNames: List<String>): GameState {
        val players = playerNames.mapIndexed { id, name ->
            // Each player owns a separate 52-card deck; offset the seed per player
            // so two players never get the same shuffle.
            val deck = fullDeck().shuffled(Random(seed + id * 7919L))
            PlayerState(
                id = id,
                name = name,
                demon = deck.take(DEMON_SIZE),
                work = (0 until WORK_PILE_COUNT).map { listOf(deck[DEMON_SIZE + it]) },
                stock = deck.drop(DEMON_SIZE + WORK_PILE_COUNT),
                waste = emptyList(),
            )
        }
        return GameState(players = players, foundations = emptyList(), seed = seed)
    }
}
