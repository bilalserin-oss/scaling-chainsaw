package com.racingdemon.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racingdemon.engine.Card
import com.racingdemon.engine.CardColor
import com.racingdemon.ui.theme.CardBack
import com.racingdemon.ui.theme.CardBlack
import com.racingdemon.ui.theme.CardRed
import com.racingdemon.ui.theme.CardWhite
import com.racingdemon.ui.theme.Gold
import com.racingdemon.ui.theme.SlotOutline

val CardCorner = 6.dp

/** A face-up card. Rank and suit sit in the corner so fanned piles stay readable. */
@Composable
fun CardFace(
    card: Card,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
    highlighted: Boolean = false,
) {
    val ink = if (card.color == CardColor.RED) CardRed else CardBlack
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(CardCorner))
            .background(if (dimmed) CardWhite.copy(alpha = 0.55f) else CardWhite)
            .border(
                width = if (highlighted) 2.dp else 1.dp,
                color = if (highlighted) Gold else Color(0x33000000),
                shape = RoundedCornerShape(CardCorner),
            ),
    ) {
        Column(modifier = Modifier.padding(start = 4.dp, top = 2.dp)) {
            Text(
                text = card.rank.label,
                color = ink,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 16.sp,
            )
            Text(
                text = card.suit.symbol,
                color = ink,
                fontSize = 14.sp,
                lineHeight = 14.sp,
            )
        }
        Text(
            text = card.suit.symbol,
            color = ink.copy(alpha = 0.25f),
            fontSize = 26.sp,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 3.dp, bottom = 1.dp),
        )
    }
}

/** A face-down card. Used for the demon pile body and the stock. */
@Composable
fun CardBackView(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(CardCorner))
            .background(
                Brush.linearGradient(listOf(CardBack, CardBack.copy(alpha = 0.75f))),
            )
            .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(CardCorner)),
    )
}

/** An empty place on the table that can still be dropped onto. */
@Composable
fun EmptySlot(
    modifier: Modifier = Modifier,
    label: String? = null,
    active: Boolean = false,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(CardCorner))
            .background(Color(0x14FFFFFF))
            .border(
                width = if (active) 2.dp else 1.dp,
                color = if (active) Gold else SlotOutline,
                shape = RoundedCornerShape(CardCorner),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (label != null) {
            Text(label, color = Color(0x66FFFFFF), fontSize = 11.sp)
        }
    }
}

/**
 * Wraps a slot in its feedback animations: a quick scale pulse when a card
 * lands, and a horizontal shake with a red wash when a move is refused. Both are
 * driven by tokens so they fire even when the same slot reacts twice in a row.
 */
@Composable
fun FeedbackBox(
    pulseToken: Long?,
    shakeToken: Long?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val scale = remember { Animatable(1f) }
    val offset = remember { Animatable(0f) }
    val flash = remember { Animatable(0f) }

    LaunchedEffect(pulseToken) {
        if (pulseToken == null) return@LaunchedEffect
        scale.snapTo(1f)
        scale.animateTo(1.14f, tween(90, easing = FastOutSlowInEasing))
        scale.animateTo(1f, tween(130, easing = FastOutSlowInEasing))
    }

    LaunchedEffect(shakeToken) {
        if (shakeToken == null) return@LaunchedEffect
        flash.snapTo(1f)
        offset.snapTo(0f)
        // Three decaying kicks: enough to read as "no", short enough not to delay.
        listOf(14f, -11f, 7f, -4f, 0f).forEach { target ->
            offset.animateTo(target, tween(45, easing = FastOutSlowInEasing))
        }
        flash.animateTo(0f, tween(220))
    }

    Box(
        modifier = modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
            translationX = offset.value
        },
    ) {
        content()
        if (flash.value > 0f) {
            Box(
                Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(CardCorner))
                    .background(CardRed.copy(alpha = 0.45f * flash.value)),
            )
        }
    }
}

/** Standard card footprint; piles size themselves from this. */
fun cardHeightFor(width: Dp): Dp = width * 1.45f

@Composable
fun PileBadge(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xCC000000))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) {
        Text(text, color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun FillMax(content: @Composable () -> Unit) = Box(Modifier.fillMaxSize()) { content() }
