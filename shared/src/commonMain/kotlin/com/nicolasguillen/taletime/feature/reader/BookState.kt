package com.nicolasguillen.taletime.feature.reader

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect

/** How many blank leaves the book riffles through after a choice, and the most a rewind brings back. */
internal const val LEAVES = 3

/** A page that doesn't turn (a cross-fade) comes in over this long while the one before goes in [FADE_OUT_MILLIS]. */
internal const val FADE_IN_MILLIS = 450f
private const val FADE_OUT_MILLIS = 250f

/** How a story page is on the stack. */
internal enum class Shown {
    /** The view model's page now. */
    LIVE,

    /** The next page, beneath the folded corner: its words haven't come yet. */
    NEXT,

    /** A page held as it was: the fork while the book flips after a choice, or the page fading out. */
    HELD,
}

/** A sheet of the book on screen: a story page as [Story.ui] shows it, or one of the blank leaves of a riffle. */
internal sealed interface Sheet {
    val key: Any

    data class Story(
        val ui: ReaderUiState,
        val role: Shown,
    ) : Sheet {
        override val key: Any get() = ui.key
    }

    data class Leaf(
        val n: Int,
    ) : Sheet {
        override val key: Any get() = this
    }
}

internal val ReaderUiState.key: String get() = page?.nodeId.orEmpty()

/**
 * The sheets on screen, bottom to top: the next page beneath the page now; during a choice's magic the new page at
 * the bottom, the leaves still to turn, and the fork on top; during a rewind the ending held at the bottom, the leaves
 * come back so far, and the fork once it comes back too; during a cross-fade the page fading out under the one fading
 * in. A key shows once, the topmost.
 */
internal fun sheets(
    state: ReaderUiState,
    magic: Magic?,
    fade: Fade?,
    rewind: Rewind?,
): List<Sheet> {
    val live = Sheet.Story(state, Shown.LIVE)
    if (rewind != null) {
        return buildList {
            add(Sheet.Story(rewind.from, Shown.HELD))
            for (n in 1..minOf(rewind.back, rewind.leaves)) add(Sheet.Leaf(n))
            if (rewind.back > rewind.leaves) add(live)
        }
    }
    val all =
        buildList {
            if (magic == null) {
                state.upcoming?.let { next ->
                    add(Sheet.Story(ReaderUiState(page = next, textScale = state.textScale, title = state.title), Shown.NEXT))
                }
            }
            when {
                magic == null -> {
                    if (fade != null) add(Sheet.Story(fade.from, Shown.HELD))
                    add(live)
                }

                magic.riffles -> {
                    add(live)
                    for (n in LEAVES downTo maxOf(1, magic.turned)) add(Sheet.Leaf(n))
                    if (magic.turned == 0) add(Sheet.Story(magic.fork, Shown.HELD))
                }

                else -> {
                    add(live)
                    add(Sheet.Story(magic.fork, Shown.HELD))
                }
            }
        }
    return all.asReversed().distinctBy { it.key }.asReversed()
}

/**
 * A card was picked (docs/page-turn.md §4): the fork page as it was is held in front, its card [index] glowing, then
 * (when it [riffles]) the book flips through a few leaves by itself to the new page.
 */
internal class Magic(
    val fork: ReaderUiState,
    val index: Int,
    val riffles: Boolean,
) {
    /** How many sheets have turned over: 0 while the fork is in front, then one more for each leaf. */
    var turned by mutableIntStateOf(0)

    fun chosenOn(sheet: Sheet.Story): Int? = index.takeIf { sheet.key == fork.key }
}

/**
 * The book flips back from an ending to a fork read on the way there (a "?" badge, or [ReaderEvent.TryAnotherPath]):
 * the ending as it was, [from], is held while blank leaves come back over it from the left, one for each of the
 * [pages] read in between (up to [LEAVES]), then the fork page itself, [to] (its key). No page the reader hasn't read
 * ever shows.
 */
internal class Rewind(
    val from: ReaderUiState,
    val to: Any,
    pages: Int,
) {
    val leaves = pages.coerceIn(0, LEAVES)

    /** How many sheets have started coming back: the leaves, then the fork page. */
    var back by mutableIntStateOf(0)
}

/** A page change that isn't a turn: the page [from] fades out under the one fading in (docs/page-turn.md §5). */
internal class Fade(
    val from: ReaderUiState,
    val chosen: Int? = null,
) {
    var millis by mutableFloatStateOf(0f)

    val inAlpha: Float get() = FastOutSlowInEasing.transform((millis / FADE_IN_MILLIS).coerceIn(0f, 1f))
    val outAlpha: Float get() = 1f - FastOutSlowInEasing.transform((millis / FADE_OUT_MILLIS).coerceIn(0f, 1f))

    fun chosenOn(sheet: Sheet.Story): Int? = chosen?.takeIf { sheet.key == from.key }
}

/** How the page in front came to be there: a turn, a choice's magic, or a cross-fade. */
@Stable
internal class Book {
    var magic by mutableStateOf<Magic?>(null)
    var fade by mutableStateOf<Fade?>(null)
    var rewind by mutableStateOf<Rewind?>(null)

    /** The page a corner turn is bringing in front: it comes without a cross-fade. */
    var turningTo: String? = null

    private var shown: ReaderUiState? = null

    /**
     * Sees every state the screen shows, before anything reads [fade] or [rewind]: a rewind flips back (unless the
     * device asks for [reduceMotion]), and a page that came any other way than a turn or a choice (opening a story is
     * no change) cross-fades in over the one before.
     */
    fun arrive(
        state: ReaderUiState,
        reduceMotion: Boolean,
    ) {
        val before = shown
        shown = state
        val now = state.page?.nodeId ?: return
        val was = before?.page?.nodeId ?: return
        if (now == was) return
        val expected = now == turningTo || (state.landing && magic != null)
        turningTo = null
        if (expected) return
        val pages = state.rewinding
        if (state.landing && pages != null && !reduceMotion) rewind = Rewind(before, state.key, pages) else fade = Fade(before)
    }
}

/** Where the cards and the endings' badges are on screen, so sparkles can burst from them. */
internal class Where {
    var origin = Offset.Zero
    val cards = arrayOfNulls<Rect>(2)
    val badges = mutableMapOf<String, Rect>()
}
