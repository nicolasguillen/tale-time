package com.nicolasguillen.taletime.data

import android.app.Activity
import android.content.Context
import android.util.Log
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.DeviceIdentifierCollectionMode
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.PurchasesTransactionException
import com.revenuecat.purchases.awaitCustomerInfo
import com.revenuecat.purchases.awaitOfferings
import com.revenuecat.purchases.awaitPurchase
import com.revenuecat.purchases.awaitRestore
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import com.revenuecat.purchases.models.StoreProduct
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
        onCustomer: (StoreCustomer) -> Unit,
    ) {
        Purchases.configure(
            PurchasesConfiguration
                .Builder(context.applicationContext, apiKey)
                // Device identifiers only on an explicit call, which the app never makes (docs/purchases.md).
                .deviceIdentifierCollectionMode(DeviceIdentifierCollectionMode.MANUAL_ONLY)
                // Google Play's messages (a payment to fix) would pop up over a child's story: Google Play tells the
                // grown-up itself, by email and in the store.
                .showInAppMessagesAutomatically(false)
                .build(),
        )
        purchases.updatedCustomerInfoListener = UpdatedCustomerInfoListener { onCustomer(it.customer) }
        scope.launch {
            try {
                onCustomer(purchases.awaitCustomerInfo().customer)
            } catch (e: PurchasesException) {
                Log.w(TAG, "No customer info yet: ${e.code}")
            }
        }
    }

    override fun plans(done: (List<StorePlan>) -> Unit) {
        scope.launch {
            done(packagesOrEmpty().map { it.plan })
        }
    }

    override fun subscribe(
        planId: String,
        done: (StoreOutcome, StoreCustomer?) -> Unit,
    ) {
        scope.launch {
            val activity = currentActivity?.get()
            val plan = activity?.let { packagesOrEmpty().firstOrNull { it.identifier == planId } }
            if (plan == null) return@launch done(StoreOutcome.UNAVAILABLE, null)
            try {
                val result = purchases.awaitPurchase(PurchaseParams.Builder(activity, plan).build())
                done(StoreOutcome.SUBSCRIBED, result.customerInfo.customer)
            } catch (e: PurchasesTransactionException) {
                when {
                    e.userCancelled || e.code == PurchasesErrorCode.PurchaseCancelledError -> {
                        done(StoreOutcome.CANCELLED, null)
                    }

                    // Subscribed or bought lifetime already, under another anonymous ID (a reinstall): restoring
                    // brings it back.
                    e.code == PurchasesErrorCode.ProductAlreadyPurchasedError -> {
                        val customer = restoredOrNull()
                        done(if (customer != null) StoreOutcome.SUBSCRIBED else StoreOutcome.UNAVAILABLE, customer)
                    }

                    else -> {
                        done(outcome(e), null)
                    }
                }
            }
        }
    }

    override fun restore(done: (StoreCustomer?) -> Unit) {
        scope.launch { done(restoredOrNull()) }
    }

    /** The packages of the current offering (the common side puts them in order). */
    private suspend fun packagesOrEmpty(): List<Package> =
        try {
            purchases
                .awaitOfferings()
                .current
                ?.availablePackages
                .orEmpty()
        } catch (e: PurchasesException) {
            Log.w(TAG, "No offerings: ${e.code}")
            emptyList()
        }

    private suspend fun restoredOrNull(): StoreCustomer? =
        try {
            purchases.awaitRestore().customer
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

        /** MainActivity hands itself over in onCreate, so subscribing can show Google Play's sheet over it. */
        fun attach(activity: Activity) {
            currentActivity = WeakReference(activity)
        }

        /** And lets go in onDestroy. */
        fun detach(activity: Activity) {
            if (currentActivity?.get() === activity) currentActivity = null
        }
    }
}

private val CustomerInfo.customer: StoreCustomer
    get() =
        StoreCustomer(
            entitlements = entitlements.active.keys.toSet(),
            manageUrl = managementURL?.toString(),
            // Lifetime: a one-time product, so its entitlement never expires.
            forever = entitlements.active.filterValues { it.expirationDate == null }.keys,
        )

/**
 * A plan to show: a subscription, or lifetime for a one-time product (no period). A subscription's free trial is the
 * one Google Play offers this account now ([StoreProduct.defaultOption] leaves out offers it isn't eligible for).
 */
private val Package.plan: StorePlan
    get() {
        val trial = product.defaultOption?.freePhase?.billingPeriod
        return StorePlan(identifier, product.price.formatted, product.period?.iso8601, trial?.iso8601)
    }
