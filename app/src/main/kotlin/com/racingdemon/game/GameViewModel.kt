package com.racingdemon.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.racingdemon.engine.CardSource
import com.racingdemon.engine.Dealer
import com.racingdemon.engine.GameEngine
import com.racingdemon.engine.GameEvent
import com.racingdemon.engine.GameState
import com.racingdemon.engine.MatchScore
import com.racingdemon.engine.Move
import com.racingdemon.engine.MoveResult
import com.racingdemon.engine.Phase
import com.racingdemon.engine.RejectReason
import com.racingdemon.engine.RoundScore
import com.racingdemon.engine.Rules
import com.racingdemon.engine.Scoring
import com.racingdemon.engine.ai.AiDifficulty
import com.racingdemon.engine.ai.AiPlayer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

const val HUMAN_ID = 0
const val AI_ID = 1

/** Anything on the table the UI can highlight, shake or drop a card onto. */
sealed interface TableSlot {
    data class Work(val index: Int) : TableSlot
    data object Demon : TableSlot
    data object Waste : TableSlot
    data class FoundationSlot(val id: Int) : TableSlot
    data object NewFoundation : TableSlot
}

/**
 * Per-slot animation triggers. The value is a token that simply increments; a
 * composable animates whenever the token it is watching changes, which keeps
 * feedback instant without the UI having to diff game state.
 */
data class Feedback(
    val pulses: Map<TableSlot, Long> = emptyMap(),
    val shakes: Map<TableSlot, Long> = emptyMap(),
    val message: String? = null,
    val messageToken: Long = 0,
)

data class GameUiState(
    val game: GameState,
    val match: MatchScore = MatchScore(),
    val difficulty: AiDifficulty = AiDifficulty.MEDIUM,
    val roundNumber: Int = 1,
    val roundScores: List<RoundScore> = emptyList(),
    val feedback: Feedback = Feedback(),
) {
    val human get() = game.players[HUMAN_ID]
    val opponent get() = game.players[AI_ID]
    val isRoundOver get() = game.isOver
}

/**
 * Owns the clock and the feedback, nothing else. Every rule decision goes
 * through [GameEngine]; the UI submits [Move]s and never edits state itself,
 * which is the same contract the network layer will use in Phase 2.
 */
class GameViewModel : ViewModel() {

    private val _state = MutableStateFlow(newRound(seed = Random.nextLong(), roundNumber = 1))
    val state: StateFlow<GameUiState> = _state.asStateFlow()

    private var aiJob: Job? = null
    private val aiRandom = Random(Random.nextLong())
    private var tokenSource = 0L

    init {
        startAi()
    }

    private fun newRound(seed: Long, roundNumber: Int): GameUiState = GameUiState(
        game = Dealer.deal(seed, listOf("You", "Demon")),
        roundNumber = roundNumber,
    )

    // ------------------------------------------------------------ commands

    /** Tap-to-play: ask the engine for the best destination and submit it. */
    fun tap(source: CardSource) {
        val current = _state.value
        if (current.isRoundOver) return
        val move = Rules.bestMoveFor(current.game, HUMAN_ID, source)
        if (move == null) {
            shake(source.toSlot(), "Nowhere to go")
            return
        }
        submit(move)
    }

    fun flipStock() {
        if (_state.value.isRoundOver) return
        submit(Move.FlipStock(HUMAN_ID))
    }

    /** Drag-and-drop resolved to a concrete destination. */
    fun dropOn(source: CardSource, target: TableSlot) {
        val current = _state.value
        if (current.isRoundOver) return
        val move = when (target) {
            is TableSlot.FoundationSlot -> Move.PlayToFoundation(HUMAN_ID, source, target.id)
            is TableSlot.NewFoundation -> Move.PlayToFoundation(HUMAN_ID, source, null)
            is TableSlot.Work -> when (source) {
                // Dragging a work pile carries its whole sequenced run, matching tap.
                is CardSource.Work -> {
                    val start = Rules.runStartIndex(current.human, source.pileIndex)
                    if (start < 0) return
                    Move.MoveWorkStack(HUMAN_ID, source.pileIndex, start, target.index)
                }
                else -> Move.MoveToWork(HUMAN_ID, source, target.index)
            }
            TableSlot.Demon, TableSlot.Waste -> return
        }
        submit(move)
    }

    fun submit(move: Move) {
        val current = _state.value
        when (val result = GameEngine.applyMove(current.game, move)) {
            is MoveResult.Applied -> {
                _state.update {
                    it.copy(
                        game = result.state,
                        feedback = it.feedback.pulsing(slotsTouchedBy(result.events)),
                    )
                }
                if (result.state.isOver) endRound(result.state)
            }

            is MoveResult.Rejected -> {
                // Phase 2 will deliver these from the host instead; the UI reaction
                // is identical either way.
                shake(move.sourceSlot(), describe(result.reason))
            }
        }
    }

    fun setDifficulty(difficulty: AiDifficulty) {
        _state.update { it.copy(difficulty = difficulty) }
        startAi()
    }

    fun nextRound() {
        val current = _state.value
        _state.value = newRound(Random.nextLong(), current.roundNumber + 1)
            .copy(match = current.match, difficulty = current.difficulty)
        startAi()
    }

    // ------------------------------------------------------------------ ai

    private fun startAi() {
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            while (isActive) {
                val snapshot = _state.value
                delay(snapshot.difficulty.tickMillis)
                val now = _state.value
                if (now.isRoundOver) continue

                val move = AiPlayer.chooseMove(now.game, AI_ID, aiRandom, now.difficulty) ?: continue
                when (val result = GameEngine.applyMove(now.game, move)) {
                    is MoveResult.Applied -> {
                        _state.update {
                            it.copy(
                                game = result.state,
                                // Only foundation pulses: the opponent's own tableau
                                // isn't on screen, but their foundation plays are.
                                feedback = it.feedback.pulsing(
                                    slotsTouchedBy(result.events).filterIsInstance<TableSlot.FoundationSlot>().toSet(),
                                ),
                            )
                        }
                        if (result.state.isOver) endRound(result.state)
                    }

                    is MoveResult.Rejected -> Unit // the opponent simply tries again next tick
                }
            }
        }
    }

    private fun endRound(finished: GameState) {
        val scores = Scoring.scoreRound(finished)
        _state.update { it.copy(roundScores = scores, match = it.match.plus(scores)) }
    }

    // ------------------------------------------------------------ feedback

    private fun shake(slot: TableSlot?, message: String) {
        val token = ++tokenSource
        _state.update {
            it.copy(
                feedback = it.feedback.copy(
                    shakes = slot?.let { s -> it.feedback.shakes + (s to token) } ?: it.feedback.shakes,
                    message = message,
                    messageToken = token,
                ),
            )
        }
    }

    private fun Feedback.pulsing(slots: Set<TableSlot>): Feedback {
        if (slots.isEmpty()) return this
        val token = ++tokenSource
        return copy(pulses = pulses + slots.associateWith { token })
    }

    private fun slotsTouchedBy(events: List<GameEvent>): Set<TableSlot> = events.mapNotNull { event ->
        when (event) {
            is GameEvent.FoundationStarted -> TableSlot.FoundationSlot(event.foundationId)
            is GameEvent.PlayedToFoundation -> TableSlot.FoundationSlot(event.foundationId)
            is GameEvent.MovedToWork -> TableSlot.Work(event.targetPile)
            is GameEvent.DemonFlipped -> TableSlot.Demon
            else -> null
        }
    }.toSet()

    private fun describe(reason: RejectReason): String = when (reason) {
        RejectReason.FOUNDATION_OCCUPIED -> "Beaten to it"
        RejectReason.FOUNDATION_COMPLETE -> "That pile is finished"
        RejectReason.WRONG_SUIT -> "Wrong suit"
        RejectReason.SAME_COLOR -> "Needs alternating colours"
        RejectReason.WRONG_RANK -> "Doesn't fit there"
        RejectReason.NOT_AN_ACE -> "Only an ace starts a pile"
        RejectReason.NOT_SEQUENCED -> "Not a sequence"
        RejectReason.EMPTY_SOURCE -> "Nothing there"
        RejectReason.ROUND_OVER -> "Round over"
        RejectReason.NO_OP, RejectReason.SOURCE_EQUALS_TARGET -> "That changes nothing"
        RejectReason.NO_SUCH_PILE, RejectReason.NO_SUCH_FOUNDATION, RejectReason.NO_SUCH_PLAYER -> "Illegal move"
    }
}

fun CardSource.toSlot(): TableSlot = when (this) {
    is CardSource.Demon -> TableSlot.Demon
    is CardSource.Waste -> TableSlot.Waste
    is CardSource.Work -> TableSlot.Work(pileIndex)
}

private fun Move.sourceSlot(): TableSlot? = when (this) {
    is Move.PlayToFoundation -> source.toSlot()
    is Move.MoveToWork -> source.toSlot()
    is Move.MoveWorkStack -> TableSlot.Work(fromPile)
    is Move.FlipStock -> TableSlot.Waste
}

/** True when the round ended because someone actually cleared their demon. */
val GameState.wasRaced: Boolean
    get() = (phase as? Phase.RoundOver)?.winnerId != null
