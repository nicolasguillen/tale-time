package com.nicolasguillen.taletime.feature.parents

import com.nicolasguillen.taletime.domain.Subscription
import com.nicolasguillen.taletime.fakes.FakeProgress
import com.nicolasguillen.taletime.fakes.FakePurchases
import com.nicolasguillen.taletime.fakes.FakeSettings
import com.nicolasguillen.taletime.fakes.tinyLibrary
import com.nicolasguillen.taletime.platform.BuildInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ParentsViewModelTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun parents(purchases: FakePurchases) =
        ParentsViewModel(FakeSettings(), FakeProgress(), tinyLibrary(), purchases, BuildInfo(debug = true, version = "1.0 (1)"))

    @Test
    fun restoringSaysWhatTheStoreFound() {
        val purchases = FakePurchases(onTheAccount = true)
        val vm = parents(purchases)
        assertNull(vm.state.value.restored)
        assertFalse(vm.state.value.subscription.active)
        vm.onEvent(ParentsEvent.RestorePurchases)
        assertEquals(Restored.SUBSCRIBED, vm.state.value.restored)
        assertFalse(vm.state.value.restoring)
        assertTrue(vm.state.value.subscription.active)

        assertEquals(
            Restored.NOTHING,
            parents(FakePurchases())
                .also { it.onEvent(ParentsEvent.RestorePurchases) }
                .state.value.restored,
        )
        assertEquals(
            Restored.UNAVAILABLE,
            parents(FakePurchases(onTheAccount = null))
                .also { it.onEvent(ParentsEvent.RestorePurchases) }
                .state.value.restored,
        )
    }

    @Test
    fun theSubscriptionShowsWithTheStoresPageToManageIt() {
        val purchases = FakePurchases()
        val vm = parents(purchases)
        val url = "https://apps.apple.com/account/subscriptions"
        purchases.subscription.value = Subscription(active = true, manageUrl = url)
        assertEquals(Subscription(active = true, manageUrl = url), vm.state.value.subscription)
    }
}
