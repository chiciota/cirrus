package io.github.chiciota.cirrus.domain

/** Which frame loads next and which one plays next. Frames are always in time order. */
object RadarPlayback {
    const val FRAME_MILLIS = 450L

    /** The newest frame stays longer, so the eye can tell where the loop ends. */
    const val LAST_FRAME_MILLIS = 1_600L

    /**
     * The frame the user is looking at comes first, then the newest one, then further back in time.
     * Null when nothing is left to load.
     */
    fun nextToLoad(frameCount: Int, selected: Int, isSettled: (Int) -> Boolean): Int? {
        if (selected in 0 until frameCount && !isSettled(selected)) return selected
        return (frameCount - 1 downTo 0).firstOrNull { !isSettled(it) }
    }

    /** The next loaded frame, back to the oldest after the newest. */
    fun nextToPlay(frameCount: Int, selected: Int, isLoaded: (Int) -> Boolean): Int {
        if (frameCount <= 0) return selected
        return (1..frameCount)
            .map { step -> Math.floorMod(selected + step, frameCount) }
            .firstOrNull(isLoaded)
            ?: selected
    }

    fun holdMillis(selected: Int, frameCount: Int): Long =
        if (selected == frameCount - 1) LAST_FRAME_MILLIS else FRAME_MILLIS
}
