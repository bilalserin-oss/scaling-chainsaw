package com.racingdemon.engine

import kotlinx.serialization.Serializable

/**
 * Where a single card is being taken from. Only ever the exposed card of that
 * source — you can never reach into the middle of a pile with a [Move] that
 * carries a [CardSource].
 */
@Serializable
sealed interface CardSource {
    @Serializable
    data class Work(val pileIndex: Int) : CardSource

    @Serializable
    data object Demon : CardSource

    @Serializable
    data object Waste : CardSource
}

/**
 * Every player action, serializable so that in Phase 2 the same object travels
 * over Nearby Connections and is validated by the host. The UI never mutates
 * state; it only submits these.
 */
@Serializable
sealed interface Move {
    val playerId: Int

    /**
     * Play one card onto a shared foundation. [foundationId] of null means
     * "start a new foundation with this ace".
     */
    @Serializable
    data class PlayToFoundation(
        override val playerId: Int,
        val source: CardSource,
        val foundationId: Int? = null,
    ) : Move

    /** Move a single card onto one of your own work piles. */
    @Serializable
    data class MoveToWork(
        override val playerId: Int,
        val source: CardSource,
        val targetPile: Int,
    ) : Move

    /**
     * Move a sequenced run from one work pile to another. [fromIndex] is the
     * index of the head card within the source pile; everything from there down
     * travels with it.
     */
    @Serializable
    data class MoveWorkStack(
        override val playerId: Int,
        val fromPile: Int,
        val fromIndex: Int,
        val toPile: Int,
    ) : Move

    /** Turn three cards from the stock onto the waste, recycling if exhausted. */
    @Serializable
    data class FlipStock(override val playerId: Int) : Move
}

@Serializable
enum class RejectReason {
    ROUND_OVER,
    NO_SUCH_PLAYER,
    EMPTY_SOURCE,
    NO_SUCH_PILE,
    NO_SUCH_FOUNDATION,

    /** Tried to start a foundation with something that isn't an ace. */
    NOT_AN_ACE,

    /** The foundation already has a king; nothing more fits. */
    FOUNDATION_COMPLETE,

    /**
     * The foundation moved on before this move landed. In Phase 2 this is the
     * loser of a foundation race.
     */
    FOUNDATION_OCCUPIED,

    WRONG_SUIT,

    /** Work piles build down in alternating colours; this card matched colour. */
    SAME_COLOR,

    /** Not one below the target card (work) or one above (foundation). */
    WRONG_RANK,

    /** The run being dragged isn't a valid descending, alternating sequence. */
    NOT_SEQUENCED,

    /** Legal but pointless, e.g. shuffling a whole pile into an empty slot. */
    NO_OP,

    SOURCE_EQUALS_TARGET,
}

/**
 * Things that happened as a result of a move, for the UI to animate. In Phase 2
 * this same list is what the host broadcasts to the guest.
 */
@Serializable
sealed interface GameEvent {
    @Serializable
    data class FoundationStarted(val playerId: Int, val foundationId: Int, val card: Card) : GameEvent

    @Serializable
    data class PlayedToFoundation(val playerId: Int, val foundationId: Int, val card: Card) : GameEvent

    @Serializable
    data class MovedToWork(val playerId: Int, val cards: List<Card>, val targetPile: Int) : GameEvent

    @Serializable
    data class DemonFlipped(val playerId: Int, val newTop: Card?, val remaining: Int) : GameEvent

    @Serializable
    data class StockFlipped(val playerId: Int, val count: Int) : GameEvent

    @Serializable
    data class StockRecycled(val playerId: Int, val count: Int) : GameEvent

    @Serializable
    data class RoundEnded(val winnerId: Int?, val reason: RoundEndReason) : GameEvent
}

/**
 * The result of asking the engine to apply a move. [Rejected] carries the
 * original state untouched, so a caller can always keep going.
 */
sealed interface MoveResult {
    data class Applied(val state: GameState, val events: List<GameEvent>) : MoveResult

    data class Rejected(val reason: RejectReason, val state: GameState) : MoveResult
}
