package com.sumberbarokah.posparfumrefill.domain.customer.segment

import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

object CustomerSegmentConstants {
    const val MAX_SEGMENT_NAME_LENGTH = 80
    const val MAX_DESCRIPTION_LENGTH = 200
    const val AUDIT_OBJECT_SEGMENT = "customer_segment"
    const val AUDIT_OBJECT_MEMBERSHIP = "customer_segment_member"
    const val AUDIT_ACTION_SEGMENT_CREATED = "CUSTOMER_SEGMENT_CREATED"
    const val AUDIT_ACTION_SEGMENT_UPDATED = "CUSTOMER_SEGMENT_UPDATED"
    const val AUDIT_ACTION_SEGMENT_ACTIVATED = "CUSTOMER_SEGMENT_ACTIVATED"
    const val AUDIT_ACTION_SEGMENT_DEACTIVATED = "CUSTOMER_SEGMENT_DEACTIVATED"
    const val AUDIT_ACTION_MEMBER_ADDED = "CUSTOMER_SEGMENT_MEMBER_ADDED"
    const val AUDIT_ACTION_MEMBER_REMOVED = "CUSTOMER_SEGMENT_MEMBER_REMOVED"
}

data class CustomerSegmentRecord(
    val id: String,
    val tenantId: TenantId,
    val segmentName: String,
    val description: String?,
    val isActive: Boolean,
    val memberCount: Int = 0,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val createdBy: String
)

data class CreateCustomerSegmentInput(
    val segmentName: String,
    val description: String? = null
)

data class UpdateCustomerSegmentInput(
    val segmentId: String,
    val segmentName: String,
    val description: String? = null
)

data class SetCustomerSegmentActiveInput(
    val segmentId: String,
    val isActive: Boolean,
    val reason: String? = null
)

data class SegmentMembershipInput(
    val segmentId: String,
    val customerId: String
)

interface CustomerSegmentRepository {
    suspend fun listSegments(
        session: SessionContext,
        includeInactive: Boolean = true
    ): DomainResult<List<CustomerSegmentRecord>>

    suspend fun listSegmentsForCustomer(
        session: SessionContext,
        customerId: String
    ): DomainResult<List<CustomerSegmentRecord>>

    suspend fun createSegment(
        session: SessionContext,
        input: CreateCustomerSegmentInput
    ): DomainResult<CustomerSegmentRecord>

    suspend fun updateSegment(
        session: SessionContext,
        input: UpdateCustomerSegmentInput
    ): DomainResult<CustomerSegmentRecord>

    suspend fun setSegmentActive(
        session: SessionContext,
        input: SetCustomerSegmentActiveInput
    ): DomainResult<CustomerSegmentRecord>

    suspend fun addCustomerToSegment(
        session: SessionContext,
        input: SegmentMembershipInput
    ): DomainResult<Unit>

    suspend fun removeCustomerFromSegment(
        session: SessionContext,
        input: SegmentMembershipInput
    ): DomainResult<Unit>
}
