package com.music.bitchord.ui.performance

import java.util.concurrent.CopyOnWriteArrayList

/**
 * Tracks whether the app UI is currently in the background or the screen is off
 * (e.g. while gaming or sleeping with music playing).
 */
object AppBackgroundState {

    @Volatile
    var isInBackground: Boolean = false
        private set

    @Volatile
    var isScreenOff: Boolean = false
        private set

    private val backgroundListeners = CopyOnWriteArrayList<() -> Unit>()

    fun setBackground(background: Boolean) {
        val changed = isInBackground != background
        isInBackground = background
        if (changed && background) {
            notifyListeners()
        }
    }

    fun setScreenOff(screenOff: Boolean) {
        val changed = isScreenOff != screenOff
        isScreenOff = screenOff
        if (changed && screenOff) {
            notifyListeners()
        }
    }

    private fun notifyListeners() {
        for (listener in backgroundListeners) {
            runCatching { listener() }
        }
    }

    fun addBackgroundListener(listener: () -> Unit) {
        backgroundListeners.addIfAbsent(listener)
    }

    fun removeBackgroundListener(listener: () -> Unit) {
        backgroundListeners.remove(listener)
    }
}
