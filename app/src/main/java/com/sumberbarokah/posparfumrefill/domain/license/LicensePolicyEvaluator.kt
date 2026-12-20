package com.sumberbarokah.posparfumrefill.domain.license

import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot

/**
 * Kebijakan murni evaluasi demo 14 hari, langganan BIASA/PREMIUM, masa tenggang 30 hari,
 * Recovery Mode, dan deteksi rollback jam perangkat sesuai PRD & Architecture.
 */
object LicensePolicyEvaluator {
    const val DEMO_DURATION_MILLIS: Long = 14L * 24L * 60L * 60L * 1_000L
    const val GRACE_PERIOD_MILLIS: Long = 30L * 24L * 60L * 60L * 1_000L
    const val DEFAULT_CLOCK_DRIFT_TOLERANCE_MILLIS: Long = 5L * 60L * 1_000L

    private val BIASA_ENTITLEMENTS: Set<LicenseEntitlement> = setOf(
        LicenseEntitlement.POS_TRANSACTION,
        LicenseEntitlement.VIEW_HISTORY,
        LicenseEntitlement.EXPORT_REPORT,
        LicenseEntitlement.EXPORT_BACKUP,
        LicenseEntitlement.RENEW_LICENSE,
        LicenseEntitlement.LOCAL_CATALOG,
        LicenseEntitlement.STOCK_MANAGEMENT,
        LicenseEntitlement.SHIFT_CASH_MANAGEMENT
    )

    private val PREMIUM_ENTITLEMENTS: Set<LicenseEntitlement> = BIASA_ENTITLEMENTS + setOf(
        LicenseEntitlement.CENTRAL_CATALOG,
        LicenseEntitlement.ADVANCED_REPORTS,
        LicenseEntitlement.MULTI_USER_MANAGEMENT,
        LicenseEntitlement.PROMOTIONS_AND_DISCOUNTS,
        LicenseEntitlement.CUSTOMER_LOYALTY
    )

    private val GRACE_ALLOWED_ENTITLEMENTS: Set<LicenseEntitlement> = setOf(
        LicenseEntitlement.VIEW_HISTORY,
        LicenseEntitlement.EXPORT_REPORT,
        LicenseEntitlement.EXPORT_BACKUP,
        LicenseEntitlement.RENEW_LICENSE
    )

    private val RECOVERY_ALLOWED_ENTITLEMENTS: Set<LicenseEntitlement> = setOf(
        LicenseEntitlement.RENEW_LICENSE,
        LicenseEntitlement.EXPORT_BACKUP
    )

    private val EXPIRED_ALLOWED_ENTITLEMENTS: Set<LicenseEntitlement> = setOf(
        LicenseEntitlement.VIEW_HISTORY,
        LicenseEntitlement.EXPORT_REPORT,
        LicenseEntitlement.EXPORT_BACKUP,
        LicenseEntitlement.RENEW_LICENSE
    )

    private val NOT_YET_ACTIVE_ENTITLEMENTS: Set<LicenseEntitlement> = setOf(
        LicenseEntitlement.VIEW_HISTORY,
        LicenseEntitlement.EXPORT_REPORT,
        LicenseEntitlement.EXPORT_BACKUP,
        LicenseEntitlement.RENEW_LICENSE
    )

    /**
     * Menghitung batas akhir demo 14 hari secara deterministik (tidak pernah auto-convert ke berbayar).
     */
    fun calculateDemoExpiresAt(demoStartedAtEpochMillis: Long): Long =
        demoStartedAtEpochMillis + DEMO_DURATION_MILLIS

    /**
     * Menghitung batas akhir masa tenggang 30 hari dari tanggal berakhir langganan berbayar.
     */
    fun calculateGraceExpiresAt(paidPeriodExpiresAtEpochMillis: Long): Long =
        paidPeriodExpiresAtEpochMillis + GRACE_PERIOD_MILLIS

    /**
     * Deteksi rollback jam perangkat berdasarkan perbandingan terhadap lastTrustedTime
     * dan (opsional) selisih jam monotonik dalam sesi boot yang sama.
     */
    fun evaluateClock(
        nowEpochMillis: Long,
        lastTrustedTimeEpochMillis: Long,
        existingClockAnomaly: Boolean,
        driftToleranceMillis: Long = DEFAULT_CLOCK_DRIFT_TOLERANCE_MILLIS,
        expectedMonotonicWallTimeMillis: Long? = null
    ): ClockEvaluationResult {
        val wallRollback = nowEpochMillis + driftToleranceMillis < lastTrustedTimeEpochMillis
        val monotonicRollback = expectedMonotonicWallTimeMillis != null &&
            nowEpochMillis + driftToleranceMillis < expectedMonotonicWallTimeMillis

        val rollbackDetected = wallRollback || monotonicRollback
        val effectiveAnomaly = existingClockAnomaly || rollbackDetected
        val nextTrusted = if (rollbackDetected) {
            lastTrustedTimeEpochMillis
        } else {
            maxOf(lastTrustedTimeEpochMillis, nowEpochMillis)
        }

        return ClockEvaluationResult(
            isRollbackDetected = rollbackDetected,
            effectiveClockAnomaly = effectiveAnomaly,
            nextTrustedTimeEpochMillis = nextTrusted
        )
    }

    /**
     * Evaluasi status efektif berdasarkan state tersimpan dan waktu saat ini.
     * - DEMO: wajib demoStartedAt <= now <= min(demoExpiresAt, demoStartedAt + 14 hari).
     *   Sebelum demoStartedAt transaksi ditahan; setelah lewat otomatis EXPIRED (tidak auto-paid).
     * - ACTIVE (paid): wajib paidPeriodStartedAt <= now <= paidPeriodExpiresAt dengan rentang > 0.
     *   Sebelum paidPeriodStartedAt transaksi ditahan (isNotYetActive = true, effectiveStatus = EXPIRED).
     * - GRACE_PERIOD: 30 hari setelah paidPeriodExpiresAt; transaksi baru dikunci.
     * - RECOVERY_MODE: setelah masa tenggang berakhir; hanya perpanjangan & ekspor backup.
     * - clockAnomaly: menahan transaksi baru namun menjaga akses lihat/ekspor/backup/revalidasi QR.
     */
    fun evaluate(
        state: LicenseStateRecord,
        nowEpochMillis: Long,
        driftToleranceMillis: Long = DEFAULT_CLOCK_DRIFT_TOLERANCE_MILLIS,
        expectedMonotonicWallTimeMillis: Long? = null
    ): LicenseEvaluation {
        val clockEval = evaluateClock(
            nowEpochMillis = nowEpochMillis,
            lastTrustedTimeEpochMillis = state.lastTrustedTimeEpochMillis,
            existingClockAnomaly = state.clockAnomaly,
            driftToleranceMillis = driftToleranceMillis,
            expectedMonotonicWallTimeMillis = expectedMonotonicWallTimeMillis
        )

        val evaluationNow = maxOf(nowEpochMillis, clockEval.nextTrustedTimeEpochMillis)
        val effectiveStatus: SubscriptionStatus
        val effectivePlan: PlanCode
        var graceExpiresAt: Long? = state.graceExpiresAtEpochMillis
        var isNotYetActive = false

        when (state.subscriptionStatus) {
            SubscriptionStatus.DEMO -> {
                val demoStart = state.demoStartedAtEpochMillis
                if (demoStart == null) {
                    effectiveStatus = SubscriptionStatus.EXPIRED
                    effectivePlan = PlanCode.BIASA
                } else {
                    val maxDemoExpiry = calculateDemoExpiresAt(demoStart)
                    val demoExpiry = minOf(state.demoExpiresAtEpochMillis ?: maxDemoExpiry, maxDemoExpiry)
                    if (demoExpiry <= demoStart) {
                        effectiveStatus = SubscriptionStatus.EXPIRED
                        effectivePlan = PlanCode.BIASA
                    } else if (evaluationNow < demoStart) {
                        isNotYetActive = true
                        effectiveStatus = SubscriptionStatus.EXPIRED
                        effectivePlan = PlanCode.BIASA
                    } else if (evaluationNow <= demoExpiry) {
                        effectiveStatus = SubscriptionStatus.DEMO
                        effectivePlan = PlanCode.PREMIUM
                    } else {
                        effectiveStatus = SubscriptionStatus.EXPIRED
                        effectivePlan = PlanCode.BIASA
                    }
                }
            }

            SubscriptionStatus.ACTIVE -> {
                val paidStart = state.paidPeriodStartedAtEpochMillis
                val paidExpiry = state.paidPeriodExpiresAtEpochMillis
                if (paidStart == null || paidExpiry == null || paidExpiry <= paidStart) {
                    effectiveStatus = SubscriptionStatus.EXPIRED
                    effectivePlan = state.planCode
                } else if (evaluationNow < paidStart) {
                    isNotYetActive = true
                    effectiveStatus = SubscriptionStatus.EXPIRED
                    effectivePlan = state.planCode
                } else if (evaluationNow <= paidExpiry) {
                    effectiveStatus = SubscriptionStatus.ACTIVE
                    effectivePlan = state.planCode
                    graceExpiresAt = calculateGraceExpiresAt(paidExpiry)
                } else {
                    val computedGraceExpiry = state.graceExpiresAtEpochMillis ?: calculateGraceExpiresAt(paidExpiry)
                    graceExpiresAt = computedGraceExpiry
                    effectiveStatus = if (evaluationNow <= computedGraceExpiry) {
                        SubscriptionStatus.GRACE_PERIOD
                    } else {
                        SubscriptionStatus.RECOVERY_MODE
                    }
                    effectivePlan = state.planCode
                }
            }

            SubscriptionStatus.GRACE_PERIOD -> {
                val computedGraceExpiry = state.graceExpiresAtEpochMillis
                    ?: state.paidPeriodExpiresAtEpochMillis?.let(::calculateGraceExpiresAt)
                graceExpiresAt = computedGraceExpiry
                effectiveStatus = if (computedGraceExpiry != null && evaluationNow <= computedGraceExpiry) {
                    SubscriptionStatus.GRACE_PERIOD
                } else {
                    SubscriptionStatus.RECOVERY_MODE
                }
                effectivePlan = state.planCode
            }

            SubscriptionStatus.RECOVERY_MODE -> {
                effectiveStatus = SubscriptionStatus.RECOVERY_MODE
                effectivePlan = state.planCode
            }

            SubscriptionStatus.EXPIRED -> {
                effectiveStatus = SubscriptionStatus.EXPIRED
                effectivePlan = state.planCode
            }
        }

        val entitlements = if (isNotYetActive) {
            NOT_YET_ACTIVE_ENTITLEMENTS
        } else {
            resolveEntitlements(
                planCode = effectivePlan,
                effectiveStatus = effectiveStatus,
                clockAnomaly = clockEval.effectiveClockAnomaly
            )
        }

        val transactionAllowed = !clockEval.effectiveClockAnomaly &&
            !isNotYetActive &&
            (effectiveStatus == SubscriptionStatus.DEMO || effectiveStatus == SubscriptionStatus.ACTIVE)

        return LicenseEvaluation(
            effectiveStatus = effectiveStatus,
            planCode = effectivePlan,
            clockAnomaly = clockEval.effectiveClockAnomaly,
            recoveryMode = effectiveStatus == SubscriptionStatus.RECOVERY_MODE || state.recoveryMode,
            entitlements = entitlements,
            isTransactionAllowed = transactionAllowed,
            isDemoActive = !isNotYetActive && effectiveStatus == SubscriptionStatus.DEMO,
            graceExpiresAtEpochMillis = graceExpiresAt,
            isNotYetActive = isNotYetActive
        )
    }

    /**
     * Resolusi entitlement dari kombinasi paket, status efektif, dan kondisi anomali jam.
     */
    fun resolveEntitlements(
        planCode: PlanCode,
        effectiveStatus: SubscriptionStatus,
        clockAnomaly: Boolean
    ): Set<LicenseEntitlement> {
        val base = when (effectiveStatus) {
            SubscriptionStatus.DEMO -> PREMIUM_ENTITLEMENTS
            SubscriptionStatus.ACTIVE -> when (planCode) {
                PlanCode.BIASA -> BIASA_ENTITLEMENTS
                PlanCode.PREMIUM -> PREMIUM_ENTITLEMENTS
            }
            SubscriptionStatus.GRACE_PERIOD -> GRACE_ALLOWED_ENTITLEMENTS
            SubscriptionStatus.RECOVERY_MODE -> RECOVERY_ALLOWED_ENTITLEMENTS
            SubscriptionStatus.EXPIRED -> EXPIRED_ALLOWED_ENTITLEMENTS
        }

        return if (clockAnomaly) {
            // Anomali jam menahan transaksi baru & mutasi berisiko, namun menjaga akses baca/ekspor/backup/revalidasi.
            base - LicenseEntitlement.POS_TRANSACTION
        } else {
            base
        }
    }

    /**
     * Memeriksa apakah operasi dengan entitlement tertentu diizinkan oleh hasil evaluasi lisensi.
     */
    fun requireEntitlement(
        evaluation: LicenseEvaluation,
        entitlement: LicenseEntitlement
    ): DomainResult<Unit> {
        if (evaluation.entitlements.contains(entitlement)) {
            return DomainResult.Success(Unit)
        }

        if (evaluation.clockAnomaly && entitlement == LicenseEntitlement.POS_TRANSACTION) {
            return DomainResult.Failure(
                code = ErrorCode.CLOCK_ANOMALY,
                safeMessage = "Perubahan waktu perangkat terdeteksi. Validasi ulang lisensi melalui QR diperlukan sebelum transaksi baru.",
                retryable = false
            )
        }

        if (evaluation.isNotYetActive) {
            return DomainResult.Failure(
                code = ErrorCode.ENTITLEMENT_REQUIRED,
                safeMessage = "Lisensi belum memasuki masa berlaku.",
                retryable = false
            )
        }

        return when (evaluation.effectiveStatus) {
            SubscriptionStatus.GRACE_PERIOD,
            SubscriptionStatus.RECOVERY_MODE,
            SubscriptionStatus.EXPIRED -> DomainResult.Failure(
                code = ErrorCode.LICENSE_EXPIRED,
                safeMessage = "Status lisensi saat ini (${evaluation.effectiveStatus.name}) tidak mengizinkan tindakan ini.",
                retryable = false
            )
            SubscriptionStatus.DEMO,
            SubscriptionStatus.ACTIVE -> DomainResult.Failure(
                code = ErrorCode.ENTITLEMENT_REQUIRED,
                safeMessage = "Fitur ini memerlukan paket atau entitlement aktif.",
                retryable = false
            )
        }
    }

    /**
     * Konversi hasil evaluasi ke snapshot lisensi yang dipakai SessionContext T01/T02.
     */
    fun toSessionSnapshot(
        evaluation: LicenseEvaluation,
        verifiedAtEpochMillis: Long
    ): LicenseEntitlementSnapshot = LicenseEntitlementSnapshot(
        planCode = evaluation.planCode,
        subscriptionStatus = evaluation.effectiveStatus,
        activeEntitlements = evaluation.entitlements.mapTo(linkedSetOf()) { it.name },
        clockAnomaly = evaluation.clockAnomaly,
        verifiedAtEpochMillis = verifiedAtEpochMillis
    )
}
