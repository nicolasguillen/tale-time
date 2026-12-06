package com.nicolasguillen.taletime.feature.welcome

import com.nicolasguillen.taletime.domain.Language
import com.nicolasguillen.taletime.fakes.FakePurchases
import com.nicolasguillen.taletime.fakes.FakeSettings
import com.nicolasguillen.taletime.fakes.FakeStoryLibrary
import com.nicolasguillen.taletime.fakes.tinyLibrary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class WelcomeViewModelTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    /** The language the tiny story is read in. */
    private fun reading(library: FakeStoryLibrary): String {
        val installed = library.state.value.installed
        return installed.getValue("tiny").reading
    }

    @Test
    fun asksInTheDevicesLanguageWhenTaleTimeSpeaksIt() {
        fun asksIn(vararg device: String) =
            WelcomeViewModel(FakeSettings(), tinyLibrary(), FakePurchases(), device.toList()).state.value.asksIn
        assertEquals(Language.GERMAN, asksIn("de-CH"))
        assertEquals(Language.GERMAN, asksIn("de-AT"))
        assertEquals(Language.SPANISH, asksIn("fr-FR", "es-419"), "the first one it speaks")
        assertEquals(Language.ENGLISH, asksIn("fr-FR"), "else in English")
        assertEquals(Language.ENGLISH, asksIn())
    }

    @Test
    fun itOffersOnlyTheLanguagesABookCanBeReadIn() {
        // The tiny story is in English and Spanish: no German flag, since no book could be read in it.
        val vm = WelcomeViewModel(FakeSettings(), tinyLibrary(downloaded = emptyList()), FakePurchases(), listOf("de-DE"))
        assertEquals(listOf(Language.ENGLISH, Language.SPANISH), vm.state.value.offered)
        assertEquals(Language.GERMAN, vm.state.value.asksIn, "still asked in the device's language")
    }

    @Test
    fun aPickIsKeptAndTheStoriesOnTheDeviceAreReadInIt() {
        val settings = FakeSettings()
        // The intro story, put on the device in English before anyone picked.
        val library = tinyLibrary(downloaded = listOf("en", "es"))
        val vm = WelcomeViewModel(settings, library, FakePurchases(), listOf("en-US"))
        assertNull(settings.state.value.chosenLanguage)
        vm.onEvent(WelcomeEvent.Pick(Language.SPANISH))
        assertEquals(Language.SPANISH, settings.state.value.chosenLanguage)
        assertEquals(Language.SPANISH, vm.state.value.picked)
        assertEquals(
            "es",
            library.state.value.installed
                .getValue("tiny")
                .reading,
        )
    }

    @Test
    fun aStoryNotInThePickedLanguageStaysAsItIs() {
        val settings = FakeSettings()
        val library = tinyLibrary(downloaded = listOf("en", "es"))
        WelcomeViewModel(settings, library, FakePurchases(), emptyList()).onEvent(WelcomeEvent.Pick(Language.GERMAN))
        assertEquals(Language.GERMAN, settings.state.value.chosenLanguage)
        assertEquals(emptyList(), library.downloaded, "tiny has no de: nothing to download or switch")
        assertEquals(
            "en",
            library.state.value.installed
                .getValue("tiny")
                .reading,
        )
    }
}
