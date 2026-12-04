package com.nicolasguillen.taletime.feature.shelf

import com.nicolasguillen.taletime.domain.UnavailablePurchases
import com.nicolasguillen.taletime.fakes.FakeProgress
import com.nicolasguillen.taletime.fakes.FakePurchases
import com.nicolasguillen.taletime.fakes.tinyLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ShelfViewModelTest {
    private val main = UnconfinedTestDispatcher()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(main)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun withNoBooksTheShelfOpensOnTheStore() {
        val vm = ShelfViewModel(tinyLibrary(downloaded = emptyList()), UnavailablePurchases(), FakeProgress())
        val state = vm.state.value
        assertEquals(ShelfTab.STORE, state.tab)
        assertTrue(state.shown.single().open)
    }

    @Test
    fun aSubscriptionOpensTheStoresBooksWhereTheyAre() {
        val purchases = FakePurchases()
        val vm = ShelfViewModel(tinyLibrary(access = "subscription", downloaded = emptyList()), purchases, FakeProgress())
        vm.onEvent(ShelfEvent.Pick(ShelfTab.STORE))
        assertFalse(
            vm.state.value.store
                .single()
                .open,
        )

        purchases.subscribed(true)
        assertEquals(ShelfTab.STORE, vm.state.value.tab, "nothing new on My Books until a book is downloaded")
        assertTrue(
            vm.state.value.store
                .single()
                .open,
        )
    }

    @Test
    fun aDownloadedBookLocksOnMyBooksWhenTheSubscriptionEnds() {
        val purchases = FakePurchases()
        purchases.subscribed(true)
        val vm = ShelfViewModel(tinyLibrary(access = "subscription"), purchases, FakeProgress())
        assertTrue(
            vm.state.value.myBooks
                .single()
                .open,
        )

        purchases.subscribed(false)
        assertFalse(
            vm.state.value.myBooks
                .single()
                .open,
        )
        assertEquals(ShelfTab.MY_BOOKS, vm.state.value.tab)
    }

    @Test
    fun onceTheLastBookIsDeletedTheShelfGoesBackToTheStore() =
        runTest {
            val library = tinyLibrary(access = "subscription")
            val vm = ShelfViewModel(library, UnavailablePurchases(), FakeProgress())
            assertEquals(ShelfTab.MY_BOOKS, vm.state.value.tab)
            vm.onEvent(ShelfEvent.Pick(ShelfTab.MY_BOOKS))

            library.deleteSubscriptionStories()
            assertEquals(ShelfTab.STORE, vm.state.value.tab)

            // A reader can still look at the empty My Books.
            vm.onEvent(ShelfEvent.Pick(ShelfTab.MY_BOOKS))
            assertEquals(ShelfTab.MY_BOOKS, vm.state.value.tab)
        }
}
