package com.nicolasguillen.taletime.feature.welcome

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nicolasguillen.taletime.feature.parents.ParentalGate
import org.koin.compose.viewmodel.koinViewModel

/** Over every screen (navigation/TaleNavHost): shows nothing, except once, on the first launch. */
@Composable
fun WelcomeRoute(viewModel: WelcomeViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    WelcomeScreen(state, viewModel::onEvent)
}

/** The parental gate over the shelf. RevenueCat's paywall opens over the app once it's answered ([WelcomeEvent.Passed]). */
@Composable
fun WelcomeScreen(
    state: WelcomeUiState,
    onEvent: (WelcomeEvent) -> Unit,
) {
    if (state.gate) {
        ParentalGate(
            onPassed = { onEvent(WelcomeEvent.Passed) },
            onDismiss = { onEvent(WelcomeEvent.Dismissed) },
        )
    }
}
