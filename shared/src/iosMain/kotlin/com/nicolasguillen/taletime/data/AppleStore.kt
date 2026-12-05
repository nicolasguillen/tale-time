package com.nicolasguillen.taletime.data

import com.nicolasguillen.taletime.domain.Paywall

internal actual val platformStoreKey: String = RevenueCatKeys.APP_STORE

/**
 * RevenueCat on iOS, written in Swift with purchases-ios (`iosApp/iosApp/RevenueCatStore.swift`) and handed over by
 * `MainViewController(store:)` before the app starts. Null while the host doesn't link RevenueCat (docs/purchases.md,
 * "Off in v1").
 */
internal var appleStore: StoreClient? = null

/**
 * RevenueCat's paywall on iOS, written in Swift with RevenueCatUI (`iosApp/iosApp/RevenueCatPaywall.swift`) and handed
 * over by `MainViewController(store:paywall:)` before the app starts.
 */
internal var applePaywall: Paywall? = null
