import SwiftUI
import UIKit
import Shared

struct ComposeView: UIViewControllerRepresentable {
    /// RevenueCat, for the subscription, and its paywall, for the first launch's welcome: one each for the app's lifetime.
    private static let store = RevenueCatStore()
    private static let paywall = RevenueCatPaywall()

    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController(store: Self.store, paywall: Self.paywall)
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

struct ContentView: View {
    var body: some View {
        ComposeView()
            .ignoresSafeArea()
    }
}
