package com.nicolasguillen.taletime.domain

import com.nicolasguillen.taletime.fakes.TINY
import com.nicolasguillen.taletime.fakes.tinyEntry
import com.nicolasguillen.taletime.story.Step
import com.nicolasguillen.taletime.story.StoryParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShelfTest {
    private val bundle = StoryBundle(StoryParser.parse(TINY), mapOf("cover" to "/stories/tiny/cover.webp"), reading = "es")
    private val free = Library(ready = true, stories = listOf(tinyEntry()))
    private val locked = Library(ready = true, stories = listOf(tinyEntry("subscription")))
    private val downloaded = mapOf("tiny" to bundle)

    @Test
    fun aBookNotDownloadedYetShowsItsCoverAndTitleOnly() {
        val library = free.copy(covers = mapOf("tiny" to "/stories/tiny/cover-from-catalog.webp"))
        val book = shelf(library, emptyMap(), subscribed = false, progress = emptyMap()).single()
        assertFalse(book.downloaded)
        assertTrue(book.open)
        assertEquals("/stories/tiny/cover-from-catalog.webp", book.cover)
        assertEquals("Chiquito", book.title("es"))
        assertEquals("Tiny", book.title("en"))
        assertEquals(emptyList(), book.endings)
    }

    @Test
    fun aDownloadedBookIsTitledInTheLanguageItsReadIn() {
        val book = shelf(free, downloaded, subscribed = false, progress = emptyMap()).single()
        assertTrue(book.downloaded)
        assertEquals("Chiquito", book.title("en"))
        assertEquals("/stories/tiny/cover.webp", book.cover)
        assertEquals(listOf("e1", "e2"), book.endings.map { it.id })
        assertFalse(book.inProgress)
        assertEquals(emptySet(), book.endingsFound)
    }

    @Test
    fun aDownloadShowsOnItsBook() {
        val library = free.copy(downloads = mapOf("tiny" to Download.Running("es", 0.4f)))
        val book = shelf(library, emptyMap(), false, emptyMap()).single()
        assertTrue(book.downloading)
        assertNull(shelf(free, emptyMap(), false, emptyMap()).single().download)
    }

    @Test
    fun aSubscriptionBookIsLockedWithoutASubscriptionDownloadedOrNot() {
        val lapsed = shelf(locked, downloaded, false, emptyMap()).single()
        assertFalse(lapsed.open, "downloaded, and locked")
        assertTrue(lapsed.downloaded)
        assertFalse(shelf(locked, emptyMap(), false, emptyMap()).single().open)
        assertTrue(shelf(locked, downloaded, true, emptyMap()).single().open)
        assertTrue(shelf(locked, emptyMap(), true, emptyMap()).single().open)
    }

    @Test
    fun withNothingSoldTheShelfHasTheFreeStoriesAndTheOnesOnTheDeviceAllOpen() {
        val free = shelf(free, emptyMap(), false, emptyMap(), selling = false).single()
        assertTrue(free.open)
        assertEquals(emptyList(), shelf(locked, emptyMap(), false, emptyMap(), selling = false), "no lock no one can open")
        val kept = shelf(locked, downloaded, false, emptyMap(), selling = false).single()
        assertTrue(kept.open, "a story that stopped being free stays open on a device that has it")
        assertTrue(kept.downloaded)
    }

    @Test
    fun theShelfHasOnlyTheBooksThatCanBeReadInTheChosenLanguage() {
        assertEquals(listOf("tiny"), shelf(free, emptyMap(), false, emptyMap(), language = "es").map { it.id })
        assertEquals(emptyList(), shelf(free, emptyMap(), false, emptyMap(), language = "de"), "not published in German")
        assertEquals(listOf("tiny"), shelf(free, emptyMap(), false, emptyMap()).map { it.id }, "no language: every book")
    }

    @Test
    fun aBookInTheChosenLanguageOnlyOnTheDeviceStaysOnTheShelf() {
        // The catalog lists German alone now; the device still has the English and Spanish it downloaded.
        val german = Library(ready = true, stories = listOf(tinyEntry().copy(languages = mapOf("de" to LanguageOffer(1)))))
        assertEquals(emptyList(), shelf(german, emptyMap(), false, emptyMap(), language = "es"))
        assertEquals(listOf("tiny"), shelf(german, downloaded, false, emptyMap(), language = "es").map { it.id })
    }

    @Test
    fun theShelfInsideTheAppKnowsTheLanguagesFromTheTitles() {
        val bundled = Library(ready = true, stories = listOf(tinyEntry().copy(languages = emptyMap(), manifest = null)))
        assertEquals(listOf("tiny"), shelf(bundled, emptyMap(), false, emptyMap(), language = "en").map { it.id })
        assertEquals(emptyList(), shelf(bundled, emptyMap(), false, emptyMap(), language = "de"))
    }

    @Test
    fun thePickersOfferOnlyTheLanguagesABookCanBeReadIn() {
        assertEquals(listOf(Language.ENGLISH, Language.SPANISH), free.languagesOffered(selling = false))
        assertEquals(
            listOf(Language.ENGLISH, Language.SPANISH, Language.GERMAN),
            free.languagesOffered(selling = false, picked = Language.GERMAN),
            "a language picked before stays",
        )
        val german = free.copy(installed = mapOf("tiny" to Installed("m.json", listOf("es", "de"), "es")))
        assertEquals(Language.entries, german.languagesOffered(selling = false), "a language only on the device counts")
    }

    @Test
    fun aBookOffTheShelfOffersNoLanguage() {
        assertEquals(listOf(Language.ENGLISH, Language.SPANISH), locked.languagesOffered(selling = true))
        assertEquals(Language.entries, locked.languagesOffered(selling = false), "nothing on the shelf: every language")
        val onDevice = locked.copy(installed = mapOf("tiny" to Installed("m.json", listOf("es"), "es")))
        assertEquals(listOf(Language.ENGLISH, Language.SPANISH), onDevice.languagesOffered(selling = false))
    }

    @Test
    fun progressShowsAsEndingsFoundAndContinue() {
        val saved = StoryProgress(path = listOf(Step("p1"), Step("f1")), endingsFound = setOf("e1", "removed-in-v2"))
        val book = shelf(free, downloaded, false, mapOf("tiny" to saved)).single()
        assertTrue(book.inProgress)
        assertEquals(setOf("e1"), book.endingsFound)
    }

    @Test
    fun aFinishedOrBrokenPathIsNotInProgress() {
        val finished = StoryProgress(path = listOf(Step("p1"), Step("f1", 0), Step("e1")))
        val broken = StoryProgress(path = listOf(Step("p1"), Step("gone")))
        for (saved in listOf(finished, broken)) {
            assertFalse(shelf(free, downloaded, false, mapOf("tiny" to saved)).single().inProgress)
        }
    }
}
