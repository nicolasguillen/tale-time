package com.nicolasguillen.taletime.feature.shelf

import com.nicolasguillen.taletime.domain.Language
import com.nicolasguillen.taletime.domain.NoPurchases
import com.nicolasguillen.taletime.domain.Settings
import com.nicolasguillen.taletime.domain.UnavailablePurchases
import com.nicolasguillen.taletime.fakes.FakePaywall
import com.nicolasguillen.taletime.fakes.FakeProgress
import com.nicolasguillen.taletime.fakes.FakePurchases
import com.nicolasguillen.taletime.fakes.FakeSettings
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
    private val paywall = FakePaywall()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(main)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun everyBookIsOnTheShelfDownloadedOrNot() {
        val vm = ShelfViewModel(tinyLibrary(downloaded = emptyList()), UnavailablePurchases(), FakeProgress(), paywall, FakeSettings())
        val book =
            vm.state.value.books
                .single()
        assertFalse(vm.state.value.loading)
        assertFalse(book.downloaded)
        assertTrue(book.open)
    }

    @Test
    fun theShelfHasOnlyTheBooksInTheChosenLanguage() =
        runTest {
            val settings = FakeSettings(Settings(chosenLanguage = Language.GERMAN))
            val vm = ShelfViewModel(tinyLibrary(downloaded = emptyList()), UnavailablePurchases(), FakeProgress(), paywall, settings)
            assertEquals(emptyList(), vm.state.value.books, "tiny isn't in German")
            assertFalse(vm.state.value.loading)

            settings.update { it.copy(chosenLanguage = Language.ENGLISH) }
            assertEquals(
                listOf("tiny"),
                vm.state.value.books
                    .map { it.id },
            )
        }

    @Test
    fun aSubscriptionBookIsLockedUntilThereIsASubscription() {
        val purchases = FakePurchases()
        val vm =
            ShelfViewModel(
                tinyLibrary(access = "subscription", downloaded = emptyList()),
                purchases,
                FakeProgress(),
                paywall,
                FakeSettings(),
            )
        assertFalse(
            vm.state.value.books
                .single()
                .open,
        )

        purchases.subscribed(true)
        assertTrue(
            vm.state.value.books
                .single()
                .open,
        )
    }

    @Test
    fun aDownloadedBookLocksWhenTheSubscriptionEnds() {
        val purchases = FakePurchases()
        purchases.subscribed(true)
        val vm = ShelfViewModel(tinyLibrary(access = "subscription"), purchases, FakeProgress(), paywall, FakeSettings())
        assertTrue(
            vm.state.value.books
                .single()
                .open,
        )

        purchases.subscribed(false)
        val book =
            vm.state.value.books
                .single()
        assertFalse(book.open)
        assertTrue(book.downloaded, "still on the device, to open again with a subscription")
    }

    @Test
    fun aLockedBookOpensThePaywallInTheAppsLanguageAndDownloadsOnceSubscribed() {
        val library = tinyLibrary(access = "subscription", downloaded = emptyList())
        val purchases = FakePurchases()
        val vm = ShelfViewModel(library, purchases, FakeProgress(), paywall, FakeSettings())
        vm.onEvent(ShelfEvent.Unlock("tiny", Language.SPANISH))
        assertEquals(listOf(Language.SPANISH), paywall.shown)
        assertEquals(emptyList(), library.downloaded, "nothing to download until it's open")

        // Bought on the paywall, or an Ask to Buy approved later: RevenueCat says so.
        purchases.subscribed(true)
        assertEquals(listOf("tiny" to "es"), library.downloaded)
        assertTrue(
            vm.state.value.books
                .single()
                .downloaded,
        )
    }

    @Test
    fun aLockedBookOnTheDeviceIsntDownloadedAgain() {
        val library = tinyLibrary(access = "subscription", downloaded = listOf("en"))
        val purchases = FakePurchases()
        val vm = ShelfViewModel(library, purchases, FakeProgress(), paywall, FakeSettings())
        vm.onEvent(ShelfEvent.Unlock("tiny", Language.ENGLISH))
        purchases.subscribed(true)
        assertTrue(
            vm.state.value.books
                .single()
                .open,
        )
        assertEquals(emptyList(), library.downloaded)
    }

    @Test
    fun anOpenBookNeverOpensThePaywall() {
        val vm = ShelfViewModel(tinyLibrary(), FakePurchases(), FakeProgress(), paywall, FakeSettings())
        vm.onEvent(ShelfEvent.Unlock("tiny", Language.ENGLISH))
        assertEquals(emptyList(), paywall.shown)
    }

    @Test
    fun aBookOpenedWithoutThePaywallWaitsForATap() {
        val library = tinyLibrary(access = "subscription", downloaded = emptyList())
        val purchases = FakePurchases()
        val vm = ShelfViewModel(library, purchases, FakeProgress(), paywall, FakeSettings())
        // Subscribed some other way (another device): its cover shows Download.
        purchases.subscribed(true)
        assertTrue(
            vm.state.value.books
                .single()
                .open,
        )
        assertEquals(emptyList(), library.downloaded)
    }

    @Test
    fun withNothingSoldNoBookIsLockedOrOpensThePaywall() {
        val notDownloaded =
            ShelfViewModel(
                tinyLibrary(access = "subscription", downloaded = emptyList()),
                NoPurchases(),
                FakeProgress(),
                paywall,
                FakeSettings(),
            )
        assertEquals(emptyList(), notDownloaded.state.value.books, "a subscription story isn't on the shelf")
        val vm = ShelfViewModel(tinyLibrary(access = "subscription"), NoPurchases(), FakeProgress(), paywall, FakeSettings())
        val book =
            vm.state.value.books
                .single()
        assertTrue(book.open, "a story on the device is open")
        vm.onEvent(ShelfEvent.Unlock("tiny", Language.ENGLISH))
        assertEquals(emptyList(), paywall.shown)
    }

    @Test
    fun deletedSubscriptionBooksStayOnTheShelf() =
        runTest {
            val library = tinyLibrary(access = "subscription")
            val vm = ShelfViewModel(library, UnavailablePurchases(), FakeProgress(), paywall, FakeSettings())
            assertTrue(
                vm.state.value.books
                    .single()
                    .downloaded,
            )

            library.deleteDownloadedStories()
            val book =
                vm.state.value.books
                    .single()
            assertFalse(book.downloaded)
            assertFalse(book.open)
        }
}
