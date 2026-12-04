package com.nicolasguillen.taletime.designsystem

import androidx.compose.ui.graphics.Color
import platform.UIKit.UIColor

/**
 * The app's colours for the iOS host's own UIKit views, so they come from [TaleColors] too: the sheet RevenueCat's
 * paywall opens in (`iosApp/iosApp/RevenueCatPaywall.swift`).
 */
object HostColors {
    /** The page: the paywall's own background in RevenueCat's dashboard. */
    val paper: UIColor get() = TaleColors.Paper.toUIColor()

    /** Quiet ink: the spinner while the paywall is built. */
    val inkSoft: UIColor get() = TaleColors.InkSoft.toUIColor()
}

private fun Color.toUIColor(): UIColor =
    UIColor(red = red.toDouble(), green = green.toDouble(), blue = blue.toDouble(), alpha = alpha.toDouble())
