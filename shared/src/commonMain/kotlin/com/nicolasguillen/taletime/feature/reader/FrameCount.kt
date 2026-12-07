package com.nicolasguillen.taletime.feature.reader

import androidx.compose.runtime.withFrameNanos
import com.nicolasguillen.taletime.platform.AgentFlags

/** With [AgentFlags.autoTurn] or [AgentFlags.autoOpen], the app prints how many frames it drew and missed this often. */
private const val FRAME_REPORT_MILLIS = 10_000L

/**
 * Counts the frames the screen draws and the ones it misses, while [busy] ([doing] it) and the rest of the time, and
 * prints them every [FRAME_REPORT_MILLIS], for an agent measuring the page turn ([AgentFlags.autoTurn]) or the camera
 * into the book ([AgentFlags.autoOpen]): on iOS `xcrun devicectl device process launch --console …` shows them, on
 * Android logcat. The display's pace is the median frame of each report; a frame that takes n paces missed n - 1 frames.
 */
internal suspend fun countFrames(
    doing: String = "turning",
    busy: () -> Boolean,
) {
    val gaps = LongArray(4_096)
    val during = BooleanArray(gaps.size)
    var n = 0
    var last = withFrameNanos { it }
    var since = last
    while (true) {
        val now = withFrameNanos { it }
        if (n < gaps.size) {
            gaps[n] = now - last
            during[n++] = busy()
        }
        last = now
        if (now - since < FRAME_REPORT_MILLIS * 1_000_000) continue
        val pace = gaps.copyOf(n).sorted()[n / 2].coerceAtLeast(1)
        // [frames, missed] while busy, then the rest of the time; and the longest frame while busy.
        val counts = LongArray(4)
        var worst = 0L
        for (i in 0 until n) {
            val at = if (during[i]) 0 else 2
            counts[at]++
            counts[at + 1] += ((gaps[i] + pace / 2) / pace - 1).coerceAtLeast(0)
            if (during[i]) worst = maxOf(worst, gaps[i])
        }
        println(
            "TaleTime frames: $doing ${counts[0]} drawn, ${counts[1]} missed, worst ${worst / 1_000_000} ms; " +
                "otherwise ${counts[2]} drawn, ${counts[3]} missed (pace ${pace / 100_000 / 10f} ms)",
        )
        n = 0
        since = now
    }
}
