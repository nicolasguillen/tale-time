package com.nicolasguillen.taletime.platform

import kotlin.time.TimeSource

/** How often a [NarrationPlayer] asks the system's player where its clip is, for its [NarrationClock]. */
internal const val NARRATION_SYNC_MILLIS = 250L

/**
 * Where the narrator is in the clip playing, cheap enough to ask on every frame: the reading clock does, up to 120
 * times a second. Asking the system's player is a round trip to the audio service (on an iPhone 18 Pro on 2026-12-07,
 * every frame's question cost the main thread 0.4 s a minute), so the player tells this clock where the clip is now
 * and then ([sync]) and the clock counts on by [now] in between. Within a clip it never goes back, so a word that has
 * come doesn't fade out again when the player turns out to be a little behind the count: it waits for it.
 *
 * @param now milliseconds on a clock that only goes forward.
 */
class NarrationClock(
    private val now: () -> Long = monotonicMillis(),
) {
    /** Where the clip was at [since], or null with no clip. */
    private var at: Long? = null
    private var since = 0L
    private var running = false

    /** The most this clock has said, so it never says less. */
    private var said = 0L

    /** Where the clip is, in milliseconds; null with no clip. */
    fun millis(): Long? {
        val at = at ?: return null
        said = maxOf(said, if (running) at + (now() - since) else at)
        return said
    }

    /** A clip starts from its beginning, at once if [playing]. */
    fun start(playing: Boolean) {
        said = 0
        sync(0, playing)
    }

    /** The player says its clip is at [millis], and [playing] or not. */
    fun sync(
        millis: Long,
        playing: Boolean,
    ) {
        at = millis
        since = now()
        running = playing
    }

    /** The clip is paused where it is now. */
    fun hold() {
        millis()?.let { sync(it, playing = false) }
    }

    /** The clip goes on from where it was held. */
    fun go() {
        millis()?.let { sync(it, playing = true) }
    }

    /** No clip any more. */
    fun stop() {
        at = null
        running = false
        said = 0
    }
}

private fun monotonicMillis(): () -> Long {
    val start = TimeSource.Monotonic.markNow()
    return { start.elapsedNow().inWholeMilliseconds }
}
