package com.sumberbarokah.posparfumrefill.domain.customer.preference

import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

enum class FragrancePreferenceType(val code: String, val label: String) {
    LIKES("LIKES", "Suka"),
    AVOIDS("AVOIDS", "Hindari"),
    FAMILY("FAMILY", "Keluarga Aroma"),
    CHARACTER("CHARACTER", "Karakter Aroma"),
    INTENSITY("INTENSITY", "Intensitas"),
    CONTEXT("CONTEXT", "Konteks Pemakaian");

    companion object {
        fun fromCode(raw: String): FragrancePreferenceType? =
            entries.firstOrNull { it.code.equals(raw.trim(), ignoreCase = true) }
    }
}

object CustomerPreferenceConstants {
    const val MAX_PREFERENCE_TEXT_LENGTH = 200
    const val AUDIT_OBJECT_PREFERENCE = "customer_fragrance_preference"
    const val AUDIT_ACTION_PREFERENCE_ADDED = "CUSTOMER_PREFERENCE_ADDED"
    const val AUDIT_ACTION_PREFERENCE_DELETED = "CUSTOMER_PREFERENCE_DELETED"
}

data class CustomerProductOption(
    val productId: String,
    val productName: String,
    val brand: String?
)

data class CustomerFragrancePreferenceRecord(
    val id: String,
    val tenantId: TenantId,
    val customerId: String,
    val productId: String?,
    val productName: String?,
    val productBrand: String?,
    val preferenceType: FragrancePreferenceType,
    val preferenceValue: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val createdBy: String
)

data class AddCustomerPreferenceInput(
    val customerId: String,
    val preferenceType: FragrancePreferenceType,
    val productId: String? = null,
    val preferenceText: String? = null
)

data class DeleteCustomerPreferenceInput(
    val preferenceId: String,
    val reason: String? = null
)

interface CustomerPreferenceRepository {
    suspend fun listPreferences(
        session: SessionContext,
        customerId: String
    ): DomainResult<List<CustomerFragrancePreferenceRecord>>

    suspend fun listProductOptions(
        session: SessionContext,
        limit: Int = 200
    ): DomainResult<List<CustomerProductOption>>

    suspend fun addPreference(
        session: SessionContext,
        input: AddCustomerPreferenceInput
    ): DomainResult<CustomerFragrancePreferenceRecord>

    suspend fun deletePreference(
        session: SessionContext,
        input: DeleteCustomerPreferenceInput
    ): DomainResult<Unit>
}
