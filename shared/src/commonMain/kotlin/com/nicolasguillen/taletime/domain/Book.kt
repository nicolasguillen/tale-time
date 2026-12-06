package com.nicolasguillen.taletime.domain

import com.nicolasguillen.taletime.story.Ending
import com.nicolasguillen.taletime.story.Reading

/**
 * A book as the shelf and its cover show it.
 *
 * @property cover the cover picture on the device, or null for the placeholder.
 * @property bundle the story, once it's downloaded.
 * @property download a download running or failed.
 * @property open free, or there's an active subscription, or nothing is sold: a closed one shows a lock and asks for a
 *   grown-up.
 * @property inProgress a play-through stopped before its ending, which "Continue" picks up.
 */
data class Book(
    val entry: CatalogEntry,
    val cover: String?,
    val bundle: StoryBundle?,
    val download: Download?,
    val open: Boolean,
    val endingsFound: Set<String>,
    val inProgress: Boolean,
) {
    val id: String get() = entry.id
    val downloaded: Boolean get() = bundle != null
    val downloading: Boolean get() = download is Download.Running

    val endings: List<Ending> get() = bundle?.story?.endings.orEmpty()

    /** The languages it can be read in, its first language first: the ones it's published in, and any other on the device. */
    val languages: List<String> get() = (entry.published + bundle?.story?.languages.orEmpty()).distinct()

    /** How many endings it has: the story's own count once it's downloaded, the catalog's before. Null when unknown. */
    val endingCount: Int? get() = bundle?.story?.endings?.size ?: entry.endings.takeIf { it > 0 }

    /** The title in the language the book is read in once downloaded; before that, in [appLanguage] if it has it. */
    fun title(appLanguage: String): String {
        val bundle = bundle ?: return entry.title(appLanguage)
        return bundle.story.title[bundle.reading]
    }
}

/**
 * Puts the catalog, what's downloaded, whether this account is subscribed and the saved progress together, in shelf
 * order.
 *
 * @param bundles story id → the downloaded story, for the ones the device has.
 * @param selling the app sells the subscription ([Purchases.selling]). When it doesn't (docs/purchases.md, "Off in
 *   v1"), the shelf has the free stories and any other story already on the device, and every one is open: nothing
 *   shows a lock no one can open, and a story that stops being free stays on the devices that have it.
 * @param language the language a grown-up picked ([Settings.language]): the shelf has only the books that can be read
 *   in it ([Book.languages]). Null keeps every book, for a cover that's already open.
 */
fun shelf(
    library: Library,
    bundles: Map<String, StoryBundle>,
    subscribed: Boolean,
    progress: Map<String, StoryProgress>,
    selling: Boolean = true,
    language: String? = null,
): List<Book> =
    library.stories.filter { it.onShelf(selling, bundles.keys) }.mapNotNull { entry ->
        val bundle = bundles[entry.id]
        val saved = progress[entry.id] ?: StoryProgress()
        val story = bundle?.story
        val reading = story?.let { s -> saved.path?.let { Reading.resume(s, it) } }
        Book(
            entry = entry,
            cover = bundle?.image(bundle.story.cover) ?: library.covers[entry.id],
            bundle = bundle,
            download = library.downloads[entry.id],
            open = !selling || entry.isOpen(subscribed),
            // Endings a new version removed don't count any more.
            endingsFound = story?.let { s -> saved.endingsFound intersect s.endings.map { it.id }.toSet() } ?: saved.endingsFound,
            inProgress = reading != null && !reading.atEnding && reading.path.size > 1,
        ).takeIf { language == null || language in it.languages }
    }

/** On the shelf: everything while the app sells the subscription; without it, the free stories and the ones [onDevice]. */
private fun CatalogEntry.onShelf(
    selling: Boolean,
    onDevice: Set<String>,
): Boolean = selling || access == Access.FREE || id in onDevice

/**
 * The languages the pickers offer (the first launch's question and the parents area), in [Language]'s order: the ones
 * a book on the shelf can be read in ([shelf], [Book.languages]), so nobody picks a language with nothing to read
 * (Tale Time launched with no story in English, 2026-12-06). A language comes by itself once a story is published in
 * it. [picked] stays, so a choice made before still shows; with no book at all, every language.
 */
fun Library.languagesOffered(
    selling: Boolean,
    picked: Language? = null,
): List<Language> {
    val readable =
        stories
            .filter { it.onShelf(selling, installed.keys) }
            .flatMapTo(mutableSetOf()) { it.published + installed[it.id]?.languages.orEmpty() }
    return Language.entries.filter { it.code in readable || it == picked }.ifEmpty { Language.entries }
}
