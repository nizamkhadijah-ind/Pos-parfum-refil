package com.sumberbarokah.posparfumrefill.domain.customer

import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import java.util.Locale

/**
 * Kontrak konstanta dan format tetap nomor member pelanggan T16.
 * Prefix `CST` bersifat permanen dan tidak dapat diubah OWNER.
 */
object CustomerConstants {
    const val MEMBER_NUMBER_PREFIX = "CST"
    const val MEMBER_NUMBER_MIN_DIGITS = 6
    const val METADATA_KEY_MEMBER_SEQ_PREFIX = "customer_member_seq:"

    const val PERMISSION_VIEW_CUSTOMERS = "VIEW_CUSTOMERS"
    const val PERMISSION_MANAGE_CUSTOMERS = "MANAGE_CUSTOMERS"
    const val PERMISSION_LINK_ANONYMOUS_TRANSACTION = "LINK_ANONYMOUS_TRANSACTION"

    const val AUDIT_OBJECT_CUSTOMER = "customer_profile"
    const val AUDIT_OBJECT_SALE_TRANSACTION = "sale_transaction"

    const val AUDIT_ACTION_CUSTOMER_CREATED = "CUSTOMER_CREATED"
    const val AUDIT_ACTION_CUSTOMER_UPDATED = "CUSTOMER_UPDATED"
    const val AUDIT_ACTION_CUSTOMER_ACTIVATED = "CUSTOMER_ACTIVATED"
    const val AUDIT_ACTION_CUSTOMER_DEACTIVATED = "CUSTOMER_DEACTIVATED"
    const val AUDIT_ACTION_TRANSACTION_LINKED = "ANONYMOUS_TRANSACTION_LINKED"

    const val MAX_NAME_LENGTH = 100
    const val MAX_ADDRESS_LENGTH = 240
    const val MAX_REASON_LENGTH = 200

    fun memberSequenceMetadataKey(tenantId: String): String =
        "$METADATA_KEY_MEMBER_SEQ_PREFIX$tenantId"

    fun formatMemberNumber(sequence: Long): String {
        require(sequence > 0L) { "Member sequence must be positive: $sequence" }
        val digits = sequence.toString()
        val padded = if (digits.length < MEMBER_NUMBER_MIN_DIGITS) {
            digits.padStart(MEMBER_NUMBER_MIN_DIGITS, '0')
        } else {
            digits
        }
        return "$MEMBER_NUMBER_PREFIX$padded"
    }

    fun parseSequenceFromMemberNumber(memberNumber: String): Long? {
        val normalized = memberNumber.trim().uppercase(Locale.ROOT)
        if (!normalized.startsWith(MEMBER_NUMBER_PREFIX)) return null
        val suffix = normalized.removePrefix(MEMBER_NUMBER_PREFIX)
        if (suffix.isEmpty() || !suffix.all { it.isDigit() }) return null
        return suffix.toLongOrNull()?.takeIf { it > 0L }
    }
}

enum class CustomerStatusFilter {
    ALL,
    ACTIVE_ONLY,
    INACTIVE_ONLY
}

/**
 * Representasi domain profil pelanggan (T16).
 * Preferensi aroma, segmen, dan merge tidak termasuk cakupan T16 (dialokasikan ke T19).
 */
data class CustomerProfileRecord(
    val id: String,
    val tenantId: TenantId,
    val memberNumber: String,
    val name: String,
    val normalizedPhone: String?,
    val address: String?,
    val whatsappMarketingConsent: Boolean,
    val isActive: Boolean,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long
)

data class CustomerTransactionSummary(
    val transactionId: String,
    val transactionNumber: String,
    val status: String,
    val customerId: String?,
    val customerMemberNumberSnapshot: String?,
    val customerNameSnapshot: String?,
    val customerContactSnapshot: String?,
    val grandTotal: Long,
    val settledAtEpochMillis: Long
)

data class CustomerDetailRecord(
    val profile: CustomerProfileRecord,
    val recentTransactions: List<CustomerTransactionSummary>
)

data class CreateCustomerInput(
    val name: String,
    val phone: String? = null,
    val address: String? = null,
    val whatsappMarketingConsent: Boolean = false
)

data class UpdateCustomerInput(
    val customerId: String,
    val name: String,
    val phone: String? = null,
    val address: String? = null,
    val whatsappMarketingConsent: Boolean
)

data class SetCustomerActiveInput(
    val customerId: String,
    val isActive: Boolean,
    val reason: String? = null
)

data class LinkAnonymousTransactionInput(
    val transactionId: String,
    val customerId: String,
    val reason: String
)

data class LinkAnonymousTransactionResult(
    val transactionId: String,
    val transactionNumber: String,
    val linkedCustomerId: String,
    val linkedMemberNumber: String,
    val linkedCustomerName: String,
    val historicalMemberNumberSnapshot: String?,
    val historicalNameSnapshot: String?,
    val historicalContactSnapshot: String?
)
