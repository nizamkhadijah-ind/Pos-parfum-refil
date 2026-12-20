package com.sumberbarokah.posparfumrefill.domain.model

import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode

@JvmInline
value class TenantId(val value: String) {
    init {
        require(value.isNotBlank()) { "TenantId must not be blank" }
    }

    companion object {
        fun from(raw: String, fieldName: String = "tenant_id"): DomainResult<TenantId> =
            if (raw.isBlank()) {
                DomainResult.Failure(
                    code = ErrorCode.FIELD_REQUIRED,
                    safeMessage = "Identitas toko wajib tersedia.",
                    fieldErrors = mapOf(fieldName to FieldValidationCode.REQUIRED),
                    retryable = false
                )
            } else {
                DomainResult.Success(TenantId(raw.trim()))
            }
    }
}

@JvmInline
value class UserId(val value: String) {
    init {
        require(value.isNotBlank()) { "UserId must not be blank" }
    }

    companion object {
        fun from(raw: String, fieldName: String = "user_id"): DomainResult<UserId> =
            if (raw.isBlank()) {
                DomainResult.Failure(
                    code = ErrorCode.FIELD_REQUIRED,
                    safeMessage = "Identitas pengguna wajib tersedia.",
                    fieldErrors = mapOf(fieldName to FieldValidationCode.REQUIRED),
                    retryable = false
                )
            } else {
                DomainResult.Success(UserId(raw.trim()))
            }
    }
}

@JvmInline
value class DeviceId(val value: String) {
    init {
        require(value.isNotBlank()) { "DeviceId must not be blank" }
    }

    companion object {
        fun from(raw: String, fieldName: String = "device_id"): DomainResult<DeviceId> =
            if (raw.isBlank()) {
                DomainResult.Failure(
                    code = ErrorCode.FIELD_REQUIRED,
                    safeMessage = "Identitas perangkat wajib tersedia.",
                    fieldErrors = mapOf(fieldName to FieldValidationCode.REQUIRED),
                    retryable = false
                )
            } else {
                DomainResult.Success(DeviceId(raw.trim()))
            }
    }
}

@JvmInline
value class ProductId(val value: String) {
    init {
        require(value.isNotBlank()) { "ProductId must not be blank" }
    }
}

@JvmInline
value class InventoryItemId(val value: String) {
    init {
        require(value.isNotBlank()) { "InventoryItemId must not be blank" }
    }
}

@JvmInline
value class RecipeId(val value: String) {
    init {
        require(value.isNotBlank()) { "RecipeId must not be blank" }
    }
}
