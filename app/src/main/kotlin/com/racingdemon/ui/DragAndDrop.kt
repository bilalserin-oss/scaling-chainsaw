package com.racingdemon.ui

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.racingdemon.engine.Card
import com.racingdemon.engine.CardSource
import com.racingdemon.game.TableSlot

/**
 * Drag-and-drop is the secondary interaction — tap is faster — so this is kept
 * deliberately small: sources report where they are, targets report their
 * bounds, and a drop is just a hit test resolved into a Move by the ViewModel.
 */
class DragState(private val onDrop: (CardSource, TableSlot) -> Unit) {
    var source by mutableStateOf<CardSource?>(null)
        private set
    var cards by mutableStateOf<List<Card>>(emptyList())
        private set
    var position by mutableStateOf(Offset.Zero)
        private set

    private val targets = mutableStateMapOf<TableSlot, Rect>()

    /**
     * Where the table's root sits in the window. Positions are tracked in window
     * coordinates so sources and targets can be compared, but the drag overlay is
     * drawn inside the (inset-padded) root, so it has to subtract this.
     */
    var rootOffset by mutableStateOf(Offset.Zero)
        private set

    val isDragging: Boolean get() = source != null

    fun updateRootOffset(offset: Offset) {
        rootOffset = offset
    }

    /** The slot currently under the finger, so it can light up before release. */
    val hovered: TableSlot?
        get() = if (source == null) null else targets.entries.firstOrNull { it.value.contains(position) }?.key

    fun registerTarget(slot: TableSlot, bounds: Rect) {
        targets[slot] = bounds
    }

    fun start(source: CardSource, cards: List<Card>, at: Offset) {
        this.source = source
        this.cards = cards
        this.position = at
    }

    fun moveBy(delta: Offset) {
        position += delta
    }

    fun end() {
        val from = source
        val onto = hovered
        clear()
        if (from != null && onto != null) onDrop(from, onto)
    }

    fun clear() {
        source = null
        cards = emptyList()
    }
}

/** Marks a composable as the source of a drag for [source]. */
@Composable
fun Modifier.dragSource(
    drag: DragState,
    source: CardSource,
    cards: List<Card>,
    enabled: Boolean = true,
): Modifier {
    // Note the remember runs unconditionally: bailing out early would change the
    // composition's slot count every time a pile empties or refills.
    var origin by remember { mutableStateOf(Offset.Zero) }
    val active = enabled && cards.isNotEmpty()
    return this
        .onGloballyPositioned { origin = it.boundsInWindow().topLeft }
        .pointerInput(source, cards, drag, active) {
            if (!active) return@pointerInput
            detectDragGestures(
                onDragStart = { local -> drag.start(source, cards, origin + local) },
                onDrag = { change, amount ->
                    change.consume()
                    drag.moveBy(amount)
                },
                onDragEnd = { drag.end() },
                onDragCancel = { drag.clear() },
            )
        }
}

/** Marks a composable as a place a dragged card can be dropped. */
fun Modifier.dropTarget(drag: DragState, slot: TableSlot): Modifier =
    this.onGloballyPositioned { drag.registerTarget(slot, it.boundsInWindow()) }
