package com.nicolasguillen.taletime.domain

import com.nicolasguillen.taletime.fixtures.CONTENT_STORIES
import com.nicolasguillen.taletime.i18n.EnglishStrings
import com.nicolasguillen.taletime.i18n.GermanStrings
import com.nicolasguillen.taletime.i18n.SpanishStrings
import com.nicolasguillen.taletime.i18n.SwissGermanStrings
import com.nicolasguillen.taletime.i18n.stringsFor
import com.nicolasguillen.taletime.story.StoryParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class LanguageTest {
    @Test
    fun readsTheLanguageOfADeviceLocale() {
        assertEquals(Language.SPANISH, Language.of("es"))
        assertEquals(Language.SPANISH, Language.of("es-MX"))
        assertEquals(Language.SPANISH, Language.of("es_419"))
        assertEquals(Language.SPANISH, Language.of("es-419"))
        assertEquals(Language.ENGLISH, Language.of("en-GB"))
        assertNull(Language.of("fr-FR"), "Tale Time doesn't speak French")
        assertNull(Language.of(null))
        assertNull(Language.of(""))
    }

    @Test
    fun aSwissDeviceReadsSwissStandardGermanAndAnyOtherGermanOneGerman() {
        assertEquals(Language.SWISS_GERMAN, Language.of("de-CH"))
        assertEquals(Language.SWISS_GERMAN, Language.of("de_CH"))
        assertEquals(Language.SWISS_GERMAN, Language.of("de-Latn-CH"), "past a script")
        assertEquals(Language.GERMAN, Language.of("de"))
        assertEquals(Language.GERMAN, Language.of("de-DE"))
        assertEquals(Language.GERMAN, Language.of("de-AT"))
        assertEquals(Language.ENGLISH, Language.of("en-CH"), "a region picks only a variety Tale Time has")
        assertEquals(Language.SWISS_GERMAN, Language.ofDevice(listOf("fr-CH", "de-CH", "en-US")), "the first it speaks")
        assertEquals(Language.ENGLISH, Language.ofDevice(listOf("fr-FR")), "else English")
    }

    @Test
    fun eachLanguageIsKeptAndReadBackByItsCode() {
        for (language in Language.entries) assertEquals(language, Language.of(language.code))
    }

    @Test
    fun aStoryIsReadInThePickedLanguageWhenItHasIt() {
        val story = StoryParser.parse(CONTENT_STORIES.getValue("noelia-and-the-baby-squirrel"))
        assertEquals("es", story.languageFor("es"))
        assertEquals("en", story.languageFor("fr"), "else in its first language")
    }

    @Test
    fun theAppHasItsOwnWordsInEveryLanguage() {
        assertEquals(EnglishStrings, stringsFor(Language.ENGLISH))
        assertEquals(SpanishStrings, stringsFor(Language.SPANISH))
        assertNotEquals(EnglishStrings.read, SpanishStrings.read)
        assertEquals("de 4 a 5 años", SpanishStrings.ageRange("4-5"))
        assertEquals("4–5", EnglishStrings.ageRange("4-5"))
        assertEquals(GermanStrings, stringsFor(Language.GERMAN))
        assertEquals(SwissGermanStrings, stringsFor(Language.SWISS_GERMAN))
        assertEquals("4–5 Jahre", GermanStrings.ageRange("4-5"))
        assertEquals("sieben mal acht", GermanStrings.times(7, 8))
    }

    @Test
    fun swissStandardGermanNeverWritesSharpS() {
        assertEquals("Schliessen", SwissGermanStrings.close)
        assertEquals("1.3 MB", SwissGermanStrings.megabytes(1_300_000), "the Swiss decimal point")
        assertEquals("1,3 MB", GermanStrings.megabytes(1_300_000))
        val texts =
            SwissGermanStrings.toString() +
                with(SwissGermanStrings) {
                    listOf(
                        ageRange("4-5"),
                        endingsFoundOf(1, 3),
                        megabytes(1_300_000),
                        endingsFound(1, 3),
                        times(5, 5),
                        downloadsExplained("1.3 MB"),
                        version("1.0"),
                    ).joinToString()
                }
        assertFalse('ß' in texts, "a ß in de-CH: write it with ss in SwissGermanStrings")
    }
}
