package com.sumberbarokah.posparfumrefill.domain.cart

import com.sumberbarokah.posparfumrefill.domain.model.Milliliter
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.SaleItemType
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.pricing.ServicePricingRecord
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode

/**
 * Kalkulator deterministik integer ml untuk layanan cuci botol metanol T07.
 *
 * Aturan Addendum T07:
 * - REFILL: tepat 1 botol per cart line; jika aktif -> kebutuhan = ml_per_bottle.
 * - BOTTLE: quantity >= 1; jika aktif -> kebutuhan = ml_per_bottle * quantity.
 * - PURE_SEED / PERFUME_BAG / ACCESSORY: tidak mendukung layanan cuci botol.
 * - Tidak bergantung pada kapasitas wadah atau volume refill.
 * - Anti-overflow dengan Math.multiplyExact & Math.addExact (tanpa pembulatan diam-diam).
 * - Selalu gratis untuk pelanggan (Rupiah.ZERO) dan tidak pernah mengubah stok/ledger.
 */
object MethanolWashCalculator {

    private const val FIELD_CART_ID = "cart_id"
    private const val FIELD_CART_LINE_ID = "cart_line_id"
    private const val FIELD_QUANTITY = "quantity"
    private const val FIELD_WASH_ENABLED = "methanol_wash_enabled"
    private const val FIELD_ML_PER_BOTTLE = "ml_per_bottle"
    private const val FIELD_TOTAL_METHANOL_ML = "total_methanol_ml"

    fun calculateLine(
        line: MethanolWashCartLineInput,
        config: MethanolWashConfigSnapshot?
    ): DomainResult<MethanolWashLineSnapshot> {
        val cleanLineId = line.cartLineId.trim()
        if (cleanLineId.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID baris keranjang wajib diisi.",
                fieldErrors = mapOf(FIELD_CART_LINE_ID to FieldValidationCode.REQUIRED)
            )
        }

        if (line.quantity <= 0) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Quantity baris keranjang harus bilangan bulat positif.",
                fieldErrors = mapOf(FIELD_QUANTITY to FieldValidationCode.MUST_BE_POSITIVE)
            )
        }

        if (line.itemType == SaleItemType.REFILL && line.quantity != 1) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Satu baris keranjang REFILL harus mewakili tepat 1 botol (quantity = 1).",
                fieldErrors = mapOf(FIELD_QUANTITY to FieldValidationCode.OUT_OF_RANGE)
            )
        }

        if (config != null && config.mlPerBottle < 0) {
            return DomainResult.Failure(
                code = ErrorCode.INVALID_VOLUME,
                safeMessage = "Takaran metanol per botol tidak boleh negatif.",
                fieldErrors = mapOf(FIELD_ML_PER_BOTTLE to FieldValidationCode.NEGATIVE_NOT_ALLOWED)
            )
        }

        val serviceCode = config?.serviceCode ?: ServicePricingRecord.CODE_METHANOL_WASH
        val serviceName = config?.serviceName?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: ServicePricingRecord.DEFAULT_METHANOL_WASH_NAME

        val supportsWash = line.itemType == SaleItemType.REFILL || line.itemType == SaleItemType.BOTTLE
        if (!supportsWash && line.methanolWashEnabled) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Layanan cuci botol metanol hanya dapat dipilih untuk item REFILL atau BOTTLE.",
                fieldErrors = mapOf(FIELD_WASH_ENABLED to FieldValidationCode.OUT_OF_RANGE)
            )
        }

        if (!line.methanolWashEnabled) {
            return DomainResult.Success(
                MethanolWashLineSnapshot(
                    cartLineId = cleanLineId,
                    itemType = line.itemType,
                    quantity = line.quantity,
                    methanolWashEnabled = false,
                    bottleCount = 0,
                    mlPerBottleSnapshot = 0,
                    requiredMethanolMl = Milliliter.ZERO,
                    serviceCode = serviceCode,
                    serviceNameSnapshot = serviceName,
                    customerCharge = Rupiah.ZERO,
                    customerDisplayLabel = null
                )
            )
        }

        if (config == null || !config.isActive) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Layanan cuci botol metanol sedang tidak aktif.",
                fieldErrors = mapOf(FIELD_WASH_ENABLED to FieldValidationCode.OUT_OF_RANGE)
            )
        }

        if (config.mlPerBottle <= 0) {
            return DomainResult.Failure(
                code = ErrorCode.INVALID_VOLUME,
                safeMessage = "Takaran metanol per botol harus lebih besar dari 0 ml saat layanan aktif.",
                fieldErrors = mapOf(FIELD_ML_PER_BOTTLE to FieldValidationCode.MUST_BE_POSITIVE)
            )
        }

        val bottleCount = when (line.itemType) {
            SaleItemType.REFILL -> 1
            SaleItemType.BOTTLE -> line.quantity
            else -> 0
        }

        val totalLineMl = try {
            Math.multiplyExact(config.mlPerBottle, bottleCount)
        } catch (_: ArithmeticException) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Perhitungan kebutuhan metanol baris keranjang melebihi batas integer ml.",
                fieldErrors = mapOf(FIELD_TOTAL_METHANOL_ML to FieldValidationCode.OUT_OF_RANGE)
            )
        }

        return DomainResult.Success(
            MethanolWashLineSnapshot(
                cartLineId = cleanLineId,
                itemType = line.itemType,
                quantity = line.quantity,
                methanolWashEnabled = true,
                bottleCount = bottleCount,
                mlPerBottleSnapshot = config.mlPerBottle,
                requiredMethanolMl = Milliliter(totalLineMl),
                serviceCode = serviceCode,
                serviceNameSnapshot = serviceName,
                customerCharge = Rupiah.ZERO,
                customerDisplayLabel = CUSTOMER_LABEL_FREE_METHANOL_WASH
            )
        )
    }

    fun calculateCartSnapshot(
        tenantId: TenantId,
        cartId: String,
        lines: List<MethanolWashCartLineInput>,
        config: MethanolWashConfigSnapshot?,
        capturedAtEpochMillis: Long
    ): DomainResult<CartMethanolWashSnapshot> {
        val cleanCartId = cartId.trim()
        if (cleanCartId.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "ID keranjang wajib diisi.",
                fieldErrors = mapOf(FIELD_CART_ID to FieldValidationCode.REQUIRED)
            )
        }

        if (config != null && config.mlPerBottle < 0) {
            return DomainResult.Failure(
                code = ErrorCode.INVALID_VOLUME,
                safeMessage = "Takaran metanol per botol tidak boleh negatif.",
                fieldErrors = mapOf(FIELD_ML_PER_BOTTLE to FieldValidationCode.NEGATIVE_NOT_ALLOWED)
            )
        }

        val seenLineIds = mutableSetOf<String>()
        val snapshots = mutableListOf<MethanolWashLineSnapshot>()
        var totalBottles = 0
        var totalMl = 0

        for (line in lines) {
            val cleanLineId = line.cartLineId.trim()
            if (cleanLineId.isNotEmpty() && !seenLineIds.add(cleanLineId)) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Terdapat duplikasi ID baris keranjang.",
                    fieldErrors = mapOf(FIELD_CART_LINE_ID to FieldValidationCode.OUT_OF_RANGE)
                )
            }

            when (val lineResult = calculateLine(line, config)) {
                is DomainResult.Failure -> return lineResult
                is DomainResult.Success -> {
                    val snap = lineResult.data
                    snapshots += snap
                    try {
                        totalBottles = Math.addExact(totalBottles, snap.bottleCount)
                        totalMl = Math.addExact(totalMl, snap.requiredMethanolMl.value)
                    } catch (_: ArithmeticException) {
                        return DomainResult.Failure(
                            code = ErrorCode.VALIDATION_ERROR,
                            safeMessage = "Total kebutuhan metanol keranjang melebihi batas integer ml.",
                            fieldErrors = mapOf(FIELD_TOTAL_METHANOL_ML to FieldValidationCode.OUT_OF_RANGE)
                        )
                    }
                }
            }
        }

        val serviceCode = config?.serviceCode ?: ServicePricingRecord.CODE_METHANOL_WASH
        val serviceName = config?.serviceName?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: ServicePricingRecord.DEFAULT_METHANOL_WASH_NAME
        val snapshotMlPerBottle = if (totalBottles > 0) (config?.mlPerBottle ?: 0) else 0

        return DomainResult.Success(
            CartMethanolWashSnapshot(
                tenantId = tenantId,
                cartId = cleanCartId,
                capturedAtEpochMillis = capturedAtEpochMillis,
                serviceCode = serviceCode,
                serviceNameSnapshot = serviceName,
                mlPerBottleSnapshot = snapshotMlPerBottle,
                lineSnapshots = snapshots,
                totalSelectedBottles = totalBottles,
                totalRequiredMethanolMl = Milliliter(totalMl),
                totalCustomerCharge = Rupiah.ZERO
            )
        )
    }

    /**
     * Kontrak validasi konsistensi untuk T09 sebelum checkout atomik.
     * Memastikan snapshot kebutuhan metanol masih sesuai dengan daftar cart_line aktual.
     * Mengembalikan total kebutuhan metanol integer ml yang WAJIB divalidasi ulang
     * ketersediaan stoknya oleh T09.
     */
    fun validateSnapshotForT09Checkout(
        snapshot: CartMethanolWashSnapshot,
        expectedTenantId: TenantId,
        expectedCartId: String,
        currentLines: List<MethanolWashCartLineInput>
    ): DomainResult<Milliliter> {
        if (snapshot.tenantId != expectedTenantId) {
            return DomainResult.Failure(
                code = ErrorCode.TENANT_MISMATCH,
                safeMessage = "Snapshot layanan cuci botol tidak cocok dengan tenant aktif."
            )
        }
        if (snapshot.cartId != expectedCartId.trim()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Snapshot layanan cuci botol tidak cocok dengan keranjang aktif."
            )
        }
        if (snapshot.lineSnapshots.size != currentLines.size) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Isi keranjang berubah. Hitung ulang snapshot kebutuhan metanol sebelum checkout."
            )
        }

        val currentById = currentLines.associateBy { it.cartLineId.trim() }
        if (currentById.size != currentLines.size) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Terdapat duplikasi ID baris keranjang."
            )
        }

        var verifiedTotalMl = 0
        for (lineSnap in snapshot.lineSnapshots) {
            val current = currentById[lineSnap.cartLineId]
                ?: return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Baris keranjang tidak cocok dengan snapshot. Hitung ulang sebelum checkout."
                )

            if (current.itemType != lineSnap.itemType ||
                current.quantity != lineSnap.quantity ||
                current.methanolWashEnabled != lineSnap.methanolWashEnabled
            ) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Quantity atau pilihan cuci botol berubah. Hitung ulang snapshot sebelum checkout."
                )
            }

            verifiedTotalMl = try {
                val expectedBottleCount = when {
                    !lineSnap.methanolWashEnabled -> 0
                    lineSnap.itemType == SaleItemType.REFILL -> 1
                    lineSnap.itemType == SaleItemType.BOTTLE -> lineSnap.quantity
                    else -> return DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Snapshot layanan cuci botol mengandung tipe item yang tidak valid."
                    )
                }
                if (lineSnap.bottleCount != expectedBottleCount) {
                    return DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Jumlah botol pada snapshot cuci metanol tidak konsisten."
                    )
                }
                val expectedLineMl = Math.multiplyExact(lineSnap.mlPerBottleSnapshot, expectedBottleCount)
                if (lineSnap.requiredMethanolMl.value != expectedLineMl) {
                    return DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Total kebutuhan metanol baris tidak konsisten dengan snapshot takaran."
                    )
                }
                if (lineSnap.customerCharge != Rupiah.ZERO) {
                    return DomainResult.Failure(
                        code = ErrorCode.VALIDATION_ERROR,
                        safeMessage = "Layanan cuci botol wajib gratis bagi pelanggan."
                    )
                }
                Math.addExact(verifiedTotalMl, expectedLineMl)
            } catch (_: ArithmeticException) {
                return DomainResult.Failure(
                    code = ErrorCode.VALIDATION_ERROR,
                    safeMessage = "Total kebutuhan metanol melebihi batas integer ml.",
                    fieldErrors = mapOf(FIELD_TOTAL_METHANOL_ML to FieldValidationCode.OUT_OF_RANGE)
                )
            }
        }

        if (snapshot.totalRequiredMethanolMl.value != verifiedTotalMl || snapshot.totalCustomerCharge != Rupiah.ZERO) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Ringkasan snapshot kebutuhan metanol tidak konsisten."
            )
        }

        return DomainResult.Success(Milliliter(verifiedTotalMl))
    }
}
