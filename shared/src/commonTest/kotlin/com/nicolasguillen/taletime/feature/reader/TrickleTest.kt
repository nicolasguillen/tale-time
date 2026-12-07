package com.nicolasguillen.taletime.feature.reader

import kotlin.test.Test
import kotlin.test.assertEquals

/** Sparkles made per second, not per frame (Trickle): a 120 Hz screen gets as many as a 60 Hz one. */
class TrickleTest {
    private fun madeIn(
        oneSecondAt: Int,
        perSecond: Float,
    ): Int {
        val trickle = Trickle(perSecond)
        return (1..oneSecondAt).sumOf { trickle.due(1_000f / oneSecondAt) }
    }

    @Test
    fun asManyASecondAtAnyFrameRate() {
        for (hz in listOf(60, 90, 120)) {
            assertEquals(120, madeIn(oneSecondAt = hz, perSecond = 120f), "$hz Hz")
            assertEquals(180, madeIn(oneSecondAt = hz, perSecond = 180f), "$hz Hz")
        }
    }

    @Test
    fun twoAFrameAt60HzOneAt120Hz() {
        val at60 = Trickle(120f)
        assertEquals(List(6) { 2 }, List(6) { at60.due(1_000f / 60) })
        val at120 = Trickle(120f)
        assertEquals(List(6) { 1 }, List(6) { at120.due(1_000f / 120) })
    }

    @Test
    fun theFractionOwedWaitsForTheNextFrame() {
        val trickle = Trickle(120f)
        assertEquals(listOf(1, 2, 1, 2), List(4) { trickle.due(12.5f) }, "1.5 a frame at 80 Hz")
    }

    @Test
    fun aLongFrameDoesNotPourThemOut() {
        assertEquals(12, Trickle(120f).due(2_000f), "at most 100 ms' worth")
    }
}
