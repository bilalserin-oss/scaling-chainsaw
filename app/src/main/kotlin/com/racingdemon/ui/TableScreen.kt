package com.racingdemon.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racingdemon.engine.CardSource
import com.racingdemon.engine.Foundation
import com.racingdemon.engine.Rules
import com.racingdemon.engine.ai.AiDifficulty
import com.racingdemon.game.AI_ID
import com.racingdemon.game.GameUiState
import com.racingdemon.game.HUMAN_ID
import com.racingdemon.game.TableSlot
import com.racingdemon.ui.theme.Felt
import com.racingdemon.ui.theme.Gold
import com.racingdemon.ui.theme.RejectRed

@Composable
fun TableScreen(
    state: GameUiState,
    onTap: (CardSource) -> Unit,
    onFlipStock: () -> Unit,
    onDrop: (CardSource, TableSlot) -> Unit,
    onDifficulty: (AiDifficulty) -> Unit,
    onNextRound: () -> Unit,
) {
    val drag = remember { DragState(onDrop) }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Felt)
            .onGloballyPositioned { drag.updateRootOffset(it.boundsInWindow().topLeft) },
    ) {
        val gutter = 6.dp
        val workCardWidth = (maxWidth - gutter * 5) / 4
        val foundationWidth = ((maxWidth - gutter * 9) / 8).coerceIn(28.dp, 52.dp)

        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = gutter, vertical = 4.dp),
        ) {
            StatusBar(state, onDifficulty)
            Spacer(Modifier.height(6.dp))

            FoundationRow(state, drag, foundationWidth, gutter)
            Spacer(Modifier.height(4.dp))

            MessageStrip(state)

            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomStart) {
                WorkRow(state, drag, workCardWidth, gutter, onTap)
            }

            Spacer(Modifier.height(8.dp))

            BottomRow(state, drag, workCardWidth, onTap, onFlipStock)
            Spacer(Modifier.height(4.dp))
        }

        DragOverlay(drag, workCardWidth)

        if (state.isRoundOver) {
            EndOfRoundScreen(state = state, onNextRound = onNextRound)
        }
    }
}

// ------------------------------------------------------------------ chrome

@Composable
private fun StatusBar(state: GameUiState, onDifficulty: (AiDifficulty) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Round ${state.roundNumber}",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "You ${state.match.totalFor(HUMAN_ID)}   ·   Demon ${state.match.totalFor(AI_ID)}",
                color = Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            DifficultyPicker(state.difficulty, onDifficulty)
        }

        Spacer(Modifier.height(4.dp))

        // The opponent's tableau is private; what matters is how close their
        // demon pile is to empty.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Demon's pile", color = Color(0xAAFFFFFF), fontSize = 11.sp)
            Spacer(Modifier.width(6.dp))
            LinearProgressIndicator(
                progress = { 1f - state.opponent.demonRemaining / 13f },
                modifier = Modifier
                    .weight(1f)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = RejectRed,
                trackColor = Color(0x33FFFFFF),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "${state.opponent.demonRemaining}",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun DifficultyPicker(current: AiDifficulty, onPick: (AiDifficulty) -> Unit) {
    Row {
        AiDifficulty.entries.forEach { difficulty ->
            val selected = difficulty == current
            Text(
                text = difficulty.name.lowercase().replaceFirstChar { it.uppercase() },
                color = if (selected) Felt else Color.White,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) Gold else Color(0x22FFFFFF))
                    .clickable { onPick(difficulty) }
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun MessageStrip(state: GameUiState) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(state.feedback.messageToken) {
        if (state.feedback.messageToken == 0L) return@LaunchedEffect
        visible = true
        kotlinx.coroutines.delay(1100)
        visible = false
    }
    Box(Modifier.fillMaxWidth().height(16.dp), contentAlignment = Alignment.Center) {
        AnimatedVisibility(visible, enter = fadeIn(), exit = fadeOut()) {
            Text(
                state.feedback.message.orEmpty(),
                color = RejectRed,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

// ------------------------------------------------------------- foundations

@Composable
private fun FoundationRow(
    state: GameUiState,
    drag: DragState,
    cardWidth: Dp,
    gutter: Dp,
) {
    val height = cardHeightFor(cardWidth)
    Column(Modifier.fillMaxWidth()) {
        // Up to eight foundations can exist (four aces per deck), so wrap them.
        state.game.foundations.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(gutter)) {
                row.forEach { foundation ->
                    FoundationView(foundation, state, drag, cardWidth, height)
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(gutter),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val hovered = drag.hovered == TableSlot.NewFoundation
            EmptySlot(
                label = "A",
                active = hovered,
                modifier = Modifier
                    .width(cardWidth)
                    .height(height)
                    .dropTarget(drag, TableSlot.NewFoundation),
            )
            Text(
                if (state.game.foundations.isEmpty()) {
                    "Play an ace to start a pile"
                } else {
                    "Shared piles — first card there wins"
                },
                color = Color(0x99FFFFFF),
                fontSize = 11.sp,
            )
        }
    }
}

@Composable
private fun FoundationView(
    foundation: Foundation,
    state: GameUiState,
    drag: DragState,
    cardWidth: Dp,
    height: Dp,
) {
    val slot = TableSlot.FoundationSlot(foundation.id)
    val hovered = drag.hovered == slot
    FeedbackBox(
        pulseToken = state.feedback.pulses[slot],
        shakeToken = state.feedback.shakes[slot],
    ) {
        Box(
            Modifier
                .width(cardWidth)
                .height(height)
                .dropTarget(drag, slot),
        ) {
            CardFace(
                card = foundation.top,
                highlighted = hovered,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

// ---------------------------------------------------------------- work row

@Composable
private fun WorkRow(
    state: GameUiState,
    drag: DragState,
    cardWidth: Dp,
    gutter: Dp,
    onTap: (CardSource) -> Unit,
) {
    val player = state.human
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cardHeight = cardHeightFor(cardWidth)
        val longest = player.work.maxOf { it.size }
        // One fan spacing for every pile, chosen so the longest one still fits.
        val fan = if (longest <= 1) {
            22.dp
        } else {
            ((maxHeight - cardHeight) / (longest - 1)).coerceIn(7.dp, 22.dp)
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gutter),
        ) {
            player.work.indices.forEach { index ->
                WorkPileView(
                    state = state,
                    drag = drag,
                    pileIndex = index,
                    cardWidth = cardWidth,
                    fan = fan,
                    onTap = onTap,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun WorkPileView(
    state: GameUiState,
    drag: DragState,
    pileIndex: Int,
    cardWidth: Dp,
    fan: Dp,
    onTap: (CardSource) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pile = state.human.work[pileIndex]
    val slot = TableSlot.Work(pileIndex)
    val source = CardSource.Work(pileIndex)
    val cardHeight = cardHeightFor(cardWidth)

    val pileHeight = cardHeight + fan * (pile.size - 1).coerceAtLeast(0)
    val runStart = Rules.runStartIndex(state.human, pileIndex)
    val draggedCards = if (runStart >= 0) pile.drop(runStart) else emptyList()

    FeedbackBox(
        pulseToken = state.feedback.pulses[slot],
        shakeToken = state.feedback.shakes[slot],
        modifier = modifier,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(pileHeight.coerceAtLeast(cardHeight))
                .dropTarget(drag, slot)
                .clickable(enabled = pile.isNotEmpty()) { onTap(source) }
                .dragSource(drag, source, draggedCards, enabled = pile.isNotEmpty()),
        ) {
            if (pile.isEmpty()) {
                EmptySlot(
                    active = drag.hovered == slot,
                    modifier = Modifier.fillMaxWidth().height(cardHeight),
                )
            } else {
                pile.forEachIndexed { index, card ->
                    CardFace(
                        card = card,
                        highlighted = drag.hovered == slot && index == pile.lastIndex,
                        dimmed = drag.isDragging && drag.source == source && index >= runStart,
                        modifier = Modifier
                            .offset(y = fan * index)
                            .fillMaxWidth()
                            .height(cardHeight),
                    )
                }
            }
        }
    }
}

// -------------------------------------------------------------- bottom row

@Composable
private fun BottomRow(
    state: GameUiState,
    drag: DragState,
    cardWidth: Dp,
    onTap: (CardSource) -> Unit,
    onFlipStock: () -> Unit,
) {
    val player = state.human
    val cardHeight = cardHeightFor(cardWidth)

    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        // Demon pile — the one that decides the round.
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FeedbackBox(
                pulseToken = state.feedback.pulses[TableSlot.Demon],
                shakeToken = state.feedback.shakes[TableSlot.Demon],
            ) {
                Box(
                    Modifier
                        .width(cardWidth)
                        .height(cardHeight)
                        .clickable(enabled = player.demonTop != null) { onTap(CardSource.Demon) }
                        .dragSource(
                            drag,
                            CardSource.Demon,
                            listOfNotNull(player.demonTop),
                            enabled = player.demonTop != null,
                        ),
                ) {
                    val top = player.demonTop
                    if (top == null) {
                        EmptySlot(label = "clear", modifier = Modifier.fillMaxSize())
                    } else {
                        if (player.demonRemaining > 1) {
                            CardBackView(
                                Modifier
                                    .offset(y = (-3).dp)
                                    .fillMaxSize(),
                            )
                        }
                        CardFace(card = top, modifier = Modifier.fillMaxSize())
                        PileBadge(
                            "${player.demonRemaining}",
                            Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-6).dp),
                        )
                    }
                }
            }
            Text("Demon", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }

        // Stock and the three turned cards.
        Row(verticalAlignment = Alignment.Bottom) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .width(cardWidth)
                        .height(cardHeight)
                        .clickable { onFlipStock() },
                ) {
                    if (player.stock.isEmpty() && player.waste.isEmpty()) {
                        EmptySlot(label = "—", modifier = Modifier.fillMaxSize())
                    } else if (player.stock.isEmpty()) {
                        EmptySlot(label = "↻", active = true, modifier = Modifier.fillMaxSize())
                    } else {
                        CardBackView(Modifier.fillMaxSize())
                        PileBadge(
                            "${player.stock.size}",
                            Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-6).dp),
                        )
                    }
                }
                Text("Stock", color = Color(0xAAFFFFFF), fontSize = 11.sp)
            }

            Spacer(Modifier.width(6.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                FeedbackBox(
                    pulseToken = state.feedback.pulses[TableSlot.Waste],
                    shakeToken = state.feedback.shakes[TableSlot.Waste],
                ) {
                    Box(
                        Modifier
                            .width(cardWidth * 1.35f)
                            .height(cardHeight)
                            .clickable(enabled = player.wasteTop != null) { onTap(CardSource.Waste) }
                            .dragSource(
                                drag,
                                CardSource.Waste,
                                listOfNotNull(player.wasteTop),
                                enabled = player.wasteTop != null,
                            ),
                    ) {
                        val fanned = player.waste.takeLast(3)
                        if (fanned.isEmpty()) {
                            EmptySlot(modifier = Modifier.width(cardWidth).height(cardHeight))
                        } else {
                            // All three are visible; only the last one is playable.
                            fanned.forEachIndexed { index, card ->
                                CardFace(
                                    card = card,
                                    dimmed = index != fanned.lastIndex,
                                    modifier = Modifier
                                        .offset(x = 12.dp * index)
                                        .width(cardWidth)
                                        .height(cardHeight),
                                )
                            }
                        }
                    }
                }
                Text("Turned", color = Color(0xAAFFFFFF), fontSize = 11.sp)
            }
        }
    }
}

// ------------------------------------------------------------------ overlay

@Composable
private fun DragOverlay(drag: DragState, cardWidth: Dp) {
    if (!drag.isDragging) return
    val density = LocalDensity.current
    val cardHeight = cardHeightFor(cardWidth)
    val halfW = with(density) { cardWidth.toPx() / 2 }
    val halfH = with(density) { cardHeight.toPx() / 3 }

    Box(
        Modifier
            .offset {
                androidx.compose.ui.unit.IntOffset(
                    (drag.position.x - drag.rootOffset.x - halfW).toInt(),
                    (drag.position.y - drag.rootOffset.y - halfH).toInt(),
                )
            },
    ) {
        drag.cards.forEachIndexed { index, card ->
            CardFace(
                card = card,
                highlighted = true,
                modifier = Modifier
                    .offset(y = 18.dp * index)
                    .width(cardWidth)
                    .height(cardHeight),
            )
        }
    }
}
