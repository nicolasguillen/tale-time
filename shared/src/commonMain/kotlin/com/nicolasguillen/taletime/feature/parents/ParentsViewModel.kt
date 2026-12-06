package com.nicolasguillen.taletime.feature.parents

import androidx.lifecycle.viewModelScope
import com.nicolasguillen.taletime.domain.Language
import com.nicolasguillen.taletime.domain.ProgressRepository
import com.nicolasguillen.taletime.domain.Purchases
import com.nicolasguillen.taletime.domain.SettingsRepository
import com.nicolasguillen.taletime.domain.StoryLibrary
import com.nicolasguillen.taletime.domain.Subscription
import com.nicolasguillen.taletime.domain.TextSize
import com.nicolasguillen.taletime.domain.languagesOffered
import com.nicolasguillen.taletime.domain.readIn
import com.nicolasguillen.taletime.feature.StateViewModel
import com.nicolasguillen.taletime.platform.BuildInfo
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

data class ParentsUiState(
    val language: Language = Language.DEFAULT,
    /** The languages a book can be read in, and the one picked ([languagesOffered]). */
    val languages: List<Language> = listOf(language),
    val textSize: TextSize = TextSize.MEDIUM,
    val version: String = "",
    val confirmingReset: Boolean = false,
    val resetDone: Boolean = false,
    /** The space the downloaded stories take. */
    val downloadedBytes: Long = 0,
    /** A story is downloaded: the intro stories inside the app are never deleted ([com.nicolasguillen.taletime.domain.Library.deletable]). */
    val canDelete: Boolean = false,
    val confirmingDelete: Boolean = false,
    val deleteDone: Boolean = false,
    /** The app sells the subscription ([Purchases.selling]): without it, the parents area doesn't mention it. */
    val selling: Boolean = true,
    /** This store account's subscription, as RevenueCat last said. */
    val subscription: Subscription = Subscription(),
    val restoring: Boolean = false,
    /** How the last restore went, or null before one. */
    val restored: Restored? = null,
)

enum class Restored {
    /** The store account has an active subscription: every story is open here now. */
    SUBSCRIBED,
    NOTHING,

    /** The store couldn't answer. */
    UNAVAILABLE,
}

sealed interface ParentsEvent {
    /** The app and its stories speak this language from now on, the books on the device too when they have it. */
    data class SetLanguage(
        val language: Language,
    ) : ParentsEvent

    data class SetTextSize(
        val size: TextSize,
    ) : ParentsEvent

    data object AskReset : ParentsEvent

    data object ConfirmReset : ParentsEvent

    data object CancelReset : ParentsEvent

    data object AskDelete : ParentsEvent

    data object ConfirmDelete : ParentsEvent

    data object CancelDelete : ParentsEvent

    /** Asks the store whether this account has a subscription: a new device, a reinstall. */
    data object RestorePurchases : ParentsEvent
}

/**
 * The parents area (behind the gate): language, reading settings, forgetting progress, deleting the downloaded stories,
 * the subscription while the app sells it (managing it in the store, restoring it), and what Tale Time is made of.
 */
class ParentsViewModel(
    private val settings: SettingsRepository,
    private val progress: ProgressRepository,
    private val library: StoryLibrary,
    private val purchases: Purchases,
    buildInfo: BuildInfo,
) : StateViewModel<ParentsUiState, ParentsEvent>(ParentsUiState(version = buildInfo.version, selling = purchases.selling)) {
    init {
        viewModelScope.launch {
            settings.settings.collect { s -> setState { copy(language = s.language, textSize = s.textSize) } }
        }
        viewModelScope.launch {
            combine(settings.settings, library.state) { s, library -> library.languagesOffered(purchases.selling, s.language) }
                .distinctUntilChanged()
                .collect { setState { copy(languages = it) } }
        }
        viewModelScope.launch {
            purchases.subscription.collect { setState { copy(subscription = it) } }
        }
        viewModelScope.launch {
            library.state.map { it.installed to it.deletable.isNotEmpty() }.distinctUntilChanged().collect { (_, canDelete) ->
                val bytes = library.bytesOnDevice()
                setState { copy(downloadedBytes = bytes, canDelete = canDelete) }
            }
        }
    }

    override fun onEvent(event: ParentsEvent) {
        when (event) {
            is ParentsEvent.SetLanguage -> {
                viewModelScope.launch {
                    settings.update { it.copy(chosenLanguage = event.language) }
                    // The books on the device are read in it too, when they have it, as after the first launch's pick.
                    library.readIn(event.language)
                }
            }

            is ParentsEvent.SetTextSize -> {
                viewModelScope.launch { settings.update { it.copy(textSize = event.size) } }
            }

            ParentsEvent.AskReset -> {
                setState { copy(confirmingReset = true, resetDone = false) }
            }

            ParentsEvent.CancelReset -> {
                setState { copy(confirmingReset = false) }
            }

            ParentsEvent.AskDelete -> {
                setState { copy(confirmingDelete = true, deleteDone = false) }
            }

            ParentsEvent.CancelDelete -> {
                setState { copy(confirmingDelete = false) }
            }

            ParentsEvent.ConfirmDelete -> {
                viewModelScope.launch {
                    library.deleteDownloadedStories()
                    val bytes = library.bytesOnDevice()
                    setState { copy(confirmingDelete = false, deleteDone = true, downloadedBytes = bytes) }
                }
            }

            ParentsEvent.RestorePurchases -> {
                if (currentState.restoring) return
                setState { copy(restoring = true, restored = null) }
                viewModelScope.launch {
                    val restored =
                        when (purchases.restore()) {
                            null -> Restored.UNAVAILABLE
                            false -> Restored.NOTHING
                            true -> Restored.SUBSCRIBED
                        }
                    setState { copy(restoring = false, restored = restored) }
                }
            }

            ParentsEvent.ConfirmReset -> {
                viewModelScope.launch {
                    progress.resetAll()
                    setState { copy(confirmingReset = false, resetDone = true) }
                }
            }
        }
    }
}
