package com.nicolasguillen.taletime

import androidx.compose.ui.window.ComposeUIViewController
import com.nicolasguillen.taletime.data.StoreClient
import com.nicolasguillen.taletime.data.applePaywall
import com.nicolasguillen.taletime.data.appleStore
import com.nicolasguillen.taletime.domain.WelcomePaywall
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController
import kotlin.experimental.ExperimentalNativeApi

/**
 * The app, for SwiftUI. [store] is RevenueCat on iOS (`RevenueCatStore.swift`) and [paywall] its paywall
 * (`RevenueCatPaywall.swift`): purchases-ios and RevenueCatUI are Swift packages, so the host implements them in Swift
 * and hands them over here. PascalCase on purpose: Swift calls it as
 * `MainViewControllerKt.MainViewController(store:paywall:)`.
 */
@OptIn(ExperimentalNativeApi::class)
@Suppress("ktlint:standard:function-naming", "FunctionName")
fun MainViewController(
    store: StoreClient,
    paywall: WelcomePaywall,
): UIViewController {
    appleStore = store
    applePaywall = paywall
    // Debug builds keep the screen on, so agents can drive a plugged-in device.
    if (Platform.isDebugBinary) UIApplication.sharedApplication.idleTimerDisabled = true
    return ComposeUIViewController { App() }
}
