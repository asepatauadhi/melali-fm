package com.music.bitchord.ui.performance

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import java.util.Locale

/**
 * Inspects Android hardware capabilities once at process startup and configures
 * [DevicePerformance] so low-end / low-RAM devices stay smooth without changing
 * the visual layout.
 */
object AndroidDevicePerformance {

    private const val GB = 1024L * 1024L * 1024L

    fun init(context: Context) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)

        val totalRam = memInfo.totalMem
        val isLowRamDevice = am?.isLowRamDevice == true
        val memoryClassMb = am?.memoryClass ?: 256
        val cpuCores = Runtime.getRuntime().availableProcessors()

        val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.orEmpty().lowercase(Locale.ROOT)
        } else {
            ""
        }
        val hardware = "${Build.HARDWARE} ${Build.BOARD} $socModel".lowercase(Locale.ROOT)
        val entryLevelSoc = ENTRY_SOC_MARKERS.any { hardware.contains(it) }
        val midLowSoc = MID_LOW_SOC_MARKERS.any { hardware.contains(it) }

        val veryLowRam = isLowRamDevice || (totalRam in 1L..(3_300_000_000L)) || memoryClassMb <= 128
        val lowEnd = veryLowRam ||
            (totalRam in 1L..(4_600_000_000L)) ||
            memoryClassMb <= 192 ||
            cpuCores <= 6 ||
            entryLevelSoc
        val midOrLowEnd = lowEnd || midLowSoc || (totalRam in 1L..(6_600_000_000L))

        DevicePerformance.configure(
            lowEnd = lowEnd,
            midOrLowEnd = midOrLowEnd,
            veryLowRam = veryLowRam,
        )
    }

    /**
     * Common budget/entry-level mobile chipsets whose GPUs struggle with
     * full-resolution multi-pass RenderEffect blur + AGSL lens refraction.
     */
    private val ENTRY_SOC_MARKERS = listOf(
        "mt6761", "mt6762", "mt6765", "mt6768", "mt6769", "mt6781", "mt6785", "mt6789",
        "helio a", "helio p", "helio g25", "helio g35", "helio g36", "helio g37",
        "helio g70", "helio g80", "helio g81", "helio g85", "helio g88", "helio g91", "helio g96", "helio g99",
        "unisoc", "ums9", "sc9863", "t606", "t610", "t612", "t616", "t618", "t620",
        "sm4250", "sm4350", "sm4375", "sm6115", "sm6225", "sm6375",
        "sdm4", "sdm63", "sdm66", "msm89", "exynos850", "exynos7", "s5e3830",
    )

    private val MID_LOW_SOC_MARKERS = listOf(
        "mt6833", "mt6835", "mt6853", "mt6855", "mt6877",
        "dimensity 700", "dimensity 810", "dimensity 6020", "dimensity 6080", "dimensity 6100", "dimensity 6300", "dimensity 7020",
        "sm6450", "sm7125", "sm7150", "s5e8535", "exynos1330",
    )
}
