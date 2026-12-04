package com.nicolasguillen.taletime.feature.welcome

import androidx.lifecycle.viewModelScope
import com.nicolasguillen.taletime.domain.Purchases
import com.nicolasguillen.taletime.domain.SettingsRepository
import com.nicolasguillen.taletime.domain.WelcomePaywall
import com.nicolasguillen.taletime.feature.StateViewModel
import com.nicolasguillen.taletime.platform.AgentFlags
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** @property gate the parental gate is up, in front of RevenueCat's paywall. */
data class WelcomeUiState(
    val gate: Boolean = false,
)

sealed interface WelcomeEvent {
    /** A grown-up answered the gate: RevenueCat's paywall opens. */
    data object Passed : WelcomeEvent

    /** The gate was closed: the shelf, with the free story. */
    data object Dismissed : WelcomeEvent
}

/**
 * The first launch's welcome (docs/purchases.md, "The welcome"): the parental gate over the shelf, then RevenueCat's
 * paywall, its pages about Tale Time and its plans. Offered once: answered or closed, it never comes back
 * ([com.nicolasguillen.taletime.domain.Settings.welcomed]). Not while the store can't sell (offline: the next launch
 * online offers it), not to a store account that's subscribed already, and not when an agent opens a story or skips it
 * ([AgentFlags]).
 */
class WelcomeViewModel(
    private val settings: SettingsRepository,
    private val purchases: Purchases,
    private val paywall: WelcomePaywall,
    private val flags: AgentFlags,
) : StateViewModel<WelcomeUiState, WelcomeEvent>(WelcomeUiState()) {
    init {
        viewModelScope.launch { if (welcome()) setState { copy(gate = true) } }
    }

    private suspend fun welcome(): Boolean {
        if (flags.skipWelcome || flags.openStory != null) return false
        if (settings.settings.first().welcomed && !flags.showWelcome) return false
        // The plans first: by the time the store answers, RevenueCat has told what this account has.
        return purchases.plans().isNotEmpty() && !purchases.subscription.first().active
    }

    override fun onEvent(event: WelcomeEvent) {
        setState { copy(gate = false) }
        viewModelScope.launch {
            settings.update { it.copy(welcomed = true) }
            if (event == WelcomeEvent.Passed) paywall.show(settings.settings.first().language)
        }
    }
}
