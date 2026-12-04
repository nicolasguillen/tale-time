package com.nicolasguillen.taletime.data

import com.nicolasguillen.taletime.domain.Language
import com.nicolasguillen.taletime.domain.Subscription
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** RevenueCat's SDK as a [StoreClient] reports it: answers right away, like the SDK's cache. */
private class FakeStoreClient(
    var onTheAccount: StoreCustomer? = NOBODY,
) : StoreClient {
    var apiKey: String? = null
    var startedIn: String? = null
    val spoken = mutableListOf<String>()
    lateinit var onCustomer: (StoreCustomer) -> Unit

    override fun start(
        apiKey: String,
        language: String,
        onCustomer: (StoreCustomer) -> Unit,
    ) {
        this.apiKey = apiKey
        startedIn = language
        this.onCustomer = onCustomer
    }

    override fun speak(language: String) {
        spoken += language
    }

    override fun restore(done: (StoreCustomer?) -> Unit) = done(onTheAccount)
}

private val NOBODY = StoreCustomer(emptySet(), null)
private const val MANAGE = "https://play.google.com/store/account/subscriptions"
private val SUBSCRIBER = StoreCustomer(setOf(RevenueCatPurchases.ENTITLEMENT), MANAGE)

/** Unconfined: the app's language reaches the store as soon as it changes. */
private fun purchases(
    client: StoreClient,
    apiKey: String = "key",
    languages: Flow<Language> = flowOf(Language.DEFAULT),
) = RevenueCatPurchases(client, apiKey, languages, CoroutineScope(Dispatchers.Unconfined))

class RevenueCatPurchasesTest {
    @Test
    fun itStartsTheStoreWithTheKeyAndFollowsTheSubscription() {
        val client = FakeStoreClient()
        val purchases = purchases(client, RevenueCatKeys.TEST_STORE)
        assertEquals(RevenueCatKeys.TEST_STORE, client.apiKey)
        assertEquals(Subscription(), purchases.subscription.value)
        // A purchase on the paywall, or an Ask to Buy approved while the app was closed, delivered at launch.
        client.onCustomer(SUBSCRIBER)
        assertEquals(Subscription(active = true, manageUrl = MANAGE), purchases.subscription.value)
        // It lapsed, or was refunded.
        client.onCustomer(NOBODY)
        assertFalse(purchases.subscription.value.active)
    }

    @Test
    fun thePaywallSpeaksTheAppsLanguageFromLaunch() {
        val client = FakeStoreClient()
        val languages = MutableStateFlow(Language.DEFAULT)
        purchases(client, languages = languages)
        assertEquals(Language.DEFAULT.code, client.startedIn, "configured in the default, before the settings are read")
        // The settings read: the default again, which changes nothing in the SDK.
        assertEquals(listOf(Language.DEFAULT.code), client.spoken)
        // A grown-up picks English in the parents area, long before any paywall opens.
        languages.value = Language.ENGLISH
        assertEquals(listOf(Language.DEFAULT.code, Language.ENGLISH.code), client.spoken)
    }

    @Test
    fun onlyTheSubscriptionsEntitlementOpensTheStories() {
        val client = FakeStoreClient()
        val purchases = purchases(client)
        client.onCustomer(StoreCustomer(setOf("noelia-and-the-baby-squirrel"), null))
        assertFalse(purchases.subscription.value.active, "an entitlement from the one-time purchases of 2026-11")
    }

    @Test
    fun debugBuildsSubscribeInTheTestStore() {
        assertEquals(RevenueCatKeys.TEST_STORE, RevenueCatKeys.forBuild(debug = true))
        assertEquals(platformStoreKey, RevenueCatKeys.forBuild(debug = false))
    }

    @Test
    fun lifetimeOpensTheStoriesForGood() {
        val client = FakeStoreClient()
        val purchases = purchases(client)
        client.onCustomer(SUBSCRIBER)
        assertFalse(purchases.subscription.value.lifetime, "a subscription renews, or ends")
        val entitlement = setOf(RevenueCatPurchases.ENTITLEMENT)
        client.onCustomer(StoreCustomer(entitlement, manageUrl = null, forever = entitlement))
        assertEquals(Subscription(active = true, lifetime = true), purchases.subscription.value)
    }

    @Test
    fun restoreSaysWhetherTheAccountIsSubscribed() =
        runTest {
            val client = FakeStoreClient(onTheAccount = NOBODY)
            val purchases = purchases(client)
            assertEquals(false, purchases.restore())

            client.onTheAccount = SUBSCRIBER
            assertEquals(true, purchases.restore())
            assertTrue(purchases.subscription.value.active)

            client.onTheAccount = null
            assertNull(purchases.restore(), "the store couldn't answer")
            assertTrue(purchases.subscription.value.active, "what was known stays")
        }
}
