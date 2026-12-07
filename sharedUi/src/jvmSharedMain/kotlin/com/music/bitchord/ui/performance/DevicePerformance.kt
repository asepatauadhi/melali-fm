package com.music.bitchord.ui.performance

/**
 * Runtime hardware-tier parameters tuned for smooth 60fps UI rendering on
 * low-end Android phones while preserving the exact visual design.
 *
 * Defaults are conservative flagship values (for JVM desktop or before Android
 * initialization); [com.music.bitchord.ui.performance.AndroidDevicePerformance.init]
 * populates the real device profile in `Application.onCreate()`.
 */
object DevicePerformance {

    @Volatile
    var isLowEnd: Boolean = false
        private set

    @Volatile
    var isMidOrLowEnd: Boolean = false
        private set

    @Volatile
    var isVeryLowRam: Boolean = false
        private set

    /** Haze blur downscale factor (0.18f on low-end = 3.3x fewer pixels shaded under 24dp blur). */
    @Volatile
    var hazeInputScale: Float = 0.33f
        private set

    /** Progressive top-edge fade blur scale. */
    @Volatile
    var topFadeBlurInputScale: Float = 0.33f
        private set

    /** Frame interval for ambient card artwork loops that sit behind live glass. */
    @Volatile
    var motionFrameGapMs: Long = 25L
        private set

    /**
     * Whether small service/banner cards continuously orbit their live-blurred
     * MeshGradient at display refresh rate. When false on low-end devices, they
     * render the exact same blurred mesh and settle once so the GPU caches them.
     */
    @Volatile
    var allowContinuousCardMesh: Boolean = true
        private set

    /** Max decode dimension for full-screen player sleeve artwork. */
    @Volatile
    var playerArtMaxPx: Int = 1200
        private set

    /** Coil memory cache fraction of app heap. */
    @Volatile
    var coilMemoryCachePercent: Double = 0.20
        private set

    /** Coil disk cache cap in bytes. */
    @Volatile
    var coilDiskCacheBytes: Long = 100L * 1024 * 1024
        private set

    /** Coil image crossfade duration in ms. */
    @Volatile
    var coilCrossfadeMs: Int = 200
        private set

    /** Prefer RGB_565 for opaque artwork bitmaps (50% less bitmap RAM & GPU upload bandwidth). */
    @Volatile
    var preferRgb565Artwork: Boolean = false
        private set

    /** Lyrics blur settle duration. */
    @Volatile
    var lyricsBlurSettleMs: Int = 400
        private set

    /** Maximum RenderEffect blur radius (dp) for out-of-focus lyrics lines. */
    @Volatile
    var lyricsMaxBlurDp: Float = 16f
        private set

    fun configure(
        lowEnd: Boolean,
        midOrLowEnd: Boolean,
        veryLowRam: Boolean,
    ) {
        isLowEnd = lowEnd
        isMidOrLowEnd = midOrLowEnd || lowEnd
        isVeryLowRam = veryLowRam

        hazeInputScale = when {
            veryLowRam -> 0.16f
            lowEnd -> 0.18f
            midOrLowEnd -> 0.25f
            else -> 0.33f
        }
        topFadeBlurInputScale = when {
            veryLowRam -> 0.16f
            lowEnd -> 0.18f
            midOrLowEnd -> 0.25f
            else -> 0.33f
        }
        motionFrameGapMs = when {
            veryLowRam -> 50L
            lowEnd -> 42L
            else -> 25L
        }
        allowContinuousCardMesh = !lowEnd
        playerArtMaxPx = when {
            veryLowRam -> 640
            lowEnd -> 720
            else -> 1200
        }
        coilMemoryCachePercent = when {
            veryLowRam -> 0.10
            lowEnd -> 0.13
            midOrLowEnd -> 0.16
            else -> 0.20
        }
        coilDiskCacheBytes = when {
            veryLowRam -> 48L * 1024 * 1024
            lowEnd -> 64L * 1024 * 1024
            else -> 100L * 1024 * 1024
        }
        coilCrossfadeMs = when {
            lowEnd -> 100
            else -> 180
        }
        preferRgb565Artwork = lowEnd
        lyricsBlurSettleMs = if (lowEnd) 180 else 400
        lyricsMaxBlurDp = if (lowEnd) 3.5f else 16f
    }
}
