package com.racingdemon.engine

/**
 * Pure predicates and move-search helpers shared by the engine, the AI and the
 * UI's tap-to-play. Nothing here mutates anything.
 */
object Rules {

    /** Work piles build downward in alternating colours. */
    fun canStackOnWork(target: Card, moving: Card): Boolean =
        target.rank.value == moving.rank.value + 1 && target.color != moving.color

    /** True if [cards] is a descending, alternating-colour run (a movable group). */
    fun isSequencedRun(cards: List<Card>): Boolean {
        if (cards.size <= 1) return true
        return cards.zipWithNext().all { (upper, lower) -> canStackOnWork(upper, lower) }
    }

    /** The card currently exposed at [source], or null if that source is empty. */
    fun cardAt(player: PlayerState, source: CardSource): Card? = when (source) {
        is CardSource.Demon -> player.demonTop
        is CardSource.Waste -> player.wasteTop
        is CardSource.Work -> player.workExposed(source.pileIndex)
    }

    /**
     * Index of the topmost card of the longest sequenced run ending at the
     * exposed card of [pileIndex]. Returns -1 for an empty pile.
     */
    fun runStartIndex(player: PlayerState, pileIndex: Int): Int {
        val pile = player.work.getOrNull(pileIndex) ?: return -1
        if (pile.isEmpty()) return -1
        var start = pile.lastIndex
        while (start > 0 && canStackOnWork(pile[start - 1], pile[start])) start--
        return start
    }

    /** Every foundation that would accept [card] right now. */
    fun foundationsAccepting(state: GameState, card: Card): List<Foundation> =
        state.foundations.filter { it.accepts(card) }

    /**
     * All legal, state-changing moves for [playerId], roughly best-first:
     * foundation plays, then plays that shrink the demon, then work tidying,
     * then flipping the stock. Used by the AI and by tap-to-play.
     */
    fun legalMoves(state: GameState, playerId: Int): List<Move> {
        if (state.isOver) return emptyList()
        val player = state.player(playerId) ?: return emptyList()
        val moves = mutableListOf<Move>()

        val sources = buildList {
            add(CardSource.Demon)
            addAll(player.work.indices.map { CardSource.Work(it) })
            add(CardSource.Waste)
        }

        // 1. Foundation plays, demon first because they shrink the demon pile.
        for (source in sources) {
            val card = cardAt(player, source) ?: continue
            for (foundation in foundationsAccepting(state, card)) {
                moves += Move.PlayToFoundation(playerId, source, foundation.id)
            }
            if (card.rank == Rank.ACE) {
                moves += Move.PlayToFoundation(playerId, source, null)
            }
        }

        // 2. Demon card onto a work pile — the main way the demon shrinks.
        player.demonTop?.let { demonCard ->
            for (pileIndex in player.work.indices) {
                val pile = player.work[pileIndex]
                if (pile.isEmpty() || canStackOnWork(pile.last(), demonCard)) {
                    moves += Move.MoveToWork(playerId, CardSource.Demon, pileIndex)
                }
            }
        }

        // 3. Waste card onto a work pile.
        player.wasteTop?.let { wasteCard ->
            for (pileIndex in player.work.indices) {
                val pile = player.work[pileIndex]
                if (pile.isEmpty() || canStackOnWork(pile.last(), wasteCard)) {
                    moves += Move.MoveToWork(playerId, CardSource.Waste, pileIndex)
                }
            }
        }

        // 4. Work-to-work runs.
        for (from in player.work.indices) {
            val start = runStartIndex(player, from)
            if (start < 0) continue
            val head = player.work[from][start]
            for (to in player.work.indices) {
                if (to == from) continue
                val target = player.work[to]
                if (target.isEmpty()) {
                    // Emptying one slot to fill another achieves nothing.
                    if (start == 0) continue
                    moves += Move.MoveWorkStack(playerId, from, start, to)
                } else if (canStackOnWork(target.last(), head)) {
                    moves += Move.MoveWorkStack(playerId, from, start, to)
                }
            }
        }

        // 5. Stock.
        if (player.stock.isNotEmpty() || player.waste.isNotEmpty()) {
            moves += Move.FlipStock(playerId)
        }
        return moves
    }

    /** Legal moves other than flipping the stock — i.e. moves that make progress. */
    fun productiveMoves(state: GameState, playerId: Int): List<Move> =
        legalMoves(state, playerId).filterNot { it is Move.FlipStock }

    /**
     * Best single move for a tapped [source], or null if that card has nowhere
     * to go. Foundations win, then a real work pile, then an empty slot.
     */
    fun bestMoveFor(state: GameState, playerId: Int, source: CardSource): Move? {
        val player = state.player(playerId) ?: return null
        val card = cardAt(player, source) ?: return null

        foundationsAccepting(state, card).firstOrNull()?.let {
            return Move.PlayToFoundation(playerId, source, it.id)
        }
        if (card.rank == Rank.ACE) return Move.PlayToFoundation(playerId, source, null)

        // Tapping a work pile should carry the whole sequenced run with it.
        if (source is CardSource.Work) {
            val start = runStartIndex(player, source.pileIndex)
            if (start >= 0) {
                val head = player.work[source.pileIndex][start]
                player.work.indices
                    .filter { it != source.pileIndex && player.work[it].isNotEmpty() }
                    .firstOrNull { canStackOnWork(player.work[it].last(), head) }
                    ?.let { return Move.MoveWorkStack(playerId, source.pileIndex, start, it) }

                if (start > 0) {
                    player.work.indices
                        .firstOrNull { it != source.pileIndex && player.work[it].isEmpty() }
                        ?.let { return Move.MoveWorkStack(playerId, source.pileIndex, start, it) }
                }
            }
            return null
        }

        player.work.indices
            .filter { player.work[it].isNotEmpty() }
            .firstOrNull { canStackOnWork(player.work[it].last(), card) }
            ?.let { return Move.MoveToWork(playerId, source, it) }

        player.work.indices
            .firstOrNull { player.work[it].isEmpty() }
            ?.let { return Move.MoveToWork(playerId, source, it) }

        return null
    }

    /**
     * True when [playerId] has no productive move now and cannot reach one by
     * cycling their stock. Simulating the cycle is the only honest way to tell:
     * with only the top of each three playable, a player can be one flip away
     * from a move, or forever locked out.
     */
    fun isStuck(state: GameState, playerId: Int): Boolean {
        if (productiveMoves(state, playerId).isNotEmpty()) return false
        val player = state.player(playerId) ?: return true
        if (player.stock.isEmpty() && player.waste.isEmpty()) return true

        // Two full passes is more than enough to revisit every reachable top card.
        val maxFlips = 2 * (player.stock.size + player.waste.size) / STOCK_DEAL_SIZE + 4
        var probe = state
        repeat(maxFlips) {
            // applyRaw, not applyMove: the full path would re-enter this check.
            val result = GameEngine.applyRaw(probe, Move.FlipStock(playerId))
            if (result !is MoveResult.Applied) return true
            probe = result.state
            if (productiveMoves(probe, playerId).isNotEmpty()) return false
        }
        return true
    }
}
