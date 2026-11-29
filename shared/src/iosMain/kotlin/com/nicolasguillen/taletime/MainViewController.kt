package com.nicolasguillen.taletime

import androidx.compose.ui.window.ComposeUIViewController
import com.nicolasguillen.taletime.data.StoreClient
import com.nicolasguillen.taletime.data.appleStore
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController
import kotlin.experimental.ExperimentalNativeApi

/**
 * The app, for SwiftUI. [store] is RevenueCat on iOS (`RevenueCatStore.swift`): purchases-ios is a Swift package, so
 * the host implements it in Swift and hands it over here. PascalCase on purpose: Swift calls it as
 * `MainViewControllerKt.MainViewController(store:)`.
 */
@OptIn(ExperimentalNativeApi::class)
@Suppress("ktlint:standard:function-naming", "FunctionName")
fun MainViewController(store: StoreClient): UIViewController {
    appleStore = store
    // Debug builds keep the screen on, so agents can drive a plugged-in device.
    if (Platform.isDebugBinary) UIApplication.sharedApplication.idleTimerDisabled = true
    return ComposeUIViewController { App() }
}
