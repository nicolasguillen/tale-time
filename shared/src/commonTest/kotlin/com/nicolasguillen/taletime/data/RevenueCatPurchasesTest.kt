package com.nicolasguillen.taletime.data

import com.nicolasguillen.taletime.domain.Period
import com.nicolasguillen.taletime.domain.PeriodUnit
import com.nicolasguillen.taletime.domain.Plan
import com.nicolasguillen.taletime.domain.PurchaseResult
import com.nicolasguillen.taletime.domain.Subscription
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** RevenueCat's SDK as a [StoreClient] reports it: answers right away, like the SDK's cache. */
private class FakeStoreClient(
    var plans: List<StorePlan> = emptyList(),
    var outcome: StoreOutcome = StoreOutcome.SUBSCRIBED,
    var onTheAccount: StoreCustomer? = NOBODY,
) : StoreClient {
    var apiKey: String? = null
    lateinit var onCustomer: (StoreCustomer) -> Unit
    var subscribedTo: String? = null

    override fun start(
        apiKey: String,
        onCustomer: (StoreCustomer) -> Unit,
    ) {
        this.apiKey = apiKey
        this.onCustomer = onCustomer
    }

    override fun plans(done: (List<StorePlan>) -> Unit) = done(plans)

    override fun subscribe(
        planId: String,
        done: (StoreOutcome, StoreCustomer?) -> Unit,
    ) {
        subscribedTo = planId
        done(outcome, SUBSCRIBER.takeIf { outcome == StoreOutcome.SUBSCRIBED })
    }

    override fun restore(done: (StoreCustomer?) -> Unit) = done(onTheAccount)
}

private val NOBODY = StoreCustomer(emptySet(), null)
private const val MANAGE = "https://play.google.com/store/account/subscriptions"
private val SUBSCRIBER = StoreCustomer(setOf(RevenueCatPurchases.ENTITLEMENT), MANAGE)

class RevenueCatPurchasesTest {
    @Test
    fun itStartsTheStoreWithTheKeyAndFollowsTheSubscription() {
        val client = FakeStoreClient()
        val purchases = RevenueCatPurchases(client, RevenueCatKeys.TEST_STORE)
        assertEquals(RevenueCatKeys.TEST_STORE, client.apiKey)
        assertEquals(Subscription(), purchases.subscription.value)
        // An Ask to Buy approved while the app was closed, delivered at launch.
        client.onCustomer(SUBSCRIBER)
        assertEquals(Subscription(active = true, manageUrl = MANAGE), purchases.subscription.value)
        // It lapsed, or was refunded.
        client.onCustomer(NOBODY)
        assertFalse(purchases.subscription.value.active)
    }

    @Test
    fun onlyTheSubscriptionsEntitlementOpensTheStories() {
        val client = FakeStoreClient()
        val purchases = RevenueCatPurchases(client, "key")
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
        val purchases = RevenueCatPurchases(client, "key")
        client.onCustomer(SUBSCRIBER)
        assertFalse(purchases.subscription.value.lifetime, "a subscription renews, or ends")
        val entitlement = setOf(RevenueCatPurchases.ENTITLEMENT)
        client.onCustomer(StoreCustomer(entitlement, manageUrl = null, forever = entitlement))
        assertEquals(Subscription(active = true, lifetime = true), purchases.subscription.value)
    }

    @Test
    fun plansComeShortestFirstThenLifetimeWithoutWhatTheAppCantRead() =
        runTest {
            val client =
                FakeStoreClient(
                    plans =
                        listOf(
                            StorePlan("\$rc_lifetime", "€29.99", period = null, trial = null),
                            StorePlan("\$rc_annual", "€39.99", "P1Y", trial = "P7D"),
                            StorePlan("odd", "€1.00", "every now and then", trial = null),
                            StorePlan("\$rc_monthly", "€4.99", "P1M", trial = null),
                        ),
                )
            assertEquals(
                listOf(
                    Plan("\$rc_monthly", "€4.99", Period(1, PeriodUnit.MONTH)),
                    Plan("\$rc_annual", "€39.99", Period(1, PeriodUnit.YEAR), trial = Period(7, PeriodUnit.DAY)),
                    Plan("\$rc_lifetime", "€29.99", period = null),
                ),
                RevenueCatPurchases(client, "key").plans(),
            )
        }

    @Test
    fun periodsAreReadAsBothStoresWriteThem() {
        assertEquals(Period(1, PeriodUnit.MONTH), Period.parse("P1M"))
        assertEquals(Period(1, PeriodUnit.YEAR), Period.parse("P1Y"))
        assertEquals(Period(2, PeriodUnit.WEEK), Period.parse("P2W"))
        assertEquals(Period(3, PeriodUnit.DAY), Period.parse("P3D"))
        for (unreadable in listOf("", "P", "P0M", "1M", "P1M2D", "PT1H")) assertNull(Period.parse(unreadable), unreadable)
    }

    @Test
    fun subscribingOpensTheStoriesRightAway() =
        runTest {
            val client = FakeStoreClient()
            val purchases = RevenueCatPurchases(client, "key")
            assertEquals(PurchaseResult.Subscribed, purchases.subscribe("\$rc_monthly"))
            assertEquals("\$rc_monthly", client.subscribedTo)
            assertTrue(purchases.subscription.value.active)
        }

    @Test
    fun everyOutcomeMapsToAResult() =
        runTest {
            val client = FakeStoreClient()
            val purchases = RevenueCatPurchases(client, "key")
            val results =
                StoreOutcome.entries.associateWith { outcome ->
                    client.outcome = outcome
                    purchases.subscribe("\$rc_monthly")
                }
            assertEquals(
                mapOf(
                    StoreOutcome.SUBSCRIBED to PurchaseResult.Subscribed,
                    StoreOutcome.CANCELLED to PurchaseResult.Cancelled,
                    StoreOutcome.PENDING to PurchaseResult.Pending,
                    StoreOutcome.NOT_ALLOWED to PurchaseResult.Unavailable(notAllowed = true),
                    StoreOutcome.UNAVAILABLE to PurchaseResult.Unavailable(),
                ),
                results,
            )
        }

    @Test
    fun restoreSaysWhetherTheAccountIsSubscribed() =
        runTest {
            val client = FakeStoreClient(onTheAccount = NOBODY)
            val purchases = RevenueCatPurchases(client, "key")
            assertEquals(false, purchases.restore())

            client.onTheAccount = SUBSCRIBER
            assertEquals(true, purchases.restore())
            assertTrue(purchases.subscription.value.active)

            client.onTheAccount = null
            assertNull(purchases.restore(), "the store couldn't answer")
            assertTrue(purchases.subscription.value.active, "what was known stays")
        }
}
