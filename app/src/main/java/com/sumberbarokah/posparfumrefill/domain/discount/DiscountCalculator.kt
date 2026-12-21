package com.sumberbarokah.posparfumrefill.domain.discount

import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.domain.result.FieldValidationCode
import java.math.BigInteger

/**
 * Kalkulator murni diskon dasar T08 tanpa Float/Double:
 * - Memvalidasi status aktif, isolasi tenant, periode berlaku, syarat minimal subtotal sasaran,
 *   dan kecocokan item sasaran.
 * - Menolak stacking (> 1 policy).
 * - Menghitung diskon hanya atas subtotal item yang memenuhi sasaran.
 * - Diskon persentase dibulatkan half-up ke Rupiah bulat (0,5 ke atas).
 * - Potongan selalu dibatasi <= subtotal item sasaran sehingga grand total tidak pernah negatif.
 * - Alokasi ke baris item sasaran memakai Largest Remainder dengan pemecah seri lineOrder.
 */
object DiscountCalculator {

    private val HUNDRED = BigInteger.valueOf(100L)
    private val FIFTY = BigInteger.valueOf(50L)

    fun validatePolicyDefinition(
        name: String,
        discountType: DiscountType,
        value: Long,
        scope: DiscountTargetScope,
        targetProductIds: Set<*>,
        minEligibleSubtotal: Long?,
        startsAtEpochMillis: Long,
        endsAtEpochMillis: Long?
    ): DomainResult<Unit> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Nama policy diskon wajib diisi.",
                fieldErrors = mapOf("name" to FieldValidationCode.REQUIRED)
            )
        }
        if (value <= 0L) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Nilai diskon wajib lebih besar dari 0.",
                fieldErrors = mapOf("value" to FieldValidationCode.MUST_BE_POSITIVE)
            )
        }
        if (discountType == DiscountType.PERCENTAGE && value > 100L) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Persentase diskon harus berada di antara 1% sampai 100%.",
                fieldErrors = mapOf("value" to FieldValidationCode.OUT_OF_RANGE)
            )
        }
        if (scope == DiscountTargetScope.SELECTED_PRODUCTS && targetProductIds.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.FIELD_REQUIRED,
                safeMessage = "Pilih minimal satu parfum/item sasaran untuk policy diskon ini.",
                fieldErrors = mapOf("target_product_ids" to FieldValidationCode.REQUIRED)
            )
        }
        if (minEligibleSubtotal != null && minEligibleSubtotal < 0L) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Minimal subtotal syarat diskon tidak boleh negatif.",
                fieldErrors = mapOf("min_eligible_subtotal" to FieldValidationCode.NEGATIVE_NOT_ALLOWED)
            )
        }
        if (endsAtEpochMillis != null && endsAtEpochMillis < startsAtEpochMillis) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Tanggal berakhir tidak boleh lebih awal dari tanggal mulai.",
                fieldErrors = mapOf("ends_at" to FieldValidationCode.OUT_OF_RANGE)
            )
        }
        return DomainResult.Success(Unit)
    }

    fun rejectStackingIfNeeded(selectedPolicyIds: List<String>): DomainResult<String?> {
        val normalized = selectedPolicyIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        return when {
            normalized.size > 1 -> DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Hanya maksimal satu policy diskon dasar yang dapat diterapkan per transaksi (tidak ada stacking)."
            )
            else -> DomainResult.Success(normalized.firstOrNull())
        }
    }

    fun evaluatePolicy(
        policy: DiscountPolicyRecord,
        expectedTenantId: TenantId,
        cartLines: List<DiscountCartLineInput>,
        nowEpochMillis: Long
    ): DomainResult<ApplicableDiscountEvaluation> {
        if (policy.tenantId != expectedTenantId) {
            return DomainResult.Failure(
                code = ErrorCode.TENANT_MISMATCH,
                safeMessage = "Policy diskon tidak sesuai dengan toko aktif."
            )
        }
        if (!policy.isActive) {
            return DomainResult.Failure(
                code = ErrorCode.ITEM_INACTIVE,
                safeMessage = "Policy diskon sudah dinonaktifkan."
            )
        }
        if (nowEpochMillis < policy.startsAtEpochMillis) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Policy diskon belum memasuki periode berlaku."
            )
        }
        if (policy.endsAtEpochMillis != null && nowEpochMillis > policy.endsAtEpochMillis) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Periode berlaku policy diskon telah berakhir."
            )
        }
        if (cartLines.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Keranjang masih kosong."
            )
        }
        if (policy.value <= 0L || (policy.discountType == DiscountType.PERCENTAGE && policy.value > 100L)) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Nilai policy diskon tidak valid."
            )
        }

        val totalCartSubtotalAmount = try {
            cartLines.fold(0L) { acc, line -> Math.addExact(acc, line.lineSubtotal.amount) }
        } catch (_: ArithmeticException) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Subtotal keranjang melebihi batas perhitungan."
            )
        }

        val sortedLines = cartLines.sortedBy { it.lineOrder }
        val targetLines = sortedLines.filter { policy.conditions.matchesProduct(it.productId) }
        if (targetLines.isEmpty()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Tidak ada item di keranjang yang memenuhi sasaran policy diskon."
            )
        }

        val eligibleSubtotalAmount = try {
            targetLines.fold(0L) { acc, line -> Math.addExact(acc, line.lineSubtotal.amount) }
        } catch (_: ArithmeticException) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Subtotal item sasaran melebihi batas perhitungan."
            )
        }
        if (eligibleSubtotalAmount <= 0L) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Subtotal item sasaran harus lebih besar dari Rp 0."
            )
        }

        val minRequired = policy.conditions.minEligibleSubtotal?.amount
        if (minRequired != null && eligibleSubtotalAmount < minRequired) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Subtotal item sasaran belum memenuhi syarat minimum policy diskon."
            )
        }

        val rawDiscount = when (policy.discountType) {
            DiscountType.FIXED -> policy.value
            DiscountType.PERCENTAGE -> {
                val numerator = BigInteger.valueOf(eligibleSubtotalAmount)
                    .multiply(BigInteger.valueOf(policy.value))
                // Half-up: sisa >= 50/100 dibulatkan ke atas.
                numerator.add(FIFTY).divide(HUNDRED).longValueExact()
            }
        }
        val actualDiscountAmount = rawDiscount.coerceAtLeast(0L).coerceAtMost(eligibleSubtotalAmount)

        val lineAllocations = allocateLargestRemainder(
            sortedLines = sortedLines,
            targetLineIds = targetLines.map { it.cartLineId }.toSet(),
            eligibleSubtotal = eligibleSubtotalAmount,
            actualDiscount = actualDiscountAmount
        )

        val grandTotalAfterDiscount = (totalCartSubtotalAmount - actualDiscountAmount).coerceAtLeast(0L)

        return DomainResult.Success(
            ApplicableDiscountEvaluation(
                policy = policy,
                eligibleLineIds = targetLines.map { it.cartLineId }.toSet(),
                eligibleSubtotal = Rupiah(eligibleSubtotalAmount),
                actualDiscount = Rupiah(actualDiscountAmount),
                totalCartSubtotal = Rupiah(totalCartSubtotalAmount),
                grandTotalAfterDiscount = Rupiah(grandTotalAfterDiscount),
                lineAllocations = lineAllocations
            )
        )
    }

    /**
     * Alokasi proporsional integer Rupiah ke baris sasaran saja dengan Largest Remainder.
     * Pemecah seri: urutan lineOrder saat pertama kali dimasukkan ke keranjang.
     */
    private fun allocateLargestRemainder(
        sortedLines: List<DiscountCartLineInput>,
        targetLineIds: Set<String>,
        eligibleSubtotal: Long,
        actualDiscount: Long
    ): List<DiscountLineAllocation> {
        if (actualDiscount <= 0L || eligibleSubtotal <= 0L) {
            return sortedLines.map { line ->
                DiscountLineAllocation(
                    cartLineId = line.cartLineId,
                    productId = line.productId,
                    lineOrder = line.lineOrder,
                    lineSubtotal = line.lineSubtotal,
                    allocatedDiscount = Rupiah.ZERO,
                    isTargetLine = line.cartLineId in targetLineIds
                )
            }
        }

        val denom = BigInteger.valueOf(eligibleSubtotal)
        val totalDiscBig = BigInteger.valueOf(actualDiscount)

        data class Share(
            val line: DiscountCartLineInput,
            val floorAmount: Long,
            val remainder: BigInteger
        )

        val eligibleShares = sortedLines
            .filter { it.cartLineId in targetLineIds }
            .map { line ->
                val numerator = totalDiscBig.multiply(BigInteger.valueOf(line.lineSubtotal.amount))
                val divRem = numerator.divideAndRemainder(denom)
                Share(
                    line = line,
                    floorAmount = divRem[0].longValueExact(),
                    remainder = divRem[1]
                )
            }

        val assignedFloor = eligibleShares.sumOf { it.floorAmount }
        var remainingUnits = (actualDiscount - assignedFloor).toInt().coerceAtLeast(0)

        val bonusLineIds = eligibleShares
            .sortedWith(
                compareByDescending<Share> { it.remainder }
                    .thenBy { it.line.lineOrder }
            )
            .take(remainingUnits)
            .map { it.line.cartLineId }
            .toSet()

        val allocatedByLineId = eligibleShares.associate { share ->
            val bonus = if (share.line.cartLineId in bonusLineIds) 1L else 0L
            val capped = (share.floorAmount + bonus).coerceAtMost(share.line.lineSubtotal.amount)
            share.line.cartLineId to capped
        }

        return sortedLines.map { line ->
            val isTarget = line.cartLineId in targetLineIds
            val alloc = if (isTarget) allocatedByLineId[line.cartLineId] ?: 0L else 0L
            DiscountLineAllocation(
                cartLineId = line.cartLineId,
                productId = line.productId,
                lineOrder = line.lineOrder,
                lineSubtotal = line.lineSubtotal,
                allocatedDiscount = Rupiah(alloc),
                isTargetLine = isTarget
            )
        }
    }
}
