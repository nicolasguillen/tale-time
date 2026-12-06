package com.nicolasguillen.taletime.feature.shelf

import androidx.lifecycle.viewModelScope
import com.nicolasguillen.taletime.domain.Book
import com.nicolasguillen.taletime.domain.Language
import com.nicolasguillen.taletime.domain.Paywall
import com.nicolasguillen.taletime.domain.ProgressRepository
import com.nicolasguillen.taletime.domain.Purchases
import com.nicolasguillen.taletime.domain.SettingsRepository
import com.nicolasguillen.taletime.domain.StoryBundle
import com.nicolasguillen.taletime.domain.StoryLibrary
import com.nicolasguillen.taletime.domain.shelf
import com.nicolasguillen.taletime.feature.StateViewModel
import com.nicolasguillen.taletime.feature.Unlocking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

data class ShelfUiState(
    val loading: Boolean = true,
    val books: List<Book> = emptyList(),
)

sealed interface ShelfEvent {
    /**
     * A grown-up passed the gate over a locked book: RevenueCat's paywall opens in [language], the app's, and the book
     * downloads once a subscription opens it.
     */
    data class Unlock(
        val storyId: String,
        val language: Language,
    ) : ShelfEvent
}

/**
 * The bookshelf: every story in the catalog that can be read in the app's language, in shelf order, downloaded or not.
 * A book that needs the subscription shows a lock while there's none; a grown-up unlocks it from here, behind the
 * parental gate. While nothing is sold ([Purchases.selling]), the shelf has the free stories and the ones on the
 * device, all open ([shelf]).
 */
class ShelfViewModel(
    library: StoryLibrary,
    purchases: Purchases,
    progress: ProgressRepository,
    paywall: Paywall,
    settings: SettingsRepository,
) : StateViewModel<ShelfUiState, ShelfEvent>(ShelfUiState()) {
    private val unlocking = Unlocking(paywall, library)

    init {
        viewModelScope.launch {
            val ready = library.state.filter { it.ready }
            val subscribed = purchases.subscription.map { it.active }.distinctUntilChanged()
            val language = settings.settings.map { it.language.code }.distinctUntilChanged()
            combine(ready, library.downloadedBundles(), subscribed, progress.all(), language) { lib, bundles, active, saved, lang ->
                shelf(lib, bundles, active, saved, purchases.selling, lang)
            }.collect { books ->
                setState { copy(loading = false, books = books) }
                unlocking.onShelf(books)
            }
        }
    }

    override fun onEvent(event: ShelfEvent) {
        when (event) {
            is ShelfEvent.Unlock -> {
                val book = currentState.books.firstOrNull { it.id == event.storyId }?.takeIf { !it.open } ?: return
                unlocking.open(book, event.language)
            }
        }
    }
}

/**
 * The downloaded stories, read again whenever what's downloaded changes. A story that can't be read is left out, so
 * it shows as not downloaded rather than breaking the shelf.
 */
fun StoryLibrary.downloadedBundles(): Flow<Map<String, StoryBundle>> =
    state
        .filter { it.ready }
        .map { it.installed }
        .distinctUntilChanged()
        .map { installed -> installed.keys.mapNotNull { id -> runCatching { id to load(id) }.getOrNull() }.toMap() }
