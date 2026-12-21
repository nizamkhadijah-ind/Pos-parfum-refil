package com.sumberbarokah.posparfumrefill.domain.cart

import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.catalog.T05AccessPolicy
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.model.UserRole
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.validation.DomainValidators
import java.util.UUID

/**
 * Kontrak repositori khusus tabel methanol_wash_config.
 * Terisolasi per tenant dan tidak memiliki konsep harga layanan.
 */
interface MethanolWashConfigRepository {
    suspend fun getConfig(tenantId: TenantId): MethanolWashConfigRecord?

    suspend fun upsertConfigAtomic(
        tenantId: TenantId,
        enabled: Boolean,
        mlPerBottle: Int,
        actorUserId: UserId,
        nowEpochMillis: Long,
        reason: String,
        newId: String
    ): DomainResult<MethanolWashConfigRecord>
}

class GetMethanolWashConfigUseCase(
    private val repository: MethanolWashConfigRepository
) {
    suspend fun execute(session: SessionContext): DomainResult<MethanolWashConfigRecord?> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access

        return DomainResult.Success(repository.getConfig(session.tenantId))
    }
}

class SetMethanolWashConfigUseCase(
    private val repository: MethanolWashConfigRepository,
    private val clockProvider: ClockProvider,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) {
    suspend fun execute(
        session: SessionContext,
        input: SetMethanolWashConfigInput
    ): DomainResult<MethanolWashConfigRecord> {
        if (session.role != UserRole.OWNER) {
            return DomainResult.Failure(
                code = ErrorCode.PERMISSION_DENIED,
                safeMessage = "Hanya pemilik toko (OWNER) yang dapat mengatur konfigurasi cuci botol metanol."
            )
        }
        val access = T05AccessPolicy.requireOwnerConfigAccess(session, "MANAGE_SERVICE_PRICING")
        if (access is DomainResult.Failure) return access

        val mlValidation = DomainValidators.validateVolumeMl(
            volumeMl = input.mlPerBottle,
            requirePositive = input.enabled,
            fieldName = "ml_per_bottle"
        )
        if (mlValidation is DomainResult.Failure) {
            return if (input.enabled && input.mlPerBottle == 0) {
                DomainResult.Failure(
                    code = ErrorCode.INVALID_VOLUME,
                    safeMessage = "Takaran metanol per botol wajib lebih besar dari 0 ml saat layanan diaktifkan.",
                    fieldErrors = mapOf("ml_per_bottle" to FieldValidationCode.MUST_BE_POSITIVE)
                )
            } else {
                mlValidation
            }
        }

        val now = clockProvider.nowEpochMillis()
        return repository.upsertConfigAtomic(
            tenantId = session.tenantId,
            enabled = input.enabled,
            mlPerBottle = input.mlPerBottle,
            actorUserId = session.userId,
            nowEpochMillis = now,
            reason = "OWNER_SET_METHANOL_WASH_CONFIG",
            newId = idGenerator()
        )
    }
}
