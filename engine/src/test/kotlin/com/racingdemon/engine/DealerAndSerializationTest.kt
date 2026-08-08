package com.racingdemon.engine

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class DealerAndSerializationTest {

    private val json = Json

    @Test
    fun `the deal gives each player a demon, four work piles and a stock`() {
        val state = Dealer.deal(seed = 42L, playerNames = listOf("You", "Demon"))

        assertEquals(2, state.players.size)
        state.players.forEach { player ->
            assertEquals(DEMON_SIZE, player.demon.size)
            assertEquals(WORK_PILE_COUNT, player.work.size)
            assertTrue(player.work.all { it.size == 1 })
            assertEquals(52 - DEMON_SIZE - WORK_PILE_COUNT, player.stock.size)
            assertTrue(player.waste.isEmpty())

            val all = player.demon + player.work.flatten() + player.stock
            assertEquals(52, all.size)
            assertEquals(52, all.toSet().size)
        }
        assertTrue(state.foundations.isEmpty())
        assertEquals(Phase.Playing, state.phase)
    }

    @Test
    fun `the same seed always deals the same round`() {
        assertEquals(
            Dealer.deal(7L, listOf("You", "Demon")),
            Dealer.deal(7L, listOf("You", "Demon")),
        )
        assertNotEquals(
            Dealer.deal(7L, listOf("You", "Demon")),
            Dealer.deal(8L, listOf("You", "Demon")),
        )
    }

    @Test
    fun `players do not get identical shuffles`() {
        val state = Dealer.deal(11L, listOf("You", "Demon"))
        assertNotEquals(state.players[0].demon, state.players[1].demon)
    }

    @Test
    fun `game state survives a serialization round trip`() {
        val dealt = Dealer.deal(3L, listOf("You", "Demon"))
        val played = GameEngine.applyAll(
            dealt,
            listOf(Move.FlipStock(0), Move.FlipStock(1), Move.FlipStock(0)),
        )

        val text = json.encodeToString(GameState.serializer(), played)
        assertEquals(played, json.decodeFromString(GameState.serializer(), text))
    }

    @Test
    fun `a finished round survives a serialization round trip`() {
        val finished = GameEngine.applyMove(
            testState(testPlayer(demon = cards("AS"))),
            Move.PlayToFoundation(0, CardSource.Demon, null),
        ).applied().state

        val text = json.encodeToString(GameState.serializer(), finished)
        assertEquals(finished, json.decodeFromString(GameState.serializer(), text))
    }

    @Test
    fun `every move type survives a serialization round trip`() {
        // These become Nearby Connections payloads in Phase 2, so every variant
        // has to make the trip intact.
        val moves = listOf<Move>(
            Move.PlayToFoundation(0, CardSource.Demon, null),
            Move.PlayToFoundation(1, CardSource.Waste, 3),
            Move.PlayToFoundation(0, CardSource.Work(2), 0),
            Move.MoveToWork(1, CardSource.Demon, 3),
            Move.MoveWorkStack(0, fromPile = 1, fromIndex = 2, toPile = 3),
            Move.FlipStock(1),
        )
        moves.forEach { move ->
            val text = json.encodeToString(Move.serializer(), move)
            assertEquals(move, json.decodeFromString(Move.serializer(), text))
        }
    }

    @Test
    fun `game events survive a serialization round trip`() {
        val events = listOf<GameEvent>(
            GameEvent.FoundationStarted(0, 1, card("AS")),
            GameEvent.PlayedToFoundation(1, 1, card("2S")),
            GameEvent.MovedToWork(0, cards("9H", "8S"), 2),
            GameEvent.DemonFlipped(0, card("KD"), 12),
            GameEvent.StockFlipped(1, 3),
            GameEvent.StockRecycled(0, 21),
            GameEvent.RoundEnded(0, RoundEndReason.DEMON_EMPTIED),
        )
        events.forEach { event ->
            val text = json.encodeToString(GameEvent.serializer(), event)
            assertEquals(event, json.decodeFromString(GameEvent.serializer(), text))
        }
    }
}
