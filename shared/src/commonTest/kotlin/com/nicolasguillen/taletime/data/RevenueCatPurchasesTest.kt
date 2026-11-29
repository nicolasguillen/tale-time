package com.nicolasguillen.taletime.data

import com.nicolasguillen.taletime.domain.Product
import com.nicolasguillen.taletime.domain.PurchaseResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** RevenueCat's SDK as a [StoreClient] reports it: answers right away, like the SDK's cache. */
private class FakeStoreClient(
    var prices: Map<String, String> = emptyMap(),
    var outcome: StoreOutcome = StoreOutcome.BOUGHT,
    var onTheAccount: Set<String>? = emptySet(),
) : StoreClient {
    var apiKey: String? = null
    lateinit var onOwned: (Set<String>) -> Unit
    private var owned = emptySet<String>()

    override fun start(
        apiKey: String,
        onOwned: (Set<String>) -> Unit,
    ) {
        this.apiKey = apiKey
        this.onOwned = onOwned
    }

    override fun prices(
        productIds: List<String>,
        done: (Map<String, String>) -> Unit,
    ) = done(prices.filterKeys { it in productIds })

    override fun buy(
        productId: String,
        done: (StoreOutcome, Set<String>?) -> Unit,
    ) {
        if (outcome == StoreOutcome.BOUGHT) owned = owned + productId.removePrefix("story.")
        done(outcome, owned.takeIf { outcome == StoreOutcome.BOUGHT })
    }

    override fun restore(done: (Set<String>?) -> Unit) = done(onTheAccount)
}

class RevenueCatPurchasesTest {
    @Test
    fun itStartsTheStoreWithTheKeyAndFollowsWhatIsOwned() {
        val client = FakeStoreClient()
        val purchases = RevenueCatPurchases(client, RevenueCatKeys.TEST_STORE)
        assertEquals(RevenueCatKeys.TEST_STORE, client.apiKey)
        assertEquals(emptySet(), purchases.owned.value)
        // An Ask to Buy approved while the app was closed, delivered at launch.
        client.onOwned(setOf("noelia-and-the-baby-squirrel"))
        assertEquals(setOf("noelia-and-the-baby-squirrel"), purchases.owned.value)
    }

    @Test
    fun debugBuildsBuyFromTheTestStore() {
        assertEquals(RevenueCatKeys.TEST_STORE, RevenueCatKeys.forBuild(debug = true))
        assertEquals(platformStoreKey, RevenueCatKeys.forBuild(debug = false))
    }

    @Test
    fun pricesKeepTheOrderAskedAndLeaveOutUnknownProducts() =
        runTest {
            val client = FakeStoreClient(prices = mapOf("story.b" to "€1.99", "story.a" to "€2.99"))
            val purchases = RevenueCatPurchases(client, "key")
            assertEquals(
                listOf(Product("story.a", "€2.99"), Product("story.b", "€1.99")),
                purchases.products(listOf("story.a", "story.unknown", "story.b")),
            )
            assertEquals(emptyList(), purchases.products(emptyList()))
        }

    @Test
    fun aPurchaseUnlocksItsStoryRightAway() =
        runTest {
            val purchases = RevenueCatPurchases(FakeStoreClient(), "key")
            assertEquals(PurchaseResult.Bought, purchases.buy("story.tiny"))
            assertEquals(setOf("tiny"), purchases.owned.value)
        }

    @Test
    fun everyOutcomeMapsToAResult() =
        runTest {
            val client = FakeStoreClient()
            val purchases = RevenueCatPurchases(client, "key")
            val results =
                StoreOutcome.entries.associateWith { outcome ->
                    client.outcome = outcome
                    purchases.buy("story.tiny")
                }
            assertEquals(
                mapOf(
                    StoreOutcome.BOUGHT to PurchaseResult.Bought,
                    StoreOutcome.CANCELLED to PurchaseResult.Cancelled,
                    StoreOutcome.PENDING to PurchaseResult.Pending,
                    StoreOutcome.NOT_ALLOWED to PurchaseResult.Unavailable(notAllowed = true),
                    StoreOutcome.UNAVAILABLE to PurchaseResult.Unavailable(),
                ),
                results,
            )
        }

    @Test
    fun restoreBringsBackWhatTheAccountOwns() =
        runTest {
            val client = FakeStoreClient(onTheAccount = setOf("tiny"))
            val purchases = RevenueCatPurchases(client, "key")
            assertEquals(setOf("tiny"), purchases.restore())
            assertEquals(setOf("tiny"), purchases.owned.value)

            client.onTheAccount = null
            assertNull(purchases.restore(), "the store couldn't answer")
            assertEquals(setOf("tiny"), purchases.owned.value, "what was known stays")
        }
}
