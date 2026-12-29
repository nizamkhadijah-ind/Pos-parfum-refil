package com.sumberbarokah.posparfumrefill.domain.user

import com.sumberbarokah.posparfumrefill.domain.auth.AuthUserRecord
import com.sumberbarokah.posparfumrefill.domain.auth.PermissionCatalog
import com.sumberbarokah.posparfumrefill.domain.model.UserId

/**
 * Representasi akun KASIR yang dikelola oleh OWNER pada modul Pengguna & Hak Akses.
 * Tidak pernah memuat PIN plaintext, pin_hash, salt, atau parameter KDF sensitif.
 */
data class ManagedCashierRecord(
    val user: AuthUserRecord,
    val allowedPermissions: Set<String>,
    val hasCredential: Boolean,
    val failedAttempts: Int = 0,
    val lockedUntilEpochMillis: Long? = null
) {
    val totalGrantablePermissions: Int
        get() = PermissionCatalog.CASHIER_ALLOWED_PERMISSIONS.size

    val allowedCount: Int
        get() = allowedPermissions.count { PermissionCatalog.CASHIER_ALLOWED_PERMISSIONS.contains(it) }
}

/**
 * Definisi ramah-pengguna untuk setiap permission yang memang diizinkan bagi CASHIER.
 * Permission OWNER-only tidak pernah dimasukkan ke daftar ini.
 */
data class CashierPermissionOption(
    val code: String,
    val label: String,
    val description: String
)

object CashierPermissionCatalog {
    val OPTIONS: List<CashierPermissionOption> = listOf(
        CashierPermissionOption(
            code = "VIEW_ACTIVE_CATALOG",
            label = "Lihat Katalog Aktif",
            description = "Mencari aroma, notes, alias, dan harga jual yang aktif."
        ),
        CashierPermissionOption(
            code = "CREATE_SALE",
            label = "Buat Transaksi Penjualan",
            description = "Menyelesaikan transaksi refill atau penjualan produk."
        ),
        CashierPermissionOption(
            code = "MANAGE_OWN_CART",
            label = "Kelola Keranjang Sendiri",
            description = "Menambah, mengubah, atau menghapus item pada keranjang aktif."
        ),
        CashierPermissionOption(
            code = "CANCEL_UNSETTLED_TRANSACTION",
            label = "Batalkan Draft Transaksi",
            description = "Membatalkan keranjang/transaksi yang belum dibayar."
        ),
        CashierPermissionOption(
            code = "VIEW_TRANSACTION_HISTORY",
            label = "Lihat Riwayat Transaksi",
            description = "Membuka riwayat transaksi operasional sesuai izin."
        ),
        CashierPermissionOption(
            code = "REPRINT_RECEIPT",
            label = "Cetak Ulang Struk",
            description = "Mencetak ulang struk untuk transaksi yang sudah selesai."
        ),
        CashierPermissionOption(
            code = "MANAGE_OWN_CASH_SESSION",
            label = "Kelola Sesi Kas Sendiri",
            description = "Membuka dan menutup shift/sesi kas milik kasir."
        ),
        CashierPermissionOption(
            code = "RECORD_CASH_MOVEMENT",
            label = "Catat Kas Masuk/Keluar",
            description = "Mencatat pergerakan kas kecil selama shift berjalan."
        ),
        CashierPermissionOption(
            code = "VIEW_CUSTOMERS",
            label = "Lihat Pelanggan & Member",
            description = "Melihat daftar pelanggan, profil member, dan riwayat kunjungan."
        ),
        CashierPermissionOption(
            code = "VIEW_PROMOTIONS",
            label = "Lihat Promosi",
            description = "Melihat daftar aturan promosi yang berlaku pada transaksi."
        ),
        CashierPermissionOption(
            code = "VIEW_LOYALTY",
            label = "Lihat Program Loyalitas",
            description = "Melihat status poin, progres kunjungan, dan reward pelanggan."
        )
    )

    init {
        val optionCodes = OPTIONS.map { it.code }.toSet()
        require(optionCodes == PermissionCatalog.CASHIER_ALLOWED_PERMISSIONS) {
            "CashierPermissionCatalog harus selaras penuh dengan PermissionCatalog.CASHIER_ALLOWED_PERMISSIONS"
        }
    }
}

/**
 * Input pembuatan akun KASIR baru dengan PIN individual.
 * toString() menyembunyikan PIN untuk mencegah kebocoran pada log.
 */
class CreateCashierInput(
    val displayName: String,
    pin: CharArray,
    val initialAllowedPermissions: Set<String> = PermissionCatalog.CASHIER_ALLOWED_PERMISSIONS
) {
    private val pinCopy: CharArray = pin.copyOf()

    fun pinCharsCopy(): CharArray = pinCopy.copyOf()

    fun clearSensitive() {
        pinCopy.fill('\u0000')
    }

    override fun toString(): String =
        "CreateCashierInput(displayName=$displayName, pin=[REDACTED], initialAllowedCount=${initialAllowedPermissions.size})"
}

data class UpdateCashierNameInput(
    val targetUserId: UserId,
    val displayName: String
)

data class SetCashierActiveInput(
    val targetUserId: UserId,
    val isActive: Boolean
)

/**
 * Input reset PIN KASIR yang wajib disertai verifikasi PIN OWNER aktif.
 * toString() menyembunyikan seluruh PIN untuk mencegah kebocoran pada log.
 */
class ResetCashierPinInput(
    val targetUserId: UserId,
    ownerPin: CharArray,
    newCashierPin: CharArray
) {
    private val ownerPinCopy: CharArray = ownerPin.copyOf()
    private val newCashierPinCopy: CharArray = newCashierPin.copyOf()

    fun ownerPinCharsCopy(): CharArray = ownerPinCopy.copyOf()
    fun newCashierPinCharsCopy(): CharArray = newCashierPinCopy.copyOf()

    fun clearSensitive() {
        ownerPinCopy.fill('\u0000')
        newCashierPinCopy.fill('\u0000')
    }

    override fun toString(): String =
        "ResetCashierPinInput(targetUserId=${targetUserId.value}, ownerPin=[REDACTED], newCashierPin=[REDACTED])"
}

data class UpdateCashierPermissionsInput(
    val targetUserId: UserId,
    val allowedPermissions: Set<String>
)
