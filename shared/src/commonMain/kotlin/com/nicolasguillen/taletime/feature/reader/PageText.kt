package com.nicolasguillen.taletime.feature.reader

import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nicolasguillen.taletime.designsystem.Tale
import com.nicolasguillen.taletime.story.TimedWord
import kotlin.math.roundToInt

/** A breath before the first word, while the page fades in (a narration clip starts with 0.3 s of silence, too). */
private const val FIRST_WORD_DELAY_MILLIS = 700L

/** How long a word takes to fade in once its time comes. */
private const val WORD_FADE_MILLIS = 300L

/** The reading clock never jumps more than this in one frame, so it pauses while the app is in the background. */
private const val MAX_FRAME_STEP_MILLIS = 100L

/** The fewest lines the text window shows, however little room the picture leaves… */
private const val FEWEST_LINES = 3

/** …and the most, however much room there is: a page never looks like a wall of words, and longer ones slide up. */
private const val MOST_LINES = 10

/**
 * The room kept empty at the bottom of the text (the arrows' row once, and the gap above it), so no word ever sits
 * under the folded corner.
 */
private val CORNER_ROOM_PHONE = 68.dp
private val CORNER_ROOM_TABLET = 80.dp
private val CORNER_ROOM_GAP = 8.dp

/** A clock that doesn't run. */
private class Still(
    override val value: Long,
) : State<Long>

/** The page beneath: none of its words have come yet. */
internal val NotYet: State<Long> = Still(-FIRST_WORD_DELAY_MILLIS)

/** A page held as it was: all its words are there. */
internal val AllRead: State<Long> = Still(Long.MAX_VALUE)

/**
 * The page's reading clock: milliseconds since its first word (from the start of its clip when it's narrated),
 * negative during the breath before it. While the page is read aloud, it's where the narrator is in the clip
 * ([narrationMillis]), so the words come as they're said and wait while the narration pauses (docs/archive/plan-v1.md §7.4).
 * Otherwise it runs on frames, so it stops while the app is in the background. It runs only while the page is
 * [running]: in front and lying flat. It's saved, so turning the device doesn't start the page over. An agent may
 * [hold] it partway, as a share of the page's words ([heldAt]).
 */
@Composable
internal fun rememberReadingClock(
    page: ReaderPage,
    narrationMillis: (nodeId: String) -> Long?,
    running: Boolean,
    hold: Float? = null,
): State<Long> {
    val clock: MutableLongState = rememberSaveable(page.nodeId) { mutableLongStateOf(-FIRST_WORD_DELAY_MILLIS) }
    val end = hold?.let(page::heldAt) ?: page.readMillis
    val narrator by rememberUpdatedState(narrationMillis)
    LaunchedEffect(page.nodeId, end, running) {
        if (!running) return@LaunchedEffect
        var last = withFrameMillis { it }
        while (clock.longValue < end) {
            val now = withFrameMillis { it }
            val next = narrator(page.nodeId) ?: (clock.longValue + (now - last).coerceAtMost(MAX_FRAME_STEP_MILLIS))
            clock.longValue = if (hold != null) next.coerceAtMost(end) else next
            last = now
        }
    }
    return clock
}

/**
 * Where an agent holds the reading clock for a screenshot (platform/AgentFlags.holdReading): once [share] of the words
 * have come, with the next one half faded in. Null for a page without words.
 */
internal fun ReaderPage.heldAt(share: Float): Long? =
    words.getOrNull((words.size * share.coerceIn(0f, 1f)).toInt().coerceAtMost(words.size - 1))?.let {
        it.atMillis + WORD_FADE_MILLIS / 2
    }

/** Erases the text from [start] to [end] (left to right), line by line, by [alpha]. */
private fun DrawScope.erase(
    text: TextLayoutResult,
    start: Int,
    end: Int,
    alpha: Float,
) {
    val first = text.getLineForOffset(start)
    val last = text.getLineForOffset((end - 1).coerceAtLeast(start))
    for (line in first..last) {
        val left = if (line == first) text.getHorizontalPosition(start, usePrimaryDirection = true) else 0f
        val right = if (line == last && end < text.layoutInput.text.length) text.getHorizontalPosition(end, true) else size.width
        val top = text.getLineTop(line)
        drawRect(
            Color.Black,
            topLeft = Offset(left, top),
            size = Size(right - left, text.getLineBottom(line) - top),
            alpha = alpha,
            blendMode = BlendMode.DstOut,
        )
    }
}

/** At [now], some words have come and some are still coming or fading in. */
private fun List<TimedWord>.revealing(now: Long): Boolean =
    isNotEmpty() && now >= first().atMillis && now < last().atMillis + WORD_FADE_MILLIS

/** When the page is read: its last word has faded in, and the narrator has said it. */
internal val ReaderPage.readMillis: Long
    get() = maxOf((words.lastOrNull()?.atMillis ?: 0L) + WORD_FADE_MILLIS, spokenUntilMillis ?: 0L)

@Composable
internal fun TextPanel(
    page: ReaderPage,
    clock: State<Long>,
    textScale: Float,
    tablet: Boolean,
) {
    // Keyed on the clock too, as in RevealingText.
    val read by remember(page, clock) { derivedStateOf { clock.value >= page.readMillis } }
    val size = (if (tablet) 27f else 23f) * textScale
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp)) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            // The window is as many whole lines tall as the room allows, up to ten, so most pages show whole.
            val line = with(LocalDensity.current) { (size * 1.5f).sp.toDp() }
            val lines = (maxHeight / line).toInt().coerceIn(FEWEST_LINES, MOST_LINES)
            RevealingText(page, clock, Tale.type.story.copy(fontSize = size.sp), windowHeight = line * lines, scrollable = read)
        }
        // Room for the folded corner: no word ever sits under it.
        Spacer(Modifier.height(CORNER_ROOM_GAP + if (tablet) CORNER_ROOM_TABLET else CORNER_ROOM_PHONE))
    }
}

/**
 * The page text, word by word as the clock reaches each one, in a window a few lines tall. When the words reach the
 * line below the window, the text slides up a line and the oldest line fades away at the top. Once every word is
 * there, a child can scroll back up.
 *
 * The whole text is laid out from the start, and the words not read yet are erased while drawing, so no word ever
 * jumps to another line and nothing is measured again on each frame.
 */
@Composable
private fun RevealingText(
    page: ReaderPage,
    clock: State<Long>,
    style: TextStyle,
    windowHeight: Dp,
    scrollable: Boolean,
) {
    var layout by remember(page.nodeId) { mutableStateOf<TextLayoutResult?>(null) }
    val scroll = rememberScrollState()
    val words = page.words
    // The end of the last word that has started to appear. Keyed on the clock, not only the page: the page beneath
    // becomes the page in front without being composed again, and its clock goes from NotYet to the live one. Kept on
    // NotYet, the window would never follow the words down.
    val shownEnd by remember(page, clock) {
        derivedStateOf { words.lastOrNull { it.atMillis <= clock.value }?.end ?: 0 }
    }
    val target by remember(page, clock) {
        derivedStateOf {
            val text = layout ?: return@derivedStateOf 0
            if (shownEnd == 0) return@derivedStateOf 0
            val bottom = text.getLineBottom(text.getLineForOffset(shownEnd - 1))
            (bottom - scroll.viewportSize).roundToInt().coerceAtLeast(0)
        }
    }
    LaunchedEffect(target) { scroll.animateScrollTo(target, tween(600)) }
    val fade = with(LocalDensity.current) { (style.fontSize * 0.9f).toPx() }
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(max = windowHeight)
            .fadeTopWhenScrolled(scroll, fade)
            .verticalScroll(scroll, enabled = scrollable),
    ) {
        Text(
            page.text,
            style = style,
            onTextLayout = { layout = it },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        // Erasing words needs a layer of its own, only while some have come and some haven't.
                        compositingStrategy =
                            if (words.revealing(clock.value)) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                    }.drawWithContent {
                        val now = clock.value
                        // None yet (a page beneath the one in front): nothing to draw, nothing to erase.
                        if (words.isNotEmpty() && now < words.first().atMillis) return@drawWithContent
                        drawContent()
                        if (!words.revealing(now)) return@drawWithContent
                        val text = layout ?: return@drawWithContent
                        val waiting = words.indexOfFirst { it.atMillis > now }
                        // Erase every word that hasn't come yet, then fade in the ones arriving. Rectangles over their
                        // lines, not the letters' outlines: those are worked out on the CPU on some devices.
                        if (waiting >= 0) erase(text, words[waiting].start, page.text.length, 1f)
                        for (i in (if (waiting >= 0) waiting else words.size) - 1 downTo 0) {
                            val shown = (now - words[i].atMillis).toFloat() / WORD_FADE_MILLIS
                            if (shown >= 1f) break
                            erase(text, words[i].start, words[i].end, 1f - shown)
                        }
                    },
        )
    }
}

/**
 * Fades the top [fade] pixels of a scrolled window, so the oldest line melts away instead of being cut. The fade grows
 * with the first [fade] pixels of scrolling, so a text a hair taller than its window doesn't dim its first line.
 */
private fun Modifier.fadeTopWhenScrolled(
    scroll: ScrollState,
    fade: Float,
): Modifier =
    // The fade needs a layer of its own, only once the text is scrolled.
    graphicsLayer { compositingStrategy = if (scroll.value > 0) CompositingStrategy.Offscreen else CompositingStrategy.Auto }
        .drawWithContent {
            drawContent()
            val strength = (scroll.value / fade).coerceIn(0f, 1f)
            if (strength > 0f) {
                drawRect(
                    Brush.verticalGradient(0f to Color.Black.copy(alpha = 1f - strength), 1f to Color.Black, startY = 0f, endY = fade),
                    blendMode = BlendMode.DstIn,
                )
            }
        }
