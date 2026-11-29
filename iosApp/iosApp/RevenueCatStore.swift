import Foundation
import RevenueCat
import Shared

/// RevenueCat on iOS (purchases-ios, through Swift Package Manager) for the Kotlin side's `StoreClient`: the App Store
/// in release builds, RevenueCat's Test Store in debug builds (the Kotlin side picks the key). See docs/purchases.md.
///
/// An anonymous user only: no `logIn`, no attributes, no integrations. `.manualOnly` stops the device identifier
/// (IDFV) that purchases-ios otherwise sends with every request: Apple's Kids category allows no device information
/// sent to third parties (App Review Guideline 1.3).
final class RevenueCatStore: NSObject, StoreClient {
    private var store: RevenueCat.Purchases { RevenueCat.Purchases.shared }

    func start(apiKey: String, onOwned: @escaping (Set<String>) -> Void) {
        #if DEBUG
        RevenueCat.Purchases.logLevel = .debug
        #endif
        RevenueCat.Purchases.configure(
            with: Configuration.Builder(withAPIKey: apiKey)
                .with(deviceIdentifierCollectionMode: .manualOnly)
                // The App Store's messages are about subscriptions; a picture book has none.
                .with(showStoreMessagesAutomatically: false)
                .build()
        )
        // The cached customer info first, then every change: a purchase, a restore, Ask to Buy approved, a refund.
        Task {
            for await info in RevenueCat.Purchases.shared.customerInfoStream {
                onOwned(info.owned)
            }
        }
    }

    func prices(productIds: [String], done: @escaping ([String: String]) -> Void) {
        Task {
            let products = await store.products(productIds)
            let prices = products.map { ($0.productIdentifier, $0.localizedPriceString) }
            done(Dictionary(prices, uniquingKeysWith: { first, _ in first }))
        }
    }

    func buy(productId: String, done: @escaping (StoreOutcome, Set<String>?) -> Void) {
        Task {
            let products = await store.products([productId])
            guard let product = products.first(where: { $0.productIdentifier == productId }) else {
                return done(.unavailable, nil)
            }
            do {
                let result = try await store.purchase(product: product)
                if result.userCancelled {
                    done(.cancelled, nil)
                } else {
                    done(.bought, result.customerInfo.owned)
                }
            } catch {
                done(Self.outcome(of: error), nil)
            }
        }
    }

    func restore(done: @escaping (Set<String>?) -> Void) {
        Task {
            done(try? await store.restorePurchases().owned)
        }
    }

    private static func outcome(of error: Error) -> StoreOutcome {
        switch error as? RevenueCat.ErrorCode {
        case .purchaseCancelledError: return .cancelled
        // Ask to Buy: a grown-up approves it later, and `customerInfoStream` delivers it.
        case .paymentPendingError: return .pending
        // Screen Time: In-app purchases, Don't allow.
        case .purchaseNotAllowedError: return .notAllowed
        default: return .unavailable
        }
    }
}

private extension CustomerInfo {
    /// The stories this customer owns: the active entitlements' identifiers, one per paid story, named after it.
    var owned: Set<String> { Set(entitlements.active.keys) }
}
