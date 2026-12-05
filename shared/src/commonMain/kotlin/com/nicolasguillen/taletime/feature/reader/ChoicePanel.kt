package com.nicolasguillen.taletime.feature.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nicolasguillen.taletime.designsystem.ImageKind
import com.nicolasguillen.taletime.designsystem.StoryImage
import com.nicolasguillen.taletime.designsystem.Tale
import com.nicolasguillen.taletime.designsystem.TaleColors
import com.nicolasguillen.taletime.designsystem.TaleIcons
import com.nicolasguillen.taletime.designsystem.squish
import com.nicolasguillen.taletime.i18n.LocalStrings
import kotlin.math.pow

/**
 * The arrow on the card that shows the way: its size, how far into the card's edge its box reaches (the arrow's tip
 * stops just short of it), and how far it nudges toward the card, there and back every [WAY_NUDGE_MILLIS].
 */
private val WAY_ARROW = 64.dp
private val WAY_ARROW_IN = 7.dp
private val WAY_NUDGE = 6.dp
private const val WAY_NUDGE_MILLIS = 650

/** Above side-by-side cards, this much more room than the gap under the question, for the arrow. */
private val WAY_ROOM = 12.dp

/** The picked card lights up this long, its glow drawn as this many rings; the rest steps back this long. */
internal const val GLOW_MILLIS = 550
private const val GLOW_RINGS = 8
private const val STEP_BACK_MILLIS = 350

/**
 * A fork's question and its two cards.
 *
 * @param readingChoice the card whose label the narrator is reading: it lifts a little.
 * @param chosen the card picked: it lights up, and the other card and the question step back.
 */
@Composable
internal fun ChoicePanel(
    page: ReaderPage,
    textScale: Float,
    tablet: Boolean,
    readingChoice: Int?,
    chosen: Int?,
    onPick: (Int) -> Unit,
    reduceMotion: Boolean,
    where: Where,
) {
    val base = if (tablet) 26f else 22f
    val biggest = if (tablet) 300.dp else 220.dp
    val back by animateFloatAsState(if (chosen != null) 1f else 0f, tween(STEP_BACK_MILLIS), label = "back")
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            // Side by side under a wide picture; one above the other in a tall, narrow column beside it.
            val stacked = maxHeight > maxWidth * 1.4f
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            ) {
                Text(
                    page.question.orEmpty(),
                    style = Tale.type.heading.copy(fontSize = (base * textScale).sp),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.stepBack(back),
                )
                // Room for the arrow above the card that shows the way.
                if (!stacked && page.choices.any { it.toward }) Spacer(Modifier.height(WAY_ROOM))
                // The cards share the room left under the question, each as big as it allows.
                val cards: @Composable (Modifier) -> Unit = { weight ->
                    page.choices.forEachIndexed { i, choice ->
                        ChoiceCard(
                            choice,
                            i,
                            biggest,
                            read = readingChoice == i,
                            picked = chosen == i,
                            way = if (stacked) WayFrom.SIDE else WayFrom.ABOVE,
                            reduceMotion = reduceMotion,
                            modifier = weight.stepBack(if (chosen != null && chosen != i) back else 0f),
                            onPlaced = { where.cards[i] = it },
                        ) { onPick(i) }
                    }
                }
                if (stacked) {
                    cards(Modifier.weight(1f, fill = false))
                } else {
                    Row(Modifier.weight(1f, fill = false), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        cards(Modifier.weight(1f, fill = false))
                    }
                }
            }
        }
    }
}

/** Fades out and shrinks to 90% as [back] goes from 0 to 1: what wasn't picked steps back. */
private fun Modifier.stepBack(back: Float): Modifier =
    graphicsLayer {
        alpha = 1f - back
        scaleX = 1f - 0.1f * back
        scaleY = 1f - 0.1f * back
    }

/**
 * A choice card: one tap picks it and the story goes that way. It lifts a little while its label is [read] aloud.
 * Once [picked], it lights up with a gold glow (docs/page-turn.md §4). [onPlaced] gets its picture's bounds on screen.
 * When it shows the way to the ending a "?" asked for ([Choice.toward]), a gold arrow points at it from [way].
 */
@Composable
private fun ChoiceCard(
    choice: Choice,
    index: Int,
    biggest: Dp,
    read: Boolean,
    picked: Boolean,
    way: WayFrom,
    reduceMotion: Boolean,
    modifier: Modifier,
    onPlaced: (Rect) -> Unit,
    onTap: () -> Unit,
) {
    val corner = 22.dp
    val shape = RoundedCornerShape(corner)
    val interaction = remember { MutableInteractionSource() }
    val lift by animateFloatAsState(if (read) 1.06f else 1f, tween(250), label = "lift")
    val glow = remember { Animatable(0f) }
    LaunchedEffect(picked) { if (picked) glow.animateTo(1f, tween(GLOW_MILLIS, easing = LinearEasing)) }
    Column(
        modifier
            .graphicsLayer {
                // It grows to 114%, then settles at 110%.
                val scale = if (glow.value > 0f) rise(glow.value, 1f, 1.14f, 1.1f) else lift
                scaleX = scale
                scaleY = scale
            }.squish(interaction)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onTap)
            .testTag("choice-$index"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .weight(1f, fill = false)
                .sizeIn(maxWidth = biggest, maxHeight = biggest)
                .aspectRatio(1f, matchHeightConstraintsFirst = true),
        ) {
            CardPicture(choice, corner, shape, glow, onPlaced)
            if (choice.toward) {
                val at =
                    when (way) {
                        WayFrom.ABOVE -> Modifier.align(Alignment.TopCenter).offset(y = -(WAY_ARROW - WAY_ARROW_IN))
                        WayFrom.SIDE -> Modifier.align(Alignment.CenterStart).offset(x = -(WAY_ARROW - WAY_ARROW_IN))
                    }
                WayArrow(way, reduceMotion, at)
            }
        }
        Text(choice.label, style = Tale.type.label, textAlign = TextAlign.Center)
    }
}

/** A card's picture, with its gold border, and its glow once picked ([glow] from 0 to 1). */
@Composable
private fun CardPicture(
    choice: Choice,
    corner: Dp,
    shape: RoundedCornerShape,
    glow: Animatable<Float, *>,
    onPlaced: (Rect) -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { onPlaced(it.boundsInRoot()) }
            .drawBehind {
                val g = glow.value
                if (g <= 0f) return@drawBehind
                val radius = corner.toPx()
                // A soft gold glow, 40 dp at 80% settling to 30 dp at 65%: the card's shape ever bigger and fainter
                // behind it (filled, which draws on the GPU everywhere; wide strokes don't on every device)…
                val reach = rise(g, 0f, 40.dp.toPx(), 30.dp.toPx())
                val strength = rise(g, 0f, 0.8f, 0.65f)
                val each = 1f - (1f - strength / 2f).pow(1f / GLOW_RINGS)
                for (i in GLOW_RINGS downTo 1) behind(reach * i / GLOW_RINGS, radius, TaleColors.LanternGold, each)
                // …and a gold ring around the card, 6 dp at 60% settling to 4 dp at 50%.
                behind(rise(g, 0f, 6.dp.toPx(), 4.dp.toPx()), radius, TaleColors.LanternGold, rise(g, 0f, 0.6f, 0.5f))
            }.shadow(4.dp, shape)
            .clip(shape)
            .border(4.dp, TaleColors.LanternGold, shape),
    ) {
        StoryImage(choice.image, ImageKind.CARD, contentDescription = null, modifier = Modifier.fillMaxSize())
    }
}

/** Where the arrow on the card that shows the way is: above it, pointing down at it, or beside it, pointing at it. */
private enum class WayFrom { ABOVE, SIDE }

/**
 * A gold arrow pointing at the card that shows the way to the ending a "?" badge asked for, nudging toward it, unless
 * the device asks for less motion. A soft dark shadow under it keeps it clear on the paper and on any picture.
 */
@Composable
private fun WayArrow(
    from: WayFrom,
    reduceMotion: Boolean,
    modifier: Modifier,
) {
    val label = LocalStrings.current.wayToEnding
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // TaleIcons.Next points right: turned down from above, or toward the card from the side it's on.
    val degrees =
        when (from) {
            WayFrom.ABOVE -> 90f
            WayFrom.SIDE -> if (rtl) 180f else 0f
        }
    val nudge by rememberInfiniteTransition(label = "way")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(WAY_NUDGE_MILLIS), RepeatMode.Reverse), label = "nudge")
    Box(
        modifier
            .size(WAY_ARROW)
            .graphicsLayer {
                val toward = if (reduceMotion) 0f else Ease.inOutSine(nudge) * WAY_NUDGE.toPx()
                when (from) {
                    WayFrom.ABOVE -> translationY = toward
                    WayFrom.SIDE -> translationX = if (rtl) -toward else toward
                }
            }.clearAndSetSemantics { contentDescription = label },
    ) {
        val turned = Modifier.fillMaxSize().graphicsLayer { rotationZ = degrees }
        Icon(TaleIcons.Next, null, tint = TaleColors.FoldShadow.copy(alpha = 0.4f), modifier = Modifier.offset(y = 2.dp).then(turned))
        Icon(TaleIcons.Next, null, tint = TaleColors.LanternGold, modifier = turned)
    }
}

/** The card's rounded shape, [out] bigger all round, filled behind it: the card covers all but a band [out] wide. */
private fun DrawScope.behind(
    out: Float,
    radius: Float,
    color: Color,
    alpha: Float,
) = drawRoundRect(
    color,
    topLeft = Offset(-out, -out),
    size = Size(size.width + 2f * out, size.height + 2f * out),
    cornerRadius = CornerRadius(radius + out),
    alpha = alpha,
)

/** A value that rises from [from] to [peak] in the first 45% of [t] (0 to 1), then settles to [rest]. */
private fun rise(
    t: Float,
    from: Float,
    peak: Float,
    rest: Float,
): Float =
    if (t < 0.45f) {
        from + (peak - from) * Ease.outCubic(t / 0.45f)
    } else {
        peak + (rest - peak) * Ease.inOutSine((t - 0.45f) / 0.55f)
    }
