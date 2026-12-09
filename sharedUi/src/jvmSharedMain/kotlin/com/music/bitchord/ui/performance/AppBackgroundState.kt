package com.music.bitchord.ui.performance

import java.util.concurrent.CopyOnWriteArrayList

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

    private val backgroundListeners = CopyOnWriteArrayList<() -> Unit>()

    fun setBackground(background: Boolean) {
        val changed = isInBackground != background
        isInBackground = background
        if (changed && background) {
            for (listener in backgroundListeners) {
                runCatching { listener() }
            }
        }
    }

    fun addBackgroundListener(listener: () -> Unit) {
        backgroundListeners.addIfAbsent(listener)
    }

    fun removeBackgroundListener(listener: () -> Unit) {
        backgroundListeners.remove(listener)
    }
}
