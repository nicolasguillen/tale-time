package com.nicolasguillen.taletime.data

import android.app.Activity
import android.content.Context
import android.util.Log
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.DeviceIdentifierCollectionMode
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.PurchasesTransactionException
import com.revenuecat.purchases.awaitCustomerInfo
import com.revenuecat.purchases.awaitGetProducts
import com.revenuecat.purchases.awaitPurchase
import com.revenuecat.purchases.awaitRestore
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference

internal actual val platformStoreKey: String = RevenueCatKeys.PLAY_STORE

/**
 * RevenueCat on Android (purchases-android): Google Play Billing in release builds, RevenueCat's Test Store in debug
 * builds. See [StoreClient].
 */
class PlayStoreClient(
    private val context: Context,
) : StoreClient {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val purchases: Purchases get() = Purchases.sharedInstance

    override fun start(
        apiKey: String,
        onOwned: (Set<String>) -> Unit,
    ) {
        Purchases.configure(
            PurchasesConfiguration
                .Builder(context.applicationContext, apiKey)
                // Device identifiers only on an explicit call, which the app never makes (docs/purchases.md).
                .deviceIdentifierCollectionMode(DeviceIdentifierCollectionMode.MANUAL_ONLY)
                // Google Play's messages are about subscriptions; a picture book has none.
                .showInAppMessagesAutomatically(false)
                .build(),
        )
        purchases.updatedCustomerInfoListener = UpdatedCustomerInfoListener { onOwned(it.owned) }
        scope.launch {
            try {
                onOwned(purchases.awaitCustomerInfo().owned)
            } catch (e: PurchasesException) {
                Log.w(TAG, "No customer info yet: ${e.code}")
            }
        }
    }

    override fun prices(
        productIds: List<String>,
        done: (Map<String, String>) -> Unit,
    ) {
        scope.launch {
            val products =
                try {
                    purchases.awaitGetProducts(productIds)
                } catch (e: PurchasesException) {
                    Log.w(TAG, "No products: ${e.code}")
                    emptyList()
                }
            done(products.associate { it.id to it.price.formatted })
        }
    }

    override fun buy(
        productId: String,
        done: (StoreOutcome, Set<String>?) -> Unit,
    ) {
        scope.launch {
            val activity = currentActivity?.get()
            val product = activity?.let { productOrNull(productId) }
            if (product == null) return@launch done(StoreOutcome.UNAVAILABLE, null)
            try {
                val result = purchases.awaitPurchase(PurchaseParams.Builder(activity, product).build())
                done(StoreOutcome.BOUGHT, result.customerInfo.owned)
            } catch (e: PurchasesTransactionException) {
                when {
                    e.userCancelled || e.code == PurchasesErrorCode.PurchaseCancelledError -> {
                        done(StoreOutcome.CANCELLED, null)
                    }

                    // Bought before, under another anonymous ID (a reinstall): restoring brings it back.
                    e.code == PurchasesErrorCode.ProductAlreadyPurchasedError -> {
                        val owned = restoredOrNull()
                        done(if (owned != null) StoreOutcome.BOUGHT else StoreOutcome.UNAVAILABLE, owned)
                    }

                    else -> {
                        done(outcome(e), null)
                    }
                }
            }
        }
    }

    override fun restore(done: (Set<String>?) -> Unit) {
        scope.launch { done(restoredOrNull()) }
    }

    private suspend fun productOrNull(productId: String) =
        try {
            purchases.awaitGetProducts(listOf(productId)).firstOrNull { it.id == productId }
        } catch (e: PurchasesException) {
            Log.w(TAG, "No product $productId: ${e.code}")
            null
        }

    private suspend fun restoredOrNull(): Set<String>? =
        try {
            purchases.awaitRestore().owned
        } catch (e: PurchasesException) {
            Log.w(TAG, "Restore failed: ${e.code}")
            null
        }

    private fun outcome(e: PurchasesException): StoreOutcome {
        Log.w(TAG, "Purchase failed: ${e.code}")
        return when (e.code) {
            PurchasesErrorCode.PaymentPendingError -> StoreOutcome.PENDING
            PurchasesErrorCode.PurchaseNotAllowedError -> StoreOutcome.NOT_ALLOWED
            else -> StoreOutcome.UNAVAILABLE
        }
    }

    companion object {
        private const val TAG = "TaleTime"

        /** The activity the store's purchase sheet opens over: MainActivity, set by [attach]. */
        private var currentActivity: WeakReference<Activity>? = null

        /** MainActivity hands itself over in onCreate, so a purchase can show Google Play's sheet over it. */
        fun attach(activity: Activity) {
            currentActivity = WeakReference(activity)
        }

        /** And lets go in onDestroy. */
        fun detach(activity: Activity) {
            if (currentActivity?.get() === activity) currentActivity = null
        }
    }
}

/** The stories this customer owns: the active entitlements' identifiers. */
private val CustomerInfo.owned: Set<String> get() = entitlements.active.keys.toSet()
