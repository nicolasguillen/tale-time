package com.nicolasguillen.taletime.feature.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nicolasguillen.taletime.designsystem.EndingBadge
import com.nicolasguillen.taletime.designsystem.PillButton
import com.nicolasguillen.taletime.designsystem.Tale
import com.nicolasguillen.taletime.designsystem.TaleColors
import com.nicolasguillen.taletime.designsystem.TaleIcons
import com.nicolasguillen.taletime.designsystem.squish
import com.nicolasguillen.taletime.i18n.LocalStrings
import com.nicolasguillen.taletime.i18n.Strings
import kotlinx.coroutines.delay

/**
 * The endings' badges, all one size: the gap between two, and the smallest one (still a comfortable touch target).
 * The "?" ones are the buttons a child looks for at the end, so they're as big as a row allows, up to [BADGE_PHONE] on
 * a phone and [BADGE_TABLET] on a tablet.
 */
private val BADGE_GAP = 10.dp
private val SMALLEST_BADGE = 44.dp
private val BADGE_PHONE = 76.dp
private val BADGE_TABLET = 100.dp

/** An ending's closing shorter than this (beside the picture, on a phone in landscape) sits closer together. */
private val COMPACT_END_HEIGHT = 480.dp

/** A part of an ending's closing fades and rises in this long. */
private const val APPEAR_MILLIS = 500

/** Once the badges are in, the new ending's badge turns from "?" into its picture this long after. */
private const val BADGE_TURN_MILLIS = 450L

/** A "?" badge wiggles through these angles, a step every [WIGGLE_STEP_MILLIS], then rests [WIGGLE_REST_MILLIS]. */
private val WIGGLE = listOf(-12f, 10f, -7f, 4f, 0f)
private const val WIGGLE_STEP_MILLIS = 110
private const val WIGGLE_REST_MILLIS = 2_600L

/**
 * An ending's closing, as far as it's come ([Closing]): "The End", every ending's badge (a "?" for the ones not found
 * yet, which wiggle once the narrator says to tap one, and take the book back toward them). Only once every ending is
 * found, when there's no "?" left to tap, a button back to the shelf; until then the "?" badges are the only buttons,
 * and the reader's home button in the corner is the way out. A part not come yet keeps its room, so nothing jumps,
 * but can't be seen or touched.
 */
@Composable
internal fun EndPanel(
    state: ReaderUiState,
    onHome: () -> Unit,
    onFind: (String) -> Unit,
    onSparkle: (Rect) -> Unit,
    reduceMotion: Boolean,
    tablet: Boolean,
    where: Where,
) {
    if (state.page == null) return
    val strings = LocalStrings.current
    val closing = state.closing
    // Where there's little height (beside the picture on a phone in landscape, under it on a tablet), everything sits
    // closer.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight < COMPACT_END_HEIGHT
        EndColumn(compact) {
            EndContent(state, strings, closing, onHome, onFind, onSparkle, reduceMotion, tablet, where)
        }
    }
}

@Composable
private fun EndColumn(
    compact: Boolean,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = if (compact) 10.dp else 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 14.dp, Alignment.CenterVertically),
    ) { content() }
}

@Composable
private fun EndContent(
    state: ReaderUiState,
    strings: Strings,
    closing: Closing,
    onHome: () -> Unit,
    onFind: (String) -> Unit,
    onSparkle: (Rect) -> Unit,
    reduceMotion: Boolean,
    tablet: Boolean,
    where: Where,
) {
    Text(strings.theEnd, style = Tale.type.title)
    Column(
        Modifier.appear(closing >= Closing.BADGES, reduceMotion),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        EndingBadges(state, closing >= Closing.BADGES, closing >= Closing.OUTRO, reduceMotion, tablet, onFind, onSparkle, where)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(TaleIcons.Star, contentDescription = null, tint = TaleColors.LanternGold, modifier = Modifier.size(26.dp))
            Text(strings.endingsFound(state.endingsFound, state.endingsTotal), style = Tale.type.label)
        }
    }
    if (state.endings.all { it.found }) {
        PillButton(
            strings.backToShelf,
            onClick = onHome,
            modifier = Modifier.appear(closing >= Closing.DONE, reduceMotion),
            icon = TaleIcons.Home,
            large = true,
        )
    }
}

/**
 * Fades and rises in once [shown]. Until then it keeps its room but can't be seen, touched or heard by a screen
 * reader.
 */
@Composable
private fun Modifier.appear(
    shown: Boolean,
    reduceMotion: Boolean,
): Modifier {
    val t by animateFloatAsState(if (shown) 1f else 0f, tween(if (shown) APPEAR_MILLIS else 0), label = "appear")
    val hidden =
        if (shown) {
            Modifier
        } else {
            Modifier.clearAndSetSemantics {}.pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }
        }
    return graphicsLayer {
        alpha = t
        translationY = if (reduceMotion) 0f else (1f - t) * 14.dp.toPx()
    }.then(hidden)
}

/**
 * Every ending's badge, in reading order, all one size: this one with a glow, the ones found with their pictures, the
 * others a "?". Once [shown], this one turns from "?" into its picture if it's new, with a burst of sparkles. Once the
 * narrator says to tap a question mark ([wiggle]), the "?" ones wiggle now and then; a tap takes the book back toward
 * that ending.
 */
@Composable
private fun EndingBadges(
    state: ReaderUiState,
    shown: Boolean,
    wiggle: Boolean,
    reduceMotion: Boolean,
    tablet: Boolean,
    onFind: (String) -> Unit,
    onSparkle: (Rect) -> Unit,
    where: Where,
) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    // All one size, as big as one row allows, up to a size: only when even the smallest don't fit, two rows.
    val count = state.endings.size.coerceAtLeast(1)
    val room = (maxWidth - BADGE_GAP * (count - 1)) / count
    val size = room.coerceIn(SMALLEST_BADGE, if (tablet) BADGE_TABLET else BADGE_PHONE)
    val current = state.page?.nodeId
    var mystery = 0
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BADGE_GAP, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(BADGE_GAP),
    ) {
        for (spot in state.endings) {
            Box(Modifier.height(size), contentAlignment = Alignment.Center) {
                when {
                    spot.id == current -> {
                        ThisEnding(spot, state.newEnding, shown, size, onSparkle)
                    }

                    spot.found -> {
                        EndingBadge(
                            spot.image,
                            found = true,
                            size = size,
                            modifier =
                                Modifier.clearAndSetSemantics {
                                    contentDescription =
                                        spot.title
                                },
                        )
                    }

                    else -> {
                        MysteryBadge(spot, mystery++, wiggle && !reduceMotion, size, onFind, where)
                    }
                }
            }
        }
    }
}

/**
 * The badge of the ending just read, with a soft gold glow. A [new] one shows a "?" until it's [shown], then turns
 * into its picture with a pop and a burst of sparkles ([onSparkle] gets where it is). A screen reader still hears
 * that it's new.
 */
@Composable
private fun ThisEnding(
    spot: EndingSpot,
    new: Boolean,
    shown: Boolean,
    size: Dp,
    onSparkle: (Rect) -> Unit,
) {
    var turned by rememberSaveable(spot.id) { mutableStateOf(!new) }
    var bounds by remember { mutableStateOf<Rect?>(null) }
    val pop = remember { Animatable(1f) }
    LaunchedEffect(shown) {
        if (!shown || turned) return@LaunchedEffect
        delay(BADGE_TURN_MILLIS)
        turned = true
        bounds?.let(onSparkle)
        pop.animateTo(1.22f, tween(160))
        pop.animateTo(1f, tween(280))
    }
    val newEnding = LocalStrings.current.newEnding
    Box(
        Modifier
            .graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            }.drawBehind {
                // A soft gold glow: the badge's circle, bigger and fainter, filled a few times.
                for (i in 4 downTo 1) {
                    drawCircle(TaleColors.LanternGold, radius = size.toPx() / 2f + i * 3.dp.toPx(), alpha = 0.09f)
                }
            }.size(size)
            .onGloballyPositioned { bounds = it.boundsInRoot() }
            .clearAndSetSemantics { contentDescription = if (new) "${spot.title}, $newEnding" else spot.title },
    ) {
        EndingBadge(spot.image, found = turned, size = size, mystery = true)
    }
}

/**
 * The badge of an ending not found yet: a "?" that takes the book back toward it. While [wiggle], it wiggles now and
 * then, each one a little after the one before ([order]).
 */
@Composable
private fun MysteryBadge(
    spot: EndingSpot,
    order: Int,
    wiggle: Boolean,
    size: Dp,
    onFind: (String) -> Unit,
    where: Where,
) {
    val label = LocalStrings.current.findEnding
    val interaction = remember { MutableInteractionSource() }
    val tilt = remember { Animatable(0f) }
    LaunchedEffect(wiggle) {
        if (!wiggle) {
            tilt.snapTo(0f)
            return@LaunchedEffect
        }
        delay(order * WIGGLE_STEP_MILLIS * 2L)
        while (true) {
            for (angle in WIGGLE) tilt.animateTo(angle, tween(WIGGLE_STEP_MILLIS))
            delay(WIGGLE_REST_MILLIS)
        }
    }
    EndingBadge(
        imageUri = null,
        found = false,
        size = size,
        mystery = true,
        modifier =
            Modifier
                .onGloballyPositioned { where.badges[spot.id] = it.boundsInRoot() }
                .graphicsLayer { rotationZ = tilt.value }
                .squish(interaction)
                .clickable(interactionSource = interaction, indication = null, role = Role.Button) { onFind(spot.id) }
                .clearAndSetSemantics {
                    contentDescription = label
                    role = Role.Button
                    onClick {
                        onFind(spot.id)
                        true
                    }
                }.testTag("ending-${spot.id}"),
    )
}
