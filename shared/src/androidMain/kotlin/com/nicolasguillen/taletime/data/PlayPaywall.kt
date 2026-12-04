package com.nicolasguillen.taletime.data

import androidx.activity.ComponentActivity
import com.nicolasguillen.taletime.domain.Language
import com.nicolasguillen.taletime.domain.WelcomePaywall
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.ui.revenuecatui.activity.PaywallActivityLauncher
import com.revenuecat.purchases.ui.revenuecatui.activity.PaywallResult
import com.revenuecat.purchases.ui.revenuecatui.activity.PaywallResultHandler
import java.lang.ref.WeakReference

/**
 * RevenueCat's paywall on Android (purchases-ui): its own activity, full screen over MainActivity, with the pages and
 * plans of the current offering's paywall. A purchase or a restore there reaches the app through [PlayStoreClient]'s
 * listener, so the result is left alone. See [WelcomePaywall].
 */
class PlayPaywall : WelcomePaywall {
    override fun show(language: Language) {
        val launcher = current?.second ?: return
        // The app's language, picked in the parents area, rather than the device's.
        Purchases.sharedInstance.overridePreferredUILocale(language.code)
        launcher.launch()
    }

    companion object {
        /** MainActivity and its launcher, made in its onCreate: Android wants it registered before the activity starts. */
        private var current: Pair<WeakReference<ComponentActivity>, PaywallActivityLauncher>? = null

        /** MainActivity hands itself over in onCreate, so the paywall can open over it. */
        fun attach(activity: ComponentActivity) {
            current = WeakReference(activity) to PaywallActivityLauncher(activity, IgnoreResult)
        }

        /** And lets go in onDestroy. */
        fun detach(activity: ComponentActivity) {
            if (current?.first?.get() === activity) current = null
        }

        /** What happened on the paywall: [PlayStoreClient]'s listener hears of a purchase or a restore anyway. */
        private object IgnoreResult : PaywallResultHandler {
            override fun onActivityResult(result: PaywallResult) = Unit
        }
    }
}
