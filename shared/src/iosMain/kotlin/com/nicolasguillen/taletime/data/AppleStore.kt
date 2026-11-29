package com.nicolasguillen.taletime.data

internal actual val platformStoreKey: String = RevenueCatKeys.APP_STORE

/**
 * RevenueCat on iOS, written in Swift with purchases-ios (`iosApp/iosApp/RevenueCatStore.swift`) and handed over by
 * `MainViewController(store:)` before the app starts.
 */
internal var appleStore: StoreClient? = null
