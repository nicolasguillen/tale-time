package com.nicolasguillen.taletime.platform

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioPlayerDelegateProtocol
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionModeSpokenAudio
import platform.AVFAudio.setActive
import platform.Foundation.NSError
import platform.Foundation.NSURL
import platform.darwin.NSObject

private const val MILLIS_PER_SECOND = 1_000.0

/**
 * Narration with AVAudioPlayer. The audio session is for spoken audio that plays even with the ring switch on silent,
 * like an audiobook: reading aloud is what the app does (docs/archive/plan-v1.md §1, "No reading required to play").
 *
 * Every call to the system's player waits on the audio service, so none is made on the main thread: setting up the
 * session (once), opening and preparing a clip, starting, pausing and stopping it, and asking where it is
 * ([NarrationClock]). On the main thread they froze the screen before every clip, for up to 0.12 s, 85 ms of it just
 * to start the clip (an iPhone 18 Pro, 2026-12-07). The audio service calls the player back on its own threads.
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
class IosNarrationPlayer : NarrationPlayer {
    /** Where the player is called: one call at a time, in the order they're made, off the main thread. */
    private val audio = Dispatchers.IO.limitedParallelism(1)

    /** For the calls nothing waits for: pausing, resuming and stopping. */
    private val calls = CoroutineScope(SupervisorJob() + audio)

    private var player: AVAudioPlayer? = null

    /** AVAudioPlayer holds its delegate weakly: keep it here while its clip plays. */
    private var delegate: ClipEnds? = null
    private var paused = false
    private val clock = NarrationClock()

    /** The audio session is set up for this reader by its first clip. */
    private var sessionReady = false

    override suspend fun play(path: String) {
        val clip = withContext(audio) { open(path) }
        withContext(Dispatchers.Main) {
            stopCurrent()
            player = clip
            try {
                val ended = CompletableDeferred<Unit>()
                val ends =
                    ClipEnds { ok ->
                        if (ok) ended.complete(Unit) else ended.completeExceptionally(IllegalStateException("Can't play $path"))
                    }
                delegate = ends
                clip.delegate = ends
                if (!paused && !withContext(audio) { clip.play() }) throw IllegalStateException("Can't play $path")
                clock.start(playing = !paused)
                coroutineScope {
                    val following = launch { follow(clip) }
                    ended.await()
                    following.cancel()
                }
            } finally {
                if (player === clip) stopCurrent()
            }
        }
    }

    override fun positionMillis(): Long? = clock.millis()

    override fun pause() {
        paused = true
        player?.let { calls.launch { it.pause() } }
        clock.hold()
    }

    override fun resume() {
        if (!paused) return
        paused = false
        player?.let {
            calls.launch { it.play() }
            clock.go()
        }
    }

    override fun release() = stopCurrent()

    /** The clip at [path], opened and prepared to play: on [audio]. */
    private fun open(path: String): AVAudioPlayer {
        if (!sessionReady) {
            val session = AVAudioSession.sharedInstance()
            session.setCategory(AVAudioSessionCategoryPlayback, mode = AVAudioSessionModeSpokenAudio, options = 0u, error = null)
            session.setActive(true, error = null)
            sessionReady = true
        }
        val clip =
            memScoped {
                val error = alloc<ObjCObjectVar<NSError?>>()
                AVAudioPlayer(contentsOfURL = NSURL.fileURLWithPath(path), error = error.ptr).takeIf { error.value == null }
            } ?: throw IllegalStateException("Can't play $path")
        clip.prepareToPlay()
        return clip
    }

    /** Sets the clock by where [clip] is, asked on [audio] every [NARRATION_SYNC_MILLIS], while it plays. */
    private suspend fun follow(clip: AVAudioPlayer) {
        while (true) {
            delay(NARRATION_SYNC_MILLIS)
            val (seconds, playing) = withContext(audio) { clip.currentTime to clip.playing }
            if (!paused) clock.sync((seconds * MILLIS_PER_SECOND).toLong(), playing)
        }
    }

    private fun stopCurrent() {
        player?.let {
            it.delegate = null
            calls.launch { it.stop() }
        }
        player = null
        delegate = null
        clock.stop()
    }
}

/** Tells when a clip ends: [onEnd] (true) at its end, (false) if it can't be decoded. */
private class ClipEnds(
    private val onEnd: (Boolean) -> Unit,
) : NSObject(),
    AVAudioPlayerDelegateProtocol {
    override fun audioPlayerDidFinishPlaying(
        player: AVAudioPlayer,
        successfully: Boolean,
    ) = onEnd(successfully)

    override fun audioPlayerDecodeErrorDidOccur(
        player: AVAudioPlayer,
        error: NSError?,
    ) = onEnd(false)
}
