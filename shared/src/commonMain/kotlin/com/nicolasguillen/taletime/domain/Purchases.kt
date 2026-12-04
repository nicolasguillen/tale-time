package com.nicolasguillen.taletime.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class PeriodUnit { DAY, WEEK, MONTH, YEAR }

/** A length of time as the stores count it: how often a subscription renews, or how long its free trial lasts. */
data class Period(
    val count: Int,
    val unit: PeriodUnit,
) {
    /** About how many days it lasts, to put periods in order. */
    val days: Int
        get() =
            count *
                when (unit) {
                    PeriodUnit.DAY -> 1
                    PeriodUnit.WEEK -> 7
                    PeriodUnit.MONTH -> 30
                    PeriodUnit.YEAR -> 365
                }

    companion object {
        private val ISO = Regex("""P(\d+)([DWMY])""")

        /** "P1M", "P1Y", "P7D", "P2W": ISO 8601, as both stores write a period. Null for anything else. */
        fun parse(iso: String): Period? {
            val match = ISO.matchEntire(iso) ?: return null
            val count = match.groupValues[1].toIntOrNull()?.takeIf { it > 0 } ?: return null
            val unit =
                when (match.groupValues[2]) {
                    "D" -> PeriodUnit.DAY
                    "W" -> PeriodUnit.WEEK
                    "M" -> PeriodUnit.MONTH
                    else -> PeriodUnit.YEAR
                }
            return Period(count, unit)
        }
    }
}

/**
 * One way to open every story, as the store sells it: a subscription that renews, or lifetime, paid once.
 *
 * @property id the plan's package in RevenueCat's current offering (docs/purchases.md).
 * @property price what each period costs, or lifetime's one payment, as the store writes it in the family's currency.
 * @property period how often it renews, or null for lifetime (one payment, no renewal).
 * @property trial the free trial this store account gets first, or null when it gets none (or had one already).
 */
data class Plan(
    val id: String,
    val price: String,
    val period: Period?,
    val trial: Period? = null,
) {
    val lifetime: Boolean get() = period == null
}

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

sealed interface PurchaseResult {
    /** Subscribed, or lifetime bought: every story is open. */
    data object Subscribed : PurchaseResult

    data object Cancelled : PurchaseResult

    /**
     * Waiting for a grown-up's approval (Ask to Buy on a child's Apple account) or for a payment that clears later
     * (some Google Play payment methods). The stories open by themselves once it goes through: [Purchases.subscription]
     * changes.
     */
    data object Pending : PurchaseResult

    /**
     * The store can't sell right now: offline, the store not reachable, the plan not sold in this country.
     *
     * @property notAllowed purchases are turned off on this device (Screen Time, Google Play's parental controls).
     */
    data class Unavailable(
        val notAllowed: Boolean = false,
    ) : PurchaseResult
}

/**
 * The App Store and Google Play, through RevenueCat (docs/purchases.md). A monthly subscription or lifetime, paid once,
 * opens every story that isn't free; nothing else is sold, and no story is sold on its own. Every call starts behind the parental gate. RevenueCat knows the
 * family only by a random ID; it validates the subscription with the store and keeps what this store account has.
 */
interface Purchases {
    /** This store account's subscription, from the device's cache first, then every change (a renewal, a lapse, a refund). */
    val subscription: Flow<Subscription>

    /** The plans on offer: the ones that renew, the shortest first, then lifetime; empty when the store can't answer. */
    suspend fun plans(): List<Plan>

    /** Subscribes to the plan [planId] ([Plan.id]), or buys it when it's lifetime. */
    suspend fun subscribe(planId: String): PurchaseResult

    /**
     * Asks the store again what this account has (a new device, a reinstall), only when a grown-up taps the button.
     *
     * @return whether every story is open now (a subscription or lifetime), or null when the store couldn't answer.
     */
    suspend fun restore(): Boolean?
}

/** No store at all (tests): no subscription and nothing to buy, so subscription stories stay locked. */
class UnavailablePurchases : Purchases {
    private val none = MutableStateFlow(Subscription())
    override val subscription: StateFlow<Subscription> = none

    override suspend fun plans(): List<Plan> = emptyList()

    override suspend fun subscribe(planId: String): PurchaseResult = PurchaseResult.Unavailable()

    override suspend fun restore(): Boolean? = null
}
