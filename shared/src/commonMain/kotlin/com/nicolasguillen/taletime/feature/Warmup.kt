package com.nicolasguillen.taletime.feature

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.nicolasguillen.taletime.domain.Book
import com.nicolasguillen.taletime.feature.cover.CoverScreen
import com.nicolasguillen.taletime.feature.cover.CoverUiState
import com.nicolasguillen.taletime.feature.reader.Hold
import com.nicolasguillen.taletime.feature.reader.ReaderPage
import com.nicolasguillen.taletime.feature.reader.ReaderScreen
import com.nicolasguillen.taletime.feature.reader.ReaderUiState
import com.nicolasguillen.taletime.feature.shelf.BOOK_ASPECT
import com.nicolasguillen.taletime.feature.shelf.ShelfEvent
import com.nicolasguillen.taletime.feature.shelf.ShelfScreen
import com.nicolasguillen.taletime.feature.shelf.ShelfUiState
import com.nicolasguillen.taletime.platform.buildsPipelinesEveryLaunch
import com.nicolasguillen.taletime.story.TimedWord
import kotlinx.coroutines.delay

/** The warm-up ran in this launch. */
private var warmed = false

/** Once the shelf has its books, the warm-up waits this long for their pictures. */
private const val WAIT_MILLIS = 400L

/** How long it draws: long enough for its page's words to come, its corner to fold up and a finger to lift it. */
private const val RUN_MILLIS = 1_500L

/** Every move plays from one end to the other in this long, over and over. */
private const val SWEEP_MILLIS = 300f

/**
 * Draws the way from the shelf to a cover, into its pages and through a page's turn once, unseen, just after the app
 * starts. [shelf] and its callbacks are the shelf's own: a copy of it lies over the warm-up and works like it.
 *
 * The first time Skia draws something in a new way after a launch, Metal builds a pipeline for it while the render
 * thread waits: on an iPhone 18 Pro the screen stopped for 100 to 190 ms, several times, the first time a book was
 * opened (2026-12-08, docs/page-turn.md). So the same screens are drawn here first, partway through each move, and
 * the waits happen while the shelf stands still.
 *
 * They're drawn straight to the screen, under a copy of the shelf, because a pipeline built for a layer of its own (a
 * faint one, say) isn't the one the screen needs. And no screen here covers the whole window, each stopping a pixel or
 * two short of its right edge ([short]): when something plain covers all of it, Skia clears it and drops what was drawn
 * before, so nothing beneath would be drawn at all.
 */
@Composable
fun Warmup(
    shelf: ShelfUiState,
    onEvent: (ShelfEvent) -> Unit,
    onOpenBook: (Book, Rect?) -> Unit,
    onOpenParents: () -> Unit,
) {
    val book = shelf.books.firstOrNull { it.open && it.cover != null }
    if (warmed || !buildsPipelinesEveryLaunch || book == null) return
    var on by remember { mutableStateOf(false) }
    var clock by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        delay(WAIT_MILLIS)
        on = true
        val start = withFrameMillis { it }
        var now = start
        while (now - start < RUN_MILLIS && !warmed) {
            now = withFrameMillis { it }
            clock = (now - start) % SWEEP_MILLIS / SWEEP_MILLIS
        }
        warmed = true
        on = false
    }
    if (!on) return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = constraints.maxWidth.toFloat()
        val onShelf = bookAt(width * 0.06f, width * 0.2f, width * 0.3f)
        val onCover = bookAt(width * 0.2f, width * 0.25f, width * 0.6f)
        Box(Modifier.fillMaxSize().clearAndSetSemantics { }) { Moves(shelf, book, onShelf, onCover) { clock } }
        // A tap goes where it would have: the warm-up is over, and the shelf beneath takes it from there.
        Box(Modifier.fillMaxSize().short(1f)) {
            ShelfScreen(
                shelf,
                onEvent,
                onOpenBook = { tapped, at ->
                    warmed = true
                    on = false
                    onOpenBook(tapped, at)
                },
                onOpenParents,
            )
        }
    }
}

@Composable
private fun Moves(
    shelf: ShelfUiState,
    book: Book,
    onShelf: Rect,
    onCover: Rect,
    clock: () -> Float,
) {
    val hidden = Modifier.fillMaxSize().short(2f)
    val cover = CoverUiState(loading = false, book = book, selling = false)
    Box(hidden) { ShelfScreen(shelf, {}, { _, _ -> }, {}, ShelfCamera(book.id, onShelf, { onCover }, clock)) }
    Box(hidden) { CoverScreen(cover, {}, {}, {}, CoverCamera(clock, { 0f }, { onCover })) }
    Box(hidden) { CoverScreen(cover, {}, {}, {}, CoverCamera({ 1f }, clock, { onCover })) }
    val opening = remember(book) { Opening(book, onCover, clock) }
    val text = "Tale Time is about to open its very first book of the day."
    val words =
        remember {
            // One word after the other, from the start: Regex and split would do, but the times are what matter.
            var at = 0
            text.split(' ').mapIndexed { i, word ->
                TimedWord(at, at + word.length, WORDS_FROM_MILLIS + i * WORD_EVERY_MILLIS).also { at += word.length + 1 }
            }
        }
    val page = ReaderPage("warmup", text, book.cover, words)
    val reader = ReaderUiState(loading = false, page = page, upcoming = page.copy(nodeId = "warmup-next"))
    Box(hidden.graphicsLayer { opening.apply(this) }) {
        ReaderScreen(reader.copy(upcoming = null), {}, {}, coverOpen = false)
        OpeningCover(opening)
    }
    Box(hidden) { ReaderScreen(reader, {}, {}, hold = Hold(fold = HELD_ALONG)) }
}

/** The warm-up page's words come at once (the reading clock starts 700 ms before zero), one every so often. */
private const val WORDS_FROM_MILLIS = -700L
private const val WORD_EVERY_MILLIS = 20L

/** How far through its turn the warm-up page's corner is lifted. */
private const val HELD_ALONG = 0.5f

/** Draws all but the last [pixels] on the right. */
private fun Modifier.short(pixels: Float): Modifier =
    drawWithContent { clipRect(right = size.width - pixels) { this@drawWithContent.drawContent() } }

private fun bookAt(
    left: Float,
    top: Float,
    width: Float,
): Rect = Rect(left, top, left + width, top + width / BOOK_ASPECT)
