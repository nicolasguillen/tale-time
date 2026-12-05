package com.nicolasguillen.taletime.feature.reader

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.nicolasguillen.taletime.designsystem.ImageKind
import com.nicolasguillen.taletime.designsystem.StoryImage
import com.nicolasguillen.taletime.designsystem.TaleColors
import kotlinx.coroutines.launch

/**
 * The narrowest a page picture is ever shown, as width / height: its 4:3 cropped to the middle 80% of its width,
 * where the house style keeps the main action (content/style/style.json, "composition").
 */
private const val NARROWEST_PICTURE = 4f / 3f * 0.8f

/**
 * Beside the text, the picture may be cropped a little further, to 70% of its width, so it fills the screen's height
 * on every tablet in landscape (74% on a 13-inch iPad), edge to edge, instead of leaving paper above and below it.
 */
private const val NARROWEST_BESIDE = 4f / 3f * 0.7f

/** How far the picture's inner edge melts into the paper, so the picture and the text read as one page. */
private val MELT = 36.dp

/** The least room the text and the folded corner keep under the picture on a tall screen. */
private val TEXT_ROOM_TALL = 240.dp

/**
 * A page's picture comes in once the page is in front and lying flat, never beneath a turning page, which would have to
 * draw it on every frame of the turn: it fades in over this long once it's loaded.
 */
private const val PICTURE_FADE_MILLIS = 500

/** What fits on the screen: the picture beside the text when it's [wide], above it when it's tall. */
internal class PageLayout(
    val wide: Boolean,
    val tablet: Boolean,
    val width: Dp,
    val height: Dp,
)

/**
 * One story page across the whole screen, the picture and the text together, so they turn as one sheet of paper.
 *
 * @param picture its picture shows: it's in front and lying flat, or held as it was. Until then the picture's place is
 *   bare, and the picture fades in once it's loaded.
 * @param chosen the card picked on this fork, glowing while the book flips to its page; the rest steps back.
 */
@Composable
internal fun PageContent(
    ui: ReaderUiState,
    clock: State<Long>,
    layout: PageLayout,
    picture: Boolean,
    onEvent: (ReaderEvent) -> Unit,
    onHome: () -> Unit,
    chosen: Int?,
    onPick: (Int) -> Unit,
    onFind: (String) -> Unit,
    onSparkle: (Rect) -> Unit,
    reduceMotion: Boolean,
    where: Where,
) {
    val shown = ui.page ?: return
    // The picture runs to the screen's edges, under the system bars, and melts into the paper where the text is.
    Box(Modifier.fillMaxSize().background(TaleColors.Paper)) {
        if (layout.wide) {
            // The picture fills the height on the left, edge to edge, the text sits beside it.
            val pictureWidth = minOf(layout.width - if (layout.tablet) 360.dp else 300.dp, layout.height * ImageKind.PAGE.aspect)
            val pictureHeight = minOf(layout.height, pictureWidth / NARROWEST_BESIDE)
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.width(pictureWidth).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Picture(shown, picture, meltsDown = false, Modifier.fillMaxWidth().height(pictureHeight))
                }
                Panel(
                    ui,
                    clock,
                    onEvent,
                    onHome,
                    layout.tablet,
                    chosen,
                    onPick,
                    onFind,
                    onSparkle,
                    reduceMotion,
                    where,
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Vertical)),
                )
            }
        } else {
            // The picture across the top, from the very top, as tall as its main action allows; the text below it.
            val pictureHeight = minOf(layout.width / NARROWEST_PICTURE, layout.height - TEXT_ROOM_TALL)
            Column(Modifier.fillMaxSize()) {
                Picture(shown, picture, meltsDown = true, Modifier.fillMaxWidth().height(pictureHeight))
                Panel(
                    ui,
                    clock,
                    onEvent,
                    onHome,
                    layout.tablet,
                    chosen,
                    onPick,
                    onFind,
                    onSparkle,
                    reduceMotion,
                    where,
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
                )
            }
        }
    }
}

@Composable
private fun Panel(
    state: ReaderUiState,
    clock: State<Long>,
    onEvent: (ReaderEvent) -> Unit,
    onHome: () -> Unit,
    tablet: Boolean,
    chosen: Int?,
    onPick: (Int) -> Unit,
    onFind: (String) -> Unit,
    onSparkle: (Rect) -> Unit,
    reduceMotion: Boolean,
    where: Where,
    modifier: Modifier,
) {
    val page = state.page ?: return
    // A fork's cards and an ending's "The End" rise on the same page once its text is read.
    AnimatedContent(
        targetState = state.phase,
        transitionSpec = { (fadeIn(tween(350)) + slideInVertically(tween(350)) { it / 6 }) togetherWith fadeOut(tween(200)) },
        label = "phase",
        modifier = modifier,
    ) { phase ->
        when (phase) {
            Phase.TEXT -> TextPanel(page, clock, state.textScale, tablet)
            Phase.CHOICE -> ChoicePanel(page, state.textScale, tablet, state.readingChoice, chosen, onPick, reduceMotion, where)
            Phase.END -> EndPanel(state, onHome, onFind, onSparkle, reduceMotion, tablet, where)
        }
    }
}

/**
 * The page's illustration, cropped to fill its box, with a slow zoom so it feels alive (docs/archive/plan-v1.md §3.2). The zoom stays
 * inside the box, and the edge toward the text melts into the paper: the bottom one when [meltsDown], else the end one.
 * Until it's [shown] the box is bare: nothing is loaded, drawn or zoomed. Then it fades in once it's loaded.
 */
@Composable
private fun Picture(
    page: ReaderPage,
    shown: Boolean,
    meltsDown: Boolean,
    modifier: Modifier,
) {
    Box(
        modifier
            .clipToBounds()
            .background(TaleColors.PictureMat)
            .drawWithContent {
                drawContent()
                val melt = MELT.toPx()
                val stops = arrayOf(0f to Color.Transparent, 0.55f to TaleColors.Paper.copy(alpha = 0.7f), 1f to TaleColors.Paper)
                val brush =
                    when {
                        meltsDown -> {
                            Brush.verticalGradient(*stops, startY = size.height - melt, endY = size.height)
                        }

                        layoutDirection == LayoutDirection.Ltr -> {
                            Brush.horizontalGradient(
                                *stops,
                                startX = size.width - melt,
                                endX = size.width,
                            )
                        }

                        else -> {
                            Brush.horizontalGradient(*stops, startX = melt, endX = 0f)
                        }
                    }
                drawRect(brush)
            },
    ) {
        if (shown) {
            val drift = rememberInfiniteTransition(label = "drift")
            val zoom by drift.animateFloat(
                initialValue = 1f,
                targetValue = 1.06f,
                animationSpec = infiniteRepeatable(tween(18_000), RepeatMode.Reverse),
                label = "zoom",
            )
            val appear = remember { Animatable(0f) }
            val scope = rememberCoroutineScope()
            StoryImage(
                page.image,
                ImageKind.PAGE,
                contentDescription = null,
                modifier =
                    Modifier.fillMaxSize().graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        // An offscreen layer only while it fades. Not ModulateAlpha: on iOS that bakes the alpha into
                        // the recording, so the picture would stay as faint as on its first frame.
                        alpha = appear.value
                    },
                onLoaded = { scope.launch { appear.animateTo(1f, tween(PICTURE_FADE_MILLIS, easing = LinearEasing)) } },
            )
        }
    }
}
