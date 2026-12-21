package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.domain.auth.AuthUserRecord
import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.auth.KdfParameters
import com.sumberbarokah.posparfumrefill.domain.auth.LockoutPolicy
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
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
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.tenant.RegisterTenantInput
import com.sumberbarokah.posparfumrefill.domain.tenant.RegisterTenantUseCase
import com.sumberbarokah.posparfumrefill.domain.user.CreateCashierAccountUseCase
import com.sumberbarokah.posparfumrefill.domain.user.CreateCashierInput
import com.sumberbarokah.posparfumrefill.domain.user.ListCashierAccountsUseCase
import com.sumberbarokah.posparfumrefill.domain.user.ResetCashierPinInput
import com.sumberbarokah.posparfumrefill.domain.user.ResetCashierPinUseCase
import com.sumberbarokah.posparfumrefill.domain.user.SetCashierActiveInput
import com.sumberbarokah.posparfumrefill.domain.user.SetCashierActiveStatusUseCase
import com.sumberbarokah.posparfumrefill.domain.user.UpdateCashierDisplayNameUseCase
import com.sumberbarokah.posparfumrefill.domain.user.UpdateCashierNameInput
import com.sumberbarokah.posparfumrefill.domain.user.UpdateCashierPermissionsInput
import com.sumberbarokah.posparfumrefill.domain.user.UpdateCashierPermissionsUseCase
import com.sumberbarokah.posparfumrefill.platform.security.Pbkdf2PinHasher
import com.sumberbarokah.posparfumrefill.presentation.t05.UserManagementDependencies
import com.sumberbarokah.posparfumrefill.presentation.t05.UserManagementViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UserManagementUseCaseTest {

    private lateinit var database: PosParfumDatabase
    private lateinit var tenantRepo: RoomTenantRepository
    private lateinit var authorizer: SingleUseBootstrapAuthorizer
    private lateinit var authRepo: RoomAuthRepository
    private lateinit var userRepo: RoomUserManagementRepository

    private lateinit var listUseCase: ListCashierAccountsUseCase
    private lateinit var createUseCase: CreateCashierAccountUseCase
    private lateinit var renameUseCase: UpdateCashierDisplayNameUseCase
    private lateinit var setActiveUseCase: SetCashierActiveStatusUseCase
    private lateinit var resetPinUseCase: ResetCashierPinUseCase
    private lateinit var updatePermUseCase: UpdateCashierPermissionsUseCase

    private val fastHasher = Pbkdf2PinHasher(
        parameters = KdfParameters(
            iterations = KdfParameters.MIN_ITERATIONS,
            saltLengthBytes = 16,
            hashLengthBits = KdfParameters.REQUIRED_HASH_BITS
        ),
        dispatcher = Dispatchers.Unconfined
    )

    private var now = 1_760_000_000_000L
    private val clock = ClockProvider { now }
    private val deviceId = DeviceId("dev-user-mgmt-01")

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
            pinHasher = fastHasher,
            clockProvider = clock,
            lockoutPolicy = LockoutPolicy(),
            bootstrapAuthorizer = authorizer
        )
        userRepo = RoomUserManagementRepository(
            database = database,
            pinHasher = fastHasher,
            clockProvider = clock,
            lockoutPolicy = LockoutPolicy()
        )
        listUseCase = ListCashierAccountsUseCase(userRepo)
        createUseCase = CreateCashierAccountUseCase(userRepo)
        renameUseCase = UpdateCashierDisplayNameUseCase(userRepo)
        setActiveUseCase = SetCashierActiveStatusUseCase(userRepo)
        resetPinUseCase = ResetCashierPinUseCase(userRepo)
        updatePermUseCase = UpdateCashierPermissionsUseCase(userRepo)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun setupOwner(
        storeName: String = "Sumber Barokah",
        ownerName: String = "Pemilik Toko",
        ownerPin: String = "123456"
    ): Triple<TenantId, AuthUserRecord, SessionContext> {
        val reg = RegisterTenantUseCase(tenantRepo, clock).execute(
            RegisterTenantInput(
                storeName = storeName,
                ownerName = ownerName,
                whatsapp = "+6281234567890"
            )
        ) as DomainResult.Success
        val tenantId = reg.data.tenant.id
        val owner = (authRepo.createInitialOwnerAccountAtomic(tenantId, ownerName) as DomainResult.Success).data
        val proof = authorizer.issueProof(tenantId, owner.id, now + 60_000L)
        assertTrue(authRepo.bootstrapOwnerCredential(proof, ownerPin.toCharArray()) is DomainResult.Success)
        val login = authRepo.authenticate(owner.id, ownerPin.toCharArray(), verifiedContext(tenantId))
        val session = (login as DomainResult.Success).data
        return Triple(tenantId, owner, session)
    }

    private fun verifiedContext(
        tenantId: TenantId,
        status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
        planCode: PlanCode = PlanCode.BIASA
    ) = VerifiedAuthContext(
        tenantId = tenantId,
        deviceId = deviceId,
        licenseState = LicenseEntitlementSnapshot(
            planCode = planCode,
            subscriptionStatus = status,
            activeEntitlements = setOf("POS_TRANSACTION", "LOCAL_CATALOG"),
            clockAnomaly = false,
            verifiedAtEpochMillis = now
        )
    )

    @Test
    fun ownerCanListCreateRenameDeactivateReactivateCashier_withHashedPinAndCompleteAudit() = runBlocking {
        val (tenantId, owner, ownerSession) = setupOwner(ownerPin = "654321")

        // Empty state initially
        val initialList = listUseCase.execute(ownerSession) as DomainResult.Success
        assertTrue(initialList.data.isEmpty())

        // Create cashier with unique PIN (min 6 digits)
        val rawCashierPin = "908172"
        val createdRes = createUseCase.execute(
            ownerSession,
            CreateCashierInput(displayName = "  Kasir Siti  ", pin = rawCashierPin.toCharArray())
        )
        assertTrue(createdRes is DomainResult.Success)
        val created = (createdRes as DomainResult.Success).data
        assertEquals("Kasir Siti", created.user.displayName)
        assertEquals(UserRole.CASHIER, created.user.role)
        assertTrue(created.user.isActive)
        assertTrue(created.hasCredential)
        assertEquals(PermissionCatalog.CASHIER_ALLOWED_PERMISSIONS, created.allowedPermissions)

        // Credential is stored strictly hashed with salt (never plaintext)
        val storedCred = database.tenantCoreDao().getCredential(tenantId.value, created.user.id.value)
        assertNotNull(storedCred)
        assertFalse(storedCred!!.pinHash.contentEquals(rawCashierPin.toByteArray()))
        assertTrue(storedCred.salt.size >= 16)
        assertFalse(storedCred.toString().contains(rawCashierPin))

        // List excludes OWNER account
        val listed = (listUseCase.execute(ownerSession) as DomainResult.Success).data
        assertEquals(1, listed.size)
        assertEquals(created.user.id, listed.first().user.id)
        assertNotEquals(owner.id, listed.first().user.id)

        // Update display name preserving ID and role
        val renamed = (renameUseCase.execute(
            ownerSession,
            UpdateCashierNameInput(targetUserId = created.user.id, displayName = "Siti Rahma")
        ) as DomainResult.Success).data
        assertEquals(created.user.id, renamed.user.id)
        assertEquals(UserRole.CASHIER, renamed.user.role)
        assertEquals("Siti Rahma", renamed.user.displayName)

        // Cashier can log in while active
        val activeLogin = authRepo.authenticate(created.user.id, rawCashierPin.toCharArray(), verifiedContext(tenantId))
        assertTrue(activeLogin is DomainResult.Success)

        // Deactivate cashier -> login rejected, record preserved
        val deactivated = (setActiveUseCase.execute(
            ownerSession,
            SetCashierActiveInput(targetUserId = created.user.id, isActive = false)
        ) as DomainResult.Success).data
        assertFalse(deactivated.user.isActive)

        val inactiveLogin = authRepo.authenticate(created.user.id, rawCashierPin.toCharArray(), verifiedContext(tenantId))
        assertTrue(inactiveLogin is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (inactiveLogin as DomainResult.Failure).code)

        // Still present in list with inactive status (no hard deletion)
        val afterDeactivateList = (listUseCase.execute(ownerSession) as DomainResult.Success).data
        assertEquals(1, afterDeactivateList.size)
        assertFalse(afterDeactivateList.first().user.isActive)

        // Reactivate cashier -> login succeeds again
        val reactivated = (setActiveUseCase.execute(
            ownerSession,
            SetCashierActiveInput(targetUserId = created.user.id, isActive = true)
        ) as DomainResult.Success).data
        assertTrue(reactivated.user.isActive)
        assertTrue(
            authRepo.authenticate(created.user.id, rawCashierPin.toCharArray(), verifiedContext(tenantId))
                is DomainResult.Success
        )

        // Audit logs contain every mutation and ZERO plaintext secrets
        val audits = database.onboardingLicenseDao().getAuditLogs(tenantId.value)
        val actions = audits.map { it.action }
        assertTrue(actions.contains("CASHIER_CREATED"))
        assertTrue(actions.contains("CASHIER_NAME_UPDATED"))
        assertTrue(actions.contains("CASHIER_DEACTIVATED"))
        assertTrue(actions.contains("CASHIER_ACTIVATED"))
        audits.forEach { entry ->
            val summary = entry.changeSummary.orEmpty()
            assertFalse("Audit must not leak cashier PIN", summary.contains(rawCashierPin))
            assertFalse("Audit must not leak owner PIN", summary.contains("654321"))
        }
        // Verify SHA-256 hash chain linkage
        for (i in 1 until audits.size) {
            assertEquals(audits[i - 1].entryHash, audits[i].previousHash)
        }
    }

    @Test
    fun resetCashierPin_requiresValidOwnerPin_clearsLockout_andNeverLogsSecrets() = runBlocking {
        val (tenantId, owner, ownerSession) = setupOwner(ownerPin = "112233")
        val cashier = (createUseCase.execute(
            ownerSession,
            CreateCashierInput(displayName = "Kasir Andi", pin = "445566".toCharArray())
        ) as DomainResult.Success).data

        // Lock cashier via 5 failed attempts
        repeat(5) {
            authRepo.authenticate(cashier.user.id, "999999".toCharArray(), verifiedContext(tenantId))
        }
        val lockedStatus = authRepo.getCredentialStatus(tenantId, cashier.user.id)
        assertEquals(5, lockedStatus!!.first)
        assertNotNull(lockedStatus.second)

        // Wrong OWNER PIN fails & increments owner failedAttempts without changing cashier PIN
        val wrongOwnerReset = resetPinUseCase.execute(
            ownerSession,
            ResetCashierPinInput(
                targetUserId = cashier.user.id,
                ownerPin = "000000".toCharArray(),
                newCashierPin = "778899".toCharArray()
            )
        )
        assertTrue(wrongOwnerReset is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (wrongOwnerReset as DomainResult.Failure).code)
        assertEquals(1, authRepo.getCredentialStatus(tenantId, owner.id)?.first)

        // Valid OWNER PIN resets cashier PIN and clears lockout
        val validReset = resetPinUseCase.execute(
            ownerSession,
            ResetCashierPinInput(
                targetUserId = cashier.user.id,
                ownerPin = "112233".toCharArray(),
                newCashierPin = "778899".toCharArray()
            )
        )
        assertTrue(validReset is DomainResult.Success)
        val afterReset = (validReset as DomainResult.Success).data
        assertEquals(0, afterReset.failedAttempts)
        assertNull(afterReset.lockedUntilEpochMillis)
        assertEquals(0, authRepo.getCredentialStatus(tenantId, owner.id)?.first)

        // Old PIN fails, new PIN succeeds
        assertTrue(
            authRepo.authenticate(cashier.user.id, "445566".toCharArray(), verifiedContext(tenantId))
                is DomainResult.Failure
        )
        assertTrue(
            authRepo.authenticate(cashier.user.id, "778899".toCharArray(), verifiedContext(tenantId))
                is DomainResult.Success
        )

        val audits = database.onboardingLicenseDao().getAuditLogs(tenantId.value)
        assertTrue(audits.any { it.action == "OWNER_REAUTH_FAILED" })
        assertTrue(audits.any { it.action == "CASHIER_PIN_RESET" })
        audits.forEach { entry ->
            val summary = entry.changeSummary.orEmpty()
            assertFalse(summary.contains("112233"))
            assertFalse(summary.contains("445566"))
            assertFalse(summary.contains("778899"))
        }
    }

    @Test
    fun permissionOverrides_applyOnLogin_andRejectOwnerOnlyOrUnknownCodes() = runBlocking {
        val (tenantId, _, ownerSession) = setupOwner()
        val cashier = (createUseCase.execute(
            ownerSession,
            CreateCashierInput(displayName = "Kasir Dina", pin = "334455".toCharArray())
        ) as DomainResult.Success).data

        // Reject OWNER-only permission
        val grantOwnerOnly = updatePermUseCase.execute(
            ownerSession,
            UpdateCashierPermissionsInput(
                targetUserId = cashier.user.id,
                allowedPermissions = setOf("VIEW_ACTIVE_CATALOG", "MANAGE_USERS")
            )
        )
        assertTrue(grantOwnerOnly is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (grantOwnerOnly as DomainResult.Failure).code)

        // Reject unknown permission
        val grantUnknown = updatePermUseCase.execute(
            ownerSession,
            UpdateCashierPermissionsInput(
                targetUserId = cashier.user.id,
                allowedPermissions = setOf("VIEW_ACTIVE_CATALOG", "DO_MAGIC_ADMIN")
            )
        )
        assertTrue(grantUnknown is DomainResult.Failure)
        assertEquals(ErrorCode.PERMISSION_DENIED, (grantUnknown as DomainResult.Failure).code)

        // Grant only a restricted subset
        val allowedSubset = setOf("VIEW_ACTIVE_CATALOG", "CREATE_SALE")
        val updated = (updatePermUseCase.execute(
            ownerSession,
            UpdateCashierPermissionsInput(
                targetUserId = cashier.user.id,
                allowedPermissions = allowedSubset
            )
        ) as DomainResult.Success).data
        assertEquals(allowedSubset, updated.allowedPermissions)

        // Login loads persisted overrides into SessionContext
        val cashierSession = (authRepo.authenticate(
            cashier.user.id,
            "334455".toCharArray(),
            verifiedContext(tenantId)
        ) as DomainResult.Success).data
        assertTrue(cashierSession.hasPermission("VIEW_ACTIVE_CATALOG"))
        assertTrue(cashierSession.hasPermission("CREATE_SALE"))
        assertFalse(cashierSession.hasPermission("REPRINT_RECEIPT"))
        assertFalse(cashierSession.hasPermission("MANAGE_USERS"))
        assertFalse(cashierSession.hasPermission("VIEW_COST_PRICE"))

        val audits = database.onboardingLicenseDao().getAuditLogs(tenantId.value)
        assertTrue(audits.any { it.action == "CASHIER_PERMISSIONS_UPDATED" })
    }

    @Test
    fun cashierCannotAccessUseCases_ownerIsProtected_andTenantsAreIsolated() = runBlocking {
        val (tenantA, ownerA, ownerSessionA) = setupOwner(storeName = "Toko A", ownerName = "Owner A", ownerPin = "111222")
        val cashierA = (createUseCase.execute(
            ownerSessionA,
            CreateCashierInput(displayName = "Kasir A", pin = "222333".toCharArray())
        ) as DomainResult.Success).data
        val cashierSessionA = (authRepo.authenticate(
            cashierA.user.id,
            "222333".toCharArray(),
            verifiedContext(tenantA)
        ) as DomainResult.Success).data

        // CASHIER rejected on EVERY user management use case
        assertEquals(ErrorCode.PERMISSION_DENIED, (listUseCase.execute(cashierSessionA) as DomainResult.Failure).code)
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (createUseCase.execute(cashierSessionA, CreateCashierInput("X", "333444".toCharArray())) as DomainResult.Failure).code
        )
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (renameUseCase.execute(cashierSessionA, UpdateCashierNameInput(cashierA.user.id, "Y")) as DomainResult.Failure).code
        )
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (setActiveUseCase.execute(cashierSessionA, SetCashierActiveInput(cashierA.user.id, false)) as DomainResult.Failure).code
        )
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (resetPinUseCase.execute(
                cashierSessionA,
                ResetCashierPinInput(cashierA.user.id, "111222".toCharArray(), "444555".toCharArray())
            ) as DomainResult.Failure).code
        )
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (updatePermUseCase.execute(
                cashierSessionA,
                UpdateCashierPermissionsInput(cashierA.user.id, setOf("VIEW_ACTIVE_CATALOG"))
            ) as DomainResult.Failure).code
        )

        // OWNER cannot be renamed, deactivated, reset, or have permissions overridden via this module
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (renameUseCase.execute(ownerSessionA, UpdateCashierNameInput(ownerA.id, "Hacked")) as DomainResult.Failure).code
        )
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (setActiveUseCase.execute(ownerSessionA, SetCashierActiveInput(ownerA.id, false)) as DomainResult.Failure).code
        )
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (resetPinUseCase.execute(
                ownerSessionA,
                ResetCashierPinInput(ownerA.id, "111222".toCharArray(), "555666".toCharArray())
            ) as DomainResult.Failure).code
        )
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (updatePermUseCase.execute(
                ownerSessionA,
                UpdateCashierPermissionsInput(ownerA.id, emptySet())
            ) as DomainResult.Failure).code
        )
        assertEquals(1, database.tenantCoreDao().countActiveOwners(tenantA.value))

        // Recovery Mode blocks mutations while allowing read
        val recoverySession = ownerSessionA.copy(
            licenseState = ownerSessionA.licenseState.copy(subscriptionStatus = SubscriptionStatus.RECOVERY_MODE)
        )
        assertTrue(listUseCase.execute(recoverySession) is DomainResult.Success)
        assertEquals(
            ErrorCode.LICENSE_EXPIRED,
            (createUseCase.execute(recoverySession, CreateCashierInput("New", "666777".toCharArray())) as DomainResult.Failure).code
        )

        // Tenant isolation: Owner B cannot list or mutate Cashier A
        val (_, _, ownerSessionB) = setupOwner(storeName = "Toko B", ownerName = "Owner B", ownerPin = "888999")
        val listB = (listUseCase.execute(ownerSessionB) as DomainResult.Success).data
        assertTrue(listB.isEmpty())
        assertTrue(
            renameUseCase.execute(ownerSessionB, UpdateCashierNameInput(cashierA.user.id, "CrossTenant"))
                is DomainResult.Failure
        )
    }

    @Test
    fun validationRejectsBlankNameShortPinAndNonDigitPin() = runBlocking {
        val (_, _, ownerSession) = setupOwner()
        assertEquals(
            ErrorCode.FIELD_REQUIRED,
            (createUseCase.execute(ownerSession, CreateCashierInput("   ", "123456".toCharArray())) as DomainResult.Failure).code
        )
        assertEquals(
            ErrorCode.VALIDATION_ERROR,
            (createUseCase.execute(ownerSession, CreateCashierInput("Kasir", "12345".toCharArray())) as DomainResult.Failure).code
        )
        assertEquals(
            ErrorCode.VALIDATION_ERROR,
            (createUseCase.execute(ownerSession, CreateCashierInput("Kasir", "12ab56".toCharArray())) as DomainResult.Failure).code
        )
    }

    @Test
    fun viewModel_enforcesFormValidation_andRejectsCashierRole() = runBlocking {
        val (tenantId, _, ownerSession) = setupOwner(ownerPin = "123456")
        val deps = UserManagementDependencies(
            listCashierAccountsUseCase = listUseCase,
            createCashierAccountUseCase = createUseCase,
            updateCashierDisplayNameUseCase = renameUseCase,
            setCashierActiveStatusUseCase = setActiveUseCase,
            resetCashierPinUseCase = resetPinUseCase,
            updateCashierPermissionsUseCase = updatePermUseCase
        )

        val ownerVm = UserManagementViewModel(deps, ownerSession, ioDispatcher = Dispatchers.Unconfined)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue(ownerVm.uiState.value.cashiers.isEmpty())

        // Validation: blank name + short PIN + mismatched confirm
        ownerVm.openCreateDialog()
        ownerVm.updateCreateDialog { it.copy(displayName = "", pin = "123", confirmPin = "456") }
        ownerVm.submitCreateCashier()
        val errs = ownerVm.uiState.value.createDialog!!.fieldErrors
        assertTrue(errs.containsKey("display_name"))
        assertTrue(errs.containsKey("pin"))
        assertTrue(errs.containsKey("confirm_pin"))

        // Valid creation
        ownerVm.updateCreateDialog { it.copy(displayName = "Kasir Baru", pin = "567890", confirmPin = "567890", fieldErrors = emptyMap()) }
        ownerVm.submitCreateCashier()
        awaitMainUntil { ownerVm.uiState.value.createDialog == null && ownerVm.uiState.value.cashiers.size == 1 }
        assertNull(ownerVm.uiState.value.createDialog)
        assertEquals(1, ownerVm.uiState.value.cashiers.size)
        val created = ownerVm.uiState.value.cashiers.first()

        // Reset PIN with wrong owner PIN clears ownerPin input
        ownerVm.openResetPinDialog(created)
        ownerVm.updateResetPinDialog { it.copy(ownerPin = "999999", newPin = "111111", confirmNewPin = "111111") }
        ownerVm.submitResetCashierPin()
        awaitMainUntil { ownerVm.uiState.value.resetPinDialog?.fieldErrors?.containsKey("owner_pin") == true }
        assertEquals("", ownerVm.uiState.value.resetPinDialog?.ownerPin)
        assertNotNull(ownerVm.uiState.value.resetPinDialog?.fieldErrors?.get("owner_pin"))

        // Cashier role session rejected on ViewModel
        val cashierSession = (authRepo.authenticate(
            created.user.id,
            "567890".toCharArray(),
            verifiedContext(tenantId)
        ) as DomainResult.Success).data
        val cashierVm = UserManagementViewModel(deps, cashierSession, ioDispatcher = Dispatchers.Unconfined)
        cashierVm.openCreateDialog()
        assertNull(cashierVm.uiState.value.createDialog)
        assertEquals(ErrorCode.PERMISSION_DENIED, cashierVm.uiState.value.banner?.errorCode)
    }

    private fun awaitMainUntil(timeoutMillis: Long = 3_000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (!condition() && System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10L)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }
}
