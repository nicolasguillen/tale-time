package com.nicolasguillen.taletime.feature.parents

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
        val purchases = FakePurchases(onTheAccount = setOf("tiny"))
        val vm = parents(purchases)
        assertNull(vm.state.value.restored)
        vm.onEvent(ParentsEvent.RestorePurchases)
        assertEquals(Restored.SOME, vm.state.value.restored)
        assertFalse(vm.state.value.restoring)
        assertEquals(setOf("tiny"), purchases.owned.value)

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
}
