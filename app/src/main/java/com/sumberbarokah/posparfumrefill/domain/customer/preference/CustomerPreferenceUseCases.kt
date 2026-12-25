package com.sumberbarokah.posparfumrefill.domain.customer.preference

import com.sumberbarokah.posparfumrefill.domain.customer.CustomerConstants
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

class ListCustomerPreferencesUseCase(
    private val repository: CustomerPreferenceRepository
) {
    suspend fun execute(
        session: SessionContext,
        customerId: String
    ): DomainResult<List<CustomerFragrancePreferenceRecord>> {
        val perm = session.requirePermission(CustomerConstants.PERMISSION_VIEW_CUSTOMERS)
        if (perm is DomainResult.Failure) return perm
        if (customerId.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.CUSTOMER_NOT_FOUND,
                safeMessage = "Profil pelanggan tidak valid."
            )
        }
        return repository.listPreferences(session, customerId.trim())
    }
}

class ListCustomerPreferenceProductOptionsUseCase(
    private val repository: CustomerPreferenceRepository
) {
    suspend fun execute(
        session: SessionContext,
        limit: Int = 200
    ): DomainResult<List<CustomerProductOption>> {
        val perm = session.requirePermission(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS)
        if (perm is DomainResult.Failure) return perm
        return repository.listProductOptions(session, limit.coerceIn(1, 500))
    }
}

class AddCustomerPreferenceUseCase(
    private val repository: CustomerPreferenceRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: AddCustomerPreferenceInput
    ): DomainResult<CustomerFragrancePreferenceRecord> {
        val perm = session.requirePermission(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS)
        if (perm is DomainResult.Failure) return perm

        val cleanCustomerId = input.customerId.trim()
        if (cleanCustomerId.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.CUSTOMER_NOT_FOUND,
                safeMessage = "Profil pelanggan wajib dipilih."
            )
        }
        val cleanProductId = input.productId?.trim()?.takeIf { it.isNotEmpty() }
        val cleanText = input.preferenceText?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanProductId == null && cleanText == null) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Isi catatan preferensi aroma atau pilih produk terkait.",
                fieldErrors = mapOf("preference_text" to FieldValidationCode.REQUIRED)
            )
        }
        if (cleanText != null && cleanText.length > CustomerPreferenceConstants.MAX_PREFERENCE_TEXT_LENGTH) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Catatan preferensi maksimal ${CustomerPreferenceConstants.MAX_PREFERENCE_TEXT_LENGTH} karakter.",
                fieldErrors = mapOf("preference_text" to FieldValidationCode.OUT_OF_RANGE)
            )
        }
        return repository.addPreference(
            session = session,
            input = input.copy(
                customerId = cleanCustomerId,
                productId = cleanProductId,
                preferenceText = cleanText
            )
        )
    }
}

class DeleteCustomerPreferenceUseCase(
    private val repository: CustomerPreferenceRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: DeleteCustomerPreferenceInput
    ): DomainResult<Unit> {
        val perm = session.requirePermission(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS)
        if (perm is DomainResult.Failure) return perm
        val cleanId = input.preferenceId.trim()
        if (cleanId.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Preferensi tidak valid."
            )
        }
        return repository.deletePreference(
            session = session,
            input = input.copy(preferenceId = cleanId)
        )
    }
}
