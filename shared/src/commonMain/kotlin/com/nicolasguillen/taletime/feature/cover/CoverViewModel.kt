package com.nicolasguillen.taletime.feature.cover

import androidx.lifecycle.viewModelScope
import com.nicolasguillen.taletime.domain.Book
import com.nicolasguillen.taletime.domain.Language
import com.nicolasguillen.taletime.domain.Paywall
import com.nicolasguillen.taletime.domain.ProgressRepository
import com.nicolasguillen.taletime.domain.Purchases
import com.nicolasguillen.taletime.domain.StoryLibrary
import com.nicolasguillen.taletime.domain.shelf
import com.nicolasguillen.taletime.feature.StateViewModel
import com.nicolasguillen.taletime.feature.Unlocking
import com.nicolasguillen.taletime.feature.reader.NARRATION_BREATH_MILLIS
import com.nicolasguillen.taletime.feature.shelf.downloadedBundles
import com.nicolasguillen.taletime.platform.NarrationPlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** @property selling the app sells the subscription, so the cover says what a book costs ([Purchases.selling]). */
data class CoverUiState(
    val loading: Boolean = true,
    val missing: Boolean = false,
    val book: Book? = null,
    val selling: Boolean = true,
)

sealed interface CoverEvent {
    /**
     * Download the story, in every language it's published in, to read it in [language] first; once it's downloaded
     * (the cog), read it in [language] from now on.
     */
    data class Download(
        val language: String,
    ) : CoverEvent

    /** Offline at the first launch: try to fetch the shelf again. */
    data object Retry : CoverEvent

    /**
     * A grown-up passed the gate over a locked book: RevenueCat's paywall opens in [language], the app's, and the book
     * downloads once a subscription opens it.
     */
    data class Unlock(
        val language: Language,
    ) : CoverEvent

    /** The book opens (Read, Continue or Start over): the title stops, so the first page can be read aloud. */
    data object OpenBook : CoverEvent

    /**
     * The cover went out of sight (the app went to the background, the screen turned, or the book opened): the title
     * pauses where it is and goes on once the cover is back, and a title due meanwhile (a download finishing) waits
     * until then.
     */
    data object Hidden : CoverEvent

    /** In sight again. */
    data object Shown : CoverEvent
}

/**
 * A book's cover: read or continue it once it's downloaded, in any of its languages; before that, what it costs, one
 * download for all of its languages, and how far that download is. A locked book (the subscription ended while its
 * cover was open) asks for a grown-up first, who can subscribe on RevenueCat's paywall, and downloads as soon as it
 * opens. Once it's downloaded, the narrator reads its title, if that clip is delivered (docs/archive/plan-v1.md §3.1):
 * when the cover opens, and again when the book switches to another language.
 */
class CoverViewModel(
    private val storyId: String,
    private val library: StoryLibrary,
    purchases: Purchases,
    progress: ProgressRepository,
    private val player: NarrationPlayer,
    paywall: Paywall,
) : StateViewModel<CoverUiState, CoverEvent>(CoverUiState(selling = purchases.selling)) {
    private var title: Job? = null

    /** The language the title was last read in. */
    private var titleReadIn: String? = null

    private val unlocking = Unlocking(paywall, library)

    init {
        viewModelScope.launch {
            val ready = library.state.filter { it.ready }
            val subscribed = purchases.subscription.map { it.active }.distinctUntilChanged()
            combine(ready, library.downloadedBundles(), subscribed, progress.all()) { lib, bundles, active, saved ->
                shelf(lib, bundles, active, saved, purchases.selling).firstOrNull { it.id == storyId }
            }.collect { book ->
                if (book == null) {
                    setState { copy(loading = false, missing = true, book = null) }
                } else {
                    setState { copy(loading = false, missing = false, book = book) }
                    unlocking.onShelf(listOf(book))
                    readTitle(book)
                }
            }
        }
    }

    private fun readTitle(book: Book) {
        val bundle = book.bundle ?: return
        if (bundle.reading == titleReadIn) return
        titleReadIn = bundle.reading
        val clip = bundle.clip("title") ?: return
        title?.cancel()
        title =
            viewModelScope.launch {
                delay(NARRATION_BREATH_MILLIS)
                try {
                    player.play(clip)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // The title is on the cover anyway.
                }
            }
    }

    override fun onCleared() {
        title?.cancel()
        player.release()
    }

    override fun onEvent(event: CoverEvent) {
        when (event) {
            is CoverEvent.Download -> {
                if (currentState.book?.open == true) library.download(storyId, event.language)
            }

            CoverEvent.Retry -> {
                viewModelScope.launch { library.refresh() }
            }

            is CoverEvent.Unlock -> {
                currentState.book?.takeIf { !it.open }?.let { unlocking.open(it, event.language) }
            }

            CoverEvent.OpenBook -> {
                title?.cancel()
            }

            // Not a stop: turning the screen hides the cover for a moment, and the title goes on after it.
            CoverEvent.Hidden -> {
                player.pause()
            }

            CoverEvent.Shown -> {
                player.resume()
            }
        }
    }
}
