package com.nicolasguillen.taletime.feature.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nicolasguillen.taletime.designsystem.Tale
import com.nicolasguillen.taletime.designsystem.TaleColors
import com.nicolasguillen.taletime.feature.LanguageChoices
import com.nicolasguillen.taletime.i18n.LocalStrings
import com.nicolasguillen.taletime.i18n.ProvideLanguage
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun WelcomeRoute(
    modifier: Modifier = Modifier,
    viewModel: WelcomeViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    WelcomeScreen(state, viewModel::onEvent, modifier)
}

/** The question and a big flag for each language: one tap picks it. */
@Composable
fun WelcomeScreen(
    state: WelcomeUiState,
    onEvent: (WelcomeEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Nothing is picked yet, so it asks in the device's language.
    ProvideLanguage(state.asksIn) {
        val strings = LocalStrings.current
        Box(modifier.fillMaxSize().background(TaleColors.Paper), contentAlignment = Alignment.Center) {
            Column(
                Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(28.dp),
            ) {
                Text(strings.welcomeAsk, style = Tale.type.title, textAlign = TextAlign.Center)
                LanguageChoices(state.offered, state.picked, onPick = { onEvent(WelcomeEvent.Pick(it)) }, big = true)
                Text(strings.welcomeLater, style = Tale.type.body, color = TaleColors.InkSoft, textAlign = TextAlign.Center)
            }
        }
    }
}
