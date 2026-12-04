package com.nicolasguillen.taletime.domain

/**
 * RevenueCat's paywall (docs/purchases.md, "The paywall"): a few pages about Tale Time that end on the plans, built in
 * RevenueCat's dashboard on the current offering and drawn by RevenueCatUI. It opens when a grown-up taps a locked book
 * and answers the parental gate, never otherwise. It buys and restores through RevenueCat by itself, so
 * [Purchases.subscription] follows without being told.
 */
interface Paywall {
    /** Opens it over the app, full screen, in [language] (the app's language, not the device's). */
    fun show(language: Language)
}
