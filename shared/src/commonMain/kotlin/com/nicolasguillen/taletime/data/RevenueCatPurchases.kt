package com.nicolasguillen.taletime.data

import com.nicolasguillen.taletime.domain.Language
import com.nicolasguillen.taletime.domain.Purchases
import com.nicolasguillen.taletime.domain.Subscription
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * RevenueCat's native SDK on one platform (docs/purchases.md, "The SDK"): purchases-android in androidMain
 * (`PlayStoreClient`), purchases-ios in the iOS host (`iosApp/iosApp/RevenueCatStore.swift`). Callbacks rather than
 * suspend functions, so Swift implements it with plain closures; [RevenueCatPurchases] turns them into coroutines. A
 * callback may come on any thread, and comes once.
 *
 * Every implementation configures the SDK with an anonymous user only (no `logIn`, no attributes, no integrations) and
 * device identifier collection off. Nothing is bought through it: RevenueCat's paywall buys by itself
 * ([com.nicolasguillen.taletime.domain.Paywall]), and [start]'s listener hears of it.
 */
interface StoreClient {
    /**
     * Configures the SDK with [apiKey], once, at launch, with its paywall in [language] (a code like "es"). [onCustomer]
     * gets what the store account has as soon as it's known, from the device's cache first, and again after every
     * change: a purchase on the paywall, a restore, an Ask to Buy approved while the app was closed, a renewal, a lapse,
     * a refund.
     */
    fun start(
        apiKey: String,
        language: String,
        onCustomer: (StoreCustomer) -> Unit,
    )

    /**
     * The paywall's language from now on (RevenueCat's `overridePreferredUILocale`). A new one throws away the offerings
     * the SDK has in memory and fetches them again; the same one changes nothing.
     */
    fun speak(language: String)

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
 *
 * RevenueCat's paywall speaks the app's language ([languages], from the parents area) from launch on, not only once it
 * opens: a new language makes the SDK fetch its offerings again, and a paywall opened then waits for the network
 * instead of drawing what the SDK fetched at launch (docs/purchases.md, "The paywall").
 */
class RevenueCatPurchases(
    private val client: StoreClient,
    apiKey: String,
    languages: Flow<Language>,
    scope: CoroutineScope,
) : Purchases {
    private val current = MutableStateFlow(Subscription())
    override val subscription: StateFlow<Subscription> = current.asStateFlow()

    init {
        // The default until the settings are read: what most families keep, so it's usually right from the start.
        client.start(apiKey, Language.DEFAULT.code) { current.value = it.subscription }
        scope.launch { languages.distinctUntilChanged().collect { client.speak(it.code) } }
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

/** Waits for a callback that comes once, on any thread. */
private suspend fun <T> await(call: (done: (T) -> Unit) -> Unit): T =
    suspendCancellableCoroutine { continuation ->
        call { value -> if (continuation.isActive) continuation.resume(value) }
    }
