package com.nicolasguillen.taletime.feature.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nicolasguillen.taletime.designsystem.HomeButton
import com.nicolasguillen.taletime.designsystem.PillButton
import com.nicolasguillen.taletime.designsystem.Tale
import com.nicolasguillen.taletime.designsystem.TaleColors
import com.nicolasguillen.taletime.designsystem.TaleIcons
import com.nicolasguillen.taletime.feature.Opening
import com.nicolasguillen.taletime.feature.OpeningCover
import com.nicolasguillen.taletime.i18n.LocalStrings
import com.nicolasguillen.taletime.platform.AgentFlags
import com.nicolasguillen.taletime.platform.KeepScreenOn
import com.nicolasguillen.taletime.platform.reduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The dog-ear's crease meets the bottom edge this far from the corner and the right edge this far up it. */
private val CREASE_PHONE = 118.dp to 96.dp
private val CREASE_TABLET = 150.dp to 122.dp

/** Where a finger takes the corner: a square at the screen's bottom-right corner. */
private val CORNER_PHONE = 132.dp
private val CORNER_TABLET = 160.dp

/** After a fork's text is read, a pause before its cards rise on the same page. */
private const val OPEN_PAUSE_MILLIS = 900L

/** After an ending's text is read, a longer one before "The End" rises: the last line lands first. */
private const val END_PAUSE_MILLIS = 1_600L

/** As "The End" rises, sparkles drift down over the top of the page. */
private const val THE_END_SPARKLES = 40

/** Sparkles burst from an ending's badge as it turns from "?" into its picture, or as a "?" is tapped. */
private const val BADGE_BURST = 26

/**
 * A "?" tapped: the book starts flipping back this long after. Blank leaves come back over the ending, one for each
 * page read since the fork (three at most, slower each time), then the fork page itself, more slowly.
 */
private const val REWIND_FROM_MILLIS = 450L
private val REWIND_LEAF_MILLIS = listOf(330L, 380L, 430L)
private const val REWIND_PAGE_MILLIS = 640L

/**
 * Sparkles burst from the picked card, then come off its edge for this long, 120 a second (two a frame at 60 Hz, as
 * they were made: a 120 Hz screen gets as many, not twice as many).
 */
private const val BURST = 36
private const val EDGE_PER_SECOND = 120f
private const val EDGE_MILLIS = 700L

/**
 * The book riffles by itself this long after the tap: the fork page turns, then [LEAVES] blank leaves, faster each
 * time, the last one uncovering the new page. A turn's length in [RIFFLE_MILLIS].
 */
private const val RIFFLE_FROM_MILLIS = 700L
private val RIFFLE_MILLIS = listOf(620L, 420L, 330L, 380L)

/** Gold dust off the crease of a page the book turns by itself: 180 a second (three a frame at 60 Hz). */
private const val DUST_PER_SECOND = 180f

/** As the new page lands, sparkles drift down over its picture: the top part of the screen. */
private const val LANDING_SPARKLES = 28
private const val LANDING_AREA = 0.45f

/** With [AgentFlags.autoTurn], the reader waits this long before it turns a page, picks a card or goes back. */
private const val AUTO_TURN_MILLIS = 1_500L

/**
 * An agent holds the page still for a store screenshot: its words partway ([reading], [AgentFlags.holdReading]), or
 * its corner partway through a turn ([fold], [AgentFlags.holdFold]). Null: as usual.
 */
data class Hold(
    val reading: Float? = null,
    val fold: Float? = null,
)

/** With [Hold.fold], the corner folds up first, for this long, before the finger lifts it. */
private const val HOLD_FOLD_AFTER_MILLIS = 500L

/**
 * @param opening the book's cover opening over the first page, coming from the cover screen (feature/BookMotion), or
 *   null: the first page waits for it before its words and narration start.
 */
@Composable
fun ReaderRoute(
    storyId: String,
    restart: Boolean,
    onHome: () -> Unit,
    at: String? = null,
    opening: Opening? = null,
    viewModel: ReaderViewModel =
        koinViewModel(key = "$storyId/$restart/$at") { parametersOf(storyId, restart, at, opening != null) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The narration pauses while the app is in the background, and stops when the reader is left.
    LifecycleStartEffect(viewModel) {
        viewModel.onEvent(ReaderEvent.Shown)
        onStopOrDispose { viewModel.onEvent(ReaderEvent.Hidden) }
    }
    val lessMotion = remember { reduceMotion() }
    val agent = koinInject<AgentFlags>()
    val open by remember(opening) { derivedStateOf { opening?.done() ?: true } }
    // The open page, shrunk into the book on the cover screen under its cover while the camera closes in.
    Box(Modifier.fillMaxSize().graphicsLayer { opening?.apply(this) }) {
        ReaderScreen(
            state,
            viewModel::onEvent,
            onHome,
            viewModel::narrationMillis,
            lessMotion,
            agent.autoTurn,
            coverOpen = open,
            hold = Hold(agent.holdReading, agent.holdFold),
        )
        if (opening != null && !open) OpeningCover(opening)
    }
}

/**
 * The open book: the page in front, the next one beneath its folded corner, and how one turns into the other
 * (docs/page-turn.md).
 *
 * @param narrationMillis the reading clock of a page while its text is read aloud
 *   ([ReaderViewModel.narrationMillis]); a page keeps its own clock while it's null.
 * @param reduceMotion the device asks for less motion: pages cross-fade instead of turning, and a choice only glows.
 * @param autoTurn an agent asked the reader to turn its pages by itself ([AgentFlags.autoTurn]).
 * @param coverOpen false while the book's cover is still opening over the first page, which waits for it.
 * @param hold an agent holds the page still for a screenshot ([AgentFlags.holdReading], [AgentFlags.holdFold]).
 */
@Composable
fun ReaderScreen(
    state: ReaderUiState,
    onEvent: (ReaderEvent) -> Unit,
    onHome: () -> Unit,
    narrationMillis: (nodeId: String) -> Long? = { null },
    reduceMotion: Boolean = false,
    autoTurn: Boolean = false,
    coverOpen: Boolean = true,
    hold: Hold = Hold(),
) {
    Box(Modifier.fillMaxSize().background(TaleColors.Paper)) {
        val page = state.page
        if (page == null) {
            if (state.failed) {
                Column(
                    Modifier.align(Alignment.Center).padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Text(LocalStrings.current.storyCantOpen, style = Tale.type.heading)
                    PillButton(LocalStrings.current.backToShelf, onClick = onHome, icon = TaleIcons.Home)
                }
            }
            return@Box
        }
        val book = remember { Book() }
        book.arrive(state, reduceMotion)
        val send by rememberUpdatedState(onEvent)
        val scope = rememberCoroutineScope()
        val turn = remember { PageTurn(scope) }
        val sparkles = remember { Sparkles() }
        val where = remember { Where() }
        val magic = book.magic
        val fade = book.fade
        val rewind = book.rewind

        // A page's words and narration start once it's in front and lying flat, never beneath a turning page.
        val clock = rememberReadingClock(page, narrationMillis, running = !state.landing && magic == null, hold.reading)
        val read by remember(page.nodeId) { derivedStateOf { clock.value >= page.readMillis } }

        // Once a plain page is read, its corner folds up; it lies flat again on the next page.
        val cornerUp = page.plain && read && state.upcoming != null && magic == null && !state.landing
        LaunchedEffect(page.nodeId, cornerUp) {
            if (cornerUp) {
                turn.foldUp(page.nodeId, reduceMotion)
                // An agent's screenshot: once the corner is up on this sheet, a finger lifts it partway through a turn.
                hold.fold?.let { along ->
                    delay(HOLD_FOLD_AFTER_MILLIS)
                    turn.hold { TurnPath(turn.home, turn.width, turn.height).at(along) }
                }
            } else if (book.magic == null) {
                turn.lie()
            }
        }
        // A fork's cards and an ending's "The End" rise on the same page once its text is read.
        val opens = !page.plain && state.phase == Phase.TEXT && read && magic == null && !state.landing
        LaunchedEffect(page.nodeId, opens) {
            if (opens) {
                delay(if (page.endingKind != null) END_PAUSE_MILLIS else OPEN_PAUSE_MILLIS)
                send(ReaderEvent.Next)
            }
        }
        // "The End" rises with sparkles drifting down over the page.
        val theEnd = state.phase == Phase.END && !state.landing
        LaunchedEffect(page.nodeId, theEnd) {
            if (theEnd && !reduceMotion) sparkles.drift(Rect(0f, 0f, turn.width, turn.height * LANDING_AREA), THE_END_SPARKLES)
        }
        // Back during a choice's riffle or a rewind (the screen was made again, the device turned), or a rewind with
        // reduced motion: the new page lands at once. The first page lands once the book's cover has opened.
        LaunchedEffect(state.landing, magic, rewind, coverOpen) {
            if (state.landing && magic == null && rewind == null && coverOpen) send(ReaderEvent.Landed)
        }
        // Back from an ending to a fork read on the way: blank leaves come back over the ending from the left, one for
        // each page read in between, then the fork page itself, which is read again.
        LaunchedEffect(rewind) {
            val back = rewind ?: return@LaunchedEffect
            turn.lie()
            delay(REWIND_FROM_MILLIS)
            val leaves = REWIND_LEAF_MILLIS.takeLast(back.leaves)
            val dust = Trickle(DUST_PER_SECOND)
            for (i in 0..back.leaves) {
                val last = i == back.leaves
                // The sheet joins the stack in the same frame its fold starts, all folded away.
                back.back = i + 1
                turn.returnNow(
                    if (last) back.to else Sheet.Leaf(i + 1),
                    if (last) Ease::outCubic else Ease::inOutSine,
                    if (last) REWIND_PAGE_MILLIS else leaves[i],
                ) { fold, frameMillis ->
                    // Gold dust flies off the crease, the way the flap goes: back to the right.
                    fold.crease()?.let { (a, b) -> sparkles.dust(a, b, fold.n, dust.due(frameMillis)) }
                }
                turn.lie()
            }
            book.rewind = null
            send(ReaderEvent.Landed)
        }
        LaunchedEffect(fade) {
            if (fade == null) return@LaunchedEffect
            val start = withFrameMillis { it }
            while (fade.millis < FADE_IN_MILLIS) withFrameMillis { fade.millis = (it - start).toFloat() }
            if (book.fade === fade) book.fade = null
        }

        /** The corner was tapped or let go far enough: the page turns, and the one beneath is the page. */
        fun turnPage(flick: Boolean) {
            val next = state.upcoming ?: return
            if (reduceMotion) {
                turn.lie()
                send(ReaderEvent.Next)
                return
            }
            book.turningTo = next.nodeId
            turn.turn(page.nodeId, if (flick) Ease::outCubic else Ease::inOutSine) { send(ReaderEvent.Next) }
        }

        /** One tap on a card: it lights up, sparkles burst from it, and the book flips by itself to the new page. */
        fun pick(index: Int) {
            if (book.magic != null || state.phase != Phase.CHOICE) return
            val chosen = Magic(state.copy(readingChoice = null), index, riffles = !reduceMotion)
            book.magic = chosen
            turn.lie()
            send(ReaderEvent.TapChoice(index))
            scope.launch {
                if (!chosen.riffles) {
                    delay(GLOW_MILLIS.toLong())
                    book.fade = Fade(chosen.fork, chosen.index)
                    book.magic = null
                    send(ReaderEvent.Landed)
                    return@launch
                }
                where.cards[index]?.translate(-where.origin)?.let { card ->
                    sparkles.burst(card.center, BURST)
                    launch {
                        val edge = Trickle(EDGE_PER_SECOND)
                        val start = withFrameMillis { it }
                        var last = start
                        while (last - start < EDGE_MILLIS) {
                            val now = withFrameMillis { it }
                            sparkles.edge(card, edge.due((now - last).toFloat()))
                            last = now
                        }
                    }
                }
                delay(RIFFLE_FROM_MILLIS)
                val order = listOf<Any>(chosen.fork.key) + (1..LEAVES).map { Sheet.Leaf(it) }
                val dust = Trickle(DUST_PER_SECOND)
                RIFFLE_MILLIS.forEachIndexed { i, millis ->
                    turn.turnNow(order[i], Ease::inOutSine, millis) { fold, frameMillis ->
                        // Gold dust flies off the crease, the way the flap goes.
                        fold.crease()?.let { (a, b) -> sparkles.dust(a, b, -fold.n, dust.due(frameMillis)) }
                    }
                    chosen.turned = i + 1
                    turn.lie()
                }
                book.magic = null
                send(ReaderEvent.Landed)
                sparkles.drift(Rect(0f, 0f, turn.width, turn.height * LANDING_AREA), LANDING_SPARKLES)
            }
        }

        /** A "?" badge tapped: sparkles burst from it, and the book flips back to the fork that can lead there. */
        fun find(endingId: String) {
            if (book.rewind != null || book.magic != null || state.phase != Phase.END || state.landing) return
            if (!reduceMotion) where.badges[endingId]?.translate(-where.origin)?.let { sparkles.burst(it.center, BADGE_BURST) }
            send(ReaderEvent.FindEnding(endingId))
        }

        /** An ending's badge has turned from "?" into its picture: sparkles burst from it. */
        fun sparkle(badge: Rect) {
            if (!reduceMotion) sparkles.burst(badge.translate(-where.origin).center, BADGE_BURST)
        }

        if (autoTurn) {
            KeepScreenOn()
            var picks by remember { mutableIntStateOf(0) }
            LaunchedEffect(page.nodeId, cornerUp, state.phase, magic, state.landing, state.closing) {
                delay(AUTO_TURN_MILLIS)
                when {
                    cornerUp && !turn.turning -> {
                        turnPage(flick = false)
                    }

                    state.phase == Phase.CHOICE && magic == null && !state.landing -> {
                        pick(page.choices.indexOfFirst { it.toward }.takeIf { it >= 0 } ?: (picks++ % 2))
                    }

                    state.phase == Phase.END && state.closing == Closing.DONE && !state.landing -> {
                        val left = state.endings.firstOrNull { !it.found }
                        if (left != null) find(left.id) else send(ReaderEvent.TryAnotherPath)
                    }
                }
            }
            // How smooth it was: frames missed while a page turns or the book flips, and the rest of the time.
            val turning by rememberUpdatedState(turn.turning || magic != null || rewind != null)
            LaunchedEffect(Unit) { countFrames { turning } }
        }

        val sheets = sheets(state, magic, fade, rewind)
        BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { where.origin = it.positionInRoot() }) {
            val tablet = minOf(maxWidth, maxHeight) >= 600.dp
            val density = LocalDensity.current
            val crease = if (tablet) CREASE_TABLET else CREASE_PHONE
            turn.width = constraints.maxWidth.toFloat()
            turn.height = constraints.maxHeight.toFloat()
            turn.crease = with(density) { Offset(crease.first.toPx(), crease.second.toPx()) }
            val layout = PageLayout(wide = maxWidth > maxHeight, tablet = tablet, width = maxWidth, height = maxHeight)
            PageStack(
                sheets,
                keyOf = { it.key },
                turn = turn,
                frontAlpha = { fade?.inAlpha ?: 1f },
                underAlpha = { fade?.outAlpha ?: 1f },
                accessible = { it is Sheet.Story && it.role == Shown.LIVE },
                modifier = Modifier.fillMaxSize(),
            ) { sheet ->
                when (sheet) {
                    is Sheet.Leaf -> {
                        Leaf()
                    }

                    is Sheet.Story -> {
                        PageContent(
                            sheet.ui,
                            clock =
                                when (sheet.role) {
                                    Shown.LIVE -> clock
                                    Shown.NEXT -> NotYet
                                    Shown.HELD -> AllRead
                                },
                            layout = layout,
                            // Not beneath the folded corner, nor while the book flips by itself.
                            picture = sheet.role == Shown.HELD || (sheet.role == Shown.LIVE && magic == null && rewind == null),
                            onEvent = onEvent,
                            onHome = onHome,
                            chosen = if (sheet.role == Shown.HELD) magic?.chosenOn(sheet) ?: fade?.chosenOn(sheet) else null,
                            onPick = ::pick,
                            onFind = ::find,
                            onSparkle = ::sparkle,
                            reduceMotion = reduceMotion,
                            where = where,
                        )
                    }
                }
            }
            SparkleLayer(sparkles, Modifier.fillMaxSize())
            if (cornerUp && !turn.turning) {
                FoldedCorner(
                    turn,
                    side = if (tablet) CORNER_TABLET else CORNER_PHONE,
                    label = LocalStrings.current.nextPage,
                    reduceMotion = reduceMotion,
                    onTurn = ::turnPage,
                    modifier = Modifier.align(Alignment.BottomEnd),
                )
            }
            // While a page turns, nothing takes a touch but the home button.
            if (turn.turning || magic != null || rewind != null) {
                Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } })
            }
            HomeButton(onClick = onHome, quiet = true, modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(14.dp))
        }
    }
}
