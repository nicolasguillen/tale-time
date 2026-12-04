package com.nicolasguillen.taletime.data

import android.content.res.ColorStateList
import android.widget.ProgressBar
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
            AndroidView(
                factory = { context ->
                    ProgressBar(context).apply {
                        isIndeterminate = true
                        indeterminateTintList = ColorStateList.valueOf(TaleColors.InkSoft.toArgb())
                    }
                },
                modifier = Modifier.align(Alignment.Center).size(32.dp),
            )
            if (up) {
                CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                    // The plain theme RevenueCat's own activity gives it, not the app's.
                    MaterialTheme(colorScheme = lightColorScheme(), shapes = Shapes(), typography = Typography()) {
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
        }
    }
}

private const val SLIDE_IN_MS = 300
private const val SLIDE_OUT_MS = 250
