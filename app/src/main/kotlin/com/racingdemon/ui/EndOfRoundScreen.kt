package com.racingdemon.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.racingdemon.engine.Phase
import com.racingdemon.engine.RoundEndReason
import com.racingdemon.engine.RoundScore
import com.racingdemon.game.GameUiState
import com.racingdemon.game.HUMAN_ID
import com.racingdemon.ui.theme.Felt
import com.racingdemon.ui.theme.Gold
import com.racingdemon.ui.theme.RejectRed

@Composable
fun EndOfRoundScreen(state: GameUiState, onNextRound: () -> Unit) {
    val phase = state.game.phase as? Phase.RoundOver ?: return
    val youWon = phase.winnerId == HUMAN_ID

    val headline = when {
        phase.reason == RoundEndReason.DEADLOCK -> "Stuck!"
        youWon -> "Racing Demon!"
        else -> "Beaten to it"
    }
    val subtitle = when {
        phase.reason == RoundEndReason.DEADLOCK -> "Nobody could move — the round is scored as it stands"
        youWon -> "You cleared your demon pile first"
        else -> "The demon cleared its pile first"
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xE6000000)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Felt)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                headline,
                color = if (youWon) Gold else RejectRed,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(subtitle, color = Color(0xAAFFFFFF), fontSize = 12.sp)

            Spacer(Modifier.height(16.dp))

            state.roundScores.forEach { score ->
                ScoreBreakdown(score)
                Spacer(Modifier.height(10.dp))
            }

            HorizontalDivider(color = Color(0x33FFFFFF))
            Spacer(Modifier.height(10.dp))

            Text(
                "Match after ${state.match.roundsPlayed} round${if (state.match.roundsPlayed == 1) "" else "s"}",
                color = Color(0xAAFFFFFF),
                fontSize = 11.sp,
            )
            Spacer(Modifier.height(4.dp))
            state.roundScores.forEach { score ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(score.playerName, color = Color.White, fontSize = 15.sp)
                    Text(
                        "${state.match.totalFor(score.playerId)}",
                        color = Gold,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = onNextRound,
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Felt),
            ) {
                Text("Next round", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ScoreBreakdown(score: RoundScore) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    score.playerName,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (score.isWinner) {
                    Spacer(Modifier.width(6.dp))
                    Text("winner", color = Gold, fontSize = 11.sp)
                }
            }
            Text(
                if (score.total >= 0) "+${score.total}" else "${score.total}",
                color = if (score.total >= 0) Gold else RejectRed,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        ScoreLine("Cards on foundations", "${score.foundationCards} × 1", score.foundationPoints)
        ScoreLine("Cards left in demon", "${score.demonRemaining} × −2", score.demonPenalty)
    }
}

@Composable
private fun ScoreLine(label: String, workings: String, value: Int) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = Color(0x99FFFFFF), fontSize = 12.sp)
        Row {
            Text(workings, color = Color(0x66FFFFFF), fontSize = 12.sp)
            Spacer(Modifier.width(8.dp))
            Text(
                if (value >= 0) "+$value" else "$value",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(34.dp),
            )
        }
    }
}
