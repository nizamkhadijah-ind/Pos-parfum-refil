package com.sumberbarokah.posparfumrefill.domain.pricing

import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.catalog.CatalogRepository
import com.sumberbarokah.posparfumrefill.domain.catalog.T05AccessPolicy
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import com.sumberbarokah.posparfumrefill.domain.validation.DomainValidators
import java.util.UUID

class SetItemSellPriceUseCase(
    private val catalogRepository: CatalogRepository,
    private val pricingRepository: PricingRepository,
    private val clockProvider: ClockProvider,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) {
    suspend fun execute(
        session: SessionContext,
        input: SetItemSellPriceInput
    ): DomainResult<ItemPricingRecord> {
        val access = T05AccessPolicy.requireOwnerConfigAccess(session, "MANAGE_PRICING")
        if (access is DomainResult.Failure) return access

        val priceValidation = DomainValidators.validateRupiah(input.sellPriceIdr, "sell_price")
        if (priceValidation is DomainResult.Failure) return priceValidation
        val sellPrice = (priceValidation as DomainResult.Success).data

        val targetInventory = when {
            input.inventoryItemId != null -> catalogRepository.getInventoryItem(session.tenantId, input.inventoryItemId)
            input.productId != null -> catalogRepository.getCatalogItemDetail(
                tenantId = session.tenantId,
                productId = input.productId,
                includePricingHistory = false
            )?.linkedInventoryItem
            else -> null
        }

        val resolvedProductId = input.productId ?: targetInventory?.productId
        if (targetInventory == null && resolvedProductId == null) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Target produk atau bahan inventori untuk pengaturan harga wajib dipilih.",
                fieldErrors = mapOf("target_item" to FieldValidationCode.REQUIRED),
                retryable = false
            )
        }

        if (targetInventory != null && targetInventory.inventoryCategory.expectedPriceType != input.priceType) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Tipe harga ${input.priceType.name} tidak sesuai untuk kategori ${targetInventory.inventoryCategory.name}.",
                fieldErrors = mapOf("price_type" to FieldValidationCode.OUT_OF_RANGE),
                retryable = false
            )
        }

        val now = clockProvider.nowEpochMillis()
        val pricingRecord = ItemPricingRecord(
            id = idGenerator(),
            tenantId = session.tenantId,
            productId = if (input.priceType == PriceType.MATERIAL_SELL_PER_ML) null else resolvedProductId,
            inventoryItemId = targetInventory?.id,
            priceType = input.priceType,
            sellPrice = sellPrice,
            effectiveFromEpochMillis = now,
            effectiveUntilEpochMillis = null,
            isActive = true,
            createdAtEpochMillis = now
        )

        val reason = if (input.priceType == PriceType.MATERIAL_SELL_PER_ML && sellPrice.amount == 0L) {
            "OWNER_SET_MATERIAL_FREE"
        } else {
            "OWNER_SET_SELL_PRICE"
        }

        return pricingRepository.setItemSellPriceAtomic(
            newPricing = pricingRecord,
            actorUserId = session.userId,
            reason = reason
        )
    }
}

class GetSellingPriceUseCase(
    private val pricingRepository: PricingRepository
) {
    suspend fun forProduct(
        session: SessionContext,
        productId: ProductId,
        requireConfigured: Boolean = false
    ): DomainResult<ItemPricingRecord?> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access

        val activePrice = pricingRepository.getActivePriceForProduct(session.tenantId, productId)
        if (requireConfigured && activePrice == null) {
            return DomainResult.Failure(
                code = ErrorCode.PRICE_NOT_CONFIGURED,
                safeMessage = "Harga jual untuk item ini belum diatur oleh pemilik toko.",
                retryable = false
            )
        }
        return DomainResult.Success(activePrice)
    }

    suspend fun forInventoryItem(
        session: SessionContext,
        inventoryItemId: InventoryItemId,
        requireConfigured: Boolean = false
    ): DomainResult<ItemPricingRecord?> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access

        val activePrice = pricingRepository.getActivePriceForInventoryItem(session.tenantId, inventoryItemId)
        if (requireConfigured && activePrice == null) {
            return DomainResult.Failure(
                code = ErrorCode.PRICE_NOT_CONFIGURED,
                safeMessage = "Harga jual untuk bahan ini belum diatur oleh pemilik toko.",
                retryable = false
            )
        }
        return DomainResult.Success(activePrice)
    }

    suspend fun listAllActive(session: SessionContext): DomainResult<List<ItemPricingRecord>> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access

        return DomainResult.Success(pricingRepository.getAllActivePrices(session.tenantId))
    }
}

class SetMethanolWashServicePricingUseCase(
    private val pricingRepository: PricingRepository,
    private val clockProvider: ClockProvider,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) {
    suspend fun execute(
        session: SessionContext,
        input: SetMethanolWashServicePricingInput
    ): DomainResult<ServicePricingRecord> {
        val access = T05AccessPolicy.requireOwnerConfigAccess(session, "MANAGE_SERVICE_PRICING")
        if (access is DomainResult.Failure) return access

        val priceValidation = DomainValidators.validateRupiah(input.sellPricePerBottleIdr, "sell_price_per_unit")
        if (priceValidation is DomainResult.Failure) return priceValidation
        val price = (priceValidation as DomainResult.Success).data

        val mlValidation = DomainValidators.validateVolumeMl(
            volumeMl = input.methanolMlPerBottle,
            requirePositive = false,
            fieldName = "methanol_ml_per_bottle"
        )
        if (mlValidation is DomainResult.Failure) return mlValidation
        val mlPerBottle = (mlValidation as DomainResult.Success).data

        val serviceName = input.serviceName.trim().ifEmpty { ServicePricingRecord.DEFAULT_METHANOL_WASH_NAME }
        val now = clockProvider.nowEpochMillis()
        val record = ServicePricingRecord(
            id = idGenerator(),
            tenantId = session.tenantId,
            serviceCode = ServicePricingRecord.CODE_METHANOL_WASH,
            serviceName = serviceName,
            sellPricePerUnit = price,
            methanolMlPerBottle = mlPerBottle,
            effectiveFromEpochMillis = now,
            effectiveUntilEpochMillis = null,
            isActive = input.isActive
        )

        return pricingRepository.setServicePricingAtomic(
            newServicePricing = record,
            actorUserId = session.userId,
            reason = "OWNER_SET_METHANOL_WASH_SERVICE_PRICING"
        )
    }
}

class GetMethanolWashServicePricingUseCase(
    private val pricingRepository: PricingRepository
) {
    suspend fun execute(session: SessionContext): DomainResult<ServicePricingRecord?> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access

        return DomainResult.Success(
            pricingRepository.getActiveServicePricing(
                tenantId = session.tenantId,
                serviceCode = ServicePricingRecord.CODE_METHANOL_WASH
            )
        )
    }
}
