package com.sumberbarokah.posparfumrefill.domain.usage

import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogRepository
import com.sumberbarokah.posparfumrefill.domain.catalog.T05AccessPolicy
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.validation.DomainValidators
import java.util.UUID

class SetCashierUsageLimitUseCase(
    private val catalogRepository: CatalogRepository,
    private val usageLimitRepository: UsageLimitRepository,
    private val clockProvider: ClockProvider,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) {
    suspend fun execute(
        session: SessionContext,
        input: SetCashierUsageLimitInput
    ): DomainResult<CashierUsageLimitRecord> {
        val access = T05AccessPolicy.requireOwnerConfigAccess(session, "MANAGE_CASHIER_USAGE_LIMIT")
        if (access is DomainResult.Failure) return access

        val mlValidation = DomainValidators.validateVolumeMl(
            volumeMl = input.maxMlPerSaleLine,
            requirePositive = true,
            fieldName = "max_ml_per_sale_line"
        )
        if (mlValidation is DomainResult.Failure) return mlValidation
        val maxMl = (mlValidation as DomainResult.Success).data

        val item = catalogRepository.getInventoryItem(session.tenantId, input.inventoryItemId)
            ?: return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Bahan inventori tidak ditemukan untuk toko aktif.",
                fieldErrors = mapOf("inventory_item_id" to FieldValidationCode.REQUIRED),
                retryable = false
            )

        if (item.unitType != UnitType.ML) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Batas pemakaian ml hanya berlaku untuk bahan bersatuan ML.",
                fieldErrors = mapOf("inventory_item_id" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }

        val now = clockProvider.nowEpochMillis()
        val existing = usageLimitRepository.getUsageLimitForItem(session.tenantId, item.id)

        return usageLimitRepository.setUsageLimitAtomic(
            limitId = existing?.id ?: idGenerator(),
            tenantId = session.tenantId,
            inventoryItemId = item.id,
            maxMlPerSaleLine = maxMl,
            isActive = input.isActive,
            actorUserId = session.userId,
            updatedAtEpochMillis = now
        )
    }
}

class GetCashierUsageLimitsUseCase(
    private val usageLimitRepository: UsageLimitRepository
) {
    suspend fun execute(
        session: SessionContext,
        includeInactive: Boolean = false
    ): DomainResult<List<CashierUsageLimitRecord>> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access

        val effectiveIncludeInactive = if (session.role == UserRole.OWNER) includeInactive else false
        return DomainResult.Success(
            usageLimitRepository.getUsageLimits(session.tenantId, effectiveIncludeInactive)
        )
    }
}
