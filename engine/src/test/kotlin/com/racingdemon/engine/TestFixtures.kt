package com.racingdemon.engine

import kotlin.test.assertEquals
import kotlin.test.fail

/** Parses "AS", "10H", "QD" into a [Card] so test tableaux stay readable. */
fun card(text: String): Card {
    val suit = when (text.last()) {
        'S' -> Suit.SPADES
        'H' -> Suit.HEARTS
        'D' -> Suit.DIAMONDS
        'C' -> Suit.CLUBS
        else -> error("bad suit in '$text'")
    }
    val label = text.dropLast(1)
    val rank = Rank.entries.firstOrNull { it.label == label } ?: error("bad rank in '$text'")
    return Card(rank, suit)
}

fun cards(vararg text: String): List<Card> = text.map(::card)

fun testPlayer(
    id: Int = 0,
    demon: List<Card> = emptyList(),
    work: List<List<Card>> = List(WORK_PILE_COUNT) { emptyList() },
    stock: List<Card> = emptyList(),
    waste: List<Card> = emptyList(),
    foundationCardsPlayed: Int = 0,
) = PlayerState(id, "P$id", demon, work, stock, waste, foundationCardsPlayed)

fun testState(
    vararg players: PlayerState,
    foundations: List<Foundation> = emptyList(),
) = GameState(players = players.toList(), foundations = foundations)

fun foundation(id: Int, vararg text: String): Foundation {
    val list = cards(*text)
    return Foundation(id, list.first().suit, list)
}

fun MoveResult.applied(): MoveResult.Applied = this as? MoveResult.Applied
    ?: fail("expected Applied but was $this")

fun MoveResult.assertRejected(reason: RejectReason): MoveResult.Rejected {
    val rejected = this as? MoveResult.Rejected ?: fail("expected Rejected($reason) but was $this")
    assertEquals(reason, rejected.reason)
    return rejected
}
