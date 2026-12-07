package com.nicolasguillen.taletime.feature.shelf

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nicolasguillen.taletime.designsystem.ImageKind
import com.nicolasguillen.taletime.designsystem.StoryImage
import com.nicolasguillen.taletime.designsystem.Tale
import com.nicolasguillen.taletime.designsystem.TaleColors
import com.nicolasguillen.taletime.designsystem.TaleIcons
import com.nicolasguillen.taletime.domain.Book
import com.nicolasguillen.taletime.domain.Download
import com.nicolasguillen.taletime.i18n.LocalLanguage
import com.nicolasguillen.taletime.i18n.LocalStrings

/** A book's spine, beside its cover, as a share of the cover's width. */
internal const val SPINE = 0.07f

/** A book's width to its height: its cover and its spine. */
val BOOK_ASPECT = ImageKind.COVER.aspect * (1 + SPINE)

/**
 * A book: a hardcover with its spine on the left, beside the cover so the cover's picture stays whole, and, [withTitle],
 * its title drawn over the calm bottom quarter of the cover (covers have no text in them). Without it the title is only
 * the book's label for a screen reader. A badge in its corner shows a lock while the book needs a subscription the
 * family doesn't have, and a ring that fills while it downloads. The title grows with the cover, so it reads as the
 * book's title on the big cover. Without [crossfade] its picture shows at once (StoryImage).
 *
 * Its round corners are a clip. On iOS Skia cuts it on the CPU, a mask made each frame the book moves, and that's the
 * cheaper way: drawing the book aside (an offscreen layer) and wiping its corners costs the GPU two more passes over
 * the screen each frame, and on an iPad 7 the GPU is what runs out while the camera moves (2026-12-07).
 */
@Composable
fun BookCover(
    book: Book,
    modifier: Modifier = Modifier,
    withTitle: Boolean = true,
    crossfade: Boolean = true,
) {
    Row(modifier.aspectRatio(BOOK_ASPECT).shadow(6.dp, BookShape)) {
        Spine(Modifier.weight(SPINE).fillMaxHeight())
        Cover(book, withTitle, crossfade, Modifier.weight(1f).fillMaxHeight())
    }
}

/** The book's outline: the spine's round corners and the cover's. Its shadow takes it, and cuts the book to it. */
private val BookShape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 10.dp, bottomEnd = 10.dp)

/**
 * The spine: the same night-blue cloth on every book, like one collection, shaded round, with gilt bands near its ends
 * and the hinge's groove where it meets the cover.
 */
@Composable
private fun Spine(modifier: Modifier) {
    Box(modifier.background(TaleColors.NightBlue)) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    0f to TaleColors.SpineShade,
                    0.45f to TaleColors.SpineSheen,
                    1f to TaleColors.SpineShade,
                ),
            ),
        )
        for (band in listOf(Alignment.TopCenter, Alignment.BottomCenter)) {
            Box(
                Modifier
                    .align(band)
                    .padding(vertical = 14.dp)
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(TaleColors.LanternGold),
            )
        }
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(1.5.dp)
                .background(TaleColors.SpineGroove),
        )
    }
}

@Composable
private fun Cover(
    book: Book,
    withTitle: Boolean,
    crossfade: Boolean,
    modifier: Modifier,
) {
    val strings = LocalStrings.current
    val title = book.title(LocalLanguage.current.code)
    BoxWithConstraints(if (withTitle) modifier else modifier.semantics { contentDescription = title }) {
        val titleSize = (maxWidth.value * 0.075f).coerceIn(19f, 34f).sp
        val badge = (maxWidth.value * 0.2f).coerceIn(44f, 64f).dp
        StoryImage(book.cover, ImageKind.COVER, contentDescription = null, modifier = Modifier.fillMaxSize(), crossfade = crossfade)
        if (withTitle) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(TaleColors.Cream.copy(alpha = 0.92f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    title,
                    style = Tale.type.label.copy(fontSize = titleSize),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        val download = book.download
        val corner =
            Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .size(badge)
                .clip(CircleShape)
        when {
            !book.open -> {
                Badge(corner, TaleColors.NightBlue) {
                    Icon(
                        TaleIcons.Lock,
                        contentDescription = strings.locked,
                        tint = TaleColors.Cream,
                        modifier =
                            Modifier.size(badge * 0.55f),
                    )
                }
            }

            download is Download.Running -> {
                Badge(corner.semantics { contentDescription = strings.downloading }, TaleColors.Cream) {
                    CircularProgressIndicator(
                        progress = { download.fraction },
                        color = TaleColors.NightBlue,
                        trackColor = TaleColors.Line,
                        strokeWidth = 5.dp,
                        modifier = Modifier.fillMaxSize().padding(6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Badge(
    modifier: Modifier,
    color: Color,
    content: @Composable () -> Unit,
) {
    Box(modifier.background(color), contentAlignment = Alignment.Center) { content() }
}
