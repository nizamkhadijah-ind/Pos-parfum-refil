package com.sumberbarokah.posparfumrefill.domain.license

import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LicensePolicyEvaluatorTest {
    private val dayMillis = 24L * 60L * 60L * 1_000L
    private val baseTime = 1_760_000_000_000L
    private val tenantId = TenantId("tenant-policy-1")

    private fun demoState(startedAt: Long = baseTime, clockAnomaly: Boolean = false) = LicenseStateRecord(
        id = "lic-demo",
        tenantId = tenantId,
        planCode = PlanCode.PREMIUM,
        subscriptionStatus = SubscriptionStatus.DEMO,
        demoStartedAtEpochMillis = startedAt,
        demoExpiresAtEpochMillis = LicensePolicyEvaluator.calculateDemoExpiresAt(startedAt),
        paidPeriodStartedAtEpochMillis = null,
        paidPeriodExpiresAtEpochMillis = null,
        graceExpiresAtEpochMillis = null,
        recoveryMode = false,
        lastVerifiedAtEpochMillis = startedAt,
        lastTrustedTimeEpochMillis = startedAt,
        lastSequence = 1L,
        lastPayload = null,
        lastSignature = null,
        clockAnomaly = clockAnomaly,
        updatedAtEpochMillis = startedAt
    )

    private fun paidState(
        planCode: PlanCode,
        startedAt: Long = baseTime,
        paidExpiresAt: Long = baseTime + 30L * dayMillis,
        lastTrustedTime: Long = startedAt,
        clockAnomaly: Boolean = false
    ) = LicenseStateRecord(
        id = "lic-paid",
        tenantId = tenantId,
        planCode = planCode,
        subscriptionStatus = SubscriptionStatus.ACTIVE,
        demoStartedAtEpochMillis = null,
        demoExpiresAtEpochMillis = null,
        paidPeriodStartedAtEpochMillis = startedAt,
        paidPeriodExpiresAtEpochMillis = paidExpiresAt,
        graceExpiresAtEpochMillis = LicensePolicyEvaluator.calculateGraceExpiresAt(paidExpiresAt),
        recoveryMode = false,
        lastVerifiedAtEpochMillis = startedAt,
        lastTrustedTimeEpochMillis = lastTrustedTime,
        lastSequence = 2L,
        lastPayload = null,
        lastSignature = null,
        clockAnomaly = clockAnomaly,
        updatedAtEpochMillis = startedAt
    )

    @Test
    fun demo_grantsFullPremiumEntitlementsFor14Days() {
        val eval = LicensePolicyEvaluator.evaluate(demoState(), baseTime + 13L * dayMillis)
        assertEquals(SubscriptionStatus.DEMO, eval.effectiveStatus)
        assertEquals(PlanCode.PREMIUM, eval.planCode)
        assertTrue(eval.isDemoActive)
        assertTrue(eval.isTransactionAllowed)
        assertTrue(eval.entitlements.contains(LicenseEntitlement.CENTRAL_CATALOG))
        assertTrue(eval.entitlements.contains(LicenseEntitlement.ADVANCED_REPORTS))
        assertTrue(eval.entitlements.contains(LicenseEntitlement.POS_TRANSACTION))
    }

    @Test
    fun demo_after14Days_expiresAndDoesNotAutoConvertToPaid() {
        val eval = LicensePolicyEvaluator.evaluate(demoState(), baseTime + 14L * dayMillis + 1L)
        assertEquals(SubscriptionStatus.EXPIRED, eval.effectiveStatus)
        assertEquals(PlanCode.BIASA, eval.planCode)
        assertFalse(eval.isDemoActive)
        assertFalse(eval.isTransactionAllowed)
        assertFalse(eval.entitlements.contains(LicenseEntitlement.CENTRAL_CATALOG))
        assertTrue(eval.entitlements.contains(LicenseEntitlement.VIEW_HISTORY))
        assertTrue(eval.entitlements.contains(LicenseEntitlement.EXPORT_REPORT))
        assertTrue(eval.entitlements.contains(LicenseEntitlement.EXPORT_BACKUP))
        assertTrue(eval.entitlements.contains(LicenseEntitlement.RENEW_LICENSE))
    }

    @Test
    fun activeBiasa_allowsCorePosButDeniesPremiumEntitlements() {
        val eval = LicensePolicyEvaluator.evaluate(paidState(PlanCode.BIASA), baseTime + 5L * dayMillis)
        assertEquals(SubscriptionStatus.ACTIVE, eval.effectiveStatus)
        assertEquals(PlanCode.BIASA, eval.planCode)
        assertTrue(eval.isTransactionAllowed)
        assertTrue(eval.entitlements.contains(LicenseEntitlement.LOCAL_CATALOG))
        assertFalse(eval.entitlements.contains(LicenseEntitlement.CENTRAL_CATALOG))

        val denied = LicensePolicyEvaluator.requireEntitlement(eval, LicenseEntitlement.CENTRAL_CATALOG)
        assertTrue(denied is DomainResult.Failure)
        assertEquals(ErrorCode.ENTITLEMENT_REQUIRED, (denied as DomainResult.Failure).code)
    }

    @Test
    fun activePremium_afterPaidExpiry_enters30DayGracePeriod() {
        val paidExpiry = baseTime + 30L * dayMillis
        val eval = LicensePolicyEvaluator.evaluate(
            paidState(PlanCode.PREMIUM, paidExpiresAt = paidExpiry),
            paidExpiry + 10L * dayMillis
        )
        assertEquals(SubscriptionStatus.GRACE_PERIOD, eval.effectiveStatus)
        assertFalse(eval.isTransactionAllowed)
        assertFalse(eval.recoveryMode)
        assertEquals(
            setOf(
                LicenseEntitlement.VIEW_HISTORY,
                LicenseEntitlement.EXPORT_REPORT,
                LicenseEntitlement.EXPORT_BACKUP,
                LicenseEntitlement.RENEW_LICENSE
            ),
            eval.entitlements
        )
        val txCheck = LicensePolicyEvaluator.requireEntitlement(eval, LicenseEntitlement.POS_TRANSACTION)
        assertTrue(txCheck is DomainResult.Failure)
        assertEquals(ErrorCode.LICENSE_EXPIRED, (txCheck as DomainResult.Failure).code)
    }

    @Test
    fun after30DayGracePeriod_entersRecoveryModeOnlyRenewAndBackupAllowed() {
        val paidExpiry = baseTime + 30L * dayMillis
        val graceExpiry = LicensePolicyEvaluator.calculateGraceExpiresAt(paidExpiry)
        val eval = LicensePolicyEvaluator.evaluate(
            paidState(PlanCode.PREMIUM, paidExpiresAt = paidExpiry),
            graceExpiry + 1L
        )
        assertEquals(SubscriptionStatus.RECOVERY_MODE, eval.effectiveStatus)
        assertTrue(eval.recoveryMode)
        assertFalse(eval.isTransactionAllowed)
        assertEquals(
            setOf(
                LicenseEntitlement.RENEW_LICENSE,
                LicenseEntitlement.EXPORT_BACKUP
            ),
            eval.entitlements
        )
    }

    @Test
    fun clockRollback_blocksNewTransactionsWhileKeepingViewExportBackupRenew() {
        val state = paidState(
            planCode = PlanCode.PREMIUM,
            startedAt = baseTime,
            paidExpiresAt = baseTime + 30L * dayMillis,
            lastTrustedTime = baseTime + 5L * dayMillis
        )
        // Roll back 2 hours behind lastTrustedTime (exceeds 5 min tolerance)
        val rolledBackTime = baseTime + 5L * dayMillis - (2L * 60L * 60L * 1_000L)
        val clockEval = LicensePolicyEvaluator.evaluateClock(
            nowEpochMillis = rolledBackTime,
            lastTrustedTimeEpochMillis = state.lastTrustedTimeEpochMillis,
            existingClockAnomaly = false
        )
        assertTrue(clockEval.isRollbackDetected)
        assertTrue(clockEval.effectiveClockAnomaly)
        assertEquals(state.lastTrustedTimeEpochMillis, clockEval.nextTrustedTimeEpochMillis)

        val eval = LicensePolicyEvaluator.evaluate(state, rolledBackTime)
        assertTrue(eval.clockAnomaly)
        assertFalse(eval.isTransactionAllowed)
        assertTrue(eval.entitlements.contains(LicenseEntitlement.VIEW_HISTORY))
        assertTrue(eval.entitlements.contains(LicenseEntitlement.EXPORT_REPORT))
        assertTrue(eval.entitlements.contains(LicenseEntitlement.EXPORT_BACKUP))
        assertTrue(eval.entitlements.contains(LicenseEntitlement.RENEW_LICENSE))

        val txCheck = LicensePolicyEvaluator.requireEntitlement(eval, LicenseEntitlement.POS_TRANSACTION)
        assertTrue(txCheck is DomainResult.Failure)
        assertEquals(ErrorCode.CLOCK_ANOMALY, (txCheck as DomainResult.Failure).code)
    }

    @Test
    fun smallClockDriftWithinTolerance_doesNotTriggerAnomaly() {
        val state = paidState(
            planCode = PlanCode.BIASA,
            lastTrustedTime = baseTime + 5L * dayMillis
        )
        val minorDriftTime = state.lastTrustedTimeEpochMillis - 60_000L
        val eval = LicensePolicyEvaluator.evaluate(state, minorDriftTime)
        assertFalse(eval.clockAnomaly)
        assertTrue(eval.isTransactionAllowed)
    }

    @Test
    fun monotonicRollbackWithinSession_triggersClockAnomaly() {
        val clockEval = LicensePolicyEvaluator.evaluateClock(
            nowEpochMillis = baseTime + 1_000L,
            lastTrustedTimeEpochMillis = baseTime,
            existingClockAnomaly = false,
            expectedMonotonicWallTimeMillis = baseTime + 20L * 60L * 1_000L
        )
        assertTrue(clockEval.isRollbackDetected)
        assertTrue(clockEval.effectiveClockAnomaly)
    }

    @Test
    fun demo_withFutureStartDate_doesNotAllowTransactions() {
        val futureStart = baseTime + 2L * dayMillis
        val eval = LicensePolicyEvaluator.evaluate(demoState(startedAt = futureStart).copy(lastTrustedTimeEpochMillis = baseTime), baseTime)
        assertTrue(eval.isNotYetActive)
        assertFalse(eval.isDemoActive)
        assertFalse(eval.isTransactionAllowed)
        assertEquals(SubscriptionStatus.EXPIRED, eval.effectiveStatus)
        assertFalse(eval.entitlements.contains(LicenseEntitlement.POS_TRANSACTION))
        assertFalse(eval.entitlements.contains(LicenseEntitlement.CENTRAL_CATALOG))

        val txCheck = LicensePolicyEvaluator.requireEntitlement(eval, LicenseEntitlement.POS_TRANSACTION)
        assertTrue(txCheck is DomainResult.Failure)
        assertEquals(ErrorCode.ENTITLEMENT_REQUIRED, (txCheck as DomainResult.Failure).code)

        // Saat waktu mencapai futureStart, DEMO baru aktif dengan hak PREMIUM
        val activeAtStart = LicensePolicyEvaluator.evaluate(demoState(startedAt = futureStart).copy(lastTrustedTimeEpochMillis = baseTime), futureStart)
        assertFalse(activeAtStart.isNotYetActive)
        assertTrue(activeAtStart.isDemoActive)
        assertTrue(activeAtStart.isTransactionAllowed)
        assertEquals(SubscriptionStatus.DEMO, activeAtStart.effectiveStatus)
    }

    @Test
    fun active_withFutureValidFrom_doesNotAllowTransactionsOrSessionBypass() {
        val futureStart = baseTime + 3L * dayMillis
        val state = paidState(
            planCode = PlanCode.PREMIUM,
            startedAt = futureStart,
            paidExpiresAt = futureStart + 30L * dayMillis,
            lastTrustedTime = baseTime
        )
        val eval = LicensePolicyEvaluator.evaluate(state, baseTime)
        assertTrue(eval.isNotYetActive)
        assertFalse(eval.isTransactionAllowed)
        assertEquals(SubscriptionStatus.EXPIRED, eval.effectiveStatus)
        assertFalse(eval.entitlements.contains(LicenseEntitlement.POS_TRANSACTION))

        val txCheck = LicensePolicyEvaluator.requireEntitlement(eval, LicenseEntitlement.POS_TRANSACTION)
        assertEquals(ErrorCode.ENTITLEMENT_REQUIRED, (txCheck as DomainResult.Failure).code)

        val snapshot = LicensePolicyEvaluator.toSessionSnapshot(eval, baseTime)
        assertEquals(SubscriptionStatus.EXPIRED, snapshot.subscriptionStatus)
        assertFalse(snapshot.activeEntitlements.contains(LicenseEntitlement.POS_TRANSACTION.name))

        // Invalid zero/negative window fails closed
        val zeroWindow = paidState(
            planCode = PlanCode.BIASA,
            startedAt = baseTime,
            paidExpiresAt = baseTime,
            lastTrustedTime = baseTime
        )
        val zeroEval = LicensePolicyEvaluator.evaluate(zeroWindow, baseTime)
        assertFalse(zeroEval.isTransactionAllowed)
        assertEquals(SubscriptionStatus.EXPIRED, zeroEval.effectiveStatus)
    }
}
