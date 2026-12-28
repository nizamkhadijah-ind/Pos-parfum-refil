package com.sumberbarokah.posparfumrefill.presentation.t10

import android.os.Looper
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.cash.ActiveCashSessionState
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementCategory
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementDirection
import com.sumberbarokah.posparfumrefill.domain.cash.CashMovementRecord
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionRecord
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionRepository
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionStatus
import com.sumberbarokah.posparfumrefill.domain.cash.CashSessionSummary
import com.sumberbarokah.posparfumrefill.domain.cash.CloseCashSessionInput
import com.sumberbarokah.posparfumrefill.domain.cash.CloseCashSessionUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.GetActiveCashSessionUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.GetCashSessionSummaryUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.ListCashSessionsUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionInput
import com.sumberbarokah.posparfumrefill.domain.cash.OpenCashSessionUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.OwnerCashCorrectionRecord
import com.sumberbarokah.posparfumrefill.domain.cash.RecordCashMovementInput
import com.sumberbarokah.posparfumrefill.domain.cash.RecordCashMovementUseCase
import com.sumberbarokah.posparfumrefill.domain.cash.RecordOwnerCashCorrectionInput
import com.sumberbarokah.posparfumrefill.domain.cash.RecordOwnerCashCorrectionUseCase
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class T10CashViewModelTest {

    private val now = 1_766_900_000_000L
    private val clock = ClockProvider { now }
    private val tenantId = TenantId("tenant-vm")
    private val cashierId = UserId("cashier-vm")
    private val ownerId = UserId("owner-vm")

    private fun cashierSession() = SessionContext(
        tenantId = tenantId,
        userId = cashierId,
        role = UserRole.CASHIER,
        deviceId = DeviceId("dev-1"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.CASHIER),
        isAuthenticated = true
    )

    private fun ownerSession() = SessionContext(
        tenantId = tenantId,
        userId = ownerId,
        role = UserRole.OWNER,
        deviceId = DeviceId("dev-1"),
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION", "ADJUST_CASH_SESSION"),
            verifiedAtEpochMillis = now
        ),
        effectivePermissions = PermissionCatalog.defaultPermissionsFor(UserRole.OWNER),
        isAuthenticated = true
    )

    private fun createViewModel(
        repo: CashSessionRepository,
        session: SessionContext = cashierSession()
    ): T10CashViewModel {
        var seq = 0
        val deps = T10Dependencies(
            openCashSessionUseCase = OpenCashSessionUseCase(repo),
            getActiveCashSessionUseCase = GetActiveCashSessionUseCase(repo),
            recordCashMovementUseCase = RecordCashMovementUseCase(repo),
            closeCashSessionUseCase = CloseCashSessionUseCase(repo),
            getCashSessionSummaryUseCase = GetCashSessionSummaryUseCase(repo),
            listCashSessionsUseCase = ListCashSessionsUseCase(repo),
            recordOwnerCashCorrectionUseCase = RecordOwnerCashCorrectionUseCase(repo),
            clockProvider = clock
        )
        return T10CashViewModel(deps, session) {
            seq += 1
            "t10-gen-$seq"
        }
    }

    private fun drainMain(
        vm: T10CashViewModel,
        condition: (T10CashUiState) -> Boolean
    ) {
        val looper = Shadows.shadowOf(Looper.getMainLooper())
        val deadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline) {
            looper.idle()
            if (condition(vm.uiState.value)) {
                looper.idle()
                return
            }
            Thread.sleep(10)
        }
        looper.idle()
    }

    @Test
    fun openSessionDoubleSubmitGuardMovementAndVarianceRequiredOnClose() {
        val repo = FakeCashSessionRepository(writeDelayMs = 40L)
        val vm = createViewModel(repo, cashierSession())
        drainMain(vm) { !it.isLoading }

        assertFalse(vm.uiState.value.canOwnerCorrect)
        vm.updateOpeningCashRaw("150000")
        vm.submitOpenCashSession()
        vm.submitOpenCashSession() // double-submit ignored
        drainMain(vm) { !it.isSubmitting && it.ownActiveSummary != null }

        assertEquals(1, repo.openCalls.size)
        assertEquals(150_000L, vm.uiState.value.ownActiveSummary?.session?.openingCash?.amount)

        // Open movement dialog, validate missing reason, then submit valid cash OUT
        vm.openMovementDialog(CashMovementDirection.OUT)
        vm.updateMovementAmountRaw("20000")
        vm.submitCashMovement()
        assertNotNull(vm.uiState.value.movementForm.errorMessage)
        assertEquals(0, repo.movementCalls.size)

        vm.updateMovementReason("Beli plastik packing")
        vm.submitCashMovement()
        drainMain(vm) { !it.isSubmitting && !it.showMovementDialog }

        assertEquals(1, repo.movementCalls.size)
        assertEquals(130_000L, vm.uiState.value.ownActiveSummary?.expectedCash?.amount)

        // Open close dialog, enter mismatched physical cash without reason -> inline validation blocks submit
        vm.openCloseSessionDialog()
        assertTrue(vm.uiState.value.showCloseDialog)
        vm.updateClosePhysicalCashRaw("125000")
        assertEquals(-5_000L, vm.uiState.value.closeForm.previewVariance)
        assertTrue(vm.uiState.value.closeForm.requiresVarianceReason)

        vm.submitCloseCashSession()
        assertNotNull(vm.uiState.value.closeForm.errorMessage)
        assertEquals(0, repo.closeCalls.size)

        // Provide reason and close
        vm.updateCloseVarianceReason("Salah kembalian")
        vm.submitCloseCashSession()
        drainMain(vm) { !it.isSubmitting && !it.showCloseDialog }

        assertEquals(1, repo.closeCalls.size)
        assertNull(vm.uiState.value.ownActiveSummary)
        assertEquals(CashSessionStatus.CLOSED, vm.uiState.value.selectedSummary?.session?.status)
    }

    @Test
    fun ownerCanSubmitAppendOnlyCorrectionOnClosedSession() {
        val repo = FakeCashSessionRepository(seedClosedSession = true)
        val vm = createViewModel(repo, ownerSession())
        drainMain(vm) { !it.isLoading && it.selectedSummary != null }

        assertTrue(vm.uiState.value.canOwnerCorrect)
        val closedSummary = vm.uiState.value.selectedSummary!!
        vm.openOwnerCorrectionDialog(closedSummary)
        assertTrue(vm.uiState.value.showOwnerCorrectionDialog)

        vm.updateOwnerCorrectionPhysicalRaw("150000")
        vm.submitOwnerCashCorrection()
        assertNotNull(vm.uiState.value.ownerCorrectionForm.errorMessage)
        assertEquals(0, repo.correctionCalls.size)

        vm.updateOwnerCorrectionReason("Ditemukan selipan uang di laci")
        vm.submitOwnerCashCorrection()
        drainMain(vm) { !it.isSubmitting && !it.showOwnerCorrectionDialog }

        assertEquals(1, repo.correctionCalls.size)
        assertEquals(1, vm.uiState.value.selectedSummary?.corrections?.size)
        assertEquals(150_000L, vm.uiState.value.selectedSummary?.effectivePhysicalCash?.amount)
        assertEquals(0L, vm.uiState.value.selectedSummary?.effectiveVariance)
    }

    @Test
    fun openSessionShowsWarningBannerWhenPostSaveRefreshFails() {
        val repo = FakeCashSessionRepository(writeDelayMs = 10L)
        val vm = createViewModel(repo, cashierSession())
        drainMain(vm) { !it.isLoading }

        repo.failListSessions = true
        vm.updateOpeningCashRaw("100000")
        vm.submitOpenCashSession()
        drainMain(vm) { !it.isSubmitting && it.banner != null }

        assertEquals(1, repo.openCalls.size)
        assertEquals(
            com.sumberbarokah.posparfumrefill.presentation.t04.MessageSeverity.WARNING,
            vm.uiState.value.banner?.severity
        )
    }

    private class FakeCashSessionRepository(
        private val writeDelayMs: Long = 0L,
        seedClosedSession: Boolean = false
    ) : CashSessionRepository {
        var failListSessions: Boolean = false
        val openCalls = mutableListOf<OpenCashSessionInput>()
        val movementCalls = mutableListOf<RecordCashMovementInput>()
        val closeCalls = mutableListOf<CloseCashSessionInput>()
        val correctionCalls = mutableListOf<RecordOwnerCashCorrectionInput>()

        private val sessions = mutableListOf<CashSessionRecord>()
        private val movements = mutableListOf<CashMovementRecord>()
        private val corrections = mutableListOf<OwnerCashCorrectionRecord>()

        init {
            if (seedClosedSession) {
                sessions.add(
                    CashSessionRecord(
                        id = "cs-closed-1",
                        tenantId = TenantId("tenant-vm"),
                        cashierUserId = UserId("cashier-vm"),
                        cashierName = "Kasir VM",
                        cashierRole = UserRole.CASHIER,
                        openedAtEpochMillis = 1_766_890_000_000L,
                        openingCash = Rupiah(100_000L),
                        closedAtEpochMillis = 1_766_895_000_000L,
                        physicalCash = Rupiah(142_000L),
                        expectedCash = Rupiah(150_000L),
                        variance = -8_000L,
                        varianceReason = "Kurang hitung",
                        status = CashSessionStatus.CLOSED
                    )
                )
            }
        }

        override suspend fun openCashSession(
            session: SessionContext,
            input: OpenCashSessionInput
        ): DomainResult<CashSessionRecord> {
            if (writeDelayMs > 0L) withContext(Dispatchers.Default) { delay(writeDelayMs) }
            openCalls.add(input)
            val record = CashSessionRecord(
                id = "cs-${sessions.size + 1}",
                tenantId = session.tenantId,
                cashierUserId = session.userId,
                cashierName = "Kasir VM",
                cashierRole = session.role,
                openedAtEpochMillis = 1_766_900_000_000L,
                openingCash = input.openingCash,
                closedAtEpochMillis = null,
                physicalCash = null,
                expectedCash = null,
                variance = null,
                varianceReason = null,
                status = CashSessionStatus.OPEN
            )
            sessions.add(0, record)
            return DomainResult.Success(record)
        }

        override suspend fun getActiveCashSession(session: SessionContext): DomainResult<ActiveCashSessionState> {
            val active = sessions.firstOrNull { it.status == CashSessionStatus.OPEN && it.cashierUserId == session.userId }
            return DomainResult.Success(
                ActiveCashSessionState(
                    ownActiveSession = active?.let(::toSummary),
                    lockingOpenSession = null
                )
            )
        }

        override suspend fun recordCashMovement(
            session: SessionContext,
            input: RecordCashMovementInput
        ): DomainResult<CashMovementRecord> {
            if (writeDelayMs > 0L) withContext(Dispatchers.Default) { delay(writeDelayMs) }
            movementCalls.add(input)
            val mv = CashMovementRecord(
                id = "mv-${movements.size + 1}",
                tenantId = session.tenantId,
                cashSessionId = input.cashSessionId,
                direction = input.direction,
                category = input.category,
                amount = input.amount,
                reason = input.reason.trim(),
                actorUserId = session.userId,
                actorName = "Kasir VM",
                approvedBy = null,
                approvedByName = null,
                occurredAtEpochMillis = 1_766_900_010_000L,
                referenceType = input.referenceType,
                referenceId = input.referenceId
            )
            movements.add(mv)
            return DomainResult.Success(mv)
        }

        override suspend fun closeCashSession(
            session: SessionContext,
            input: CloseCashSessionInput
        ): DomainResult<CashSessionSummary> {
            if (writeDelayMs > 0L) withContext(Dispatchers.Default) { delay(writeDelayMs) }
            closeCalls.add(input)
            val idx = sessions.indexOfFirst { it.id == input.cashSessionId }
            val current = sessions[idx]
            val summaryBefore = toSummary(current)
            val expected = summaryBefore.expectedCash.amount
            val variance = input.physicalCash.amount - expected
            val updated = current.copy(
                status = CashSessionStatus.CLOSED,
                closedAtEpochMillis = 1_766_900_050_000L,
                physicalCash = input.physicalCash,
                expectedCash = Rupiah(expected),
                variance = variance,
                varianceReason = input.varianceReason
            )
            sessions[idx] = updated
            return DomainResult.Success(toSummary(updated))
        }

        override suspend fun getCashSessionSummary(
            session: SessionContext,
            cashSessionId: String
        ): DomainResult<CashSessionSummary> {
            val found = sessions.firstOrNull { it.id == cashSessionId }
                ?: return DomainResult.Failure(ErrorCode.TENANT_MISMATCH, "Not found")
            return DomainResult.Success(toSummary(found))
        }

        override suspend fun listCashSessions(
            session: SessionContext,
            limit: Int
        ): DomainResult<List<CashSessionSummary>> =
            if (failListSessions) {
                DomainResult.Failure(ErrorCode.VALIDATION_ERROR, "Gagal memuat riwayat sesi kas")
            } else {
                DomainResult.Success(sessions.map(::toSummary))
            }

        override suspend fun recordOwnerCashCorrection(
            session: SessionContext,
            input: RecordOwnerCashCorrectionInput
        ): DomainResult<OwnerCashCorrectionRecord> {
            if (writeDelayMs > 0L) delay(writeDelayMs)
            correctionCalls.add(input)
            val target = sessions.first { it.id == input.cashSessionId }
            val expected = target.expectedCash?.amount ?: 0L
            val oldPhys = corrections.lastOrNull()?.newPhysicalCash ?: target.physicalCash ?: Rupiah.ZERO
            val rec = OwnerCashCorrectionRecord(
                auditId = "aud-${corrections.size + 1}",
                cashSessionId = target.id,
                actorUserId = session.userId,
                actorName = "Owner",
                oldPhysicalCash = oldPhys,
                newPhysicalCash = input.correctedPhysicalCash,
                expectedCash = Rupiah(expected),
                oldVariance = oldPhys.amount - expected,
                newVariance = input.correctedPhysicalCash.amount - expected,
                reason = input.reason.trim(),
                occurredAtEpochMillis = 1_766_900_090_000L,
                idempotencyKey = input.idempotencyKey
            )
            corrections.add(rec)
            return DomainResult.Success(rec)
        }

        private fun toSummary(session: CashSessionRecord): CashSessionSummary {
            val sessMovements = movements.filter { it.cashSessionId == session.id }
            val inTotal = sessMovements.filter { it.direction == CashMovementDirection.IN }.sumOf { it.amount.amount }
            val outTotal = sessMovements.filter { it.direction == CashMovementDirection.OUT }.sumOf { it.amount.amount }
            val expected = session.expectedCash?.amount ?: (session.openingCash.amount + inTotal - outTotal)
            return CashSessionSummary(
                session = session,
                cashSalesTotal = Rupiah.ZERO,
                transferSalesTotal = Rupiah.ZERO,
                qrisSalesTotal = Rupiah.ZERO,
                nonSaleCashInTotal = Rupiah(inTotal),
                nonSaleCashOutTotal = Rupiah(outTotal),
                cashRefundsTotal = Rupiah.ZERO,
                nonCashRefundsTotal = Rupiah.ZERO,
                expectedCash = Rupiah(expected),
                movements = sessMovements,
                corrections = corrections.filter { it.cashSessionId == session.id }
            )
        }
    }
}
