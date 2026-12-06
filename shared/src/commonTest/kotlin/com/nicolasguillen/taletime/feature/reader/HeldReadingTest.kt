package com.nicolasguillen.taletime.feature.reader

import com.nicolasguillen.taletime.story.TimedWord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Where an agent holds a page's words for a store screenshot (AgentFlags.holdReading). */
class HeldReadingTest {
    /** Ten words, one a second. */
    private val page =
        ReaderPage(
            nodeId = "p1",
            text = "one two three four five six seven eight nine ten",
            image = null,
            words = List(10) { TimedWord(it, it + 1, it * 1_000L) },
        )

    @Test
    fun itStopsWithThatShareOfTheWordsComeAndTheNextHalfFadedIn() {
        // Eight words have come; the ninth, due at 8 s, is halfway through its 300 ms fade.
        assertEquals(8_150L, page.heldAt(0.8f))
        assertEquals(150L, page.heldAt(0f))
    }

    @Test
    fun allTheWordsHoldOnTheLastOne() {
        assertEquals(9_150L, page.heldAt(1f))
        assertEquals(9_150L, page.heldAt(2f))
    }

    @Test
    fun aPageWithoutWordsIsntHeld() {
        assertNull(page.copy(words = emptyList()).heldAt(0.5f))
    }
}
