package com.sumberbarokah.posparfumrefill.domain.result

/**
 * Kode error stabil sesuai docs/05-API-CONTRACT.md Bagian 11.
 */
enum class ErrorCode {
    VALIDATION_ERROR,
    FIELD_REQUIRED,
    INVALID_VOLUME,
    CAPACITY_EXCEEDED,
    RECIPE_TOTAL_INVALID,
    PRICE_NOT_CONFIGURED,
    ITEM_INACTIVE,
    PERMISSION_DENIED,
    SESSION_INVALID,
    TENANT_MISMATCH,
    LICENSE_EXPIRED,
    ENTITLEMENT_REQUIRED,
    CLOCK_ANOMALY,
    INSUFFICIENT_STOCK,
    USAGE_LIMIT_EXCEEDED,
    PAYMENT_TOTAL_MISMATCH,
    CHECKOUT_IN_PROGRESS,
    IDEMPOTENCY_CONFLICT,
    DATABASE_WRITE_FAILED,
    STORAGE_FULL,
    MIGRATION_FAILED,
    BACKUP_INVALID,
    RESTORE_VALIDATION_FAILED,
    QR_EXPIRED,
    QR_REPLAY,
    QR_SIGNATURE_INVALID,
    QR_BINDING_MISMATCH,
    PRINTER_UNAVAILABLE,
    LICENSE_TRUST_UNAVAILABLE,
    PREMIUM_REQUIRED,
    CATALOG_ASSET_CORRUPT,
    DUPLICATE_CUSTOMER_PHONE,
    CUSTOMER_NOT_FOUND,
    CUSTOMER_INACTIVE,
    TRANSACTION_ALREADY_LINKED,
    LOYALTY_REWARD_NOT_AVAILABLE,
    LOYALTY_REWARD_ALREADY_REDEEMED,
    LOYALTY_BISI_VOLUME_LIMIT_NOT_CONFIGURED,
    LOYALTY_BISI_VOLUME_LIMIT_EXCEEDED,
    LOYALTY_OPERATION_DUPLICATE,
    PROMOTION_NOT_ELIGIBLE,
    PROMOTION_QUOTA_EXHAUSTED,
    OWNER_PERMISSION_REQUIRED,
    UNKNOWN_ERROR
}

/**
 * Kode validasi field stabil untuk pemetaan fieldErrors (bukan pesan exception mentah).
 */
enum class FieldValidationCode {
    REQUIRED,
    MUST_BE_INTEGER,
    NEGATIVE_NOT_ALLOWED,
    MUST_BE_POSITIVE,
    OUT_OF_RANGE,
    EXCEEDS_CAPACITY,
    RECIPE_TOTAL_NOT_100
}

/**
 * Kontrak hasil operasi domain tunggal sesuai docs/05-API-CONTRACT.md Bagian 2.
 */
sealed interface DomainResult<out T> {
    data class Success<T>(
        val data: T,
        val operationId: String? = null
    ) : DomainResult<T>

    data class Failure(
        val code: ErrorCode,
        val safeMessage: String,
        val fieldErrors: Map<String, FieldValidationCode> = emptyMap(),
        val retryable: Boolean = false,
        val correlationId: String? = null
    ) : DomainResult<Nothing>
}
