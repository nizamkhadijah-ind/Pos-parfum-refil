package com.sumberbarokah.posparfumrefill.domain.cart

import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult

/**
 * Kontrak repositori keranjang aktif T07.
 * Terisolasi per tenantId dan tidak pernah mengurangi stok, menulis ledger,
 * melakukan reservasi, ataupun alokasi FIFO (tanggung jawab T09).
 */
interface CartRepository {
    suspend fun getOrCreateActiveCart(
        tenantId: TenantId,
        cashierUserId: UserId,
        nowEpochMillis: Long,
        newCartId: String
    ): DomainResult<CartRecord>

    suspend fun getCart(
        tenantId: TenantId,
        cartId: String
    ): DomainResult<CartRecord>

    suspend fun listCatalogOptions(
        tenantId: TenantId
    ): DomainResult<List<CartCatalogOption>>

    suspend fun addCartLine(
        tenantId: TenantId,
        input: AddCartLineInput,
        nowEpochMillis: Long,
        newLineId: String
    ): DomainResult<CartRecord>

    suspend fun updateCartLineQuantity(
        tenantId: TenantId,
        cartId: String,
        cartLineId: String,
        newQuantity: Int,
        nowEpochMillis: Long
    ): DomainResult<CartRecord>

    suspend fun setCartLineMethanolWash(
        tenantId: TenantId,
        cartId: String,
        cartLineId: String,
        enabled: Boolean,
        nowEpochMillis: Long
    ): DomainResult<CartRecord>

    suspend fun removeCartLine(
        tenantId: TenantId,
        cartId: String,
        cartLineId: String,
        nowEpochMillis: Long
    ): DomainResult<CartRecord>
}
