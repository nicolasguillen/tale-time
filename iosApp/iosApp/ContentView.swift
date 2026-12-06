import SwiftUI
import UIKit
import Shared

struct ComposeView: UIViewControllerRepresentable {
    #if PURCHASES
    /// RevenueCat, for the subscription, and its paywall, for a locked book: one each for the app's lifetime.
    private static let store: StoreClient? = RevenueCatStore()
    private static let paywall: Paywall? = RevenueCatPaywall()
    #else
    /// RevenueCat isn't in this build: the app sells nothing (docs/purchases.md, "Off in v1").
    private static let store: StoreClient? = nil
    private static let paywall: Paywall? = nil
    #endif

    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController(store: Self.store, paywall: Self.paywall)
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

struct ContentView: View {
    #if DEBUG
    /// An agent taking the store screenshots (`-hideSystemBars`, docs/releases.md, "Store screenshots"): no status bar,
    /// and the home indicator hides until the screen is touched.
    private static let bare = ProcessInfo.processInfo.arguments.contains("-hideSystemBars")
    #else
    private static let bare = false
    #endif

    var body: some View {
        ComposeView()
            .ignoresSafeArea()
            .statusBarHidden(Self.bare)
            .persistentSystemOverlays(Self.bare ? .hidden : .automatic)
    }
}
