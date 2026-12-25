package com.sumberbarokah.posparfumrefill.domain.customer.segment

import com.sumberbarokah.posparfumrefill.domain.customer.CustomerConstants
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext

class ListCustomerSegmentsUseCase(
    private val repository: CustomerSegmentRepository
) {
    suspend fun execute(
        session: SessionContext,
        includeInactive: Boolean = true
    ): DomainResult<List<CustomerSegmentRecord>> {
        val perm = session.requirePermission(CustomerConstants.PERMISSION_VIEW_CUSTOMERS)
        if (perm is DomainResult.Failure) return perm
        return repository.listSegments(session, includeInactive)
    }
}

class ListCustomerAssignedSegmentsUseCase(
    private val repository: CustomerSegmentRepository
) {
    suspend fun execute(
        session: SessionContext,
        customerId: String
    ): DomainResult<List<CustomerSegmentRecord>> {
        val perm = session.requirePermission(CustomerConstants.PERMISSION_VIEW_CUSTOMERS)
        if (perm is DomainResult.Failure) return perm
        if (customerId.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.CUSTOMER_NOT_FOUND,
                safeMessage = "Profil pelanggan tidak valid."
            )
        }
        return repository.listSegmentsForCustomer(session, customerId.trim())
    }
}

class CreateCustomerSegmentUseCase(
    private val repository: CustomerSegmentRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: CreateCustomerSegmentInput
    ): DomainResult<CustomerSegmentRecord> {
        val perm = session.requirePermission(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS)
        if (perm is DomainResult.Failure) return perm

        val nameErr = validateSegmentName(input.segmentName)
        if (nameErr != null) return nameErr
        val cleanName = input.segmentName.trim()
        val cleanDesc = input.description?.trim()?.take(CustomerSegmentConstants.MAX_DESCRIPTION_LENGTH)
            ?.takeIf { it.isNotEmpty() }
        return repository.createSegment(session, CreateCustomerSegmentInput(cleanName, cleanDesc))
    }
}

class UpdateCustomerSegmentUseCase(
    private val repository: CustomerSegmentRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: UpdateCustomerSegmentInput
    ): DomainResult<CustomerSegmentRecord> {
        val perm = session.requirePermission(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS)
        if (perm is DomainResult.Failure) return perm

        val cleanId = input.segmentId.trim()
        if (cleanId.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Segmen tidak valid."
            )
        }
        val nameErr = validateSegmentName(input.segmentName)
        if (nameErr != null) return nameErr
        val cleanName = input.segmentName.trim()
        val cleanDesc = input.description?.trim()?.take(CustomerSegmentConstants.MAX_DESCRIPTION_LENGTH)
            ?.takeIf { it.isNotEmpty() }
        return repository.updateSegment(
            session,
            UpdateCustomerSegmentInput(cleanId, cleanName, cleanDesc)
        )
    }
}

class SetCustomerSegmentActiveUseCase(
    private val repository: CustomerSegmentRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: SetCustomerSegmentActiveInput
    ): DomainResult<CustomerSegmentRecord> {
        val perm = session.requirePermission(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS)
        if (perm is DomainResult.Failure) return perm
        val cleanId = input.segmentId.trim()
        if (cleanId.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Segmen tidak valid."
            )
        }
        return repository.setSegmentActive(session, input.copy(segmentId = cleanId))
    }
}

class AddCustomerToSegmentUseCase(
    private val repository: CustomerSegmentRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: SegmentMembershipInput
    ): DomainResult<Unit> {
        val perm = session.requirePermission(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS)
        if (perm is DomainResult.Failure) return perm
        if (input.segmentId.isBlank() || input.customerId.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Pilih segmen dan pelanggan yang valid."
            )
        }
        return repository.addCustomerToSegment(
            session,
            SegmentMembershipInput(input.segmentId.trim(), input.customerId.trim())
        )
    }
}

class RemoveCustomerFromSegmentUseCase(
    private val repository: CustomerSegmentRepository
) {
    suspend fun execute(
        session: SessionContext,
        input: SegmentMembershipInput
    ): DomainResult<Unit> {
        val perm = session.requirePermission(CustomerConstants.PERMISSION_MANAGE_CUSTOMERS)
        if (perm is DomainResult.Failure) return perm
        if (input.segmentId.isBlank() || input.customerId.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Pilih segmen dan pelanggan yang valid."
            )
        }
        return repository.removeCustomerFromSegment(
            session,
            SegmentMembershipInput(input.segmentId.trim(), input.customerId.trim())
        )
    }
}

private fun validateSegmentName(raw: String): DomainResult.Failure? {
    val clean = raw.trim()
    if (clean.isEmpty()) {
        return DomainResult.Failure(
            code = ErrorCode.FIELD_REQUIRED,
            safeMessage = "Nama segmen wajib diisi.",
            fieldErrors = mapOf("segment_name" to FieldValidationCode.REQUIRED)
        )
    }
    if (clean.length > CustomerSegmentConstants.MAX_SEGMENT_NAME_LENGTH) {
        return DomainResult.Failure(
            code = ErrorCode.VALIDATION_ERROR,
            safeMessage = "Nama segmen maksimal ${CustomerSegmentConstants.MAX_SEGMENT_NAME_LENGTH} karakter.",
            fieldErrors = mapOf("segment_name" to FieldValidationCode.OUT_OF_RANGE)
        )
    }
    return null
}
