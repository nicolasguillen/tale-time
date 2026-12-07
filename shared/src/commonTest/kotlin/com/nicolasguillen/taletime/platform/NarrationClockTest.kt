package com.nicolasguillen.taletime.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Where the narrator is, counted between the player's answers (NarrationClock). */
class NarrationClockTest {
    private var now = 10_000L
    private val clock = NarrationClock { now }

    @Test
    fun noClipNoPosition() {
        assertNull(clock.millis())
        clock.start(playing = true)
        clock.stop()
        assertNull(clock.millis())
    }

    @Test
    fun countsOnBetweenThePlayersAnswers() {
        clock.start(playing = true)
        assertEquals(0L, clock.millis())
        now += 16
        assertEquals(16L, clock.millis())
        now += 234
        clock.sync(260, playing = true)
        assertEquals(260L, clock.millis(), "the player's answer wins when it's ahead")
        now += 8
        assertEquals(268L, clock.millis())
    }

    @Test
    fun neverGoesBack() {
        clock.start(playing = true)
        now += 250
        assertEquals(250L, clock.millis())
        clock.sync(230, playing = true)
        assertEquals(250L, clock.millis(), "a word that has come stays")
        now += 10
        assertEquals(250L, clock.millis(), "it waits for the player to catch up")
        now += 30
        assertEquals(270L, clock.millis(), "then counts on from the player's answer")
    }

    @Test
    fun holdsWhilePaused() {
        clock.start(playing = true)
        now += 500
        clock.hold()
        now += 3_000
        assertEquals(500L, clock.millis())
        clock.go()
        now += 100
        assertEquals(600L, clock.millis())
    }

    @Test
    fun aClipStartedWhilePausedWaitsAtItsStart() {
        clock.start(playing = false)
        now += 1_000
        assertEquals(0L, clock.millis())
        clock.go()
        now += 40
        assertEquals(40L, clock.millis())
    }

    @Test
    fun aPlayerThatStoppedByItselfStopsTheCount() {
        clock.start(playing = true)
        now += 250
        assertEquals(250L, clock.millis())
        clock.sync(240, playing = false)
        now += 1_000
        assertEquals(250L, clock.millis(), "no further than it had said, and no less")
    }

    @Test
    fun theNextClipStartsFromZero() {
        clock.start(playing = true)
        now += 2_000
        assertEquals(2_000L, clock.millis())
        clock.stop()
        clock.start(playing = true)
        assertEquals(0L, clock.millis())
    }
}
