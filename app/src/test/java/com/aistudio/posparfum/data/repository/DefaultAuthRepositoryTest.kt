package com.aistudio.posparfum.data.repository

import com.aistudio.posparfum.domain.auth.AuthUserRecord
import com.aistudio.posparfum.domain.auth.AuthorizeActionUseCase
import com.aistudio.posparfum.domain.auth.ClockProvider
import com.aistudio.posparfum.domain.auth.KdfParameters
import com.aistudio.posparfum.domain.auth.LockoutPolicy
import com.aistudio.posparfum.domain.auth.PermissionCatalog
import com.aistudio.posparfum.domain.auth.UserPermissionOverride
import com.aistudio.posparfum.domain.auth.VerifiedAuthContext
import com.aistudio.posparfum.domain.model.DeviceId
import com.aistudio.posparfum.domain.model.PlanCode
import com.aistudio.posparfum.domain.model.SubscriptionStatus
import com.aistudio.posparfum.domain.model.TenantId
import com.aistudio.posparfum.domain.model.UserId
import com.aistudio.posparfum.domain.model.UserRole
import com.aistudio.posparfum.domain.result.DomainResult
import com.aistudio.posparfum.domain.result.ErrorCode
import com.aistudio.posparfum.domain.session.LicenseEntitlementSnapshot
import com.aistudio.posparfum.domain.session.SessionContext
import com.aistudio.posparfum.platform.security.Pbkdf2PinHasher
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
        overrides: List<UserPermissionOverride> = emptyList()
    ): DefaultAuthRepository {
        val users = listOf(
            AuthUserRecord(ownerId, tenantA, "Pemilik", UserRole.OWNER, true, 1L, 1L),
            AuthUserRecord(cashierId, tenantA, "Kasir 1", UserRole.CASHIER, true, 1L, 1L),
            AuthUserRecord(inactiveCashierId, tenantA, "Kasir Nonaktif", UserRole.CASHIER, false, 1L, 1L),
            AuthUserRecord(noCredUserId, tenantA, "Kasir Tanpa PIN", UserRole.CASHIER, true, 1L, 1L)
        )
        val repo = DefaultAuthRepository(
            pinHasher = testHasher,
            clockProvider = clock,
            lockoutPolicy = LockoutPolicy(),
            initialUsers = users,
            initialOverrides = overrides
        )
        assertTrue(repo.createCredential(ownerId, tenantA, "918273".toCharArray()) is DomainResult.Success)
        assertTrue(repo.createCredential(cashierId, tenantA, "465768".toCharArray()) is DomainResult.Success)
        assertTrue(repo.createCredential(inactiveCashierId, tenantA, "112233".toCharArray()) is DomainResult.Success)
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
}
