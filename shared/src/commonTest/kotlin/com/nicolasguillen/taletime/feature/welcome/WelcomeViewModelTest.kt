package com.nicolasguillen.taletime.feature.welcome

import com.nicolasguillen.taletime.domain.Language
import com.nicolasguillen.taletime.domain.Settings
import com.nicolasguillen.taletime.fakes.FakePurchases
import com.nicolasguillen.taletime.fakes.FakeSettings
import com.nicolasguillen.taletime.fakes.FakeWelcomePaywall
import com.nicolasguillen.taletime.platform.AgentFlags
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
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class WelcomeViewModelTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val settings = FakeSettings()
    private val paywall = FakeWelcomePaywall()

    private fun welcome(
        purchases: FakePurchases = FakePurchases(),
        flags: AgentFlags = AgentFlags(),
    ) = WelcomeViewModel(settings, purchases, paywall, flags)

    @Test
    fun theFirstLaunchAsksAGrownUpThenOpensThePaywallInTheAppsLanguage() {
        settings.state.value = Settings(language = Language.ENGLISH)
        val vm = welcome()
        assertTrue(vm.state.value.gate)
        assertTrue(paywall.shown.isEmpty(), "nothing to buy before the gate")

        vm.onEvent(WelcomeEvent.Passed)
        assertFalse(vm.state.value.gate)
        assertEquals(listOf(Language.ENGLISH), paywall.shown)
        assertTrue(settings.state.value.welcomed)
    }

    @Test
    fun closingTheGateGoesToTheShelfAndNeverAsksAgain() {
        val vm = welcome()
        vm.onEvent(WelcomeEvent.Dismissed)
        assertFalse(vm.state.value.gate)
        assertTrue(paywall.shown.isEmpty())
        assertTrue(settings.state.value.welcomed)
        assertFalse(welcome().state.value.gate, "the next launch")
    }

    @Test
    fun offlineItWaitsForALaunchOnline() {
        assertFalse(welcome(FakePurchases(plans = emptyList())).state.value.gate)
        assertFalse(settings.state.value.welcomed)
        assertTrue(welcome().state.value.gate)
    }

    @Test
    fun aSubscribedStoreAccountIsNotAsked() {
        val purchases = FakePurchases().apply { subscribed(true) }
        assertFalse(welcome(purchases).state.value.gate)
    }

    @Test
    fun agentsSkipItOrSeeItAgain() {
        assertFalse(welcome(flags = AgentFlags(skipWelcome = true)).state.value.gate)
        assertFalse(welcome(flags = AgentFlags(openStory = "noelia-and-coco")).state.value.gate)
        settings.state.value = Settings(welcomed = true)
        assertFalse(welcome().state.value.gate)
        assertTrue(welcome(flags = AgentFlags(showWelcome = true)).state.value.gate)
    }
}
