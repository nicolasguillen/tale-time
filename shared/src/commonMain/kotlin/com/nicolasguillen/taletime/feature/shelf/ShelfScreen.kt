package com.nicolasguillen.taletime.feature.shelf

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nicolasguillen.taletime.designsystem.ImageKind
import com.nicolasguillen.taletime.designsystem.RoundButton
import com.nicolasguillen.taletime.designsystem.StoryImage
import com.nicolasguillen.taletime.designsystem.Tale
import com.nicolasguillen.taletime.designsystem.TaleColors
import com.nicolasguillen.taletime.designsystem.TaleIcons
import com.nicolasguillen.taletime.designsystem.squish
import com.nicolasguillen.taletime.domain.Book
import com.nicolasguillen.taletime.domain.Download
import com.nicolasguillen.taletime.feature.ShelfCamera
import com.nicolasguillen.taletime.feature.parents.ParentalGate
import com.nicolasguillen.taletime.i18n.LocalLanguage
import com.nicolasguillen.taletime.i18n.LocalStrings
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.roundToInt

/**
 * @param onOpenBook an open book was tapped, standing where it is in the window (null if that isn't known).
 * @param camera the camera on its way to a book's cover, or back (feature/BookMotion), or null.
 */
@Composable
fun ShelfRoute(
    onOpenBook: (Book, Rect?) -> Unit,
    onOpenParents: () -> Unit,
    camera: ShelfCamera?,
    viewModel: ShelfViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ShelfScreen(state, viewModel::onEvent, onOpenBook, onOpenParents, camera)
}

/** What the parental gate stands in front of. */
private sealed interface Gate {
    data object Parents : Gate

    /** A locked book: RevenueCat's paywall, once it's answered. */
    data class Unlock(
        val storyId: String,
    ) : Gate
}

@Composable
fun ShelfScreen(
    state: ShelfUiState,
    onEvent: (ShelfEvent) -> Unit,
    onOpenBook: (Book, Rect?) -> Unit,
    onOpenParents: () -> Unit,
    camera: ShelfCamera? = null,
) {
    val strings = LocalStrings.current
    val language = LocalLanguage.current
    var gate by remember { mutableStateOf<Gate?>(null) }
    // Where each book stands, while the shelf is still.
    val places = remember { mutableMapOf<String, Rect>() }
    val rest = { camera?.rest() ?: 1f }
    Box(Modifier.fillMaxSize().background(TaleColors.Paper)) {
        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer { camera?.apply(this) }
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = rest() }
                    .padding(start = 24.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Tale Time", style = Tale.type.title, modifier = Modifier.weight(1f))
                RoundButton(
                    icon = TaleIcons.Parents,
                    contentDescription = strings.forGrownUps,
                    onClick = { gate = Gate.Parents },
                    size = 48.dp,
                    container = TaleColors.Cream,
                    content = TaleColors.InkSoft,
                )
            }
            if (!state.loading && state.books.isEmpty()) NoStories()
            Bookshelf(
                books = state.books,
                // An open book opens its cover; a locked one asks for a grown-up, then RevenueCat's paywall.
                onTap = { book -> if (book.open) onOpenBook(book, places[book.id]) else gate = Gate.Unlock(book.id) },
                onPlaced = { id, at -> if (rest() == 1f) places[id] = at },
                flying = camera?.book,
                rest = rest,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
        gate?.let { asked ->
            ParentalGate(
                onPassed = {
                    gate = null
                    when (asked) {
                        Gate.Parents -> onOpenParents()
                        is Gate.Unlock -> onEvent(ShelfEvent.Unlock(asked.storyId, language))
                    }
                },
                onDismiss = { gate = null },
            )
        }
    }
}

/** Over an empty shelf: no story can be read in the app's language yet, and where a grown-up picks another. */
@Composable
private fun NoStories() {
    Text(
        LocalStrings.current.noStoriesInLanguage,
        style = Tale.type.body,
        color = TaleColors.InkSoft,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 16.dp),
    )
}

/** Room above the books on each shelf. */
private val Headroom = 28.dp

/** The books' sides to the screen's, and between two books. */
private val ShelfSide = 24.dp
private val BookGap = 20.dp

/**
 * A plank: its top, its front edge, and its shadow. Books stand a little way into the top, so they look set on it.
 */
private val PlankTop = 10.dp
private val PlankFront = 24.dp
private val PlankShadow = 14.dp
private val BookSink = 5.dp
private val BelowBooks = PlankTop + PlankFront + PlankShadow - BookSink

/**
 * Wooden shelves with the books standing on them, as many to a shelf as fit. Whole shelves fill the screen, down to
 * its bottom, empty ones too; more books than that scroll. While the camera goes to the [flying] book's cover, the
 * rest of the shelf fades: [rest] is how much of it is still there.
 *
 * @param onPlaced where each book stands in the window.
 */
@Composable
private fun Bookshelf(
    books: List<Book>,
    onTap: (Book) -> Unit,
    onPlaced: (String, Rect) -> Unit,
    flying: String?,
    rest: () -> Float,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        val available = maxWidth - ShelfSide * 2
        val smallest = if (maxWidth >= 600.dp) 200.dp else 140.dp
        val fit = ((available + BookGap) / (smallest + BookGap)).toInt().coerceAtLeast(2)
        val natural = (available - BookGap * (fit - 1)) / fit / BOOK_ASPECT
        // The nearest whole number of shelves to the screen's height: the books a little shorter to fit one more, or
        // the shelves a little farther apart to fill it.
        val onScreen = (maxHeight / (Headroom + natural + BelowBooks)).roundToInt().coerceAtLeast(1)
        val bookHeight = minOf(natural, maxHeight / onScreen - Headroom - BelowBooks).coerceAtLeast(96.dp)
        val shelfHeight = maxOf(maxHeight / onScreen, Headroom + bookHeight + BelowBooks)
        val bookWidth = bookHeight * BOOK_ASPECT
        val columns = ((available + BookGap) / (bookWidth + BookGap)).toInt().coerceAtLeast(1)
        val rows = books.chunked(columns)
        val shelves = maxOf(rows.size, onScreen)
        LazyColumn(Modifier.fillMaxSize()) {
            items(shelves) { index ->
                Shelf(Modifier.fillMaxWidth().height(shelfHeight), rest) {
                    val row = rows.getOrNull(index)
                    if (row != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(BookGap)) {
                            for (book in row) {
                                BookOnShelf(
                                    book,
                                    onClick = { onTap(book) },
                                    Modifier
                                        .width(bookWidth)
                                        .onGloballyPositioned { onPlaced(book.id, it.boundsInRoot()) }
                                        .graphicsLayer { if (book.id != flying) alpha = rest() },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One shelf: a wooden plank across the screen with [books] standing on it. The plank is there as much as [rest]. */
@Composable
private fun Shelf(
    modifier: Modifier,
    rest: () -> Float,
    books: @Composable () -> Unit,
) {
    Box(modifier) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer { alpha = rest() }
                .padding(horizontal = ShelfSide - 10.dp),
        ) {
            val wood = RoundedCornerShape(4.dp)
            Column(Modifier.fillMaxWidth().clip(wood)) {
                Box(Modifier.fillMaxWidth().height(PlankTop).background(TaleColors.ShelfTop))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(PlankFront)
                        .background(Brush.verticalGradient(listOf(TaleColors.ShelfFront, TaleColors.ShelfFrontShade))),
                )
            }
            Box(
                Modifier
                    .padding(horizontal = 6.dp)
                    .fillMaxWidth()
                    .height(PlankShadow)
                    .background(Brush.verticalGradient(listOf(TaleColors.ShelfShadow, Color.Transparent))),
            )
        }
        Box(Modifier.align(Alignment.BottomStart).padding(start = ShelfSide, end = ShelfSide, bottom = BelowBooks)) {
            books()
        }
    }
}

@Composable
private fun BookOnShelf(
    book: Book,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    BookCover(
        book,
        modifier
            .squish(interaction)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        // The picture says which book it is: a title over a cover this small hides half of it. A book with no
        // picture yet keeps its title, or every placeholder would look the same.
        withTitle = book.cover == null,
    )
}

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
 */
@Composable
fun BookCover(
    book: Book,
    modifier: Modifier = Modifier,
    withTitle: Boolean = true,
    crossfade: Boolean = true,
) {
    val shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 10.dp, bottomEnd = 10.dp)
    Row(modifier.aspectRatio(BOOK_ASPECT).shadow(6.dp, shape).clip(shape)) {
        Spine(Modifier.weight(SPINE).fillMaxHeight())
        Cover(book, withTitle, crossfade, Modifier.weight(1f).fillMaxHeight())
    }
}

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
