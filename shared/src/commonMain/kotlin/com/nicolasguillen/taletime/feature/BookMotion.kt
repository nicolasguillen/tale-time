package com.nicolasguillen.taletime.feature

import androidx.compose.animation.core.EaseInOut
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import com.nicolasguillen.taletime.designsystem.ImageKind
import com.nicolasguillen.taletime.designsystem.TaleColors
import com.nicolasguillen.taletime.domain.Book
import com.nicolasguillen.taletime.feature.shelf.BookCover
import com.nicolasguillen.taletime.feature.shelf.SPINE
import kotlin.math.max
import kotlin.math.roundToInt

/*
 * The camera between the shelf, a book's cover and its pages (navigation/TaleNavHost).
 *
 * Shelf to cover: the camera closes in on the book that was tapped, the rest of the shelf fading as it comes, until the
 * book stands where the cover screen has it; then the rest of the cover comes in. Cover to pages: the rest of the
 * cover fades, and at once the camera closes in on the book and its cover swings open on its spine, until the first
 * page fills the screen. Going back plays the same backwards, and a back gesture scrubs it.
 *
 * Each screen draws its own part, from its own side of the navigation's transition, on one clock running from 0 to 1.
 * The shelf hands its book over to the cover screen where both draw it in the same place. Into the book, one camera
 * moves both screens: the cover screen beneath, and the reader on top, laid out as the open page and shrunk into the
 * book where it stands, under its opening cover.
 */

/** Shelf to cover: the camera's move, then the rest of the cover coming in. */
const val TO_COVER_MILLIS = 850
private const val CLOSE_IN_ON_SHELF_MILLIS = 600

/** Cover to pages: the camera closing in and the cover opening, together. */
const val INTO_BOOK_MILLIS = 1_000

/** With platform/AgentFlags.autoOpen, the book stays still this long, open or shut, before it moves again. */
const val AUTO_OPEN_STILL_MILLIS = 1_500

/** The share of the shelf's clock the camera takes to close in. */
private const val ON_SHELF = CLOSE_IN_ON_SHELF_MILLIS.toFloat() / TO_COVER_MILLIS

/** The share of the clock into the book by which the rest of the cover screen is gone. */
private const val DETAILS_GONE_BY = 0.3f

/**
 * The share of the clock into the book from which the cover screen's book is left to the reader's opening cover: a
 * moment for that one to show its picture, while the book is still small.
 */
private const val HANDED_OVER_BY = 0.2f

/**
 * The book a child is going into, so each screen can take it over from the one before: the book itself, for the screens
 * that come before its own copy is read, and where it stands on the shelf and on its cover screen, in the window's
 * coordinates, with nothing moving.
 */
@Stable
class BookTransit {
    var book: Book? by mutableStateOf(null)
    var onShelf: Rect? by mutableStateOf(null)
    var onCover: Rect? by mutableStateOf(null)

    /** A book was tapped on the shelf, where it stands. */
    fun pick(
        book: Book,
        at: Rect?,
    ) {
        this.book = book
        onShelf = at
        onCover = null
    }

    /** The shelf can hand the book over to its cover, and the cover back to the shelf. */
    val toCover: Boolean get() = book != null && onShelf != null

    /** The cover screen can hand the book over to the reader, and back. */
    val intoBook: Boolean get() = book != null && onCover != null
}

/**
 * The shelf's side of the way to a cover. [clock] is how far the camera is on its way to [book]'s cover, from 0 (the
 * shelf at rest) to 1; [to] is where the cover screen has the book, once it's laid out.
 */
class ShelfCamera(
    val book: String,
    private val from: Rect,
    private val to: () -> Rect?,
    private val clock: () -> Float,
) {
    /** How much of the rest of the shelf is still there: it fades while the camera closes in. */
    fun rest(): Float = 1f - phase(clock(), 0f, ON_SHELF)

    /** Moves the whole shelf the way the camera has come. */
    fun apply(layer: GraphicsLayerScope) {
        val to = to() ?: return
        layer.closeIn(from, to, ease(phase(clock(), 0f, ON_SHELF)))
    }
}

/**
 * The cover screen's side of the way from the shelf and into the book. [toCover] runs from 0 (on the shelf) to 1 (at
 * rest on the cover); [intoBook] from 0 (at rest on the cover) to 1 (the book open). [onCover] is where the book stands
 * at rest, kept from the last time it was still: coming back from the pages, it's measured mid-move.
 */
class CoverCamera(
    private val toCover: () -> Float,
    private val intoBook: () -> Float,
    private val onCover: () -> Rect?,
) {
    /**
     * Its own book stands once the shelf's has landed where it is: until then the shelf's is the one that's seen. Into the
     * book, the reader's opening cover ([OpeningCover]) stands on it exactly, so once the camera is on its way it isn't
     * drawn beneath: on an iPad 7 the GPU ran out filling both as the camera closed in (2026-12-07).
     */
    fun bookShown(): Boolean = toCover() >= ON_SHELF && intoBook() < HANDED_OVER_BY

    /** Everything but the book: in once the book has landed, out as the camera starts closing in on it. */
    fun details(): Float = phase(toCover(), ON_SHELF, 1f) * (1f - phase(intoBook(), 0f, DETAILS_GONE_BY))

    /** At rest: nothing moves, so the book's place on the screen can be measured. */
    fun still(): Boolean = intoBook() == 0f

    /** Closes in on the book until its cover fills the [layer]'s screen: the same camera as the reader's ([Opening]). */
    fun apply(layer: GraphicsLayerScope) {
        val t = intoBook()
        val book = onCover() ?: return
        if (t > 0f) layer.closeIn(book, closeUp(layer.size), ease(t))
    }
}

/**
 * The reader's side of the way into the book: the page, inside [book] where the cover screen has it ([onCover]), under
 * its cover, which swings open while the camera closes in. [clock] runs from 0 (on the cover screen) to 1 (the book open,
 * the page filling the screen).
 */
class Opening(
    val book: Book,
    val onCover: Rect,
    private val clock: () -> Float,
) {
    /** How far the cover has swung open, 0 to 1: in step with the camera. */
    fun opened(): Float = ease(clock())

    /** The book is open: the reader can start reading. */
    fun done(): Boolean = clock() >= 1f

    /**
     * Shrinks the reader, laid out on the whole [layer] as the open page, into the book where the camera has it: the
     * close-up's cover onto the cover screen's book, as far as the camera hasn't closed in.
     */
    fun apply(layer: GraphicsLayerScope) {
        val t = ease(clock())
        if (t < 1f) layer.closeIn(closeUp(layer.size), onCover, 1f - t)
    }
}

/**
 * Moves what the layer draws so that [from] lands on [to] at [t], 0 to 1, scaling it evenly from the window's top-left
 * corner: a camera closing in on [from]. The layer must start at the window's top-left corner.
 */
fun GraphicsLayerScope.closeIn(
    from: Rect,
    to: Rect,
    t: Float,
) {
    val k = lerp(from.width, to.width, t) / from.width
    transformOrigin = TransformOrigin(0f, 0f)
    scaleX = k
    scaleY = k
    translationX = lerp(from.left, to.left, t) - from.left * k
    translationY = lerp(from.top, to.top, t) - from.top * k
}

/** The book on a [screen] so close its cover fills it, cropped like its picture, the spine just off the left edge. */
fun closeUp(screen: Size): Rect {
    val coverWidth = max(screen.width, screen.height * ImageKind.COVER.aspect)
    val coverHeight = coverWidth / ImageKind.COVER.aspect
    val coverLeft = (screen.width - coverWidth) / 2
    val top = (screen.height - coverHeight) / 2
    return Rect(coverLeft - coverWidth * SPINE, top, coverLeft + coverWidth, top + coverHeight)
}

/**
 * The book opening over the reader, laid out like the reader as the open page: the page's paper past the screen's
 * edges, the cover's shadow on it, and [opening]'s cover swinging open on its spine like a front cover, toward the
 * reader and over to the left. The cover is laid out at its size on the cover screen and blown up to the close-up, so
 * it's the same picture, already in memory, and the reader's camera ([Opening.apply]) brings it back to that size.
 */
@Composable
fun OpeningCover(
    opening: Opening,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .drawBehind {
                val page = closeUp(size).let { Rect(it.left + it.width * SPINE / (1 + SPINE), it.top, it.right, it.bottom) }
                // The page is larger than the screen the reader fills: paper all round it.
                clipRect(0f, 0f, size.width, size.height, ClipOp.Difference) { drawRect(TaleColors.Paper, page.topLeft, page.size) }
                drawRect(TaleColors.CoverShade, page.topLeft, page.size, alpha = 1f - opening.opened())
            },
    ) {
        val screen = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val full = closeUp(screen)
        val width = opening.onCover.width.roundToInt()
        val height = opening.onCover.height.roundToInt()
        // The hinge, where the spine meets the cover.
        val hinge = SPINE / (1 + SPINE)
        BookCover(
            opening.book,
            Modifier
                .layout { measurable, _ ->
                    val placeable = measurable.measure(Constraints.fixed(width, height))
                    layout(width, height) { placeable.place(0, 0) }
                }.graphicsLayer {
                    val scale = full.width / width
                    transformOrigin = TransformOrigin(hinge, 0.5f)
                    scaleX = scale
                    scaleY = scale
                    // Scaled around the hinge, its top-left corner lands on the close-up's.
                    translationX = full.left + hinge * width * (scale - 1)
                    translationY = full.top + height / 2f * (scale - 1)
                    rotationY = OPEN_ANGLE * opening.opened()
                    // Far enough that the edge swinging toward the reader stays in front of the camera.
                    cameraDistance = CAMERA_DEPTH * full.width / POINTS_PER_INCH
                }.drawWithContent {
                    drawContent()
                    // It turns away from the light as it opens.
                    drawRect(TaleColors.CoverShade, alpha = opening.opened())
                },
            withTitle = opening.book.cover == null,
            crossfade = false,
            swinging = true,
        )
    }
}

/** A cover swings this far, in degrees around the vertical axis, to open: edge on. */
private const val OPEN_ANGLE = -90f

/** The camera's distance, in book widths, and the layer's unit for it (pixels per inch). */
private const val CAMERA_DEPTH = 5f
private const val POINTS_PER_INCH = 72f

/** Where [x] is between [from] and [to], 0 to 1. */
private fun phase(
    x: Float,
    from: Float,
    to: Float,
): Float = ((x - from) / (to - from)).coerceIn(0f, 1f)

/**
 * Even both ways, so a back gesture halfway across shows half of the move back: an easing that lands slowly going in
 * would barely move under the finger.
 */
private fun ease(t: Float): Float = EaseInOut.transform(t)

private fun lerp(
    a: Float,
    b: Float,
    t: Float,
): Float = a + (b - a) * t
