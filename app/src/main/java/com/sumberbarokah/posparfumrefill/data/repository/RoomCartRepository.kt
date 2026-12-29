package com.sumberbarokah.posparfumrefill.data.repository

import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import androidx.room.withTransaction
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.entity.CartEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.CartLineEntity
import com.sumberbarokah.posparfumrefill.domain.cart.AddCartLineInput
import com.sumberbarokah.posparfumrefill.domain.cart.CUSTOMER_LABEL_FREE_METHANOL_WASH
import com.sumberbarokah.posparfumrefill.domain.cart.CartCatalogOption
import com.sumberbarokah.posparfumrefill.domain.cart.CartLineRecord
import com.sumberbarokah.posparfumrefill.domain.cart.CartRecord
import com.sumberbarokah.posparfumrefill.domain.cart.CartRepository
import com.sumberbarokah.posparfumrefill.domain.cart.MethanolWashCalculator
import com.sumberbarokah.posparfumrefill.domain.cart.MethanolWashCartLineInput
import com.sumberbarokah.posparfumrefill.domain.cart.MethanolWashConfigRecord
import com.sumberbarokah.posparfumrefill.domain.cart.MethanolWashConfigSnapshot
import com.sumberbarokah.posparfumrefill.domain.catalog.ProductType
import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.Milliliter
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.RecipeId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UnitType
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import com.sumberbarokah.posparfumrefill.domain.validation.DomainValidators

/**
 * Implementasi Room untuk keranjang aktif T07 dengan persistensi snapshot cuci botol metanol
 * pada tabel cart_line.
 *
 * Jaminan:
 * - Isolasi ketat per tenant_id.
 * - Tidak membaca/menulis harga layanan cuci botol (selalu gratis).
 * - Tidak mengurangi stok, tidak menulis ledger, tidak membuat reservasi/FIFO (T09).
 * - Saat konfigurasi OWNER berubah setelah cart dibuat, snapshot pada baris cart_line yang
 *   sudah tersimpan tetap utuh (termasuk ketika quantity baris diubah).
 */
class RoomCartRepository(
    private val database: PosParfumDatabase
) : CartRepository {

    private val cartDao = database.cartDao()
    private val t05Dao = database.t05CatalogRecipeDao()
    private val methanolWashConfigDao = database.methanolWashConfigDao()

    override suspend fun getOrCreateActiveCart(
        tenantId: TenantId,
        cashierUserId: UserId,
        nowEpochMillis: Long,
        newCartId: String
    ): DomainResult<CartRecord> = executeDbSafely {
        database.withTransaction {
            val existing = cartDao.getActiveCartForUser(tenantId.value, cashierUserId.value)
            val cart = if (existing != null) {
                existing
            } else {
                val created = CartEntity(
                    id = newCartId,
                    tenantId = tenantId.value,
                    cashierUserId = cashierUserId.value,
                    status = STATUS_ACTIVE,
                    createdAt = nowEpochMillis,
                    updatedAt = nowEpochMillis
                )
                cartDao.insertCart(created)
                created
            }
            loadCartRecordLocked(tenantId, cart)
        }
    }

    override suspend fun getCart(
        tenantId: TenantId,
        cartId: String
    ): DomainResult<CartRecord> = executeDbSafely {
        val cart = cartDao.getCartById(tenantId.value, cartId)
            ?: return@executeDbSafely DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Keranjang tidak ditemukan pada toko aktif."
            )
        loadCartRecordLocked(tenantId, cart)
    }

    override suspend fun listCatalogOptions(
        tenantId: TenantId
    ): DomainResult<List<CartCatalogOption>> = executeDbSafely {
        val products = t05Dao.searchDistinctProducts(
            tenantId = tenantId.value,
            includeInactive = 0,
            filterByTypes = 0,
            productTypes = emptyList(),
            likePattern = "",
            limit = 10_000,
            offset = 0
        )
        if (products.isEmpty()) {
            return@executeDbSafely DomainResult.Success(emptyList())
        }

        val productIds = products.map { it.id }
        val invByProduct = productIds.chunked(500)
            .flatMap { chunk -> t05Dao.getInventoryItemsByProductIds(tenantId.value, chunk) }
            .associateBy { it.productId }
        val profilesByProduct = productIds.chunked(500)
            .flatMap { chunk -> t05Dao.getFragranceProfilesForProducts(tenantId.value, chunk) }
            .associateBy { it.productId }
        val aliasesByProduct = productIds.chunked(500)
            .flatMap { chunk -> t05Dao.getAliasesForProducts(tenantId.value, chunk) }
            .groupBy { it.productId }
        val activePricings = t05Dao.getAllActivePricings(tenantId.value)
        val priceByProduct = activePricings
            .filter { it.productId != null }
            .groupBy { it.productId!! }
            .mapValues { it.value.first() }
        val priceByInvItem = activePricings
            .filter { it.inventoryItemId != null }
            .groupBy { it.inventoryItemId!! }
            .mapValues { it.value.first() }

        val centralProfilesByProduct = database.tenantCentralCatalogSelectionDao()
            .getAllLinkedCentralProfiles(tenantId.value)
            .associateBy { it.productId }
        val selectedCentralUuids = if (centralProfilesByProduct.isNotEmpty()) {
            database.tenantCentralCatalogSelectionDao()
                .getSelectedByTenant(tenantId.value)
                .mapTo(HashSet()) { it.centralCatalogItemUuid }
        } else {
            emptySet()
        }
        val hasCentralEntitlement = if (centralProfilesByProduct.isNotEmpty()) {
            CentralCatalogOperationalGuard.hasLiveCentralCatalogEntitlement(
                database = database,
                tenantId = tenantId.value,
                nowEpochMillis = System.currentTimeMillis()
            )
        } else {
            false
        }

        val options = products.mapNotNull { product ->
            val type = ProductType.fromRaw(product.productType) ?: return@mapNotNull null
            if (type == ProductType.MATERIAL) return@mapNotNull null
            val centralProfile = centralProfilesByProduct[product.id]
            if (centralProfile != null) {
                val centralUuid = centralProfile.centralCatalogItemId
                if (!hasCentralEntitlement || centralUuid == null || centralUuid !in selectedCentralUuids) {
                    return@mapNotNull null
                }
            }
            val invItem = invByProduct[product.id]
            val pricing = priceByProduct[product.id] ?: invItem?.let { priceByInvItem[it.id] }
                ?: return@mapNotNull null
            if (centralProfile != null && pricing.sellPrice <= 0L) {
                return@mapNotNull null
            }
            val unitType = invItem?.unitType?.let { runCatching { UnitType.valueOf(it) }.getOrNull() }
                ?: type.defaultUnitType
            val profile = profilesByProduct[product.id] ?: centralProfile
            val aliases = aliasesByProduct[product.id].orEmpty().map { it.aliasText }
            val searchKeywords = buildList {
                profile?.localDisplayName?.let(::add)
                profile?.localAlias?.let(::add)
                profile?.gender?.let(::add)
                profile?.fragranceFamily?.let(::add)
                profile?.topNotes?.let(::add)
                profile?.middleNotes?.let(::add)
                profile?.baseNotes?.let(::add)
                profile?.overallNotes?.let(::add)
                profile?.seasonRecommendation?.let(::add)
                profile?.timeOfDayRecommendation?.let(::add)
                aliases.forEach(::add)
            }.filter { it.isNotBlank() }.joinToString(" ")

            CartCatalogOption(
                productId = ProductId(product.id),
                inventoryItemId = invItem?.id?.let(::InventoryItemId),
                productName = product.productName,
                brand = product.brand,
                productType = type,
                unitType = unitType,
                sellPrice = Rupiah(pricing.sellPrice),
                localDisplayName = profile?.localDisplayName,
                gender = profile?.gender,
                fragranceFamily = profile?.fragranceFamily,
                searchKeywords = searchKeywords
            )
        }
        DomainResult.Success(options)
    }

    override suspend fun addCartLine(
        tenantId: TenantId,
        input: AddCartLineInput,
        nowEpochMillis: Long,
        newLineId: String
    ): DomainResult<CartRecord> = executeDbSafely {
        database.withTransaction {
            val cart = cartDao.getCartById(tenantId.value, input.cartId)
                ?: return@withTransaction DomainResult.Failure(
                    code = ErrorCode.TENANT_MISMATCH,
                    safeMessage = "Keranjang tidak ditemukan pada toko aktif."
                )
            ensureCartMutable(cart)?.let { return@withTransaction it }

            val product = t05Dao.getProductById(tenantId.value, input.productId.value)
                ?: return@withTransaction DomainResult.Failure(
                    code = ErrorCode.TENANT_MISMATCH,
                    safeMessage = "Produk tidak ditemukan pada toko aktif."
                )
            if (product.isActive != 1) {
                return@withTransaction DomainResult.Failure(
                    code = ErrorCode.ITEM_INACTIVE,
                    safeMessage = "Produk sedang nonaktif dan tidak dapat ditambahkan ke keranjang."
                )
            }
            CentralCatalogOperationalGuard.validateIfCentralCatalogProduct(
                database = database,
                tenantId = tenantId.value,
                productId = product.id,
                productName = product.productName,
                nowEpochMillis = nowEpochMillis
            )?.let { return@withTransaction it }

            if (input.quantity <= 0) {
                return@withTransaction DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Jumlah item harus bilangan bulat positif.",
                    fieldErrors = mapOf("quantity" to FieldValidationCode.MUST_BE_POSITIVE)
                )
            }
            if (input.itemType == SaleItemType.REFILL && input.quantity != 1) {
                return@withTransaction DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Satu baris REFILL harus mewakili tepat 1 botol (quantity = 1).",
                    fieldErrors = mapOf("quantity" to FieldValidationCode.OUT_OF_RANGE)
                )
            }

            val configSnapshot = if (input.methanolWashEnabled) {
                readCurrentMethanolConfigSnapshot(tenantId)
            } else {
                null
            }

            val washResult = MethanolWashCalculator.calculateLine(
                line = MethanolWashCartLineInput(
                    cartLineId = newLineId,
                    itemType = input.itemType,
                    quantity = input.quantity,
                    methanolWashEnabled = input.methanolWashEnabled
                ),
                config = configSnapshot
            )
            if (washResult is DomainResult.Failure) {
                return@withTransaction washResult
            }
            val washSnap = (washResult as DomainResult.Success).data

            val unitType = when (input.itemType) {
                SaleItemType.REFILL, SaleItemType.PURE_SEED -> UnitType.ML
                SaleItemType.BOTTLE, SaleItemType.PERFUME_BAG, SaleItemType.ACCESSORY -> UnitType.UNIT
            }

            val subtotalAmount = try {
                if (input.itemType == SaleItemType.REFILL) {
                    val fillMl = input.actualFillMl ?: 0
                    val capacityMl = input.containerCapacityMl
                    if (capacityMl != null) {
                        val volCheck = DomainValidators.validateRefillVolumes(capacityMl, fillMl)
                        if (volCheck is DomainResult.Failure) {
                            return@withTransaction volCheck
                        }
                    } else if (fillMl <= 0) {
                        return@withTransaction DomainResult.Failure(
                            code = ErrorCode.INVALID_VOLUME,
                            safeMessage = "Volume isi refill harus lebih besar dari 0 ml.",
                            fieldErrors = mapOf("actual_fill_ml" to FieldValidationCode.MUST_BE_POSITIVE)
                        )
                    }
                    if (input.recipeId != null) {
                        val recipe = t05Dao.getRecipeById(tenantId.value, input.recipeId.value)
                            ?: return@withTransaction DomainResult.Failure(
                                code = ErrorCode.VALIDATION_ERROR,
                                safeMessage = "Resep racikan yang dipilih tidak ditemukan."
                            )
                        if (recipe.isActive != 1) {
                            return@withTransaction DomainResult.Failure(
                                code = ErrorCode.ITEM_INACTIVE,
                                safeMessage = "Resep \"${recipe.recipeName}\" sedang nonaktif."
                            )
                        }
                    }
                    Math.multiplyExact(input.unitPriceSnapshot.amount, fillMl.toLong())
                } else {
                    Math.multiplyExact(input.unitPriceSnapshot.amount, input.quantity.toLong())
                }
            } catch (_: ArithmeticException) {
                return@withTransaction DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Total harga baris melebihi batas perhitungan."
                )
            }

            val nextOrder = cartDao.getMaxLineOrder(tenantId.value, cart.id) + 1
            val entity = CartLineEntity(
                id = newLineId,
                tenantId = tenantId.value,
                cartId = cart.id,
                lineOrder = nextOrder,
                itemType = input.itemType.name,
                productId = input.productId.value,
                inventoryItemId = input.inventoryItemId?.value,
                quantity = input.quantity,
                unitType = unitType.name,
                unitPriceSnapshot = input.unitPriceSnapshot.amount,
                subtotal = subtotalAmount,
                recipeId = input.recipeId?.value,
                containerCapacityMl = input.containerCapacityMl,
                actualFillMl = input.actualFillMl,
                methanolWashEnabled = if (washSnap.methanolWashEnabled) 1 else 0,
                methanolWashServiceCode = if (washSnap.methanolWashEnabled) washSnap.serviceCode else null,
                methanolWashServiceNameSnapshot = if (washSnap.methanolWashEnabled) washSnap.serviceNameSnapshot else null,
                methanolWashMlPerBottleSnapshot = washSnap.mlPerBottleSnapshot,
                methanolWashBottleCountSnapshot = washSnap.bottleCount,
                methanolWashTotalMlSnapshot = washSnap.requiredMethanolMl.value,
                customerLabel = if (washSnap.methanolWashEnabled) CUSTOMER_LABEL_FREE_METHANOL_WASH else null,
                createdAt = nowEpochMillis
            )
            cartDao.insertCartLine(entity)
            cartDao.updateCartUpdatedAt(tenantId.value, cart.id, nowEpochMillis)

            val refreshedCart = cart.copy(updatedAt = nowEpochMillis)
            loadCartRecordLocked(tenantId, refreshedCart)
        }
    }

    override suspend fun updateCartLineQuantity(
        tenantId: TenantId,
        cartId: String,
        cartLineId: String,
        newQuantity: Int,
        nowEpochMillis: Long
    ): DomainResult<CartRecord> = executeDbSafely {
        database.withTransaction {
            val cart = cartDao.getCartById(tenantId.value, cartId)
                ?: return@withTransaction DomainResult.Failure(
                    code = ErrorCode.TENANT_MISMATCH,
                    safeMessage = "Keranjang tidak ditemukan pada toko aktif."
                )
            ensureCartMutable(cart)?.let { return@withTransaction it }
            val existing = cartDao.getCartLineById(tenantId.value, cartId, cartLineId)
                ?: return@withTransaction DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Baris keranjang tidak ditemukan."
                )

            val itemType = runCatching { SaleItemType.valueOf(existing.itemType) }.getOrNull()
                ?: return@withTransaction DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Tipe item baris keranjang tidak valid."
                )

            if (newQuantity <= 0) {
                return@withTransaction DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Jumlah item harus bilangan bulat positif.",
                    fieldErrors = mapOf("quantity" to FieldValidationCode.MUST_BE_POSITIVE)
                )
            }
            if (itemType == SaleItemType.REFILL && newQuantity != 1) {
                return@withTransaction DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Satu baris REFILL harus mewakili tepat 1 botol (quantity = 1).",
                    fieldErrors = mapOf("quantity" to FieldValidationCode.OUT_OF_RANGE)
                )
            }

            // Pertahankan snapshot konfigurasi beku milik baris ini jika layanan cuci sudah aktif,
            // sehingga perubahan konfigurasi OWNER tidak menimpa snapshot lama.
            val washEnabled = existing.methanolWashEnabled == 1
            val effectiveConfig = if (washEnabled) {
                if (existing.methanolWashMlPerBottleSnapshot <= 0) {
                    return@withTransaction DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Snapshot takaran cuci botol pada baris keranjang tidak valid."
                    )
                }
                MethanolWashConfigSnapshot(
                    serviceCode = existing.methanolWashServiceCode ?: MethanolWashConfigSnapshot.CODE_METHANOL_WASH,
                    serviceName = existing.methanolWashServiceNameSnapshot ?: MethanolWashConfigSnapshot.DEFAULT_SERVICE_NAME,
                    mlPerBottle = existing.methanolWashMlPerBottleSnapshot,
                    isActive = true
                )
            } else {
                null
            }

            val washResult = MethanolWashCalculator.calculateLine(
                line = MethanolWashCartLineInput(
                    cartLineId = existing.id,
                    itemType = itemType,
                    quantity = newQuantity,
                    methanolWashEnabled = washEnabled
                ),
                config = effectiveConfig
            )
            if (washResult is DomainResult.Failure) {
                return@withTransaction washResult
            }
            val washSnap = (washResult as DomainResult.Success).data

            val newSubtotal = try {
                if (itemType == SaleItemType.REFILL) {
                    existing.subtotal
                } else {
                    Math.multiplyExact(existing.unitPriceSnapshot, newQuantity.toLong())
                }
            } catch (_: ArithmeticException) {
                return@withTransaction DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Total harga baris melebihi batas perhitungan."
                )
            }

            val updated = existing.copy(
                quantity = newQuantity,
                subtotal = newSubtotal,
                methanolWashEnabled = if (washSnap.methanolWashEnabled) 1 else 0,
                methanolWashServiceCode = if (washSnap.methanolWashEnabled) washSnap.serviceCode else null,
                methanolWashServiceNameSnapshot = if (washSnap.methanolWashEnabled) washSnap.serviceNameSnapshot else null,
                methanolWashMlPerBottleSnapshot = washSnap.mlPerBottleSnapshot,
                methanolWashBottleCountSnapshot = washSnap.bottleCount,
                methanolWashTotalMlSnapshot = washSnap.requiredMethanolMl.value,
                customerLabel = if (washSnap.methanolWashEnabled) CUSTOMER_LABEL_FREE_METHANOL_WASH else null
            )
            cartDao.updateCartLine(updated)
            cartDao.updateCartUpdatedAt(tenantId.value, cart.id, nowEpochMillis)

            loadCartRecordLocked(tenantId, cart.copy(updatedAt = nowEpochMillis))
        }
    }

    override suspend fun setCartLineMethanolWash(
        tenantId: TenantId,
        cartId: String,
        cartLineId: String,
        enabled: Boolean,
        nowEpochMillis: Long
    ): DomainResult<CartRecord> = executeDbSafely {
        database.withTransaction {
            val cart = cartDao.getCartById(tenantId.value, cartId)
                ?: return@withTransaction DomainResult.Failure(
                    code = ErrorCode.TENANT_MISMATCH,
                    safeMessage = "Keranjang tidak ditemukan pada toko aktif."
                )
            ensureCartMutable(cart)?.let { return@withTransaction it }
            val existing = cartDao.getCartLineById(tenantId.value, cartId, cartLineId)
                ?: return@withTransaction DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Baris keranjang tidak ditemukan."
                )

            val itemType = runCatching { SaleItemType.valueOf(existing.itemType) }.getOrNull()
                ?: return@withTransaction DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Tipe item baris keranjang tidak valid."
                )

            if (enabled && existing.methanolWashEnabled == 1) {
                // Sudah aktif dengan snapshot beku: biarkan konsisten tanpa menimpa snapshot.
                return@withTransaction loadCartRecordLocked(tenantId, cart)
            }

            val configSnapshot = if (enabled) {
                readCurrentMethanolConfigSnapshot(tenantId)
            } else {
                null
            }

            val washResult = MethanolWashCalculator.calculateLine(
                line = MethanolWashCartLineInput(
                    cartLineId = existing.id,
                    itemType = itemType,
                    quantity = existing.quantity,
                    methanolWashEnabled = enabled
                ),
                config = configSnapshot
            )
            if (washResult is DomainResult.Failure) {
                return@withTransaction washResult
            }
            val washSnap = (washResult as DomainResult.Success).data

            val updated = existing.copy(
                methanolWashEnabled = if (washSnap.methanolWashEnabled) 1 else 0,
                methanolWashServiceCode = if (washSnap.methanolWashEnabled) washSnap.serviceCode else null,
                methanolWashServiceNameSnapshot = if (washSnap.methanolWashEnabled) washSnap.serviceNameSnapshot else null,
                methanolWashMlPerBottleSnapshot = washSnap.mlPerBottleSnapshot,
                methanolWashBottleCountSnapshot = washSnap.bottleCount,
                methanolWashTotalMlSnapshot = washSnap.requiredMethanolMl.value,
                customerLabel = if (washSnap.methanolWashEnabled) CUSTOMER_LABEL_FREE_METHANOL_WASH else null
            )
            cartDao.updateCartLine(updated)
            cartDao.updateCartUpdatedAt(tenantId.value, cart.id, nowEpochMillis)

            loadCartRecordLocked(tenantId, cart.copy(updatedAt = nowEpochMillis))
        }
    }

    override suspend fun removeCartLine(
        tenantId: TenantId,
        cartId: String,
        cartLineId: String,
        nowEpochMillis: Long
    ): DomainResult<CartRecord> = executeDbSafely {
        database.withTransaction {
            val cart = cartDao.getCartById(tenantId.value, cartId)
                ?: return@withTransaction DomainResult.Failure(
                    code = ErrorCode.TENANT_MISMATCH,
                    safeMessage = "Keranjang tidak ditemukan pada toko aktif."
                )
            ensureCartMutable(cart)?.let { return@withTransaction it }
            cartDao.deleteCartLine(tenantId.value, cartId, cartLineId)
            cartDao.updateCartUpdatedAt(tenantId.value, cart.id, nowEpochMillis)
            loadCartRecordLocked(tenantId, cart.copy(updatedAt = nowEpochMillis))
        }
    }

    private suspend fun readCurrentMethanolConfigSnapshot(tenantId: TenantId): MethanolWashConfigSnapshot? {
        val entity = methanolWashConfigDao.getByTenant(tenantId.value) ?: return null
        val record = MethanolWashConfigRecord(
            id = entity.id,
            tenantId = TenantId(entity.tenantId),
            enabled = entity.enabled == 1,
            mlPerBottle = Milliliter(entity.mlPerBottle),
            updatedBy = entity.updatedBy?.let(::UserId),
            createdAtEpochMillis = entity.createdAt,
            updatedAtEpochMillis = entity.updatedAt
        )
        return MethanolWashConfigSnapshot.fromConfigRecord(record)
    }

    private suspend fun loadCartRecordLocked(
        tenantId: TenantId,
        cart: CartEntity
    ): DomainResult<CartRecord> {
        val lines = cartDao.getCartLines(tenantId.value, cart.id)
        val records = mutableListOf<CartLineRecord>()
        for (entity in lines) {
            val itemType = runCatching { SaleItemType.valueOf(entity.itemType) }.getOrNull()
                ?: return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Data baris keranjang tidak konsisten (tipe item tidak dikenal)."
                )
            val unitType = runCatching { UnitType.valueOf(entity.unitType) }.getOrNull()
                ?: return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Data baris keranjang tidak konsisten (satuan tidak dikenal)."
                )
            if (entity.methanolWashEnabled == 1) {
                val expectedBottleCount = when (itemType) {
                    SaleItemType.REFILL -> 1
                    SaleItemType.BOTTLE -> entity.quantity
                    else -> -1
                }
                val expectedTotal = runCatching {
                    Math.multiplyExact(entity.methanolWashMlPerBottleSnapshot, expectedBottleCount)
                }.getOrNull()
                if (expectedBottleCount <= 0 ||
                    entity.methanolWashMlPerBottleSnapshot <= 0 ||
                    entity.methanolWashBottleCountSnapshot != expectedBottleCount ||
                    expectedTotal == null ||
                    entity.methanolWashTotalMlSnapshot != expectedTotal
                ) {
                    return DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Snapshot layanan cuci botol pada keranjang tidak konsisten."
                    )
                }
            }
            val product = t05Dao.getProductById(tenantId.value, entity.productId)
            records += CartLineRecord(
                id = entity.id,
                tenantId = TenantId(entity.tenantId),
                cartId = entity.cartId,
                lineOrder = entity.lineOrder,
                itemType = itemType,
                productId = ProductId(entity.productId),
                productName = product?.productName ?: "Item Katalog",
                inventoryItemId = entity.inventoryItemId?.let(::InventoryItemId),
                quantity = entity.quantity,
                unitType = unitType,
                unitPriceSnapshot = Rupiah(entity.unitPriceSnapshot),
                subtotal = Rupiah(entity.subtotal),
                recipeId = entity.recipeId?.let(::RecipeId),
                containerCapacityMl = entity.containerCapacityMl,
                actualFillMl = entity.actualFillMl,
                methanolWashEnabled = entity.methanolWashEnabled == 1,
                methanolWashServiceCode = entity.methanolWashServiceCode,
                methanolWashServiceNameSnapshot = entity.methanolWashServiceNameSnapshot,
                methanolWashMlPerBottleSnapshot = entity.methanolWashMlPerBottleSnapshot,
                methanolWashBottleCountSnapshot = entity.methanolWashBottleCountSnapshot,
                methanolWashTotalMlSnapshot = Milliliter(entity.methanolWashTotalMlSnapshot),
                customerLabel = entity.customerLabel,
                createdAtEpochMillis = entity.createdAt
            )
        }
        return DomainResult.Success(
            CartRecord(
                id = cart.id,
                tenantId = TenantId(cart.tenantId),
                cashierUserId = UserId(cart.cashierUserId),
                status = cart.status,
                createdAtEpochMillis = cart.createdAt,
                updatedAtEpochMillis = cart.updatedAt,
                lines = records
            )
        )
    }

    private inline fun <T> executeDbSafely(block: () -> DomainResult<T>): DomainResult<T> =
        try {
            block()
        } catch (_: SQLiteFullException) {
            DomainResult.Failure(
                code = ErrorCode.STORAGE_FULL,
                safeMessage = "Penyimpanan perangkat penuh. Gagal menyimpan perubahan keranjang."
            )
        } catch (_: SQLiteException) {
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Gagal memproses data keranjang pada penyimpanan lokal.",
                retryable = true
            )
        }

    private fun ensureCartMutable(cart: CartEntity): DomainResult.Failure? = when (cart.status) {
        STATUS_ACTIVE -> null
        STATUS_CHECKOUT_PROCESSING -> DomainResult.Failure(
            code = ErrorCode.CHECKOUT_IN_PROGRESS,
            safeMessage = "Keranjang sedang dalam proses checkout dan tidak dapat diubah."
        )
        else -> DomainResult.Failure(
            code = ErrorCode.VALIDATION_ERROR,
            safeMessage = "Keranjang sudah selesai (${cart.status}) dan tidak dapat diubah."
        )
    }

    companion object {
        const val STATUS_ACTIVE = "ACTIVE"
        const val STATUS_CHECKOUT_PROCESSING = "CHECKOUT_PROCESSING"
        const val STATUS_COMPLETED = "COMPLETED"
    }
}
