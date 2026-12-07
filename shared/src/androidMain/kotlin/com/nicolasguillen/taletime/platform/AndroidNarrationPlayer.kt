package com.nicolasguillen.taletime.platform

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Narration with Android's MediaPlayer: the clips are small local files, so no streaming player is needed. While a clip
 * plays it holds the audio focus for a moment (music in another app pauses or ducks), and lets go of it when paused or
 * released. Preparing a clip reads it and sets up the system's decoder, off the main thread; where it is comes from a
 * [NarrationClock], set by the player a few times a second rather than asked on every frame.
 */
class AndroidNarrationPlayer(
    context: Context,
) : NarrationPlayer {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val focus =
        AudioFocusRequest
            .Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(SPEECH)
            .build()
    private var player: MediaPlayer? = null
    private var paused = false
    private val clock = NarrationClock()

    override suspend fun play(path: String) =
        withContext(Dispatchers.Main) {
            stopCurrent()
            // Made on the main thread, so it calls back there; it's the player only once prepared, so nothing else
            // touches it while it prepares.
            val clip = MediaPlayer()
            try {
                clip.setAudioAttributes(SPEECH)
                withContext(Dispatchers.IO) {
                    clip.setDataSource(path)
                    clip.prepare()
                }
                player = clip
                coroutineScope {
                    val following = launch { follow(clip) }
                    suspendCancellableCoroutine { done ->
                        clip.setOnCompletionListener { if (done.isActive) done.resume(Unit) }
                        clip.setOnErrorListener { _, what, extra ->
                            if (done.isActive) done.resumeWithException(IOException("Can't play $path ($what, $extra)"))
                            true
                        }
                        if (!paused) start(clip)
                        clock.start(playing = !paused)
                    }
                    following.cancel()
                }
            } finally {
                if (player === clip) stopCurrent() else clip.release()
            }
        }

    override fun positionMillis(): Long? = clock.millis()

    override fun pause() {
        paused = true
        player?.let { if (it.isPlaying) it.pause() }
        clock.hold()
        audio.abandonAudioFocusRequest(focus)
    }

    override fun resume() {
        if (!paused) return
        paused = false
        player?.let {
            start(it)
            clock.go()
        }
    }

    override fun release() {
        stopCurrent()
        audio.abandonAudioFocusRequest(focus)
    }

    private fun start(clip: MediaPlayer) {
        audio.requestAudioFocus(focus)
        clip.start()
    }

    /** Sets the clock by where [clip] is, every [NARRATION_SYNC_MILLIS] while it plays. */
    private suspend fun follow(clip: MediaPlayer) {
        while (true) {
            delay(NARRATION_SYNC_MILLIS)
            if (!paused) runCatching { clock.sync(clip.currentPosition.toLong(), clip.isPlaying) }
        }
    }

    private fun stopCurrent() {
        player?.release()
        player = null
        clock.stop()
    }

    private companion object {
        val SPEECH: AudioAttributes =
            AudioAttributes
                .Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
    }
}
