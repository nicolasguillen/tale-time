import SwiftUI
import UIKit
import Shared

struct ComposeView: UIViewControllerRepresentable {
    /// RevenueCat, for the subscription: one for the app's lifetime.
    private static let store = RevenueCatStore()

    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController(store: Self.store)
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

struct ContentView: View {
    var body: some View {
        ComposeView()
            .ignoresSafeArea()
    }
}
