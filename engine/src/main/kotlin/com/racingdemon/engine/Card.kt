package com.racingdemon.engine

import kotlinx.serialization.Serializable

enum class CardColor { RED, BLACK }

enum class Suit(val symbol: String, val color: CardColor) {
    CLUBS("♣", CardColor.BLACK),
    DIAMONDS("♦", CardColor.RED),
    HEARTS("♥", CardColor.RED),
    SPADES("♠", CardColor.BLACK),
}

enum class Rank(val value: Int, val label: String) {
    ACE(1, "A"),
    TWO(2, "2"),
    THREE(3, "3"),
    FOUR(4, "4"),
    FIVE(5, "5"),
    SIX(6, "6"),
    SEVEN(7, "7"),
    EIGHT(8, "8"),
    NINE(9, "9"),
    TEN(10, "10"),
    JACK(11, "J"),
    QUEEN(12, "Q"),
    KING(13, "K"),
}

@Serializable
data class Card(val rank: Rank, val suit: Suit) {
    val color: CardColor get() = suit.color

    /** Stable identity for Compose animation keys. Unique within one player's deck. */
    val id: Int get() = suit.ordinal * 13 + rank.ordinal

    override fun toString(): String = "${rank.label}${suit.symbol}"
}

/** A full 52-card deck in a deterministic order. Each player owns one. */
fun fullDeck(): List<Card> = Suit.entries.flatMap { suit -> Rank.entries.map { rank -> Card(rank, suit) } }
