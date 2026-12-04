package com.nicolasguillen.taletime.feature.shelf

import androidx.lifecycle.viewModelScope
import com.nicolasguillen.taletime.domain.Book
import com.nicolasguillen.taletime.domain.ProgressRepository
import com.nicolasguillen.taletime.domain.Purchases
import com.nicolasguillen.taletime.domain.StoryBundle
import com.nicolasguillen.taletime.domain.StoryLibrary
import com.nicolasguillen.taletime.domain.shelf
import com.nicolasguillen.taletime.feature.StateViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** The shelf's two tabs: the books on this device, and the rest of the catalog. */
enum class ShelfTab { MY_BOOKS, STORE }

/** @property picked the tab a reader tapped, or null until they tap one. */
data class ShelfUiState(
    val loading: Boolean = true,
    val books: List<Book> = emptyList(),
    val picked: ShelfTab? = null,
) {
    /** The downloaded books, ready to read offline (locked again if they need the subscription and it ended). */
    val myBooks: List<Book> get() = books.filter { it.mine }

    /**
     * Every other book in the catalog: free ones to download, and the subscription's, to download or to unlock. A
     * book's download stays here until it's done.
     */
    val store: List<Book> get() = books.filterNot { it.mine }

    /**
     * The tab picked, or until one is: My Books, or the Store while My Books is empty. Null while the shelf is read,
     * so it never shows My Books first only to switch to the Store.
     */
    val tab: ShelfTab?
        get() =
            when {
                picked != null -> picked
                loading -> null
                myBooks.isEmpty() -> ShelfTab.STORE
                else -> ShelfTab.MY_BOOKS
            }

    /** The books on the shelf of [tab]. */
    val shown: List<Book>
        get() =
            when (tab) {
                ShelfTab.MY_BOOKS -> myBooks
                ShelfTab.STORE -> store
                null -> emptyList()
            }
}

sealed interface ShelfEvent {
    data class Pick(
        val tab: ShelfTab,
    ) : ShelfEvent
}

/** The bookshelf: every story in the catalog, in My Books once downloaded, and in the Store until then. */
class ShelfViewModel(
    library: StoryLibrary,
    purchases: Purchases,
    progress: ProgressRepository,
) : StateViewModel<ShelfUiState, ShelfEvent>(ShelfUiState()) {
    init {
        viewModelScope.launch {
            val ready = library.state.filter { it.ready }
            val subscribed = purchases.subscription.map { it.active }.distinctUntilChanged()
            combine(ready, library.downloadedBundles(), subscribed, progress.all()) { lib, bundles, active, saved ->
                shelf(lib, bundles, active, saved)
            }.collect { books ->
                setState {
                    // Once the last book is deleted, the shelf goes back to opening on the Store.
                    val emptied = myBooks.isNotEmpty() && books.none { it.mine }
                    copy(loading = false, books = books, picked = if (emptied) null else picked)
                }
            }
        }
    }

    override fun onEvent(event: ShelfEvent) {
        when (event) {
            is ShelfEvent.Pick -> setState { copy(picked = event.tab) }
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
