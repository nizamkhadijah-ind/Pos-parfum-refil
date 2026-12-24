package com.sumberbarokah.posparfumrefill.domain.auth

import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.session.PermissionPolicy
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import java.util.Locale

/**
 * Katalog permission resmi terpusat.
 * Permission yang tidak terdaftar ditolak secara default; hak OWNER-only tetap merujuk
 * pada PermissionPolicy.OWNER_ONLY_PERMISSIONS dari T01.
 */
object PermissionCatalog {
    val CASHIER_ALLOWED_PERMISSIONS: Set<String> = setOf(
        "VIEW_ACTIVE_CATALOG",
        "CREATE_SALE",
        "MANAGE_OWN_CART",
        "CANCEL_UNSETTLED_TRANSACTION",
        "VIEW_TRANSACTION_HISTORY",
        "REPRINT_RECEIPT",
        "MANAGE_OWN_CASH_SESSION",
        "RECORD_CASH_MOVEMENT",
        "REQUEST_STOCK_USAGE_APPROVAL",
        "VIEW_CUSTOMERS",
        "VIEW_PROMOTIONS",
        "VIEW_LOYALTY"
    )

    val OWNER_ONLY_PERMISSIONS: Set<String> = PermissionPolicy.OWNER_ONLY_PERMISSIONS

    val ALL_REGISTERED_PERMISSIONS: Set<String> =
        CASHIER_ALLOWED_PERMISSIONS + OWNER_ONLY_PERMISSIONS

    fun normalize(permissionCode: String): String =
        permissionCode.trim().uppercase(Locale.ROOT)

    fun isRegistered(permissionCode: String): Boolean =
        ALL_REGISTERED_PERMISSIONS.contains(normalize(permissionCode))

    fun isOwnerOnly(permissionCode: String): Boolean =
        PermissionPolicy.isOwnerOnly(permissionCode)

    fun defaultPermissionsFor(role: UserRole): Set<String> = when (role) {
        UserRole.OWNER -> ALL_REGISTERED_PERMISSIONS
        UserRole.CASHIER -> CASHIER_ALLOWED_PERMISSIONS
    }
}

/**
 * Use case otorisasi domain yang menegakkan registered-permission check, role check,
 * dan SessionContext deny-by-default dari T01.
 */
class AuthorizeActionUseCase {
    fun execute(session: SessionContext, permissionCode: String): DomainResult<Unit> {
        val authResult = session.requireAuthenticated()
        if (authResult is DomainResult.Failure) return authResult

        val normalized = PermissionCatalog.normalize(permissionCode)
        if (!PermissionCatalog.isRegistered(normalized)) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Izin untuk tindakan ini tidak dikenali.",
                retryable = false
            )
        }

        return session.requirePermission(normalized)
    }
}
