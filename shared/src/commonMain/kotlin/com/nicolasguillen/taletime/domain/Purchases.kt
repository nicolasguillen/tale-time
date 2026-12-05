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
 * Whether this version of the app sells the subscription. Not the first one (docs/purchases.md, "Off in v1"): it ships
 * without purchases, RevenueCat is never started, and every story on the shelf is open. Turning it on is the first step
 * of the checklist there. A debug build can sell already, with the agent switch `purchases`.
 */
const val SELLS_SUBSCRIPTION = false

/**
 * Whether RevenueCat starts and the app sells the subscription: once this version does ([SELLS_SUBSCRIPTION]), or when
 * an agent turns it on in a debug build ([agentAsked]), and only if RevenueCat is in the build at all.
 */
fun sellsSubscription(
    revenueCatInTheBuild: Boolean,
    agentAsked: Boolean,
): Boolean = (SELLS_SUBSCRIPTION || agentAsked) && revenueCatInTheBuild

/**
 * The App Store and Google Play, through RevenueCat (docs/purchases.md). A monthly subscription or lifetime, paid once,
 * opens every story that isn't free; nothing else is sold, and no story is sold on its own. The app buys through
 * RevenueCat's [Paywall], behind the parental gate, and hears of it here. RevenueCat knows the family only by a random
 * ID; it validates the subscription with the store and keeps what this store account has.
 */
interface Purchases {
    /**
     * Whether anything is sold. Without it ([NoPurchases]) the shelf shows the free stories and any story on the device,
     * all open, and the parents area has no subscription.
     */
    val selling: Boolean get() = true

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

/**
 * Nothing is sold ([SELLS_SUBSCRIPTION] off, or RevenueCat isn't in this build): RevenueCat is never started, so nothing
 * leaves the device, and every story on the shelf is open (docs/purchases.md, "Off in v1").
 */
class NoPurchases : Purchases {
    override val selling = false
    override val subscription: StateFlow<Subscription> = MutableStateFlow(Subscription())

    override suspend fun restore(): Boolean? = null
}

/** A store that doesn't answer (tests): no subscription, so subscription stories stay locked. */
class UnavailablePurchases : Purchases {
    private val none = MutableStateFlow(Subscription())
    override val subscription: StateFlow<Subscription> = none

    override suspend fun restore(): Boolean? = null
}
