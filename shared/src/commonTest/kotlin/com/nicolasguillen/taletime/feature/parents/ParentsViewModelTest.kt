package com.nicolasguillen.taletime.feature.parents

import com.nicolasguillen.taletime.domain.Subscription
import com.nicolasguillen.taletime.fakes.FakeProgress
import com.nicolasguillen.taletime.fakes.FakePurchases
import com.nicolasguillen.taletime.fakes.FakeSettings
import com.nicolasguillen.taletime.fakes.FakeStoryLibrary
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

    private fun parents(
        purchases: FakePurchases,
        library: FakeStoryLibrary = tinyLibrary(),
    ) = ParentsViewModel(FakeSettings(), FakeProgress(), library, purchases, BuildInfo(debug = true, version = "1.0 (1)"))

    @Test
    fun aFreeStoryIsNeverDeleted() {
        val library = tinyLibrary(access = "free")
        val vm = parents(FakePurchases(), library)
        assertFalse(vm.state.value.canDelete, "nothing to delete: the button is off")
        vm.onEvent(ParentsEvent.AskDelete)
        vm.onEvent(ParentsEvent.ConfirmDelete)
        assertTrue("tiny" in library.state.value.installed)
    }

    @Test
    fun deletingRemovesTheSubscriptionStories() {
        val library = tinyLibrary(access = "subscription")
        val vm = parents(FakePurchases(), library)
        assertTrue(vm.state.value.canDelete)
        vm.onEvent(ParentsEvent.AskDelete)
        vm.onEvent(ParentsEvent.ConfirmDelete)
        assertTrue(
            library.state.value.installed
                .isEmpty(),
        )
        assertFalse(vm.state.value.canDelete)
        assertTrue(vm.state.value.deleteDone)
    }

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
