package com.nicolasguillen.taletime.data

import android.content.Context
import android.util.Log
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.DeviceIdentifierCollectionMode
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.awaitCustomerInfo
import com.revenuecat.purchases.awaitRestore
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

internal actual val platformStoreKey: String = RevenueCatKeys.PLAY_STORE

/**
 * RevenueCat on Android (purchases-android): Google Play Billing in release builds, RevenueCat's Test Store in debug
 * builds. See [StoreClient]; the purchases themselves are made on RevenueCat's paywall ([PlayPaywall]).
 */
class PlayStoreClient(
    private val context: Context,
) : StoreClient {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val purchases: Purchases get() = Purchases.sharedInstance

    override fun start(
        apiKey: String,
        language: String,
        onCustomer: (StoreCustomer) -> Unit,
    ) {
        Purchases.configure(
            PurchasesConfiguration
                .Builder(context.applicationContext, apiKey)
                // Device identifiers only on an explicit call, which the app never makes (docs/purchases.md).
                .deviceIdentifierCollectionMode(DeviceIdentifierCollectionMode.MANUAL_ONLY)
                // The paywall in the app's language, so the offerings fetched now are the ones it opens on.
                .preferredUILocaleOverride(language)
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

    override fun speak(language: String) {
        scope.launch { purchases.overridePreferredUILocale(language) }
    }

    override fun restore(done: (StoreCustomer?) -> Unit) {
        scope.launch { done(restoredOrNull()) }
    }

    private suspend fun restoredOrNull(): StoreCustomer? =
        try {
            purchases.awaitRestore().customer
        } catch (e: PurchasesException) {
            Log.w(TAG, "Restore failed: ${e.code}")
            null
        }

    companion object {
        private const val TAG = "TaleTime"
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
