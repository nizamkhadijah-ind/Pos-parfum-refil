package com.sumberbarokah.posparfumrefill.domain.cart

import com.sumberbarokah.posparfumrefill.domain.auth.ClockProvider
import com.sumberbarokah.posparfumrefill.domain.catalog.T05AccessPolicy
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.session.SessionContext
import java.util.UUID

class GetOrCreateActiveCartUseCase(
    private val repository: CartRepository,
    private val clockProvider: ClockProvider,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) {
    suspend fun execute(session: SessionContext): DomainResult<CartRecord> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access
        return repository.getOrCreateActiveCart(
            tenantId = session.tenantId,
            cashierUserId = session.userId,
            nowEpochMillis = clockProvider.nowEpochMillis(),
            newCartId = idGenerator()
        )
    }
}

class ListCartCatalogOptionsUseCase(
    private val repository: CartRepository
) {
    suspend fun execute(session: SessionContext): DomainResult<List<CartCatalogOption>> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access
        return repository.listCatalogOptions(session.tenantId)
    }
}

class AddCartLineUseCase(
    private val repository: CartRepository,
    private val clockProvider: ClockProvider,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() }
) {
    suspend fun execute(
        session: SessionContext,
        input: AddCartLineInput
    ): DomainResult<CartRecord> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access

        if (input.quantity <= 0) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Jumlah item harus bilangan bulat positif.",
                fieldErrors = mapOf("quantity" to FieldValidationCode.MUST_BE_POSITIVE)
            )
        }
        if (input.itemType == SaleItemType.REFILL && input.quantity != 1) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Satu baris REFILL mewakili tepat 1 botol (quantity = 1).",
                fieldErrors = mapOf("quantity" to FieldValidationCode.OUT_OF_RANGE)
            )
        }
        val supportsWash = input.itemType == SaleItemType.REFILL || input.itemType == SaleItemType.BOTTLE
        if (input.methanolWashEnabled && !supportsWash) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Layanan cuci botol metanol hanya tersedia untuk item REFILL atau BOTTLE.",
                fieldErrors = mapOf("methanol_wash_enabled" to FieldValidationCode.OUT_OF_RANGE)
            )
        }

        return repository.addCartLine(
            tenantId = session.tenantId,
            input = input,
            nowEpochMillis = clockProvider.nowEpochMillis(),
            newLineId = idGenerator()
        )
    }
}

class UpdateCartLineQuantityUseCase(
    private val repository: CartRepository,
    private val clockProvider: ClockProvider
) {
    suspend fun execute(
        session: SessionContext,
        cartId: String,
        cartLineId: String,
        newQuantity: Int
    ): DomainResult<CartRecord> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access

        if (newQuantity <= 0) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Jumlah item harus bilangan bulat positif.",
                fieldErrors = mapOf("quantity" to FieldValidationCode.MUST_BE_POSITIVE)
            )
        }

        return repository.updateCartLineQuantity(
            tenantId = session.tenantId,
            cartId = cartId,
            cartLineId = cartLineId,
            newQuantity = newQuantity,
            nowEpochMillis = clockProvider.nowEpochMillis()
        )
    }
}

class SetCartLineMethanolWashUseCase(
    private val repository: CartRepository,
    private val clockProvider: ClockProvider
) {
    suspend fun execute(
        session: SessionContext,
        cartId: String,
        cartLineId: String,
        enabled: Boolean
    ): DomainResult<CartRecord> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access

        return repository.setCartLineMethanolWash(
            tenantId = session.tenantId,
            cartId = cartId,
            cartLineId = cartLineId,
            enabled = enabled,
            nowEpochMillis = clockProvider.nowEpochMillis()
        )
    }
}

class RemoveCartLineUseCase(
    private val repository: CartRepository,
    private val clockProvider: ClockProvider
) {
    suspend fun execute(
        session: SessionContext,
        cartId: String,
        cartLineId: String
    ): DomainResult<CartRecord> {
        val access = T05AccessPolicy.requireCatalogReadAccess(session)
        if (access is DomainResult.Failure) return access

        return repository.removeCartLine(
            tenantId = session.tenantId,
            cartId = cartId,
            cartLineId = cartLineId,
            nowEpochMillis = clockProvider.nowEpochMillis()
        )
    }
}
