package com.nicolasguillen.taletime.data

import com.nicolasguillen.taletime.domain.Product
import com.nicolasguillen.taletime.domain.PurchaseResult
import com.nicolasguillen.taletime.domain.Purchases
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
     * Configures the SDK with [apiKey], once, at launch. [onOwned] gets the identifiers of the active entitlements (the
     * story ids) as soon as they're known, from the device's cache first, and again after every change: a purchase, a
     * restore, an Ask to Buy approved while the app was closed, a refund.
     */
    fun start(
        apiKey: String,
        onOwned: (Set<String>) -> Unit,
    )

    /** [done] gets product id → the price the store shows, for the products among [productIds] the store knows. */
    fun prices(
        productIds: List<String>,
        done: (Map<String, String>) -> Unit,
    )

    /** Buys [productId]. [done] gets the outcome and, once [StoreOutcome.BOUGHT], the active entitlements. */
    fun buy(
        productId: String,
        done: (StoreOutcome, Set<String>?) -> Unit,
    )

    /** Restores the store account's purchases. [done] gets the active entitlements, or null when the store couldn't answer. */
    fun restore(done: (Set<String>?) -> Unit)
}

/** How a purchase ended, as a [StoreClient] reports it. */
enum class StoreOutcome {
    BOUGHT,
    CANCELLED,

    /** Ask to Buy, or a payment that clears later: see [PurchaseResult.Pending]. */
    PENDING,

    /** Purchases are turned off on the device (Screen Time, Play's parental controls). */
    NOT_ALLOWED,

    /** Offline, the store not reachable, the product not sold here, anything else. */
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
     * Debug builds buy from the Test Store, on any device or simulator. Release builds (TestFlight and Play's testing
     * tracks included) buy from the real store, which charges nothing to sandbox and license testers.
     */
    fun forBuild(debug: Boolean): String = if (debug) TEST_STORE else platformStoreKey
}

/** [RevenueCatKeys.APP_STORE] on iOS, [RevenueCatKeys.PLAY_STORE] on Android. */
internal expect val platformStoreKey: String

/**
 * [Purchases] through RevenueCat. Created once, at launch (App): purchases that finished while the app was closed arrive
 * then, and RevenueCat has to be listening.
 */
class RevenueCatPurchases(
    private val client: StoreClient,
    apiKey: String,
) : Purchases {
    private val active = MutableStateFlow(emptySet<String>())
    override val owned: StateFlow<Set<String>> = active.asStateFlow()

    init {
        client.start(apiKey) { active.value = it }
    }

    override suspend fun products(ids: List<String>): List<Product> {
        if (ids.isEmpty()) return emptyList()
        val prices = await { done -> client.prices(ids, done) }
        return ids.mapNotNull { id -> prices[id]?.let { Product(id, it) } }
    }

    override suspend fun buy(productId: String): PurchaseResult {
        val (outcome, owned) = await { done -> client.buy(productId) { outcome, owned -> done(outcome to owned) } }
        owned?.let { active.value = it }
        return when (outcome) {
            StoreOutcome.BOUGHT -> PurchaseResult.Bought
            StoreOutcome.CANCELLED -> PurchaseResult.Cancelled
            StoreOutcome.PENDING -> PurchaseResult.Pending
            StoreOutcome.NOT_ALLOWED -> PurchaseResult.Unavailable(notAllowed = true)
            StoreOutcome.UNAVAILABLE -> PurchaseResult.Unavailable()
        }
    }

    override suspend fun restore(): Set<String>? = await(client::restore)?.also { active.value = it }
}

/** Waits for a callback that comes once, on any thread. */
private suspend fun <T> await(call: (done: (T) -> Unit) -> Unit): T =
    suspendCancellableCoroutine { continuation ->
        call { value -> if (continuation.isActive) continuation.resume(value) }
    }
