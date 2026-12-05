package com.nicolasguillen.taletime.data

import android.content.res.ColorStateList
import android.widget.ProgressBar
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.nicolasguillen.taletime.designsystem.TaleColors
import com.nicolasguillen.taletime.domain.Language
import com.nicolasguillen.taletime.domain.Paywall
import com.nicolasguillen.taletime.platform.reduceMotion
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.ui.revenuecatui.PaywallOptions
import kotlinx.coroutines.flow.MutableStateFlow
import org.koin.compose.koinInject
import com.revenuecat.purchases.ui.revenuecatui.Paywall as RevenueCatPaywall

/**
 * RevenueCat's paywall on Android (purchases-ui): the pages and plans of the current offering's paywall, full screen in
 * a [PaywallSheet] over the app. A purchase or a restore there reaches the app through [PlayStoreClient]'s listener.
 * See [Paywall].
 */
class PlayPaywall : Paywall {
    internal val open = MutableStateFlow(false)

    /** The open paywall's view models, kept through a rotation like an activity's, and let go once it's closed. */
    private var models: ViewModelStore? = null

    override fun show(language: Language) {
        // The app's language, picked in the parents area, rather than the device's. RevenueCat has spoken it since
        // launch (StoreClient.speak), so this changes nothing and the paywall opens on the offerings already fetched.
        Purchases.sharedInstance.overridePreferredUILocale(language.code)
        open.value = true
    }

    internal fun close() {
        open.value = false
    }

    internal fun owner(): ViewModelStoreOwner {
        val store = models ?: ViewModelStore().also { models = it }
        return object : ViewModelStoreOwner {
            override val viewModelStore = store
        }
    }

    /** Once it's off the screen, unless it's only being drawn again (a rotation). */
    internal fun release() {
        if (open.value) return
        models?.clear()
        models = null
    }
}

/**
 * The sheet RevenueCat's paywall opens in, over every screen (MainActivity hands it to App). RevenueCatUI keeps the main
 * thread busy while it builds the paywall: about 0.4 s for the first paywall of a launch, 0.1 s after (Pixel 6a, debug
 * build). Opened in its own activity, the paywall left the shelf on screen, still, all that time after the gate was
 * answered. This sheet is empty, in the paywall's own background with a spinner, so it slides up at once. Compose
 * animates on the main thread, so the paywall goes in once the sheet is up, and the spinner (a platform ProgressBar,
 * which the render thread animates) keeps turning while it's built. The same as on iOS
 * (`iosApp/iosApp/RevenueCatPaywall.swift`).
 *
 * RevenueCatUI draws a picture twice on Android: a blurry low-resolution copy first, then the sharp one a few frames
 * later (67 to 83 ms on the Pixel 6a, on the first paywall of a launch and after), so Noelia flickered as it opened.
 * The paper and the spinner stay over it ([Cover]) until its frames have come on time for [REVEAL_HOLD_MS] (RevenueCatUI
 * builds it in one go on the main thread, 0.1 to 0.5 s, then frames flow and the swap comes), then fade away: the
 * paywall shows about 0.15 s later than it used to, sharp from its first frame.
 */
@Composable
fun PaywallSheet(paywall: PlayPaywall = koinInject()) {
    val open by paywall.open.collectAsState()
    val still = remember { reduceMotion() }
    AnimatedVisibility(
        visible = open,
        enter = if (still) fadeIn() else slideInVertically(tween(SLIDE_IN_MS, easing = LinearOutSlowInEasing)) { it },
        exit = if (still) fadeOut() else slideOutVertically(tween(SLIDE_OUT_MS, easing = FastOutLinearInEasing)) { it },
    ) {
        val owner = remember { paywall.owner() }
        DisposableEffect(owner) { onDispose { paywall.release() } }
        // Once it's up (and while it slides away).
        val up = transition.currentState == EnterExitState.Visible
        // Back closes it until the paywall is in; then the paywall's own back takes over (it closes it too).
        BackHandler(enabled = !up) { paywall.close() }
        Box(
            Modifier
                .fillMaxSize()
                .background(TaleColors.Paper)
                // Nothing behind it can be touched.
                .pointerInput(Unit) {},
        ) {
            if (up) {
                CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                    // The plain theme RevenueCat's own activity gives it, not the app's. Made once: a new one would
                    // build the whole paywall again (a quarter of a second), right as the cover fades.
                    val colors = remember { lightColorScheme() }
                    val shapes = remember { Shapes() }
                    val type = remember { Typography() }
                    MaterialTheme(colorScheme = colors, shapes = shapes, typography = type) {
                        RevenueCatPaywall(
                            remember {
                                // It closes the sheet: from its close button, and once a plan is bought.
                                PaywallOptions
                                    .Builder(dismissRequest = paywall::close)
                                    .setShouldDisplayDismissButton(true)
                                    .build()
                            },
                        )
                    }
                }
            }
            Cover(up)
        }
    }
}

/**
 * The paper and the spinner, over the paywall until it's settled, then fading away. Once the sheet is [up], the
 * paywall draws beneath it from its first frame (drawn for the first time as the cover lifted, it held the main thread
 * and the fade was lost). Only the cover recomposes as it fades, never the paywall.
 */
@Composable
private fun BoxScope.Cover(up: Boolean) {
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(up) {
        if (!up) return@LaunchedEffect
        val first = withFrameNanos { it }
        var last = first
        var smoothSince = last
        // Never more than REVEAL_MAX_MS, on a phone whose frames never come on time.
        while (last - smoothSince < REVEAL_HOLD_MS * 1_000_000 && last - first < REVEAL_MAX_MS * 1_000_000) {
            val now = withFrameNanos { it }
            // A late frame: RevenueCatUI is still building or first drawing the paywall on the main thread.
            if (now - last > LATE_FRAME_MS * 1_000_000) smoothSince = now
            last = now
        }
        settled = true
    }
    val alpha by animateFloatAsState(if (settled) 0f else 1f, tween(REVEAL_FADE_MS), label = "cover")
    if (alpha == 0f) return
    Box(
        Modifier
            .matchParentSize()
            .graphicsLayer { this.alpha = alpha }
            .background(TaleColors.Paper)
            // The paywall beneath can't be touched until it shows.
            .pointerInput(Unit) {},
    ) {
        AndroidView(
            factory = { context ->
                ProgressBar(context).apply {
                    isIndeterminate = true
                    indeterminateTintList = ColorStateList.valueOf(TaleColors.InkSoft.toArgb())
                }
            },
            modifier = Modifier.align(Alignment.Center).size(32.dp),
        )
    }
}

private const val SLIDE_IN_MS = 300
private const val SLIDE_OUT_MS = 250

/** How long frames must come on time before the paywall shows, while RevenueCatUI swaps in its sharp pictures. */
private const val REVEAL_HOLD_MS = 120L

/** The cover lifts this long after the paywall's first frame at the latest. */
private const val REVEAL_MAX_MS = 1_000L

/** A frame this long after the one before shows the main thread was busy. */
private const val LATE_FRAME_MS = 50L

/** The cover's fade out, after [REVEAL_HOLD_MS]. */
private const val REVEAL_FADE_MS = 150
