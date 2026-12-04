import Foundation
import RevenueCat
import Shared

/// RevenueCat on iOS (purchases-ios, through Swift Package Manager) for the Kotlin side's `StoreClient`: the App Store
/// in release builds, RevenueCat's Test Store in debug builds (the Kotlin side picks the key). It sells one thing, every
/// story, through the plans of RevenueCat's current offering: a monthly subscription and lifetime (a non-consumable,
/// paid once). See docs/purchases.md.
///
/// An anonymous user only: no `logIn`, no attributes, no integrations. `.manualOnly` stops the device identifier
/// (IDFV) that purchases-ios otherwise sends with every request: Apple's Kids category allows no device information
/// sent to third parties (App Review Guideline 1.3).
final class RevenueCatStore: NSObject, StoreClient {
    private var store: RevenueCat.Purchases { RevenueCat.Purchases.shared }

    func start(apiKey: String, onCustomer: @escaping (StoreCustomer) -> Void) {
        #if DEBUG
        RevenueCat.Purchases.logLevel = .debug
        #endif
        RevenueCat.Purchases.configure(
            with: Configuration.Builder(withAPIKey: apiKey)
                .with(deviceIdentifierCollectionMode: .manualOnly)
                // The App Store's messages (a payment to fix, a price rise to accept) would pop up over a child's
                // story: Apple tells the grown-up itself, by email and in the store.
                .with(showStoreMessagesAutomatically: false)
                .build()
        )
        // The cached customer info first, then every change: a subscription, a restore, Ask to Buy approved, a
        // renewal, a lapse, a refund.
        Task {
            for await info in RevenueCat.Purchases.shared.customerInfoStream {
                onCustomer(info.customer)
            }
        }
    }

    func plans(done: @escaping ([StorePlan]) -> Void) {
        Task {
            var plans: [StorePlan] = []
            for package in await packages() {
                let product = package.storeProduct
                // No period: lifetime, a non-consumable paid once. Nothing else is sold.
                guard product.subscriptionPeriod != nil || product.productType == .nonConsumable else { continue }
                plans.append(StorePlan(
                    planId: package.identifier,
                    price: product.localizedPriceString,
                    period: product.subscriptionPeriod?.iso8601,
                    trial: await freeTrial(of: product)?.iso8601
                ))
            }
            done(plans)
        }
    }

    func subscribe(planId: String, done: @escaping (StoreOutcome, StoreCustomer?) -> Void) {
        Task {
            guard let package = await packages().first(where: { $0.identifier == planId }) else {
                return done(.unavailable, nil)
            }
            do {
                let result = try await store.purchase(package: package)
                if result.userCancelled {
                    done(.cancelled, nil)
                } else {
                    done(.subscribed, result.customerInfo.customer)
                }
            } catch {
                done(Self.outcome(of: error), nil)
            }
        }
    }

    func restore(done: @escaping (StoreCustomer?) -> Void) {
        Task {
            done(try? await store.restorePurchases().customer)
        }
    }

    /// The packages of the current offering (the Kotlin side puts them in order).
    private func packages() async -> [Package] {
        (try? await store.offerings())?.current?.availablePackages ?? []
    }

    /// The free trial this account would get: the product's introductory offer, if it's free and the account is
    /// eligible (it never had one in this subscription group).
    private func freeTrial(of product: StoreProduct) async -> SubscriptionPeriod? {
        guard let offer = product.introductoryDiscount, offer.paymentMode == .freeTrial else { return nil }
        let eligibility = await store.checkTrialOrIntroDiscountEligibility(product: product)
        return eligibility.isEligible ? offer.subscriptionPeriod : nil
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

private extension SubscriptionPeriod {
    /// "P1M", "P1Y", "P7D": how the Kotlin side reads a period.
    var iso8601: String {
        let letter: String
        switch unit {
        case .day: letter = "D"
        case .week: letter = "W"
        case .month: letter = "M"
        case .year: letter = "Y"
        @unknown default: letter = "D"
        }
        return "P\(value)\(letter)"
    }
}
