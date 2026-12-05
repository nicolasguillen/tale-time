// Only with RevenueCat in the build (TALETIME_PURCHASES=YES xcodegen generate, docs/purchases.md, "Off in v1").
#if PURCHASES
import UIKit
import RevenueCat
import RevenueCatUI
import Shared

/// RevenueCat's paywall on iOS (RevenueCatUI) for the Kotlin side's `Paywall`: the pages and plans of the current
/// offering's paywall, built in RevenueCat's dashboard, shown when a grown-up taps a locked book and answers the
/// parental gate (docs/purchases.md, "The paywall"). It buys and restores through `Purchases.shared` itself, and closes
/// itself after a purchase; `RevenueCatStore`'s `customerInfoStream` tells the Kotlin side. It opens inside a
/// `PaywallSheet`, so it slides up the moment the gate is answered.
final class RevenueCatPaywall: NSObject, Paywall {
    func show(language: Language) {
        // The app's language, picked in the parents area, rather than the device's. RevenueCat has spoken it since
        // launch (`RevenueCatStore.speak`), so this changes nothing and the paywall opens on the offerings already fetched.
        RevenueCat.Purchases.shared.overridePreferredUILocale(language.code)
        guard let top = Self.topViewController() else { return }
        let sheet = PaywallSheet()
        sheet.modalPresentationStyle = .fullScreen
        top.present(sheet, animated: true)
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

/// The screen RevenueCat's paywall opens in. RevenueCatUI keeps the main thread busy while it builds the paywall's
/// views: most of a second for the first paywall of a launch, a fifth of that after. Presented by itself, the paywall
/// can't start sliding up until that's done, so the gate seemed to do nothing once answered. This sheet is empty, in
/// the paywall's own background with a spinner, so it slides up at once; the paywall goes in right after, and Core
/// Animation plays the slide and the spinner while the main thread builds it.
private final class PaywallSheet: UIViewController {
    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = HostColors.shared.paper
        let spinner = UIActivityIndicatorView(style: .medium)
        spinner.color = HostColors.shared.inkSoft
        spinner.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(spinner)
        NSLayoutConstraint.activate([
            spinner.centerXAnchor.constraint(equalTo: view.centerXAnchor),
            spinner.centerYAnchor.constraint(equalTo: view.centerYAnchor),
        ])
        spinner.startAnimating()
    }

    override func viewWillAppear(_ animated: Bool) {
        super.viewWillAppear(animated)
        guard children.isEmpty else { return }
        DispatchQueue.main.async {
            // The slide is set up by now: hand it to Core Animation before the main thread gets busy.
            CATransaction.flush()
            self.addPaywall()
        }
    }

    private func addPaywall() {
        // It closes the whole sheet: from its close button, and once a plan is bought.
        let paywall = PaywallViewController(displayCloseButton: true) { [weak self] _ in
            self?.dismiss(animated: true)
        }
        addChild(paywall)
        paywall.view.frame = view.bounds
        paywall.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        view.addSubview(paywall.view)
        paywall.didMove(toParent: self)
    }
}
#endif
