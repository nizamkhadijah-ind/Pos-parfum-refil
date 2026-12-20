package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.AppUserEntity
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.LockoutPolicy
import com.sumberbarokah.posparfumrefill.domain.auth.SingleUseBootstrapAuthorizer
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
import com.sumberbarokah.posparfumrefill.domain.tenant.RegisterTenantInput
import com.sumberbarokah.posparfumrefill.domain.tenant.RegisterTenantUseCase
import com.sumberbarokah.posparfumrefill.platform.security.Pbkdf2PinHasher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomAuthRepositoryTest {

    private lateinit var database: PosParfumDatabase
    private lateinit var tenantRepo: RoomTenantRepository
    private lateinit var authorizer: SingleUseBootstrapAuthorizer
    private lateinit var authRepo: RoomAuthRepository
    private val hasher = Pbkdf2PinHasher()

    private var now = 1_760_000_000_000L
    private val clock = ClockProvider { now }
    private val deviceId = DeviceId("dev-room-auth-01")

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PosParfumDatabase::class.java)
            .addCallback(PosParfumDatabase.createIntegrityCallback())
            .allowMainThreadQueries()
            .build()
        tenantRepo = RoomTenantRepository(database)
        authorizer = SingleUseBootstrapAuthorizer()
        authRepo = RoomAuthRepository(
            database = database,
            pinHasher = hasher,
            clockProvider = clock,
            lockoutPolicy = LockoutPolicy(),
            bootstrapAuthorizer = authorizer
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun onboardTenant(): TenantId {
        val res = RegisterTenantUseCase(tenantRepo, clock).execute(
            RegisterTenantInput(
                storeName = "Aroma Nusantara",
                ownerName = "Budi Santoso",
                whatsapp = "+6281234567890"
            )
        )
        return (res as DomainResult.Success).data.tenant.id
    }

    private fun verifiedContext(tenantId: TenantId) = VerifiedAuthContext(
        tenantId = tenantId,
        deviceId = deviceId,
        licenseState = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("POS_TRANSACTION"),
            clockAnomaly = false,
            verifiedAtEpochMillis = now
        )
    )

    @Test
    fun ownerSetupAndBootstrap_persistsAcrossNewRepositoryInstance_andMaintainsAuditChain() = runBlocking {
        val tenantId = onboardTenant()
        assertFalse(authRepo.hasOwnerAccount(tenantId))
        assertFalse(authRepo.hasOwnerCredential(tenantId))

        val ownerRes = authRepo.createInitialOwnerAccountAtomic(tenantId, "Budi Santoso")
        assertTrue(ownerRes is DomainResult.Success)
        val owner = (ownerRes as DomainResult.Success).data
        assertEquals(UserRole.OWNER, owner.role)
        assertTrue(authRepo.hasOwnerAccount(tenantId))
        assertFalse(authRepo.hasOwnerCredential(tenantId))

        val proof = authorizer.issueProof(tenantId, owner.id, now + 60_000L)
        val credRes = authRepo.bootstrapOwnerCredential(proof, "123456".toCharArray())
        assertTrue(credRes is DomainResult.Success)
        assertTrue(authRepo.hasOwnerCredential(tenantId))

        // Proof sekali pakai tidak bisa dipakai ulang
        val replayCred = authRepo.bootstrapOwnerCredential(proof, "654321".toCharArray())
        assertTrue(replayCred is DomainResult.Failure)

        // Buat instance RoomAuthRepository baru di atas DB yang sama (simulasi restart)
        val reopenedRepo = RoomAuthRepository(
            database = database,
            pinHasher = hasher,
            clockProvider = clock,
            bootstrapAuthorizer = SingleUseBootstrapAuthorizer()
        )
        val loginOk = reopenedRepo.authenticate(owner.id, "123456".toCharArray(), verifiedContext(tenantId))
        assertTrue(loginOk is DomainResult.Success)
        val session = (loginOk as DomainResult.Success).data
        assertTrue(session.isAuthenticated)
        assertEquals(tenantId, session.tenantId)
        assertEquals(UserRole.OWNER, session.role)

        // Audit chain utuh
        val logs = database.onboardingLicenseDao().getAuditLogs(tenantId.value)
        assertTrue(logs.size >= 4)
        for (i in 1 until logs.size) {
            assertEquals(logs[i - 1].entryHash, logs[i].previousHash)
        }
    }

    @Test
    fun wrongPin_triggersProgressiveLockout_andInactiveUserIsRejected() = runBlocking {
        val tenantId = onboardTenant()
        val owner = (authRepo.createInitialOwnerAccountAtomic(tenantId, "Owner") as DomainResult.Success).data
        val proof = authorizer.issueProof(tenantId, owner.id, now + 60_000L)
        assertTrue(authRepo.bootstrapOwnerCredential(proof, "246810".toCharArray()) is DomainResult.Success)

        // 5 kali salah PIN -> terkunci
        repeat(5) {
            val fail = authRepo.authenticate(owner.id, "000000".toCharArray(), verifiedContext(tenantId))
            assertTrue(fail is DomainResult.Failure)
            assertEquals(ErrorCode.PERMISSION_DENIED, (fail as DomainResult.Failure).code)
        }
        val status = authRepo.getCredentialStatus(tenantId, owner.id)
        assertNotNull(status)
        assertEquals(5, status!!.first)
        assertNotNull(status.second)

        // PIN benar tetap ditolak saat masa kunci belum habis
        val blocked = authRepo.authenticate(owner.id, "246810".toCharArray(), verifiedContext(tenantId))
        assertTrue(blocked is DomainResult.Failure)
        assertTrue((blocked as DomainResult.Failure).safeMessage.contains("terkunci", ignoreCase = true))

        // Setelah masa kunci lewat -> login berhasil & failed_attempts di-reset
        now = status.second!! + 1_000L
        val recovered = authRepo.authenticate(owner.id, "246810".toCharArray(), verifiedContext(tenantId))
        assertTrue(recovered is DomainResult.Success)
        assertEquals(0, authRepo.getCredentialStatus(tenantId, owner.id)!!.first)

        // Nonaktifkan akun kasir -> ditolak meski PIN valid
        val cashierId = UserId("cashier-1")
        database.tenantCoreDao().insertUser(
            AppUserEntity(
                id = cashierId.value,
                tenantId = tenantId.value,
                displayName = "Kasir Nonaktif",
                role = UserRole.CASHIER,
                isActive = 0,
                createdAt = now,
                updatedAt = now
            )
        )
        val inactiveLogin = authRepo.authenticate(cashierId, "123456".toCharArray(), verifiedContext(tenantId))
        assertTrue(inactiveLogin is DomainResult.Failure)
        assertTrue((inactiveLogin as DomainResult.Failure).safeMessage.contains("dinonaktifkan", ignoreCase = true))
    }

    @Test
    fun changeOwnerPin_updatesHashAndRejectsOldPin() = runBlocking {
        val tenantId = onboardTenant()
        val owner = (authRepo.createInitialOwnerAccountAtomic(tenantId, "Owner") as DomainResult.Success).data
        val proof = authorizer.issueProof(tenantId, owner.id, now + 60_000L)
        assertTrue(authRepo.bootstrapOwnerCredential(proof, "111222".toCharArray()) is DomainResult.Success)

        val session = (authRepo.authenticate(owner.id, "111222".toCharArray(), verifiedContext(tenantId))
            as DomainResult.Success).data

        val changeRes = authRepo.changeOwnerPin(session, "111222".toCharArray(), "999888".toCharArray())
        assertTrue(changeRes is DomainResult.Success)

        val oldPinRes = authRepo.authenticate(owner.id, "111222".toCharArray(), verifiedContext(tenantId))
        assertTrue(oldPinRes is DomainResult.Failure)

        val newPinRes = authRepo.authenticate(owner.id, "999888".toCharArray(), verifiedContext(tenantId))
        assertTrue(newPinRes is DomainResult.Success)
    }
}
