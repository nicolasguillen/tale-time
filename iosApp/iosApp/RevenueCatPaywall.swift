import UIKit
import RevenueCat
import RevenueCatUI
import Shared

/// RevenueCat's paywall on iOS (RevenueCatUI) for the Kotlin side's `WelcomePaywall`: the pages and plans of the current
/// offering's paywall, built in RevenueCat's dashboard, shown once on the first launch behind the parental gate
/// (docs/purchases.md, "The welcome"). It buys and restores through `Purchases.shared` itself, and closes itself after
/// a purchase; `RevenueCatStore`'s `customerInfoStream` tells the Kotlin side.
final class RevenueCatPaywall: NSObject, WelcomePaywall {
    func show(language: Language) {
        // The app's language, picked in the parents area, rather than the device's.
        RevenueCat.Purchases.shared.overridePreferredUILocale(language.code)
        guard let top = Self.topViewController() else { return }
        let paywall = PaywallViewController(displayCloseButton: true)
        paywall.modalPresentationStyle = .fullScreen
        top.present(paywall, animated: true)
    }

    /// The screen in front: the app's own, or whatever it presented over it.
    private static func topViewController() -> UIViewController? {
        let window = UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .flatMap(\.windows)
            .first(where: \.isKeyWindow)
        var top = window?.rootViewController
        while let presented = top?.presentedViewController { top = presented }
        return top
    }
}
