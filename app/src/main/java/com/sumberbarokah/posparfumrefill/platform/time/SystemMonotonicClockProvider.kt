package com.sumberbarokah.posparfumrefill.platform.time

import android.os.SystemClock
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider

/**
 * Menyediakan waktu dinding perangkat sekaligus referensi waktu monotonik dalam satu sesi boot
 * untuk mendeteksi pemunduran jam selama aplikasi berjalan.
 */
class SystemMonotonicClockProvider : ClockProvider {
    private val anchorWallTimeMillis: Long = System.currentTimeMillis()
    private val anchorElapsedRealtimeMillis: Long = SystemClock.elapsedRealtime()

    override fun nowEpochMillis(): Long = System.currentTimeMillis()

    /**
     * Estimasi waktu dinding saat ini berdasarkan selisih elapsedRealtime sejak objek dibuat.
     */
    fun expectedWallTimeFromMonotonic(): Long {
        val delta = (SystemClock.elapsedRealtime() - anchorElapsedRealtimeMillis).coerceAtLeast(0L)
        return anchorWallTimeMillis + delta
    }
}
