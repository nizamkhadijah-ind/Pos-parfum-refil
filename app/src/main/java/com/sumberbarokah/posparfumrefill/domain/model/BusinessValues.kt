package com.sumberbarokah.posparfumrefill.domain.model

/**
 * Nilai uang Rupiah bulat (non-negatif). Tidak menggunakan Float/Double.
 */
@JvmInline
value class Rupiah(val amount: Long) {
    init {
        require(amount >= 0L) { "Rupiah amount must be non-negative" }
    }

    operator fun plus(other: Rupiah): Rupiah = Rupiah(Math.addExact(amount, other.amount))

    operator fun minus(other: Rupiah): Rupiah {
        val result = Math.subtractExact(amount, other.amount)
        require(result >= 0L) { "Rupiah result must be non-negative" }
        return Rupiah(result)
    }

    companion object {
        val ZERO = Rupiah(0L)
    }
}

/**
 * Kuantitas cairan dalam integer ml bulat (non-negatif). Tidak menerima pecahan.
 */
@JvmInline
value class Milliliter(val value: Int) {
    init {
        require(value >= 0) { "Milliliter value must be non-negative" }
    }

    val isPositive: Boolean get() = value > 0

    operator fun plus(other: Milliliter): Milliliter =
        Milliliter(Math.addExact(value, other.value))

    companion object {
        val ZERO = Milliliter(0)
    }
}

/**
 * Kuantitas barang satuan dalam integer PCS (non-negatif).
 */
@JvmInline
value class PieceQuantity(val value: Int) {
    init {
        require(value >= 0) { "PieceQuantity value must be non-negative" }
    }

    val isPositive: Boolean get() = value > 0

    operator fun plus(other: PieceQuantity): PieceQuantity =
        PieceQuantity(Math.addExact(value, other.value))

    companion object {
        val ZERO = PieceQuantity(0)
    }
}

/**
 * Persentase komponen resep dalam bilangan bulat 0..100 (tanpa desimal).
 */
@JvmInline
value class RecipePercentage(val value: Int) {
    init {
        require(value in MIN_VALUE..MAX_VALUE) {
            "RecipePercentage must be between $MIN_VALUE and $MAX_VALUE"
        }
    }

    companion object {
        const val MIN_VALUE = 0
        const val MAX_VALUE = 100
        const val REQUIRED_TOTAL = 100
    }
}

/**
 * Satuan stok inventori sesuai tabel inventory_item (ML / UNIT).
 */
enum class UnitType {
    ML,
    UNIT
}

/**
 * Lima tipe item penjualan sesuai PRD, Schema cart_line, dan API Contract.
 */
enum class SaleItemType {
    REFILL,
    PURE_SEED,
    BOTTLE,
    PERFUME_BAG,
    ACCESSORY
}
