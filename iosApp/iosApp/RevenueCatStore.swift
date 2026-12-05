// Only with RevenueCat in the build (TALETIME_PURCHASES=YES xcodegen generate, docs/purchases.md, "Off in v1").
#if PURCHASES
import Foundation
import RevenueCat
import Shared

/// RevenueCat on iOS (purchases-ios, through Swift Package Manager) for the Kotlin side's `StoreClient`: the App Store
/// in release builds, RevenueCat's Test Store in debug builds (the Kotlin side picks the key). It tells the Kotlin side
/// what the store account has, and restores. The purchases themselves (a monthly subscription, or lifetime, a
/// non-consumable paid once) are made on RevenueCat's paywall (`RevenueCatPaywall`). See docs/purchases.md.
///
/// An anonymous user only: no `logIn`, no attributes, no integrations. `.manualOnly` stops the device identifier
/// (IDFV) that purchases-ios otherwise sends with every request: Apple's Kids category allows no device information
/// sent to third parties (App Review Guideline 1.3).
final class RevenueCatStore: NSObject, StoreClient {
    private var store: RevenueCat.Purchases { RevenueCat.Purchases.shared }

    func start(apiKey: String, language: String, onCustomer: @escaping (StoreCustomer) -> Void) {
        #if DEBUG
        RevenueCat.Purchases.logLevel = .debug
        #endif
        RevenueCat.Purchases.configure(
            with: Configuration.Builder(withAPIKey: apiKey)
                .with(deviceIdentifierCollectionMode: .manualOnly)
                // The paywall in the app's language, so the offerings fetched now are the ones it opens on.
                .with(preferredUILocaleOverride: language)
                // The App Store's messages (a payment to fix, a price rise to accept) would pop up over a child's
                // story: Apple tells the grown-up itself, by email and in the store.
                .with(showStoreMessagesAutomatically: false)
                .build()
        )
        // The cached customer info first, then every change: a purchase on the paywall, a restore, Ask to Buy
        // approved, a renewal, a lapse, a refund.
        Task {
            for await info in RevenueCat.Purchases.shared.customerInfoStream {
                onCustomer(info.customer)
            }
        }
    }

    func speak(language: String) {
        DispatchQueue.main.async {
            RevenueCat.Purchases.shared.overridePreferredUILocale(language)
        }
    }

    func restore(done: @escaping (StoreCustomer?) -> Void) {
        Task {
            done(try? await store.restorePurchases().customer)
        }
    }
}

private extension CustomerInfo {
    /// The active entitlements (`subscription` while subscribed or after lifetime), the store's page to manage the
    /// subscription, and the entitlements that never expire (lifetime).
    var customer: StoreCustomer {
        StoreCustomer(
            entitlements: Set(entitlements.active.keys),
            manageUrl: managementURL?.absoluteString,
            forever: Set(entitlements.active.filter { $0.value.expirationDate == nil }.keys)
        )
    }
}
#endif
