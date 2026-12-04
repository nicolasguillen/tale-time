package com.nicolasguillen.taletime.feature.cover

import androidx.lifecycle.viewModelScope
import com.nicolasguillen.taletime.domain.Book
import com.nicolasguillen.taletime.domain.Plan
import com.nicolasguillen.taletime.domain.ProgressRepository
import com.nicolasguillen.taletime.domain.PurchaseResult
import com.nicolasguillen.taletime.domain.Purchases
import com.nicolasguillen.taletime.domain.StoryLibrary
import com.nicolasguillen.taletime.domain.shelf
import com.nicolasguillen.taletime.feature.StateViewModel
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

/**
 * The subscription sheet, shown over a locked book once a grown-up passed the gate.
 *
 * @property plans the plans on offer, as the store prices them, or null while they load.
 * @property picked the id of the plan picked: the first (the longest) until a grown-up picks another.
 * @property notice what the sheet says about the store, in the app's language, or null.
 */
data class SubscribeUiState(
    val plans: List<Plan>? = null,
    val picked: String? = null,
    val busy: Boolean = false,
    val notice: SubscribeNotice? = null,
) {
    val plan: Plan? get() = plans?.firstOrNull { it.id == picked }
}

enum class SubscribeNotice {
    /** The store has no plans to offer, or couldn't sell or restore. */
    STORE_UNAVAILABLE,

    /** Purchases are turned off on the device. */
    NOT_ALLOWED,

    /** Waiting for a grown-up's approval or a payment: the sheet closes by itself once the book opens. */
    PENDING,

    /** Restore found no subscription on the store account. */
    NOTHING_TO_RESTORE,
}

data class CoverUiState(
    val loading: Boolean = true,
    val missing: Boolean = false,
    val book: Book? = null,
    val subscribe: SubscribeUiState? = null,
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

    /** The gate was passed: show the subscription's plans. */
    data object OpenSubscribe : CoverEvent

    data class PickPlan(
        val planId: String,
    ) : CoverEvent

    /**
     * Subscribe to the plan picked. Once the book opens (or the subscription is approved, while the cover is open), it
     * downloads at once, to read in [language] first; null when the catalog has no language for it yet.
     */
    data class Subscribe(
        val language: String?,
    ) : CoverEvent

    /** Restore purchases. If there's a subscription, the book downloads at once, like after [Subscribe]. */
    data class Restore(
        val language: String?,
    ) : CoverEvent

    data object CloseSubscribe : CoverEvent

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
 * download for all of its languages, and how far that download is. A locked book asks for a grown-up first, who can
 * subscribe, and downloads as soon as it opens. Once it's downloaded, the narrator reads its title, if
 * that clip is delivered (docs/archive/plan-v1.md §3.1): when the cover opens, and again when the book switches to another language.
 */
class CoverViewModel(
    private val storyId: String,
    private val library: StoryLibrary,
    private val purchases: Purchases,
    progress: ProgressRepository,
    private val player: NarrationPlayer,
) : StateViewModel<CoverUiState, CoverEvent>(CoverUiState()) {
    private var title: Job? = null

    /** The language the title was last read in. */
    private var titleReadIn: String? = null

    /** A subscription or restore under way here: the language to download the book in once it opens. */
    private var downloadOnceOpen: String? = null

    init {
        viewModelScope.launch {
            val ready = library.state.filter { it.ready }
            val subscribed = purchases.subscription.map { it.active }.distinctUntilChanged()
            combine(ready, library.downloadedBundles(), subscribed, progress.all()) { lib, bundles, active, saved ->
                shelf(lib, bundles, active, saved).firstOrNull { it.id == storyId }
            }.collect { book ->
                if (book == null) {
                    setState { copy(loading = false, missing = true, book = null) }
                } else {
                    setState { copy(loading = false, missing = false, book = book, subscribe = subscribe.takeIf { !book.open }) }
                    downloadOnceOpen(book)
                    readTitle(book)
                }
            }
        }
    }

    /** A book opened here by subscribing or restoring downloads at once, unless it's on the device already. */
    private fun downloadOnceOpen(book: Book) {
        val language = downloadOnceOpen ?: return
        if (!book.open) return
        downloadOnceOpen = null
        if (!book.downloaded && !book.downloading) library.download(storyId, language)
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

            CoverEvent.OpenSubscribe -> {
                if (currentState.book?.open != false) return
                setState { copy(subscribe = SubscribeUiState()) }
                viewModelScope.launch {
                    val plans = purchases.plans()
                    val notice = SubscribeNotice.STORE_UNAVAILABLE.takeIf { plans.isEmpty() }
                    setState { copy(subscribe = subscribe?.copy(plans = plans, picked = plans.firstOrNull()?.id, notice = notice)) }
                }
            }

            is CoverEvent.PickPlan -> {
                setState { copy(subscribe = subscribe?.copy(picked = event.planId)) }
            }

            is CoverEvent.Subscribe -> {
                val plan = currentState.subscribe?.plan ?: return
                downloadOnceOpen = event.language
                setState { copy(subscribe = subscribe?.copy(busy = true, notice = null)) }
                viewModelScope.launch {
                    // Subscribed: the book opens, the sheet closes and the download starts, as soon as the store says so.
                    val result = purchases.subscribe(plan.id)
                    if (result == PurchaseResult.Cancelled || result is PurchaseResult.Unavailable) downloadOnceOpen = null
                    val notice =
                        when (result) {
                            PurchaseResult.Subscribed, PurchaseResult.Cancelled -> {
                                null
                            }

                            PurchaseResult.Pending -> {
                                SubscribeNotice.PENDING
                            }

                            is PurchaseResult.Unavailable -> {
                                if (result.notAllowed) SubscribeNotice.NOT_ALLOWED else SubscribeNotice.STORE_UNAVAILABLE
                            }
                        }
                    setState { copy(subscribe = subscribe?.copy(busy = false, notice = notice)) }
                }
            }

            is CoverEvent.Restore -> {
                downloadOnceOpen = event.language
                setState { copy(subscribe = subscribe?.copy(busy = true, notice = null)) }
                viewModelScope.launch {
                    // Restored: the book opens, the sheet closes and the download starts, as soon as the store says so.
                    val subscribed = purchases.restore()
                    if (subscribed != true) downloadOnceOpen = null
                    val notice =
                        when (subscribed) {
                            null -> SubscribeNotice.STORE_UNAVAILABLE
                            false -> SubscribeNotice.NOTHING_TO_RESTORE
                            true -> null
                        }
                    setState { copy(subscribe = subscribe?.copy(busy = false, notice = notice)) }
                }
            }

            CoverEvent.CloseSubscribe -> {
                setState { copy(subscribe = null) }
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
