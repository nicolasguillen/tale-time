package com.nicolasguillen.taletime.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** A store product, with the price the store shows in the family's own currency. */
data class Product(
    val id: String,
    val price: String,
)

sealed interface PurchaseResult {
    data object Bought : PurchaseResult

    data object Cancelled : PurchaseResult

    /**
     * Waiting for a grown-up's approval (Ask to Buy on a child's Apple account) or for a payment that clears later
     * (some Google Play payment methods). The story unlocks by itself once the purchase goes through: [Purchases.owned]
     * changes.
     */
    data object Pending : PurchaseResult

    /**
     * The store can't sell right now: offline, the store not reachable, the product not sold in this country.
     *
     * @property notAllowed purchases are turned off on this device (Screen Time, Google Play's parental controls).
     */
    data class Unavailable(
        val notAllowed: Boolean = false,
    ) : PurchaseResult
}

/**
 * The App Store and Google Play, through RevenueCat (docs/purchases.md), for paid stories: one-time purchases, never
 * subscriptions or consumables. Every call starts behind the parental gate. RevenueCat knows the family only by a
 * random ID; it validates each purchase with the store and keeps what this store account owns.
 */
interface Purchases {
    /** The stories this store account owns: the ids of its active entitlements, one per paid story, named after it. */
    val owned: Flow<Set<String>>

    /** Prices for the products [ids]; products the store doesn't know are left out. */
    suspend fun products(ids: List<String>): List<Product>

    suspend fun buy(productId: String): PurchaseResult

    /**
     * Asks the store again what this account owns (a new device, a reinstall), only when a grown-up taps the button.
     *
     * @return the stories owned now, or null when the store couldn't answer.
     */
    suspend fun restore(): Set<String>?
}

/** No store at all (tests): nothing is owned and nothing can be bought, so paid stories stay locked. */
class UnavailablePurchases : Purchases {
    private val none = MutableStateFlow(emptySet<String>())
    override val owned: StateFlow<Set<String>> = none

    override suspend fun products(ids: List<String>): List<Product> = emptyList()

    override suspend fun buy(productId: String): PurchaseResult = PurchaseResult.Unavailable()

    override suspend fun restore(): Set<String>? = null
}
