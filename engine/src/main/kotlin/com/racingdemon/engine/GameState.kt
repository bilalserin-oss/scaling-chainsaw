package com.racingdemon.engine

import kotlinx.serialization.Serializable

const val WORK_PILE_COUNT = 4
const val DEMON_SIZE = 13
const val STOCK_DEAL_SIZE = 3

/**
 * One player's private tableau.
 *
 * List conventions (kept identical everywhere so serialization is unambiguous):
 *  - [demon]: index 0 is the bottom, `last()` is the face-up top card.
 *  - [work]:  index 0 is the bottom (highest card), `last()` is the exposed card
 *             you can play or build on.
 *  - [stock]: face down. `last()` is the next card to be turned over.
 *  - [waste]: face up. `last()` is the only playable card.
 */
@Serializable
data class PlayerState(
    val id: Int,
    val name: String,
    val demon: List<Card>,
    val work: List<List<Card>>,
    val stock: List<Card>,
    val waste: List<Card>,
    val foundationCardsPlayed: Int = 0,
) {
    val demonTop: Card? get() = demon.lastOrNull()
    val wasteTop: Card? get() = waste.lastOrNull()
    val demonRemaining: Int get() = demon.size
    val hasWon: Boolean get() = demon.isEmpty()

    fun workExposed(pileIndex: Int): Card? = work.getOrNull(pileIndex)?.lastOrNull()
}

/**
 * A shared foundation pile in the middle of the table. Started by an ace and
 * built up by suit to the king. Once a card is here it never leaves.
 */
@Serializable
data class Foundation(val id: Int, val suit: Suit, val cards: List<Card>) {
    val top: Card get() = cards.last()
    val isComplete: Boolean get() = top.rank == Rank.KING

    /** The rank this foundation will accept next, or null when complete. */
    val nextRank: Rank? get() = if (isComplete) null else Rank.entries[top.rank.ordinal + 1]

    fun accepts(card: Card): Boolean = card.suit == suit && card.rank == nextRank
}

@Serializable
sealed interface Phase {
    @Serializable
    data object Playing : Phase

    /** Someone emptied their demon pile: the round stops immediately for everyone. */
    @Serializable
    data class RoundOver(val winnerId: Int?, val reason: RoundEndReason) : Phase
}

@Serializable
enum class RoundEndReason {
    /** A player emptied their demon pile — a genuine "Racing Demon!" call. */
    DEMON_EMPTIED,

    /**
     * Nobody has a legal move that can change anything. This can't happen in a
     * two-human game in practice, but a single-player round can wedge, so we
     * detect it rather than soft-lock the table.
     */
    DEADLOCK,
}

/**
 * The complete, serializable state of a round. Everything the UI draws and
 * everything Phase 2's host needs to broadcast lives here.
 */
@Serializable
data class GameState(
    val players: List<PlayerState>,
    val foundations: List<Foundation>,
    val phase: Phase = Phase.Playing,
    /** Monotonic; the authoritative ordering of applied moves in Phase 2. */
    val moveCounter: Long = 0,
    val seed: Long = 0,
) {
    val isOver: Boolean get() = phase is Phase.RoundOver

    fun player(id: Int): PlayerState? = players.firstOrNull { it.id == id }

    fun foundation(id: Int): Foundation? = foundations.firstOrNull { it.id == id }

    internal fun withPlayer(updated: PlayerState): GameState =
        copy(players = players.map { if (it.id == updated.id) updated else it })
}
