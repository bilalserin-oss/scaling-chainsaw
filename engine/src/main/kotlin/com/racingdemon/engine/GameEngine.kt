package com.racingdemon.engine

/**
 * The rules engine. Entirely pure: `applyMove(state, move)` returns a brand new
 * state or a rejection, never touching the input. That property is what lets
 * Phase 2's host replay moves in arrival order and stay authoritative.
 */
object GameEngine {

    fun applyMove(state: GameState, move: Move): MoveResult {
        val result = applyRaw(state, move)
        if (result !is MoveResult.Applied) return result

        // A deadlock can only newly appear once someone has run out of things to
        // do and is reduced to cycling their stock, so that's the only time we
        // pay for the check.
        if (move is Move.FlipStock && !result.state.isOver) {
            val stuck = result.state.players.all { Rules.isStuck(result.state, it.id) }
            if (stuck) {
                return MoveResult.Applied(
                    result.state.copy(phase = Phase.RoundOver(null, RoundEndReason.DEADLOCK)),
                    result.events + GameEvent.RoundEnded(null, RoundEndReason.DEADLOCK),
                )
            }
        }
        return result
    }

    /** [applyMove] without the deadlock sweep, so the sweep can use it safely. */
    internal fun applyRaw(state: GameState, move: Move): MoveResult {
        if (state.isOver) return MoveResult.Rejected(RejectReason.ROUND_OVER, state)
        val player = state.player(move.playerId)
            ?: return MoveResult.Rejected(RejectReason.NO_SUCH_PLAYER, state)

        return when (move) {
            is Move.PlayToFoundation -> playToFoundation(state, player, move)
            is Move.MoveToWork -> moveToWork(state, player, move)
            is Move.MoveWorkStack -> moveWorkStack(state, player, move)
            is Move.FlipStock -> flipStock(state, player)
        }
    }

    /** Apply a list of moves, ignoring rejections. Handy for tests and replay. */
    fun applyAll(state: GameState, moves: List<Move>): GameState =
        moves.fold(state) { acc, move ->
            when (val result = applyMove(acc, move)) {
                is MoveResult.Applied -> result.state
                is MoveResult.Rejected -> acc
            }
        }

    // ---------------------------------------------------------------- moves

    private fun playToFoundation(
        state: GameState,
        player: PlayerState,
        move: Move.PlayToFoundation,
    ): MoveResult {
        if (move.source is CardSource.Work && move.source.pileIndex !in player.work.indices) {
            return MoveResult.Rejected(RejectReason.NO_SUCH_PILE, state)
        }
        val card = Rules.cardAt(player, move.source)
            ?: return MoveResult.Rejected(RejectReason.EMPTY_SOURCE, state)

        val events = mutableListOf<GameEvent>()
        val foundations: List<Foundation>

        if (move.foundationId == null) {
            if (card.rank != Rank.ACE) return MoveResult.Rejected(RejectReason.NOT_AN_ACE, state)
            val newId = (state.foundations.maxOfOrNull { it.id } ?: -1) + 1
            foundations = state.foundations + Foundation(newId, card.suit, listOf(card))
            events += GameEvent.FoundationStarted(player.id, newId, card)
        } else {
            val foundation = state.foundation(move.foundationId)
                ?: return MoveResult.Rejected(RejectReason.NO_SUCH_FOUNDATION, state)
            if (!foundation.accepts(card)) {
                return MoveResult.Rejected(foundationRejection(foundation, card), state)
            }
            foundations = state.foundations.map {
                if (it.id == foundation.id) it.copy(cards = it.cards + card) else it
            }
            events += GameEvent.PlayedToFoundation(player.id, foundation.id, card)
        }

        val afterRemoval = removeCard(player, move.source)
            .copy(foundationCardsPlayed = player.foundationCardsPlayed + 1)
        if (move.source is CardSource.Demon) {
            events += GameEvent.DemonFlipped(player.id, afterRemoval.demonTop, afterRemoval.demonRemaining)
        }

        val next = state.withPlayer(afterRemoval).copy(
            foundations = foundations,
            moveCounter = state.moveCounter + 1,
        )
        return finish(next, player, afterRemoval, events)
    }

    /**
     * Distinguish "someone beat me to it" from "that was never going to fit" —
     * Phase 2 shows the two very differently.
     */
    private fun foundationRejection(foundation: Foundation, card: Card): RejectReason = when {
        foundation.suit != card.suit -> RejectReason.WRONG_SUIT
        foundation.isComplete -> RejectReason.FOUNDATION_COMPLETE
        card.rank.value <= foundation.top.rank.value -> RejectReason.FOUNDATION_OCCUPIED
        else -> RejectReason.WRONG_RANK
    }

    private fun moveToWork(state: GameState, player: PlayerState, move: Move.MoveToWork): MoveResult {
        if (move.targetPile !in player.work.indices) {
            return MoveResult.Rejected(RejectReason.NO_SUCH_PILE, state)
        }
        if (move.source is CardSource.Work) {
            if (move.source.pileIndex !in player.work.indices) {
                return MoveResult.Rejected(RejectReason.NO_SUCH_PILE, state)
            }
            if (move.source.pileIndex == move.targetPile) {
                return MoveResult.Rejected(RejectReason.SOURCE_EQUALS_TARGET, state)
            }
        }
        val card = Rules.cardAt(player, move.source)
            ?: return MoveResult.Rejected(RejectReason.EMPTY_SOURCE, state)

        val target = player.work[move.targetPile]
        if (target.isEmpty()) {
            // Sliding the last card out of one slot into another empty slot is a
            // no-op that would let the AI spin forever.
            if (move.source is CardSource.Work && player.work[move.source.pileIndex].size == 1) {
                return MoveResult.Rejected(RejectReason.NO_OP, state)
            }
        } else if (!Rules.canStackOnWork(target.last(), card)) {
            return MoveResult.Rejected(workRejection(target.last(), card), state)
        }

        val events = mutableListOf<GameEvent>()
        var updated = removeCard(player, move.source)
        updated = updated.copy(
            work = updated.work.mapIndexed { index, pile ->
                if (index == move.targetPile) pile + card else pile
            },
        )
        events += GameEvent.MovedToWork(player.id, listOf(card), move.targetPile)
        if (move.source is CardSource.Demon) {
            events += GameEvent.DemonFlipped(player.id, updated.demonTop, updated.demonRemaining)
        }

        val next = state.withPlayer(updated).copy(moveCounter = state.moveCounter + 1)
        return finish(next, player, updated, events)
    }

    private fun moveWorkStack(state: GameState, player: PlayerState, move: Move.MoveWorkStack): MoveResult {
        if (move.fromPile !in player.work.indices || move.toPile !in player.work.indices) {
            return MoveResult.Rejected(RejectReason.NO_SUCH_PILE, state)
        }
        if (move.fromPile == move.toPile) {
            return MoveResult.Rejected(RejectReason.SOURCE_EQUALS_TARGET, state)
        }
        val from = player.work[move.fromPile]
        if (from.isEmpty()) return MoveResult.Rejected(RejectReason.EMPTY_SOURCE, state)
        if (move.fromIndex !in from.indices) return MoveResult.Rejected(RejectReason.NOT_SEQUENCED, state)

        val run = from.subList(move.fromIndex, from.size).toList()
        if (!Rules.isSequencedRun(run)) return MoveResult.Rejected(RejectReason.NOT_SEQUENCED, state)

        val target = player.work[move.toPile]
        if (target.isEmpty()) {
            if (move.fromIndex == 0) return MoveResult.Rejected(RejectReason.NO_OP, state)
        } else if (!Rules.canStackOnWork(target.last(), run.first())) {
            return MoveResult.Rejected(workRejection(target.last(), run.first()), state)
        }

        val updated = player.copy(
            work = player.work.mapIndexed { index, pile ->
                when (index) {
                    move.fromPile -> pile.subList(0, move.fromIndex).toList()
                    move.toPile -> pile + run
                    else -> pile
                }
            },
        )
        val events = listOf<GameEvent>(GameEvent.MovedToWork(player.id, run, move.toPile))
        val next = state.withPlayer(updated).copy(moveCounter = state.moveCounter + 1)
        return finish(next, player, updated, events)
    }

    private fun workRejection(target: Card, moving: Card): RejectReason = when {
        target.color == moving.color -> RejectReason.SAME_COLOR
        else -> RejectReason.WRONG_RANK
    }

    private fun flipStock(state: GameState, player: PlayerState): MoveResult {
        if (player.stock.isEmpty() && player.waste.isEmpty()) {
            return MoveResult.Rejected(RejectReason.EMPTY_SOURCE, state)
        }
        val events = mutableListOf<GameEvent>()
        var stock = player.stock
        var waste = player.waste

        if (stock.isEmpty()) {
            // Turn the whole waste face down again without shuffling: the card at
            // the bottom of the waste becomes the top of the new stock.
            stock = waste.reversed()
            waste = emptyList()
            events += GameEvent.StockRecycled(player.id, stock.size)
        }

        val count = minOf(STOCK_DEAL_SIZE, stock.size)
        val drawn = stock.takeLast(count).reversed() // last of stock is drawn first
        val updated = player.copy(
            stock = stock.subList(0, stock.size - count).toList(),
            waste = waste + drawn,
        )
        events += GameEvent.StockFlipped(player.id, count)

        val next = state.withPlayer(updated).copy(moveCounter = state.moveCounter + 1)
        return MoveResult.Applied(next, events)
    }

    // ------------------------------------------------------------- helpers

    private fun removeCard(player: PlayerState, source: CardSource): PlayerState = when (source) {
        is CardSource.Demon -> player.copy(demon = player.demon.dropLast(1))
        is CardSource.Waste -> player.copy(waste = player.waste.dropLast(1))
        is CardSource.Work -> player.copy(
            work = player.work.mapIndexed { index, pile ->
                if (index == source.pileIndex) pile.dropLast(1) else pile
            },
        )
    }

    /**
     * Stamp the round as over the instant a demon pile empties. The win has to be
     * caused by *this* move — it's the act of clearing the last demon card that
     * wins, not merely having none left.
     */
    private fun finish(
        state: GameState,
        before: PlayerState,
        after: PlayerState,
        events: List<GameEvent>,
    ): MoveResult {
        if (before.demon.isEmpty() || after.demon.isNotEmpty()) {
            return MoveResult.Applied(state, events)
        }
        return MoveResult.Applied(
            state.copy(phase = Phase.RoundOver(after.id, RoundEndReason.DEMON_EMPTIED)),
            events + GameEvent.RoundEnded(after.id, RoundEndReason.DEMON_EMPTIED),
        )
    }
}
