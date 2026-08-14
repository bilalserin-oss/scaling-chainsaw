package com.racingdemon

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.racingdemon.game.GameViewModel
import com.racingdemon.ui.TableScreen
import com.racingdemon.ui.theme.Felt
import com.racingdemon.ui.theme.RacingDemonTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            RacingDemonTheme {
                val model: GameViewModel = viewModel()
                val state by model.state.collectAsStateWithLifecycle()

                Surface(
                    color = Felt,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.systemBars),
                ) {
                    TableScreen(
                        state = state,
                        onTap = model::tap,
                        onFlipStock = model::flipStock,
                        onDrop = model::dropOn,
                        onDifficulty = model::setDifficulty,
                        onNextRound = model::nextRound,
                    )
                }
            }
        }
    }
}
