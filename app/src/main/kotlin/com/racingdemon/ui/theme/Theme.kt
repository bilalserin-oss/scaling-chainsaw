package com.racingdemon.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// A card table, not a form: the felt is the background and everything else is
// tuned to sit on top of it.
val Felt = Color(0xFF0B3D26)
val FeltLight = Color(0xFF145A38)
val CardWhite = Color(0xFFFAF7F0)
val CardRed = Color(0xFFC62828)
val CardBlack = Color(0xFF1B1B1B)
val CardBack = Color(0xFF1E3A8A)
val SlotOutline = Color(0x33FFFFFF)
val Gold = Color(0xFFE0B252)
val RejectRed = Color(0xFFEF5350)

private val scheme = darkColorScheme(
    primary = Gold,
    onPrimary = CardBlack,
    secondary = CardBack,
    background = Felt,
    onBackground = Color.White,
    surface = Felt,
    onSurface = Color.White,
    error = RejectRed,
)

@Composable
fun RacingDemonTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}
