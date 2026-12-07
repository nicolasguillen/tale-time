package com.nicolasguillen.taletime.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.DefaultNavTransitions
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.nicolasguillen.taletime.designsystem.TaleColors
import com.nicolasguillen.taletime.domain.Settings
import com.nicolasguillen.taletime.domain.SettingsRepository
import com.nicolasguillen.taletime.feature.AUTO_OPEN_STILL_MILLIS
import com.nicolasguillen.taletime.feature.BookTransit
import com.nicolasguillen.taletime.feature.CoverCamera
import com.nicolasguillen.taletime.feature.INTO_BOOK_MILLIS
import com.nicolasguillen.taletime.feature.Opening
import com.nicolasguillen.taletime.feature.ShelfCamera
import com.nicolasguillen.taletime.feature.TO_COVER_MILLIS
import com.nicolasguillen.taletime.feature.cover.CoverRoute
import com.nicolasguillen.taletime.feature.parents.ParentsRoute
import com.nicolasguillen.taletime.feature.reader.ReaderRoute
import com.nicolasguillen.taletime.feature.reader.countFrames
import com.nicolasguillen.taletime.feature.shelf.ShelfRoute
import com.nicolasguillen.taletime.feature.welcome.WelcomeRoute
import com.nicolasguillen.taletime.platform.AgentFlags
import com.nicolasguillen.taletime.platform.KeepScreenOn
import com.nicolasguillen.taletime.platform.reduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import org.koin.compose.koinInject

/**
 * The first launch's question, which language the stories speak (feature/welcome), then the shelf, which fades in once
 * it's answered. Until the settings are read, only the paper.
 */
@Composable
fun TaleNavHost(modifier: Modifier = Modifier) {
    val settings = koinInject<SettingsRepository>()
    val chosen by remember(settings) { settings.settings.map<Settings, Boolean?> { it.chosenLanguage != null } }
        .collectAsState(initial = null)
    AnimatedContent(
        targetState = chosen,
        modifier = modifier.fillMaxSize().background(TaleColors.Paper),
        transitionSpec = {
            if (initialState == false) {
                fadeIn(tween(FADE_MILLIS)) togetherWith fadeOut(tween(FADE_MILLIS))
            } else {
                EnterTransition.None togetherWith ExitTransition.None
            }
        },
        label = "welcome",
    ) { state ->
        when (state) {
            null -> Unit
            false -> WelcomeRoute()
            true -> Books()
        }
    }
}

/**
 * Shelf → cover → reader, and the parents area behind the gate (docs/archive/plan-v1.md §3.1). Between the shelf and a
 * cover, and between a cover and its pages, a camera moves into the book and back out (feature/BookMotion); every other
 * move, and every one when the device asks for less motion, cross-fades.
 */
@Composable
private fun Books(modifier: Modifier = Modifier) {
    val nav = rememberNavController()

    fun backToShelf() {
        nav.popBackStack(ShelfRoute, inclusive = false)
    }
    // An agent asked for a story at launch (platform/AgentFlags): its reader, from the first page or on the ending it
    // asked for, once; or its cover, to open and close the book over and over.
    val agent = koinInject<AgentFlags>()
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val story = agent.openStory
        if (story != null && !opened) {
            opened = true
            nav.navigate(CoverRoute(story))
            if (!agent.autoOpen) nav.navigate(ReaderRoute(story, restart = true, at = agent.openEnding))
        }
    }
    if (agent.autoOpen) {
        KeepScreenOn()
        // Busy while two screens are on: the camera moving between them.
        val visible by nav.visibleEntries.collectAsState()
        LaunchedEffect(Unit) { countFrames(doing = "moving") { visible.size > 1 } }
    }
    // The screens' own background: the cover screen has none, so the shelf shows through it while the camera moves.
    TaleNavGraph(nav, ::backToShelf, agent.autoOpen, modifier.fillMaxSize().background(TaleColors.Paper))
}

@Composable
private fun TaleNavGraph(
    nav: NavHostController,
    backToShelf: () -> Unit,
    autoOpen: Boolean,
    modifier: Modifier,
) {
    val transit = remember { BookTransit() }
    val calm = remember { reduceMotion() }
    val stage = remember { Stage() }
    DisposableEffect(nav) {
        val listener = NavController.OnDestinationChangedListener { controller, _, _ -> stage.arrive(controller) }
        nav.addOnDestinationChangedListener(listener)
        onDispose { nav.removeOnDestinationChangedListener(listener) }
    }

    /** The camera moves between [a] and [b], either way: each screen draws its part, and the navigation none. */
    fun moves(
        a: NavDestination,
        b: NavDestination,
    ): Boolean {
        if (calm) return false
        val shelfAndCover = (a.isShelf() && b.isCover()) || (a.isCover() && b.isShelf())
        val coverAndReader = (a.isCover() && b.isReader()) || (a.isReader() && b.isCover())
        return (transit.toCover && shelfAndCover) || (transit.intoBook && coverAndReader)
    }

    NavHost(
        navController = nav,
        startDestination = ShelfRoute,
        modifier = modifier,
        enterTransition = {
            if (moves(initialState.destination, targetState.destination)) EnterTransition.None else fadeIn(tween(FADE_MILLIS))
        },
        exitTransition = {
            if (moves(initialState.destination, targetState.destination)) {
                ExitTransition.KeepUntilTransitionsFinished
            } else {
                fadeOut(tween(FADE_MILLIS))
            }
        },
        // A back gesture between the shelf, a cover and its pages scrubs the camera back; any other keeps the platform's.
        predictivePopEnterTransition = { edge ->
            if (moves(initialState.destination, targetState.destination)) {
                EnterTransition.None
            } else {
                DefaultNavTransitions.predictivePopEnterTransition(this, edge)
            }
        },
        predictivePopExitTransition = { edge ->
            if (moves(initialState.destination, targetState.destination)) {
                ExitTransition.KeepUntilTransitionsFinished
            } else {
                DefaultNavTransitions.predictivePopExitTransition(this, edge)
            }
        },
    ) {
        composable<ShelfRoute> { entry ->
            val partner = partnerOf(stage, entry)
            val moving = partner != null && moves(entry.destination, partner)
            val clock = clock(moving, TO_COVER_MILLIS, atRest = 0f)
            val book = transit.book
            val from = transit.onShelf
            ShelfRoute(
                onOpenBook = { tapped, at ->
                    // Once: a second tap while the camera moves goes nowhere.
                    if (nav.currentBackStackEntry?.id == entry.id) {
                        transit.pick(tapped, at)
                        nav.navigate(CoverRoute(tapped.id))
                    }
                },
                onOpenParents = { nav.navigate(ParentsRoute) },
                camera =
                    if (moving && book != null && from != null) {
                        ShelfCamera(book.id, from, { transit.onCover }, { clock.value })
                    } else {
                        null
                    },
            )
        }
        composable<CoverRoute> { entry ->
            val route = entry.toRoute<CoverRoute>()
            val partner = partnerOf(stage, entry)
            val moving = partner != null && moves(entry.destination, partner)
            val toCover = clock(moving && partner.isShelf(), TO_COVER_MILLIS, atRest = 1f)
            val intoBook = clock(moving && partner.isReader(), INTO_BOOK_MILLIS, atRest = 0f)
            CoverRoute(
                storyId = route.storyId,
                onRead = { book, restart ->
                    if (nav.currentBackStackEntry?.id == entry.id) {
                        transit.book = book
                        nav.navigate(ReaderRoute(route.storyId, restart))
                    }
                },
                onBack = backToShelf,
                preview = transit.book?.takeIf { it.id == route.storyId },
                camera = CoverCamera({ toCover.value }, { intoBook.value }, { transit.onCover }),
                onBookPlaced = { transit.onCover = it },
                autoOpen = autoOpen,
            )
        }
        composable<ReaderRoute> { entry ->
            val route = entry.toRoute<ReaderRoute>()
            val partner = partnerOf(stage, entry)
            val moving = partner != null && moves(entry.destination, partner)
            val clock = clock(moving, INTO_BOOK_MILLIS, atRest = 1f)
            val book = transit.book
            val onCover = transit.onCover
            if (autoOpen) {
                // An agent measuring the camera closes the book a moment after it's open (platform/AgentFlags).
                LaunchedEffect(entry.id) {
                    delay((INTO_BOOK_MILLIS + AUTO_OPEN_STILL_MILLIS).toLong())
                    if (nav.currentBackStackEntry?.id == entry.id) nav.popBackStack()
                }
            }
            ReaderRoute(
                storyId = route.storyId,
                restart = route.restart,
                at = route.at,
                onHome = backToShelf,
                opening = if (moving && book != null && onCover != null) Opening(book, onCover) { clock.value } else null,
            )
        }
        composable<ParentsRoute> { ParentsRoute(onBack = backToShelf) }
    }
}

private const val FADE_MILLIS = 300

private fun NavDestination?.isShelf() = this?.hasRoute<ShelfRoute>() == true

private fun NavDestination?.isCover() = this?.hasRoute<CoverRoute>() == true

private fun NavDestination?.isReader() = this?.hasRoute<ReaderRoute>() == true

/**
 * The screen on top, the one it replaced and the one beneath it: the screens the navigation moves between. Home from
 * the reader goes from the reader to the shelf, past the cover. A back gesture moves from the top screen to the one
 * beneath it before the top one changes, and takes it back if it's let go.
 */
@Stable
private class Stage {
    private var previous: NavBackStackEntry? by mutableStateOf(null)
    private var current: NavBackStackEntry? by mutableStateOf(null)
    private var beneath: NavBackStackEntry? by mutableStateOf(null)

    fun arrive(controller: NavController) {
        val top = controller.currentBackStackEntry
        if (top?.id == current?.id) return
        previous = current
        current = top
        beneath = controller.previousBackStackEntry
    }

    /** The other screen on its way in or out with [entry]'s, which is [leaving] when it's on its way out. */
    fun partner(
        entry: NavBackStackEntry,
        leaving: Boolean,
    ): NavDestination? =
        when (entry.id) {
            // Still on top, and going: a back gesture, to the screen beneath it.
            current?.id -> if (leaving) beneath?.destination else previous?.destination

            previous?.id -> current?.destination

            // Beneath the top one, and composed: a screen just pushed over it, or a back gesture coming to it.
            beneath?.id -> current?.destination

            else -> null
        }
}

/** The other screen on its way in or out with this one, [entry]. */
private fun AnimatedVisibilityScope.partnerOf(
    stage: Stage,
    entry: NavBackStackEntry,
): NavDestination? = stage.partner(entry, leaving = transition.targetState == EnterExitState.PostExit)

/**
 * This screen's side of the camera's move, on the navigation's clock: [atRest] while it's on screen and still, the
 * other end, 1 or 0, while it's away; linear, so a back gesture scrubs it evenly. It stays [atRest] unless [moving].
 */
@Composable
private fun AnimatedVisibilityScope.clock(
    moving: Boolean,
    millis: Int,
    atRest: Float,
): State<Float> =
    transition.animateFloat(transitionSpec = { tween(millis, easing = LinearEasing) }, label = "camera") { state ->
        if (moving && state != EnterExitState.Visible) 1f - atRest else atRest
    }
