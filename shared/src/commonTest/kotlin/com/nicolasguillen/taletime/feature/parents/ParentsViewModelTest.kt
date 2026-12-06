package com.nicolasguillen.taletime.feature.parents

import com.nicolasguillen.taletime.domain.Language
import com.nicolasguillen.taletime.domain.NoPurchases
import com.nicolasguillen.taletime.domain.Purchases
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
        purchases: Purchases,
        library: FakeStoryLibrary = tinyLibrary(),
    ) = ParentsViewModel(FakeSettings(), FakeProgress(), library, purchases, BuildInfo(debug = true, version = "1.0 (1)"))

    @Test
    fun aNewLanguageSwitchesTheBooksOnTheDeviceThatHaveIt() {
        val settings = FakeSettings()
        // Read in English, picked with its cover's cog.
        val library = tinyLibrary(downloaded = listOf("en", "es"))
        val vm = ParentsViewModel(settings, FakeProgress(), library, FakePurchases(), BuildInfo(debug = true, version = "1.0 (1)"))

        vm.onEvent(ParentsEvent.SetLanguage(Language.SPANISH))
        assertEquals(Language.SPANISH, settings.state.value.chosenLanguage)
        assertEquals(
            "es",
            library.state.value.installed
                .getValue("tiny")
                .reading,
        )

        vm.onEvent(ParentsEvent.SetLanguage(Language.GERMAN))
        assertEquals(Language.GERMAN, settings.state.value.chosenLanguage)
        assertEquals(
            "es",
            library.state.value.installed
                .getValue("tiny")
                .reading,
            "tiny has no German: it stays as it is",
        )
        assertEquals(listOf("tiny" to "es"), library.downloaded, "a switch on the device, nothing else")
        assertEquals(Language.entries, vm.state.value.languages, "German stays on offer while it's the one picked")
    }

    @Test
    fun itOffersTheLanguagesABookCanBeReadIn() {
        // FakeSettings starts on Language.DEFAULT, Spanish; the tiny story is in English and Spanish.
        assertEquals(listOf(Language.ENGLISH, Language.SPANISH), parents(NoPurchases()).state.value.languages)
    }

    @Test
    fun thePrivacyPolicyOpensInTheAppsLanguage() {
        assertEquals(
            Language.entries.size,
            Language.entries
                .map(::privacyPolicyUrl)
                .toSet()
                .size,
            "one page per language",
        )
        assertEquals("https://tale-time-b537d.web.app/es/privacy", privacyPolicyUrl(Language.SPANISH))
    }

    @Test
    fun anIntroStoryInsideTheAppIsNeverDeleted() {
        val library = tinyLibrary(insideTheApp = true)
        val vm = parents(FakePurchases(), library)
        assertFalse(vm.state.value.canDelete, "nothing to delete: the button is off")
        vm.onEvent(ParentsEvent.AskDelete)
        vm.onEvent(ParentsEvent.ConfirmDelete)
        assertTrue("tiny" in library.state.value.installed)
    }

    @Test
    fun deletingRemovesTheDownloadedStoriesFreeOrNot() {
        for (access in listOf("free", "subscription")) {
            val library = tinyLibrary(access = access)
            val vm = parents(FakePurchases(), library)
            assertTrue(vm.state.value.canDelete, access)
            vm.onEvent(ParentsEvent.AskDelete)
            vm.onEvent(ParentsEvent.ConfirmDelete)
            assertTrue(
                library.state.value.installed
                    .isEmpty(),
                access,
            )
            assertFalse(vm.state.value.canDelete)
            assertTrue(vm.state.value.deleteDone)
        }
    }

    @Test
    fun withNothingSoldThereIsNoSubscription() {
        assertFalse(parents(NoPurchases()).state.value.selling)
        assertTrue(parents(FakePurchases()).state.value.selling)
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
