package com.nicolasguillen.taletime.feature

import com.nicolasguillen.taletime.domain.Book
import com.nicolasguillen.taletime.domain.Language
import com.nicolasguillen.taletime.domain.Paywall
import com.nicolasguillen.taletime.domain.StoryLibrary

/**
 * A locked book, for a grown-up past the parental gate (docs/purchases.md, "The paywall"): RevenueCat's paywall opens,
 * and the book downloads as soon as a subscription opens it, there or later while the screen is still there (an Ask to
 * Buy approved). A book on the device already isn't downloaded again. One per screen that unlocks books: the shelf, and
 * a book's cover.
 */
class Unlocking(
    private val paywall: Paywall,
    private val library: StoryLibrary,
) {
    /** The book the paywall was opened for, and the language to download it in (null: the catalog has none yet). */
    private var waiting: Pair<String, String?>? = null

    /**
     * Opens the paywall in [language], the app's, for [book]. Once [book] opens, it downloads, to read in [language] when
     * it's published in it, else in its first language.
     */
    fun open(
        book: Book,
        language: Language,
    ) {
        waiting = book.id to book.entry.firstChoice(language.code)
        paywall.show(language)
    }

    /** With every new shelf: the book waiting downloads once it's open. */
    fun onShelf(books: List<Book>) {
        val (id, language) = waiting ?: return
        val book = books.firstOrNull { it.id == id }?.takeIf { it.open } ?: return
        waiting = null
        if (language != null && !book.downloaded && !book.downloading) library.download(id, language)
    }
}
