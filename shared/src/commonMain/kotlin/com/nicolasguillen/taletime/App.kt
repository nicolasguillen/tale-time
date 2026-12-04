package com.nicolasguillen.taletime

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.request.crossfade
import coil3.svg.SvgDecoder
import com.nicolasguillen.taletime.designsystem.TaleTheme
import com.nicolasguillen.taletime.di.appModules
import com.nicolasguillen.taletime.domain.Language
import com.nicolasguillen.taletime.domain.Purchases
import com.nicolasguillen.taletime.domain.SettingsRepository
import com.nicolasguillen.taletime.domain.StoryLibrary
import com.nicolasguillen.taletime.i18n.ProvideLanguage
import com.nicolasguillen.taletime.navigation.TaleNavHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.compose.KoinApplication
import org.koin.compose.koinInject
import org.koin.dsl.koinConfiguration

private val koinConfig = koinConfiguration { modules(appModules) }

/**
 * The whole app, from the shelf on. [overlay] is drawn over every screen, for what a platform shows inside the app's own
 * window: on Android, the sheet RevenueCat's paywall opens in (`data/PlayPaywall`).
 */
@Composable
fun App(overlay: @Composable () -> Unit = {}) {
    // Story pictures and the SVG placeholders (content/placeholders/) that stand in until pictures are delivered.
    setSingletonImageLoaderFactory { context ->
        ImageLoader
            .Builder(context)
            .components { add(SvgDecoder.Factory()) }
            .crossfade(true)
            .build()
    }
    KoinApplication(configuration = koinConfig) {
        // The language from the parents area; the default until the settings are read.
        val settings = koinInject<SettingsRepository>()
        val language by remember(settings) { settings.settings.map { it.language } }
            .collectAsState(initial = Language.DEFAULT)
        // Every time the app opens, when it's online: the shelf from the host, and downloaded stories brought up to date.
        val library = koinInject<StoryLibrary>()
        val appScope = koinInject<CoroutineScope>()
        // RevenueCat starts listening at launch: a subscription that went through while the app was closed (Ask to Buy
        // approved, a payment cleared), a renewal or a lapse arrives now.
        koinInject<Purchases>()
        LifecycleEventEffect(Lifecycle.Event.ON_START) { appScope.launch { library.refresh() } }
        TaleTheme {
            ProvideLanguage(language) {
                Box(Modifier.fillMaxSize()) {
                    TaleNavHost()
                    overlay()
                }
            }
        }
    }
}
