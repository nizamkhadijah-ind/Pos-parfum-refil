package com.sumberbarokah.posparfumrefill.data.repository

import com.sumberbarokah.posparfumrefill.domain.auth.AuthUserRecord
import com.sumberbarokah.posparfumrefill.domain.auth.AuthorizeActionUseCase
import com.sumberbarokah.posparfumrefill.domain.auth.BootstrapAuthorizationProof
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.KdfParameters
import com.sumberbarokah.posparfumrefill.domain.auth.LockoutPolicy
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.auth.SingleUseBootstrapAuthorizer
import com.sumberbarokah.posparfumrefill.domain.auth.UserPermissionOverride
import com.sumberbarokah.posparfumrefill.domain.auth.VerifiedAuthContext
import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.LicenseEntitlementSnapshot
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.platform.security.Pbkdf2PinHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultAuthRepositoryTest {

    private val tenantA = TenantId("tenant-a")
    private val tenantB = TenantId("tenant-b")
    private val device1 = DeviceId("device-01")
    private val device2 = DeviceId("device-02")

    private val ownerId = UserId("owner-01")
    private val cashierId = UserId("cashier-01")
    private val inactiveCashierId = UserId("cashier-inactive")
    private val noCredUserId = UserId("cashier-nocred")

    private val validLicense = LicenseEntitlementSnapshot(
        planCode = PlanCode.PREMIUM,
        subscriptionStatus = SubscriptionStatus.ACTIVE,
        activeEntitlements = setOf("POS_TRANSACTION"),
        verifiedAtEpochMillis = 1_766_000_000_000L
    )

    private val authContext = VerifiedAuthContext(
        tenantId = tenantA,
        deviceId = device1,
        licenseState = validLicense
    )

    // Lower iteration count strictly in unit test harness for fast deterministic lockout/concurrency tests.
    // Production default remains 120,000 iterations (tested in Pbkdf2PinHasherTest).
    private val testHasher = Pbkdf2PinHasher(
        parameters = KdfParameters(
            iterations = 10_000,
            saltLengthBytes = 32,
            hashLengthBits = 256
        )
    )

    private class FakeClock(var currentMillis: Long) : ClockProvider {
        override fun nowEpochMillis(): Long = currentMillis
    }

    private suspend fun createFixture(
        clock: FakeClock = FakeClock(1_000_000L),
        overrides: List<UserPermissionOverride> = emptyList(),
        authorizer: SingleUseBootstrapAuthorizer = SingleUseBootstrapAuthorizer(),
        extraUsers: List<AuthUserRecord> = emptyList()
    ): DefaultAuthRepository {
        val users = listOf(
            AuthUserRecord(ownerId, tenantA, "Pemilik", UserRole.OWNER, true, 1L, 1L),
            AuthUserRecord(cashierId, tenantA, "Kasir 1", UserRole.CASHIER, true, 1L, 1L),
            AuthUserRecord(inactiveCashierId, tenantA, "Kasir Nonaktif", UserRole.CASHIER, false, 1L, 1L),
            AuthUserRecord(noCredUserId, tenantA, "Kasir Tanpa PIN", UserRole.CASHIER, true, 1L, 1L)
        ) + extraUsers
        val repo = DefaultAuthRepository(
            pinHasher = testHasher,
            clockProvider = clock,
            lockoutPolicy = LockoutPolicy(),
            bootstrapAuthorizer = authorizer,
            initialUsers = users,
            initialOverrides = overrides
        )
        val bootstrapProof = authorizer.issueProof(
            tenantId = tenantA,
            ownerUserId = ownerId,
            expiresAtEpochMillis = clock.currentMillis + 60_000L
        )
        assertTrue(repo.bootstrapOwnerCredential(bootstrapProof, "918273".toCharArray()) is DomainResult.Success)
        val ownerSession = (repo.authenticate(ownerId, "918273".toCharArray(), authContext) as DomainResult.Success).data
        assertTrue(repo.createCredential(ownerSession, tenantA, cashierId, "465768".toCharArray()) is DomainResult.Success)
        assertTrue(repo.createCredential(ownerSession, tenantA, inactiveCashierId, "112233".toCharArray()) is DomainResult.Success)
        return repo
    }

    @Test
    fun authenticate_distinguishesOwnerAndCashierRolesAndPopulatesValidatedSession() = runBlocking {
        val repo = createFixture()

        val ownerSession = (repo.authenticate(ownerId, "918273".toCharArray(), authContext) as DomainResult.Success).data
        assertEquals(UserRole.OWNER, ownerSession.role)
        assertEquals(tenantA, ownerSession.tenantId)
        assertEquals(device1, ownerSession.deviceId)
        assertTrue(ownerSession.isAuthenticated)
        assertTrue(ownerSession.hasPermission("MANAGE_PRICING"))

        val cashierSession = (repo.authenticate(cashierId, "465768".toCharArray(), authContext) as DomainResult.Success).data
        assertEquals(UserRole.CASHIER, cashierSession.role)
        assertEquals(tenantA, cashierSession.tenantId)
        assertEquals(device1, cashierSession.deviceId)
        assertTrue(cashierSession.hasPermission("CREATE_SALE"))
        assertFalse(cashierSession.hasPermission("MANAGE_PRICING"))
    }

    @Test
    fun authenticate_rejectsInactiveAccountAndMissingCredentialSafely() = runBlocking {
        val repo = createFixture()

        val inactive = repo.authenticate(inactiveCashierId, "112233".toCharArray(), authContext)
        assertTrue(inactive is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (inactive as DomainResult.Failure).code)

        val missingCred = repo.authenticate(noCredUserId, "123456".toCharArray(), authContext)
        val wrongUser = repo.authenticate(UserId("unknown"), "123456".toCharArray(), authContext)
        val wrongPin = repo.authenticate(cashierId, "000000".toCharArray(), authContext)

        // Ensure generic error message does not leak account/PIN existence details
        assertEquals((wrongUser as DomainResult.Failure).safeMessage, (missingCred as DomainResult.Failure).safeMessage)
        assertEquals(wrongUser.safeMessage, (wrongPin as DomainResult.Failure).safeMessage)
    }

    @Test
    fun authenticate_enforcesProgressiveLockout30s5m30mAndResetsOnSuccess() = runBlocking {
        val clock = FakeClock(1_000_000L)
        val repo = createFixture(clock)

        // 4 wrong attempts -> not locked yet
        repeat(4) {
            assertTrue(repo.authenticate(cashierId, "000000".toCharArray(), authContext) is DomainResult.Failure)
        }
        assertNull(repo.getCredentialSnapshot(tenantA, cashierId)?.lockedUntilEpochMillis)

        // 5th failure -> locked 30 seconds (30,000 ms)
        assertTrue(repo.authenticate(cashierId, "000000".toCharArray(), authContext) is DomainResult.Failure)
        val cred5 = repo.getCredentialSnapshot(tenantA, cashierId)!!
        assertEquals(5, cred5.failedAttempts)
        assertEquals(clock.currentMillis + 30_000L, cred5.lockedUntilEpochMillis)

        // Even CORRECT PIN is rejected while locked!
        val duringLock = repo.authenticate(cashierId, "465768".toCharArray(), authContext)
        assertTrue(duringLock is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (duringLock as DomainResult.Failure).code)

        // Advance past 30s -> wrong attempts 6..9 re-lock 30s each; 10th locks 5 minutes (300,000 ms)
        repeat(5) { idx ->
            clock.currentMillis += 31_000L
            assertTrue(repo.authenticate(cashierId, "000000".toCharArray(), authContext) is DomainResult.Failure)
            val snap = repo.getCredentialSnapshot(tenantA, cashierId)!!
            assertEquals(6 + idx, snap.failedAttempts)
            val expectedDuration = if (6 + idx < 10) 30_000L else 300_000L
            assertEquals(clock.currentMillis + expectedDuration, snap.lockedUntilEpochMillis)
        }
        val cred10 = repo.getCredentialSnapshot(tenantA, cashierId)!!
        assertEquals(10, cred10.failedAttempts)
        assertEquals(clock.currentMillis + 300_000L, cred10.lockedUntilEpochMillis)

        // Advance past 5m -> wrong attempts 11..14 re-lock 5m each; 15th locks 30 minutes (1,800,000 ms)
        repeat(5) { idx ->
            clock.currentMillis += 301_000L
            assertTrue(repo.authenticate(cashierId, "000000".toCharArray(), authContext) is DomainResult.Failure)
            val snap = repo.getCredentialSnapshot(tenantA, cashierId)!!
            assertEquals(11 + idx, snap.failedAttempts)
            val expectedDuration = if (11 + idx < 15) 300_000L else 1_800_000L
            assertEquals(clock.currentMillis + expectedDuration, snap.lockedUntilEpochMillis)
        }
        val cred15 = repo.getCredentialSnapshot(tenantA, cashierId)!!
        assertEquals(15, cred15.failedAttempts)
        assertEquals(clock.currentMillis + 1_800_000L, cred15.lockedUntilEpochMillis)

        // Even CORRECT PIN is rejected while 30m locked!
        assertTrue(repo.authenticate(cashierId, "465768".toCharArray(), authContext) is DomainResult.Failure)

        // Advance past 30m -> valid PIN succeeds and resets failedAttempts & lockedUntil
        clock.currentMillis += 1_801_000L
        val success = repo.authenticate(cashierId, "465768".toCharArray(), authContext)
        assertTrue(success is DomainResult.Success)
        val afterReset = repo.getCredentialSnapshot(tenantA, cashierId)!!
        assertEquals(0, afterReset.failedAttempts)
        assertNull(afterReset.lockedUntilEpochMillis)
    }

    @Test
    fun authenticate_concurrentFailuresDoNotLoseCount() = runBlocking {
        val repo = createFixture()

        // Fire 5 concurrent wrong PIN attempts across worker threads -> all must increment failedAttempts atomically
        val results = (1..5).map {
            async(Dispatchers.Default) {
                repo.authenticate(cashierId, "999999".toCharArray(), authContext)
            }
        }.awaitAll()

        assertTrue(results.all { it is DomainResult.Failure })
        val snapshot = repo.getCredentialSnapshot(tenantA, cashierId)!!
        assertEquals(5, snapshot.failedAttempts)
        assertNotNull(snapshot.lockedUntilEpochMillis)
    }

    @Test
    fun permissionOverrides_neverEscalateCashierToOwnerOnlyAndRejectUnregistered() = runBlocking {
        val overrides = listOf(
            UserPermissionOverride(tenantA, cashierId, "MANAGE_PRICING", true),
            UserPermissionOverride(tenantA, cashierId, "CREATE_REFUND", true),
            UserPermissionOverride(tenantA, cashierId, "manage_discounts", true),
            UserPermissionOverride(tenantA, cashierId, "UNKNOWN_CUSTOM_PERMISSION", true),
            // Different tenant override must be ignored
            UserPermissionOverride(tenantB, cashierId, "CREATE_SALE", false)
        )
        val repo = createFixture(overrides = overrides)
        val authorize = AuthorizeActionUseCase()

        val cashierSession = (repo.authenticate(cashierId, "465768".toCharArray(), authContext) as DomainResult.Success).data

        // Regular cashier permission still allowed
        assertTrue(authorize.execute(cashierSession, "CREATE_SALE") is DomainResult.Success)

        // OWNER-only overrides must be blocked
        for (ownerOnly in listOf("MANAGE_PRICING", "CREATE_REFUND", "MANAGE_DISCOUNTS")) {
            assertFalse(cashierSession.hasPermission(ownerOnly))
            assertEquals(
                ErrorCode.PERMISSION_DENIED,
                (authorize.execute(cashierSession, ownerOnly) as DomainResult.Failure).code
            )
        }

        // Unregistered permissions must be rejected for BOTH cashier and owner
        assertFalse(PermissionCatalog.isRegistered("UNKNOWN_CUSTOM_PERMISSION"))
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (authorize.execute(cashierSession, "UNKNOWN_CUSTOM_PERMISSION") as DomainResult.Failure).code
        )
        val ownerSession = (repo.authenticate(ownerId, "918273".toCharArray(), authContext) as DomainResult.Success).data
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (authorize.execute(ownerSession, "UNKNOWN_CUSTOM_PERMISSION") as DomainResult.Failure).code
        )
    }

    @Test
    fun setUserActive_cannotDeactivateLastActiveOwner() = runBlocking {
        val repo = createFixture()
        val ownerSession = (repo.authenticate(ownerId, "918273".toCharArray(), authContext) as DomainResult.Success).data

        val deactivateLastOwner = repo.setUserActive(ownerSession, ownerId, false)
        assertTrue(deactivateLastOwner is DomainResult.Failure)
        assertEquals(ErrorCode.VALIDATION_ERROR, (deactivateLastOwner as DomainResult.Failure).code)

        // Cashier can be deactivated by OWNER
        val deactivateCashier = repo.setUserActive(ownerSession, cashierId, false)
        assertTrue(deactivateCashier is DomainResult.Success)
        assertFalse((deactivateCashier as DomainResult.Success).data.isActive)
    }

    @Test
    fun validateSessionContext_rejectsTenantDeviceOrLicenseMismatchAndUnauthenticated() = runBlocking {
        val repo = createFixture()
        val validSession = (repo.authenticate(ownerId, "918273".toCharArray(), authContext) as DomainResult.Success).data

        assertTrue(repo.validateSessionContext(validSession, tenantA, device1) is DomainResult.Success)

        val tenantMismatch = repo.validateSessionContext(validSession, tenantB, device1) as DomainResult.Failure
        assertEquals(ErrorCode.TENANT_MISMATCH, tenantMismatch.code)

        val deviceMismatch = repo.validateSessionContext(validSession, tenantA, device2) as DomainResult.Failure
        assertEquals(ErrorCode.SESSION_INVALID, deviceMismatch.code)

        val unverifiedLicense = validSession.copy(
            licenseState = validLicense.copy(verifiedAtEpochMillis = 0L)
        )
        assertEquals(
            ErrorCode.SESSION_INVALID,
            (repo.validateSessionContext(unverifiedLicense, tenantA, device1) as DomainResult.Failure).code
        )

        val unauthSession: SessionContext = validSession.copy(isAuthenticated = false)
        assertEquals(
            ErrorCode.SESSION_INVALID,
            (repo.validateSessionContext(unauthSession, tenantA, device1) as DomainResult.Failure).code
        )
    }

    @Test
    fun credentialRecord_toStringRedactsSensitiveMaterial() = runBlocking {
        val repo = createFixture()
        val record = repo.getCredentialSnapshot(tenantA, ownerId)!!
        val rendered = record.toString()
        assertTrue(rendered.contains("pinHash=[REDACTED]"))
        assertTrue(rendered.contains("salt=[REDACTED]"))
        assertFalse(rendered.contains("918273"))
    }

    @Test
    fun createCredential_rejectsCashierEvenWithManageUsersInEffectivePermissions() = runBlocking {
        val repo = createFixture()
        val cashierSession = (repo.authenticate(cashierId, "465768".toCharArray(), authContext) as DomainResult.Success).data
        val escalatedCashier = cashierSession.copy(
            effectivePermissions = cashierSession.effectivePermissions + "MANAGE_USERS"
        )

        val attemptSelf = repo.createCredential(escalatedCashier, tenantA, cashierId, "654321".toCharArray())
        val attemptOwner = repo.createCredential(escalatedCashier, tenantA, ownerId, "654321".toCharArray())

        assertEquals(ErrorCode.PERMISSION_DENIED, (attemptSelf as DomainResult.Failure).code)
        assertEquals(ErrorCode.PERMISSION_DENIED, (attemptOwner as DomainResult.Failure).code)
        // Original PINs remain unchanged
        assertTrue(repo.authenticate(cashierId, "465768".toCharArray(), authContext) is DomainResult.Success)
        assertTrue(repo.authenticate(ownerId, "918273".toCharArray(), authContext) is DomainResult.Success)
    }

    @Test
    fun createCredential_rejectsUnauthenticatedAndTenantMismatch() = runBlocking {
        val repo = createFixture()
        val ownerSession = (repo.authenticate(ownerId, "918273".toCharArray(), authContext) as DomainResult.Success).data
        val unauthenticated = ownerSession.copy(isAuthenticated = false)

        val unauthResult = repo.createCredential(unauthenticated, tenantA, noCredUserId, "135790".toCharArray())
        assertEquals(ErrorCode.SESSION_INVALID, (unauthResult as DomainResult.Failure).code)

        val tenantMismatchResult = repo.createCredential(ownerSession, tenantB, noCredUserId, "135790".toCharArray())
        assertEquals(ErrorCode.TENANT_MISMATCH, (tenantMismatchResult as DomainResult.Failure).code)
        assertNull(repo.getCredentialSnapshot(tenantA, noCredUserId))
    }

    @Test
    fun createCredential_rejectsMissingPermissionAndMissingUserAndAllowsAuthorizedCashierCredential() = runBlocking {
        val repo = createFixture()
        val ownerSession = (repo.authenticate(ownerId, "918273".toCharArray(), authContext) as DomainResult.Success).data

        val withoutManageUsers = ownerSession.copy(
            effectivePermissions = ownerSession.effectivePermissions - "MANAGE_USERS"
        )
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (repo.createCredential(withoutManageUsers, tenantA, noCredUserId, "135790".toCharArray()) as DomainResult.Failure).code
        )

        val missingTarget = repo.createCredential(ownerSession, tenantA, UserId("missing-user"), "135790".toCharArray())
        assertEquals(ErrorCode.VALIDATION_ERROR, (missingTarget as DomainResult.Failure).code)

        val created = repo.createCredential(ownerSession, tenantA, noCredUserId, "135790".toCharArray())
        assertTrue(created is DomainResult.Success)
        assertTrue(repo.authenticate(noCredUserId, "135790".toCharArray(), authContext) is DomainResult.Success)

        // Authorized OWNER can reset CASHIER credential
        val replaced = repo.createCredential(ownerSession, tenantA, cashierId, "246810".toCharArray())
        assertTrue(replaced is DomainResult.Success)
        assertTrue(repo.authenticate(cashierId, "465768".toCharArray(), authContext) is DomainResult.Failure)
        assertTrue(repo.authenticate(cashierId, "246810".toCharArray(), authContext) is DomainResult.Success)
    }

    @Test
    fun createCredential_cannotOverwriteOrCreateOwnerCredentialEvenByAuthorizedOwner() = runBlocking {
        val secondOwnerId = UserId("owner-02")
        val repo = createFixture(
            extraUsers = listOf(AuthUserRecord(secondOwnerId, tenantA, "Pemilik 2", UserRole.OWNER, true, 1L, 1L))
        )
        val ownerSession = (repo.authenticate(ownerId, "918273".toCharArray(), authContext) as DomainResult.Success).data

        val overwriteSelf = repo.createCredential(ownerSession, tenantA, ownerId, "111222".toCharArray())
        assertEquals(ErrorCode.PERMISSION_DENIED, (overwriteSelf as DomainResult.Failure).code)

        val createOtherOwner = repo.createCredential(ownerSession, tenantA, secondOwnerId, "111222".toCharArray())
        assertEquals(ErrorCode.PERMISSION_DENIED, (createOtherOwner as DomainResult.Failure).code)

        assertTrue(repo.authenticate(ownerId, "918273".toCharArray(), authContext) is DomainResult.Success)
        assertNull(repo.getCredentialSnapshot(tenantA, secondOwnerId))
    }

    @Test
    fun changeOwnerPin_requiresLiveReauthenticationAndEnforcesLockout() = runBlocking {
        val clock = FakeClock(1_000_000L)
        val repo = createFixture(clock)
        val ownerSession = (repo.authenticate(ownerId, "918273".toCharArray(), authContext) as DomainResult.Success).data
        val cashierSession = (repo.authenticate(cashierId, "465768".toCharArray(), authContext) as DomainResult.Success).data

        // Cashier cannot call changeOwnerPin
        val cashierAttempt = repo.changeOwnerPin(cashierSession, "465768".toCharArray(), "555666".toCharArray())
        assertEquals(ErrorCode.PERMISSION_DENIED, (cashierAttempt as DomainResult.Failure).code)

        // Wrong current PIN fails and increments failedAttempts
        val wrongCurrent = repo.changeOwnerPin(ownerSession, "000000".toCharArray(), "555666".toCharArray())
        assertEquals(ErrorCode.PERMISSION_DENIED, (wrongCurrent as DomainResult.Failure).code)
        assertEquals(1, repo.getCredentialSnapshot(tenantA, ownerId)!!.failedAttempts)

        // 4 more wrong attempts trigger 30s lockout
        repeat(4) {
            assertTrue(repo.changeOwnerPin(ownerSession, "000000".toCharArray(), "555666".toCharArray()) is DomainResult.Failure)
        }
        val lockedSnap = repo.getCredentialSnapshot(tenantA, ownerId)!!
        assertEquals(5, lockedSnap.failedAttempts)
        assertEquals(clock.currentMillis + 30_000L, lockedSnap.lockedUntilEpochMillis)

        // Even valid current PIN is rejected during lockout
        val duringLock = repo.changeOwnerPin(ownerSession, "918273".toCharArray(), "555666".toCharArray())
        assertEquals(ErrorCode.PERMISSION_DENIED, (duringLock as DomainResult.Failure).code)

        // After lockout expires, valid current PIN rotates credential and resets failedAttempts
        clock.currentMillis += 31_000L
        val rotated = repo.changeOwnerPin(ownerSession, "918273".toCharArray(), "555666".toCharArray())
        assertTrue(rotated is DomainResult.Success)
        val afterRotate = repo.getCredentialSnapshot(tenantA, ownerId)!!
        assertEquals(0, afterRotate.failedAttempts)
        assertNull(afterRotate.lockedUntilEpochMillis)

        assertTrue(repo.authenticate(ownerId, "918273".toCharArray(), authContext) is DomainResult.Failure)
        assertTrue(repo.authenticate(ownerId, "555666".toCharArray(), authContext) is DomainResult.Success)
    }

    @Test
    fun bootstrapOwnerCredential_enforcesTrustedSingleUseProofAndRejectsRebootstrap() = runBlocking {
        val clock = FakeClock(2_000_000L)
        val authorizer = SingleUseBootstrapAuthorizer()
        val users = listOf(
            AuthUserRecord(ownerId, tenantA, "Pemilik", UserRole.OWNER, true, 1L, 1L),
            AuthUserRecord(cashierId, tenantA, "Kasir", UserRole.CASHIER, true, 1L, 1L)
        )

        // Repository without authorizer denies bootstrap by default
        val repoNoAuthorizer = DefaultAuthRepository(testHasher, clock, initialUsers = users)
        val orphanProof = authorizer.issueProof(tenantA, ownerId, clock.currentMillis + 60_000L)
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (repoNoAuthorizer.bootstrapOwnerCredential(orphanProof, "918273".toCharArray()) as DomainResult.Failure).code
        )

        val repo = DefaultAuthRepository(testHasher, clock, bootstrapAuthorizer = authorizer, initialUsers = users)

        // Forged proof rejected
        val forgedProof = BootstrapAuthorizationProof(tenantA, ownerId, ByteArray(32) { 7 }, clock.currentMillis + 60_000L)
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (repo.bootstrapOwnerCredential(forgedProof, "918273".toCharArray()) as DomainResult.Failure).code
        )

        // Expired proof rejected
        val expiredProof = authorizer.issueProof(tenantA, ownerId, clock.currentMillis - 1L)
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (repo.bootstrapOwnerCredential(expiredProof, "918273".toCharArray()) as DomainResult.Failure).code
        )

        // Wrong tenant proof rejected by authorizer binding and repository lookup
        val wrongTenantProof = authorizer.issueProof(tenantB, ownerId, clock.currentMillis + 60_000L)
        assertEquals(
            ErrorCode.TENANT_MISMATCH,
            (authorizer.verify(wrongTenantProof, tenantA, ownerId, clock.currentMillis) as DomainResult.Failure).code
        )
        assertEquals(
            ErrorCode.VALIDATION_ERROR,
            (repo.bootstrapOwnerCredential(wrongTenantProof, "918273".toCharArray()) as DomainResult.Failure).code
        )

        // Wrong user proof (CASHIER target or mismatched user binding) rejected
        val wrongUserProof = authorizer.issueProof(tenantA, cashierId, clock.currentMillis + 60_000L)
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (authorizer.verify(wrongUserProof, tenantA, ownerId, clock.currentMillis) as DomainResult.Failure).code
        )
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (repo.bootstrapOwnerCredential(wrongUserProof, "918273".toCharArray()) as DomainResult.Failure).code
        )

        // Valid proof succeeds once
        val validProof = authorizer.issueProof(tenantA, ownerId, clock.currentMillis + 60_000L)
        assertFalse(validProof.toString().contains("Byte"))
        assertTrue(validProof.toString().contains("token=[REDACTED]"))
        assertTrue(repo.bootstrapOwnerCredential(validProof, "918273".toCharArray()) is DomainResult.Success)

        // Reusing same proof is rejected
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (repo.bootstrapOwnerCredential(validProof, "112233".toCharArray()) as DomainResult.Failure).code
        )

        // Fresh proof cannot re-bootstrap tenant that already has OWNER credential
        val freshProof = authorizer.issueProof(tenantA, ownerId, clock.currentMillis + 60_000L)
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (repo.bootstrapOwnerCredential(freshProof, "112233".toCharArray()) as DomainResult.Failure).code
        )

        // Original bootstrapped PIN stays intact
        assertTrue(repo.authenticate(ownerId, "918273".toCharArray(), authContext) is DomainResult.Success)
    }

    @Test
    fun bootstrapOwnerCredential_concurrentCallsAllowOnlySingleWinner() = runBlocking {
        val clock = FakeClock(3_000_000L)
        val authorizer = SingleUseBootstrapAuthorizer()
        val users = listOf(AuthUserRecord(ownerId, tenantA, "Pemilik", UserRole.OWNER, true, 1L, 1L))
        val repo = DefaultAuthRepository(testHasher, clock, bootstrapAuthorizer = authorizer, initialUsers = users)

        val proofs = (1..6).map {
            authorizer.issueProof(tenantA, ownerId, clock.currentMillis + 60_000L)
        }

        val results = proofs.mapIndexed { idx, proof ->
            async(Dispatchers.Default) {
                repo.bootstrapOwnerCredential(proof, "91827$idx".toCharArray())
            }
        }.awaitAll()

        assertEquals(1, results.count { it is DomainResult.Success })
        assertEquals(5, results.count { it is DomainResult.Failure })
        assertNotNull(repo.getCredentialSnapshot(tenantA, ownerId))
    }
}
