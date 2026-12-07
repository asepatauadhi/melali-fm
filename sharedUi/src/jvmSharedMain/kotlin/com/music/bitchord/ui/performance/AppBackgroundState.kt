package com.music.bitchord.ui.performance

/**
 * Tracks whether the app UI is currently in the background (e.g. while the user
 * is playing a game or using another app with music playing in the background).
 *
 * Driven by `ProcessLifecycleOwner` in `BitChordApplication` so `PlaybackService`,
 * `CrossfadeController`, and UI caches can immediately drop non-essential work
 * and free RAM for the foreground app.
 */
object AppBackgroundState {

    @Volatile
    var isInBackground: Boolean = false
        private set

    fun setBackground(background: Boolean) {
        isInBackground = background
    }
}
