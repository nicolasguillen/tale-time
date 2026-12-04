package com.nicolasguillen.taletime.data

import com.nicolasguillen.taletime.domain.Period
import com.nicolasguillen.taletime.domain.Plan
import com.nicolasguillen.taletime.domain.PurchaseResult
import com.nicolasguillen.taletime.domain.Purchases
import com.nicolasguillen.taletime.domain.Subscription
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * RevenueCat's native SDK on one platform (docs/purchases.md, "The SDK"): purchases-android in androidMain
 * (`PlayStoreClient`), purchases-ios in the iOS host (`iosApp/iosApp/RevenueCatStore.swift`). Callbacks rather than
 * suspend functions, so Swift implements it with plain closures; [RevenueCatPurchases] turns them into coroutines. A
 * callback may come on any thread, and comes once.
 *
 * Every implementation configures the SDK with an anonymous user only (no `logIn`, no attributes, no integrations) and
 * device identifier collection off.
 */
interface StoreClient {
    /**
     * Configures the SDK with [apiKey], once, at launch. [onCustomer] gets what the store account has as soon as it's
     * known, from the device's cache first, and again after every change: a subscription, a restore, an Ask to Buy
     * approved while the app was closed, a renewal, a lapse, a refund.
     */
    fun start(
        apiKey: String,
        onCustomer: (StoreCustomer) -> Unit,
    )

    /** [done] gets the plans of RevenueCat's current offering: empty when the store can't answer. */
    fun plans(done: (List<StorePlan>) -> Unit)

    /** Subscribes to the plan [planId]. [done] gets the outcome and, once [StoreOutcome.SUBSCRIBED], the customer. */
    fun subscribe(
        planId: String,
        done: (StoreOutcome, StoreCustomer?) -> Unit,
    )

    /** Restores the store account's purchases. [done] gets the customer, or null when the store couldn't answer. */
    fun restore(done: (StoreCustomer?) -> Unit)
}

/**
 * What RevenueCat knows of this store account.
 *
 * @property entitlements the identifiers of its active entitlements: [RevenueCatPurchases.ENTITLEMENT] while it's
 *   subscribed or bought lifetime.
 * @property manageUrl the store's page to change or cancel the subscription, or null.
 * @property forever the active entitlements with no expiry date: a lifetime purchase.
 */
data class StoreCustomer(
    val entitlements: Set<String>,
    val manageUrl: String?,
    val forever: Set<String> = emptySet(),
)

/**
 * A package of RevenueCat's current offering.
 *
 * @property planId the package's identifier (`$rc_monthly`, `$rc_annual`).
 * @property price as the store writes it.
 * @property period how often it renews, in ISO 8601 ("P1M", "P1Y"), or null for a one-time purchase: lifetime.
 * @property trial the free trial this store account would get first, in ISO 8601 ("P7D"), or null.
 */
data class StorePlan(
    val planId: String,
    val price: String,
    val period: String?,
    val trial: String?,
)

/** How a purchase ended, as a [StoreClient] reports it. */
enum class StoreOutcome {
    SUBSCRIBED,
    CANCELLED,

    /** Ask to Buy, or a payment that clears later: see [PurchaseResult.Pending]. */
    PENDING,

    /** Purchases are turned off on the device (Screen Time, Play's parental controls). */
    NOT_ALLOWED,

    /** Offline, the store not reachable, the plan not sold here, anything else. */
    UNAVAILABLE,
}

/**
 * RevenueCat's public SDK keys (docs/purchases.md, "What exists in RevenueCat"). They're made to ship inside apps: they
 * can only read and make purchases for the anonymous user. RevenueCat's secret keys never go into the app.
 */
object RevenueCatKeys {
    /** RevenueCat's simulated store: purchases are a dialog, nothing is paid. Debug builds only. */
    const val TEST_STORE = "test_efXxLBcriPJqgOuaLiluzunzmjO"
    const val APP_STORE = "appl_DCtBVaBElqorQXWyMaCFDNgZXlT"
    const val PLAY_STORE = "goog_ZVWWHNOvtJrnjZsqDevMwIwhCsG"

    /**
     * Debug builds subscribe in the Test Store, on any device or simulator. Release builds (TestFlight and Play's
     * testing tracks included) subscribe in the real store, which charges nothing to sandbox and license testers.
     */
    fun forBuild(debug: Boolean): String = if (debug) TEST_STORE else platformStoreKey
}

/** [RevenueCatKeys.APP_STORE] on iOS, [RevenueCatKeys.PLAY_STORE] on Android. */
internal expect val platformStoreKey: String

/**
 * [Purchases] through RevenueCat. Created once, at launch (App): a subscription that went through while the app was
 * closed arrives then, and RevenueCat has to be listening.
 */
class RevenueCatPurchases(
    private val client: StoreClient,
    apiKey: String,
) : Purchases {
    private val current = MutableStateFlow(Subscription())
    override val subscription: StateFlow<Subscription> = current.asStateFlow()

    init {
        client.start(apiKey) { current.value = it.subscription }
    }

    override suspend fun plans(): List<Plan> = await(client::plans).mapNotNull { it.plan }.sortedBy { it.period?.days ?: Int.MAX_VALUE }

    override suspend fun subscribe(planId: String): PurchaseResult {
        val (outcome, customer) = await { done -> client.subscribe(planId) { outcome, customer -> done(outcome to customer) } }
        customer?.let { current.value = it.subscription }
        return when (outcome) {
            StoreOutcome.SUBSCRIBED -> PurchaseResult.Subscribed
            StoreOutcome.CANCELLED -> PurchaseResult.Cancelled
            StoreOutcome.PENDING -> PurchaseResult.Pending
            StoreOutcome.NOT_ALLOWED -> PurchaseResult.Unavailable(notAllowed = true)
            StoreOutcome.UNAVAILABLE -> PurchaseResult.Unavailable()
        }
    }

    override suspend fun restore(): Boolean? = await(client::restore)?.subscription?.also { current.value = it }?.active

    companion object {
        /** The one entitlement in RevenueCat: every plan unlocks it, the monthly subscription and lifetime alike. */
        const val ENTITLEMENT = "subscription"
    }
}

private val StoreCustomer.subscription: Subscription
    get() =
        Subscription(
            active = RevenueCatPurchases.ENTITLEMENT in entitlements,
            lifetime = RevenueCatPurchases.ENTITLEMENT in forever,
            manageUrl = manageUrl,
        )

/** A plan the app can show: lifetime without a period, or null for a period it can't read. */
private val StorePlan.plan: Plan?
    get() {
        val period = period ?: return Plan(planId, price, period = null)
        return Period.parse(period)?.let { Plan(planId, price, it, trial?.let(Period::parse)) }
    }

/** Waits for a callback that comes once, on any thread. */
private suspend fun <T> await(call: (done: (T) -> Unit) -> Unit): T =
    suspendCancellableCoroutine { continuation ->
        call { value -> if (continuation.isActive) continuation.resume(value) }
    }
