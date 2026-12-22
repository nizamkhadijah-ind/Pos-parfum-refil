package com.sumberbarokah.posparfumrefill.domain.centralcatalog

import com.sumberbarokah.posparfumrefill.domain.model.InventoryItemId
import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.TenantId

/**
 * Representasi satu parfum dalam katalog pusat tertanam (11 kolom asli + UUID permanen).
 *
 * CATATAN UI: `id` (UUID) dan `centralCatalogCode` (PMTX) hanya untuk identitas internal,
 * integritas seleksi tenant, dan rekonsiliasi data. Keduanya DILARANG ditampilkan pada UI.
 */
data class CentralCatalogItem(
    val id: String,
    val centralCatalogCode: String,
    val brand: String,
    val name: String,
    val gender: String,
    val fragranceFamily: String,
    val topNotes: String,
    val middleNotes: String,
    val baseNotes: String,
    val overallNotes: String,
    val seasonRecommendation: String,
    val timeOfDayRecommendation: String,
    val catalogVersion: String
) {
    /**
     * Tampilan gabungan notes saat `overallNotes` kosong di CSV sumber tanpa mengubah
     * nilai kolom asli.
     */
    val displayOverallNotes: String
        get() = overallNotes.trim().ifEmpty {
            listOf(topNotes, middleNotes, baseNotes)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .joinToString(", ")
        }
}

/**
 * Metadata versi, integritas, dan parameter enkripsi aset katalog pusat tertanam.
 */
data class CentralCatalogMetadata(
    val schemaVersion: Int,
    val catalogVersion: String,
    val environment: String,
    val recordCount: Int,
    val columnCount: Int,
    val ivBase64: String,
    val aadUtf8: String,
    val plaintextSha256: String,
    val ciphertextSha256: String,
    val ciphertextBytes: Long
)

/**
 * Material kunci dekripsi konten yang diterima dari respons QR lisensi terverifikasi
 * dan disimpan terbungkus oleh Android Keystore.
 * Tidak pernah dicetak pada toString().
 */
data class CentralCatalogKeyMaterial(
    val tenantId: TenantId,
    val catalogVersion: String,
    val assetSha256: String,
    val keyBytes: ByteArray
) {
    fun wipe() {
        keyBytes.fill(0)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CentralCatalogKeyMaterial) return false
        return tenantId == other.tenantId &&
            catalogVersion == other.catalogVersion &&
            assetSha256 == other.assetSha256 &&
            keyBytes.contentEquals(other.keyBytes)
    }

    override fun hashCode(): Int {
        var result = tenantId.hashCode()
        result = 31 * result + catalogVersion.hashCode()
        result = 31 * result + assetSha256.hashCode()
        return result
    }

    override fun toString(): String =
        "CentralCatalogKeyMaterial(tenantId=${tenantId.value}, catalogVersion=$catalogVersion, " +
            "assetSha256=${assetSha256.take(12)}..., keyBytes=[REDACTED])"
}

/**
 * Filter pencarian & paginasi offline katalog pusat tertanam.
 */
data class CentralCatalogFilter(
    val query: String = "",
    val gender: String? = null,
    val fragranceFamily: String? = null,
    val season: String? = null,
    val timeOfDay: String? = null,
    val selectedOnly: Boolean? = null,
    val page: Int = 0,
    val pageSize: Int = 40
)

/**
 * Item tampilan katalog pusat untuk UI — sengaja tidak memuat kode PMTX.
 */
data class CentralCatalogDisplayItem(
    val uuidInternal: String,
    val brand: String,
    val name: String,
    val gender: String,
    val fragranceFamily: String,
    val topNotes: String,
    val middleNotes: String,
    val baseNotes: String,
    val displayOverallNotes: String,
    val seasonRecommendation: String,
    val timeOfDayRecommendation: String,
    val isSelectedByTenant: Boolean,
    val linkedProductId: ProductId? = null,
    val activeSellPricePerMl: Rupiah? = null
)

data class CentralCatalogPage(
    val items: List<CentralCatalogDisplayItem>,
    val totalMatching: Int,
    val totalCatalogRecords: Int,
    val page: Int,
    val pageSize: Int,
    val catalogVersion: String,
    val availableGenders: List<String>,
    val availableFamilies: List<String>,
    val availableSeasons: List<String>,
    val availableTimes: List<String>
) {
    val hasNextPage: Boolean
        get() = (page + 1) * pageSize < totalMatching
}

data class TenantCentralCatalogSelectionRecord(
    val tenantId: TenantId,
    val centralCatalogItemUuid: String,
    val isSelected: Boolean,
    val selectedAtEpochMillis: Long,
    val updatedAtEpochMillis: Long
)

data class UnpricedCentralCatalogItem(
    val productId: ProductId,
    val inventoryItemId: InventoryItemId?,
    val centralCatalogUuid: String,
    val brand: String?,
    val productName: String,
    val currentPrice: Rupiah?
)

/**
 * Status akses efektif katalog pusat tertanam pada sesi aktif.
 */
sealed interface CentralCatalogAccessState {
    data class Unlocked(
        val catalogVersion: String,
        val recordCount: Int,
        val isSimulationBadgeVisible: Boolean,
        val simulationBadgeText: String?
    ) : CentralCatalogAccessState

    data class LockedNoEntitlement(val message: String) : CentralCatalogAccessState
    data class LockedTrustUnavailable(val message: String) : CentralCatalogAccessState
    data class NotProvisioned(val message: String) : CentralCatalogAccessState
    data class CorruptAsset(val message: String) : CentralCatalogAccessState
}

/**
 * Hasil mutasi toggle seleksi parfum katalog pusat oleh OWNER.
 */
data class ToggleCentralCatalogSelectionResult(
    val centralCatalogUuid: String,
    val isSelected: Boolean,
    val productId: ProductId,
    val inventoryItemId: InventoryItemId?,
    val createdNewLocalLink: Boolean,
    val hasConfiguredSellPrice: Boolean
)
