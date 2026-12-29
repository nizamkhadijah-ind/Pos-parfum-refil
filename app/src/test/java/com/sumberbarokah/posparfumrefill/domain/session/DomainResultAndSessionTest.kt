package com.sumberbarokah.posparfumrefill.domain.session

import com.sumberbarokah.posparfumrefill.domain.model.DeviceId
import com.sumberbarokah.posparfumrefill.domain.model.PlanCode
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.SubscriptionStatus
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainResultAndSessionTest {

    @Test
    fun domainResult_successPreservesDataAndOperationId() {
        val result: DomainResult<Int> = DomainResult.Success(data = 100, operationId = "op-001")
        assertTrue(result is DomainResult.Success)
        val success = result as DomainResult.Success
        assertEquals(100, success.data)
        assertEquals("op-001", success.operationId)
    }

    @Test
    fun domainResult_failurePreservesErrorCodeFieldErrorsRetryableAndCorrelationId() {
        val failure: DomainResult<Nothing> = DomainResult.Failure(
            code = ErrorCode.VALIDATION_ERROR,
            safeMessage = "Input belum valid.",
            fieldErrors = mapOf("volume_ml" to FieldValidationCode.MUST_BE_POSITIVE),
            retryable = true,
            correlationId = "corr-123"
        )
        assertTrue(failure is DomainResult.Failure)
        val f = failure as DomainResult.Failure
        assertEquals(ErrorCode.VALIDATION_ERROR, f.code)
        assertEquals("Input belum valid.", f.safeMessage)
        assertEquals(mapOf("volume_ml" to FieldValidationCode.MUST_BE_POSITIVE), f.fieldErrors)
        assertTrue(f.retryable)
        assertEquals("corr-123", f.correlationId)
    }

    @Test
    fun identifiers_rejectBlankStrings() {
        assertTrue(TenantId.from("  ") is DomainResult.Failure)
        assertTrue(UserId.from("") is DomainResult.Failure)
        assertTrue(DeviceId.from("\t") is DomainResult.Failure)

        assertEquals(TenantId("tenant-1"), (TenantId.from(" tenant-1 ") as DomainResult.Success).data)
        assertEquals(UserId("user-1"), (UserId.from("user-1") as DomainResult.Success).data)
        assertEquals(DeviceId("dev-1"), (DeviceId.from("dev-1") as DomainResult.Success).data)
    }

    @Test
    fun sessionContext_preservesIdentityAndEnforcesDenyByDefault() {
        val session = SessionContext(
            tenantId = TenantId("tenant-alpha"),
            userId = UserId("cashier-01"),
            role = UserRole.CASHIER,
            deviceId = DeviceId("device-01"),
            licenseState = LicenseEntitlementSnapshot(
                planCode = PlanCode.PREMIUM,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                activeEntitlements = setOf("POS_TRANSACTION", "CENTRAL_CATALOG"),
                clockAnomaly = false,
                verifiedAtEpochMillis = 1_766_000_000_000L
            ),
            effectivePermissions = setOf("CREATE_SALE"),
            isAuthenticated = true
        )

        assertEquals("tenant-alpha", session.tenantId.value)
        assertEquals("cashier-01", session.userId.value)
        assertEquals(UserRole.CASHIER, session.role)
        assertEquals("device-01", session.deviceId.value)
        assertEquals(PlanCode.PREMIUM, session.licenseState.planCode)
        assertEquals(SubscriptionStatus.ACTIVE, session.licenseState.subscriptionStatus)

        assertTrue(session.hasPermission("CREATE_SALE"))
        assertFalse(session.hasPermission("MANAGE_PRICING"))

        assertTrue(session.requireTenant(TenantId("tenant-alpha")) is DomainResult.Success)
        val mismatch = session.requireTenant(TenantId("tenant-beta")) as DomainResult.Failure
        assertEquals(ErrorCode.TENANT_MISMATCH, mismatch.code)

        val ownerDenied = session.requireRole(UserRole.OWNER) as DomainResult.Failure
        assertEquals(ErrorCode.PERMISSION_DENIED, ownerDenied.code)

        val permDenied = session.requirePermission("MANAGE_PRICING") as DomainResult.Failure
        assertEquals(ErrorCode.PERMISSION_DENIED, permDenied.code)

        assertTrue(session.requireTransactionAllowed() is DomainResult.Success)
        assertTrue(session.requireEntitlement("CENTRAL_CATALOG") is DomainResult.Success)
        val missingEntitlement = session.requireEntitlement("ESSENTIAL_OIL_ASSISTANT") as DomainResult.Failure
        assertEquals(ErrorCode.ENTITLEMENT_REQUIRED, missingEntitlement.code)
    }

    @Test
    fun sessionContext_ownerDoesNotReceiveImplicitPermissions() {
        val ownerSession = SessionContext(
            tenantId = TenantId("tenant-alpha"),
            userId = UserId("owner-01"),
            role = UserRole.OWNER,
            deviceId = DeviceId("device-01"),
            licenseState = LicenseEntitlementSnapshot(
                planCode = PlanCode.BIASA,
                subscriptionStatus = SubscriptionStatus.DEMO,
                activeEntitlements = emptySet(),
                verifiedAtEpochMillis = 1_766_000_000_000L
            ),
            effectivePermissions = emptySet(),
            isAuthenticated = true
        )

        assertFalse(ownerSession.hasPermission("MANAGE_PRICING"))
        assertTrue(ownerSession.requirePermission("MANAGE_PRICING") is DomainResult.Failure)
    }

    @Test
    fun sessionContext_cashierDeniedOwnerOnlyEvenWhenInEffectivePermissions() {
        val overriddenCashier = SessionContext(
            tenantId = TenantId("tenant-alpha"),
            userId = UserId("cashier-01"),
            role = UserRole.CASHIER,
            deviceId = DeviceId("device-01"),
            licenseState = LicenseEntitlementSnapshot(
                planCode = PlanCode.PREMIUM,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                activeEntitlements = setOf("POS_TRANSACTION"),
                verifiedAtEpochMillis = 1_766_000_000_000L
            ),
            effectivePermissions = setOf(
                "CREATE_SALE",
                "MANAGE_PRICING",
                "CREATE_REFUND",
                "MANAGE_DISCOUNTS",
                "ADJUST_STOCK",
                "manage_pricing"
            ),
            isAuthenticated = true
        )

        // Regular permission remains allowed for CASHIER when granted
        assertTrue(overriddenCashier.hasPermission("CREATE_SALE"))
        assertTrue(overriddenCashier.requirePermission("CREATE_SALE") is DomainResult.Success)

        // All OWNER-only permissions must be denied despite being present in effectivePermissions
        for (ownerOnly in listOf(
            "MANAGE_PRICING",
            "CREATE_REFUND",
            "MANAGE_DISCOUNTS",
            "ADJUST_STOCK",
            "manage_pricing",
            " MANAGE_PRICING "
        )) {
            assertFalse(overriddenCashier.hasPermission(ownerOnly))
            val result = overriddenCashier.requirePermission(ownerOnly) as DomainResult.Failure
            assertEquals(ErrorCode.PERMISSION_DENIED, result.code)
        }
    }

    @Test
    fun sessionContext_ownerAllowedOwnerOnlyPermissionWhenExplicitlyGranted() {
        val ownerSession = SessionContext(
            tenantId = TenantId("tenant-alpha"),
            userId = UserId("owner-01"),
            role = UserRole.OWNER,
            deviceId = DeviceId("device-01"),
            licenseState = LicenseEntitlementSnapshot(
                planCode = PlanCode.PREMIUM,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                activeEntitlements = setOf("POS_TRANSACTION"),
                verifiedAtEpochMillis = 1_766_000_000_000L
            ),
            effectivePermissions = setOf("MANAGE_PRICING", "CREATE_REFUND"),
            isAuthenticated = true
        )

        assertTrue(ownerSession.hasPermission("MANAGE_PRICING"))
        assertTrue(ownerSession.requirePermission("MANAGE_PRICING") is DomainResult.Success)
        assertTrue(ownerSession.hasPermission("CREATE_REFUND"))
        assertTrue(ownerSession.requirePermission("CREATE_REFUND") is DomainResult.Success)

        // Still denied if OWNER-only permission was not explicitly granted
        assertFalse(ownerSession.hasPermission("MANAGE_DISCOUNTS"))
        assertEquals(
            ErrorCode.PERMISSION_DENIED,
            (ownerSession.requirePermission("MANAGE_DISCOUNTS") as DomainResult.Failure).code
        )
    }

    @Test
    fun sessionContext_unauthenticatedSessionDeniedForRegularAndOwnerOnlyPermissions() {
        val unauthOwner = SessionContext(
            tenantId = TenantId("tenant-alpha"),
            userId = UserId("owner-01"),
            role = UserRole.OWNER,
            deviceId = DeviceId("device-01"),
            licenseState = LicenseEntitlementSnapshot(
                planCode = PlanCode.PREMIUM,
                subscriptionStatus = SubscriptionStatus.ACTIVE,
                activeEntitlements = setOf("POS_TRANSACTION"),
                verifiedAtEpochMillis = 1_766_000_000_000L
            ),
            effectivePermissions = setOf("CREATE_SALE", "MANAGE_PRICING"),
            isAuthenticated = false
        )

        assertFalse(unauthOwner.hasPermission("CREATE_SALE"))
        assertFalse(unauthOwner.hasPermission("MANAGE_PRICING"))
        assertEquals(
            ErrorCode.SESSION_INVALID,
            (unauthOwner.requirePermission("CREATE_SALE") as DomainResult.Failure).code
        )
        assertEquals(
            ErrorCode.SESSION_INVALID,
            (unauthOwner.requirePermission("MANAGE_PRICING") as DomainResult.Failure).code
        )
    }

    @Test
    fun sessionContext_blocksTransactionsWhenExpiredOrClockAnomalyOrUnauthenticated() {
        val baseLicense = LicenseEntitlementSnapshot(
            planCode = PlanCode.PREMIUM,
            subscriptionStatus = SubscriptionStatus.ACTIVE,
            activeEntitlements = setOf("CENTRAL_CATALOG"),
            clockAnomaly = true,
            verifiedAtEpochMillis = 1_766_000_000_000L
        )
        val clockAnomalySession = SessionContext(
            tenantId = TenantId("tenant-alpha"),
            userId = UserId("owner-01"),
            role = UserRole.OWNER,
            deviceId = DeviceId("device-01"),
            licenseState = baseLicense
        )
        assertEquals(
            ErrorCode.CLOCK_ANOMALY,
            (clockAnomalySession.requireTransactionAllowed() as DomainResult.Failure).code
        )
        assertFalse(clockAnomalySession.hasEntitlement("CENTRAL_CATALOG"))

        for (blockedStatus in listOf(
            SubscriptionStatus.GRACE_PERIOD,
            SubscriptionStatus.RECOVERY_MODE,
            SubscriptionStatus.EXPIRED
        )) {
            val expiredSession = clockAnomalySession.copy(
                licenseState = baseLicense.copy(subscriptionStatus = blockedStatus, clockAnomaly = false)
            )
            assertEquals(
                ErrorCode.LICENSE_EXPIRED,
                (expiredSession.requireTransactionAllowed() as DomainResult.Failure).code
            )
            assertFalse(expiredSession.hasEntitlement("CENTRAL_CATALOG"))
        }

        val unauthSession = clockAnomalySession.copy(
            isAuthenticated = false,
            licenseState = baseLicense.copy(clockAnomaly = false)
        )
        assertEquals(
            ErrorCode.SESSION_INVALID,
            (unauthSession.requireTransactionAllowed() as DomainResult.Failure).code
        )
    }

    @Test
    fun coreEnums_matchSchemaContractValues() {
        assertEquals(listOf("OWNER", "CASHIER"), UserRole.entries.map { it.name })
        assertEquals(listOf("ML", "UNIT"), UnitType.entries.map { it.name })
        assertEquals(
            listOf("REFILL", "PURE_SEED", "BOTTLE", "PERFUME_BAG", "ACCESSORY"),
            SaleItemType.entries.map { it.name }
        )
        assertEquals(43, ErrorCode.entries.size)
        assertFalse(ErrorCode.entries.map { it.name }.contains("USAGE_LIMIT_EXCEEDED"))
        assertTrue(
            ErrorCode.entries.map { it.name }.containsAll(
                listOf(
                    "LICENSE_TRUST_UNAVAILABLE",
                    "PREMIUM_REQUIRED",
                    "CATALOG_ASSET_CORRUPT",
                    "DUPLICATE_CUSTOMER_PHONE",
                    "CUSTOMER_NOT_FOUND",
                    "CUSTOMER_INACTIVE",
                    "TRANSACTION_ALREADY_LINKED",
                    "LOYALTY_REWARD_NOT_AVAILABLE",
                    "LOYALTY_REWARD_ALREADY_REDEEMED",
                    "LOYALTY_BISI_VOLUME_LIMIT_NOT_CONFIGURED",
                    "LOYALTY_BISI_VOLUME_LIMIT_EXCEEDED",
                    "LOYALTY_OPERATION_DUPLICATE",
                    "PROMOTION_NOT_ELIGIBLE",
                    "PROMOTION_QUOTA_EXHAUSTED",
                    "OWNER_PERMISSION_REQUIRED"
                )
            )
        )
    }
}
