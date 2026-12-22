package com.sumberbarokah.posparfumrefill.domain.centralcatalog

import com.sumberbarokah.posparfumrefill.domain.model.ProductId
import com.sumberbarokah.posparfumrefill.domain.model.Rupiah
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.model.UserId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult

/**
 * Sumber aset katalog pusat terenkripsi yang tertanam di aplikasi.
 */
interface CentralCatalogAssetSource {
    val isAssetAvailableForBuild: Boolean
    val isDebugCatalogSimulation: Boolean
    val simulationBadgeText: String?
        get() = null

    fun readMetadata(): DomainResult<CentralCatalogMetadata>
    fun readCiphertextBytes(): DomainResult<ByteArray>
}

/**
 * Penyimpanan material kunci katalog pusat berbasis Android Keystore.
 * Kunci konten mentah tidak pernah disimpan plaintext ke disk atau log.
 */
interface CentralCatalogKeyStore {
    fun saveKey(material: CentralCatalogKeyMaterial): DomainResult<Unit>
    fun loadKey(tenantId: TenantId): DomainResult<CentralCatalogKeyMaterial?>
    fun clearKey(tenantId: TenantId? = null)
}

/**
 * Dekriptor AES-256-GCM murni tanpa key hardcoded.
 */
interface CentralCatalogDecryptor {
    fun decryptAndParse(
        ciphertextBytes: ByteArray,
        metadata: CentralCatalogMetadata,
        keyMaterial: CentralCatalogKeyMaterial
    ): DomainResult<List<CentralCatalogItem>>
}

/**
 * Repositori baca-saja katalog pusat terenkripsi dengan cache memori terkontrol.
 */
interface CentralCatalogRepository {
    suspend fun evaluateAccessState(
        tenantId: TenantId,
        hasCentralCatalogEntitlement: Boolean
    ): CentralCatalogAccessState

    suspend fun loadCatalogItems(
        tenantId: TenantId,
        hasCentralCatalogEntitlement: Boolean
    ): DomainResult<Pair<CentralCatalogMetadata, List<CentralCatalogItem>>>

    suspend fun findItemByUuid(
        tenantId: TenantId,
        hasCentralCatalogEntitlement: Boolean,
        uuid: String
    ): DomainResult<CentralCatalogItem?>

    fun clearMemoryCache()
}

/**
 * Repositori persistensi pilihan katalog pusat per tenant & tautan item lokal minimum.
 */
interface TenantCentralCatalogRepository {
    suspend fun getSelections(tenantId: TenantId): List<TenantCentralCatalogSelectionRecord>
    suspend fun getSelectedUuids(tenantId: TenantId): Set<String>
    suspend fun getLinkedCatalogInfo(tenantId: TenantId): Map<String, Pair<ProductId, Rupiah?>>

    suspend fun setSelectionAtomic(
        tenantId: TenantId,
        item: CentralCatalogItem,
        selected: Boolean,
        actorUserId: UserId,
        nowEpochMillis: Long
    ): DomainResult<ToggleCentralCatalogSelectionResult>

    suspend fun listUnpricedSelectedItems(tenantId: TenantId): List<UnpricedCentralCatalogItem>

    suspend fun setPricesBulkAtomic(
        tenantId: TenantId,
        pricePerMlByProductId: Map<ProductId, Rupiah>,
        actorUserId: UserId,
        nowEpochMillis: Long
    ): DomainResult<Int>
}
