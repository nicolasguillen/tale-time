package com.nicolasguillen.taletime.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * What this store account has: a subscription, lifetime, or nothing.
 *
 * @property active every subscription story is open (subscribed, or lifetime bought).
 * @property lifetime open for good: lifetime was bought, and nothing renews or ends.
 * @property manageUrl the store's page where a grown-up changes or cancels a subscription, once the store has given one.
 */
data class Subscription(
    val active: Boolean = false,
    val lifetime: Boolean = false,
    val manageUrl: String? = null,
)

/**
 * The App Store and Google Play, through RevenueCat (docs/purchases.md). A monthly subscription or lifetime, paid once,
 * opens every story that isn't free; nothing else is sold, and no story is sold on its own. The app buys through
 * RevenueCat's [Paywall], behind the parental gate, and hears of it here. RevenueCat knows the family only by a random
 * ID; it validates the subscription with the store and keeps what this store account has.
 */
interface Purchases {
    /**
     * This store account's subscription, from the device's cache first, then every change (a purchase on the paywall,
     * an Ask to Buy approved, a renewal, a lapse, a refund).
     */
    val subscription: Flow<Subscription>

    /**
     * Asks the store again what this account has (a new device, a reinstall), only when a grown-up taps the button.
     *
     * @return whether every story is open now (a subscription or lifetime), or null when the store couldn't answer.
     */
    suspend fun restore(): Boolean?
}

/** No store at all (tests): no subscription, so subscription stories stay locked. */
class UnavailablePurchases : Purchases {
    private val none = MutableStateFlow(Subscription())
    override val subscription: StateFlow<Subscription> = none

    override suspend fun restore(): Boolean? = null
}
