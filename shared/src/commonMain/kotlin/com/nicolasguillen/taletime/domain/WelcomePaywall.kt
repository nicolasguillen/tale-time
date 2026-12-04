package com.nicolasguillen.taletime.domain

/**
 * RevenueCat's paywall for the first launch (docs/purchases.md, "The welcome"): a few pages about Tale Time that end
 * on the plans, built in RevenueCat's dashboard on the current offering and drawn by RevenueCatUI. The app opens it
 * once, and only behind the parental gate. It buys and restores through RevenueCat by itself, so
 * [Purchases.subscription] follows without being told.
 */
interface WelcomePaywall {
    /** Opens it over the app, full screen, in [language] (the app's language, not the device's). */
    fun show(language: Language)
}
