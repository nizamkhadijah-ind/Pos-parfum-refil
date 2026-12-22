package com.sumberbarokah.posparfumrefill.data.repository

import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogAccessState
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogAssetSource
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogDecryptor
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogItem
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogKeyStore
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogMetadata
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogRepository
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Repositori baca-saja katalog pusat tertanam terenkripsi.
 * - Dekripsi dilakukan hanya saat hak akses aktif & diminta pengguna.
 * - Tidak menyimpan salinan plaintext ke disk.
 * - Cache memori dikunci per tenant/versi dan dibersihkan saat kunci/logout/revokasi.
 */
class AssetCentralCatalogRepository(
    private val assetSource: CentralCatalogAssetSource,
    private val keyStore: CentralCatalogKeyStore,
    private val decryptor: CentralCatalogDecryptor
) : CentralCatalogRepository {

    private val mutex = Mutex()

    @Volatile
    private var cachedTenantId: TenantId? = null

    @Volatile
    private var cachedMetadata: CentralCatalogMetadata? = null

    @Volatile
    private var cachedItems: List<CentralCatalogItem>? = null

    @Volatile
    private var cachedIndexByUuid: Map<String, CentralCatalogItem>? = null

    override suspend fun evaluateAccessState(
        tenantId: TenantId,
        hasCentralCatalogEntitlement: Boolean
    ): CentralCatalogAccessState {
        if (!hasCentralCatalogEntitlement) {
            clearMemoryCache()
            return CentralCatalogAccessState.LockedNoEntitlement(
                "Akses Katalog Pusat memerlukan Demo 14 hari aktif atau paket Premium aktif. " +
                    "Parfum yang sudah dipilih tetap tersimpan aman dan akan aktif kembali saat langganan diperpanjang."
            )
        }
        if (!assetSource.isAssetAvailableForBuild) {
            clearMemoryCache()
            return CentralCatalogAccessState.LockedTrustUnavailable(
                "Aset dan trust anchor katalog pusat resmi untuk build ini belum tersedia. " +
                    "Katalog pusat dikunci secara aman (fail-closed)."
            )
        }
        val metaResult = withContext(Dispatchers.IO) { assetSource.readMetadata() }
        if (metaResult is DomainResult.Failure) {
            clearMemoryCache()
            return CentralCatalogAccessState.CorruptAsset(metaResult.safeMessage)
        }
        val meta = (metaResult as DomainResult.Success).data

        val keyResult = withContext(Dispatchers.IO) { keyStore.loadKey(tenantId) }
        if (keyResult is DomainResult.Failure) {
            clearMemoryCache()
            return CentralCatalogAccessState.CorruptAsset(keyResult.safeMessage)
        }
        val key = (keyResult as DomainResult.Success).data
            ?: return CentralCatalogAccessState.NotProvisioned(
                "Kunci akses katalog pusat belum tersedia di perangkat ini. " +
                    "Lakukan verifikasi QR lisensi aktif untuk membuka katalog tertanam."
            )
        try {
            if (key.catalogVersion != meta.catalogVersion || !key.assetSha256.equals(meta.ciphertextSha256, ignoreCase = true)) {
                return CentralCatalogAccessState.NotProvisioned(
                    "Versi kunci katalog di perangkat belum sesuai dengan aset tertanam terbaru. " +
                        "Perbarui verifikasi QR lisensi Anda."
                )
            }
        } finally {
            key.wipe()
        }

        return CentralCatalogAccessState.Unlocked(
            catalogVersion = meta.catalogVersion,
            recordCount = meta.recordCount,
            isSimulationBadgeVisible = assetSource.isDebugCatalogSimulation,
            simulationBadgeText = assetSource.simulationBadgeText
        )
    }

    override suspend fun loadCatalogItems(
        tenantId: TenantId,
        hasCentralCatalogEntitlement: Boolean
    ): DomainResult<Pair<CentralCatalogMetadata, List<CentralCatalogItem>>> {
        if (!hasCentralCatalogEntitlement) {
            clearMemoryCache()
            return DomainResult.Failure(
                code = ErrorCode.PREMIUM_REQUIRED,
                safeMessage = "Katalog pusat hanya tersedia pada Demo aktif atau paket Premium aktif.",
                retryable = false
            )
        }
        if (!assetSource.isAssetAvailableForBuild) {
            clearMemoryCache()
            return DomainResult.Failure(
                code = ErrorCode.LICENSE_TRUST_UNAVAILABLE,
                safeMessage = "Aset dan trust anchor katalog pusat resmi belum tersedia pada build ini.",
                retryable = false
            )
        }

        return mutex.withLock {
            val currentMeta = cachedMetadata
            val currentItems = cachedItems
            if (cachedTenantId == tenantId && currentMeta != null && currentItems != null) {
                return@withLock DomainResult.Success(currentMeta to currentItems)
            }

            withContext(Dispatchers.Default) {
                val metaRes = assetSource.readMetadata()
                if (metaRes is DomainResult.Failure) return@withContext metaRes
                val metadata = (metaRes as DomainResult.Success).data

                val keyRes = keyStore.loadKey(tenantId)
                if (keyRes is DomainResult.Failure) return@withContext keyRes
                val keyMaterial = (keyRes as DomainResult.Success).data
                    ?: return@withContext DomainResult.Failure(
                        code = ErrorCode.LICENSE_TRUST_UNAVAILABLE,
                        safeMessage = "Kunci dekripsi katalog pusat belum tersedia. Verifikasi QR lisensi terlebih dahulu.",
                        retryable = false
                    )

                try {
                    val cipherRes = assetSource.readCiphertextBytes()
                    if (cipherRes is DomainResult.Failure) return@withContext cipherRes
                    val ciphertext = (cipherRes as DomainResult.Success).data

                    val parsedRes = decryptor.decryptAndParse(ciphertext, metadata, keyMaterial)
                    if (parsedRes is DomainResult.Failure) return@withContext parsedRes
                    val items = (parsedRes as DomainResult.Success).data

                    cachedTenantId = tenantId
                    cachedMetadata = metadata
                    cachedItems = items
                    cachedIndexByUuid = items.associateBy { it.id }
                    DomainResult.Success(metadata to items)
                } finally {
                    keyMaterial.wipe()
                }
            }
        }
    }

    override suspend fun findItemByUuid(
        tenantId: TenantId,
        hasCentralCatalogEntitlement: Boolean,
        uuid: String
    ): DomainResult<CentralCatalogItem?> {
        val loaded = loadCatalogItems(tenantId, hasCentralCatalogEntitlement)
        if (loaded is DomainResult.Failure) return loaded
        return DomainResult.Success(cachedIndexByUuid?.get(uuid))
    }

    override fun clearMemoryCache() {
        cachedTenantId = null
        cachedMetadata = null
        cachedItems = null
        cachedIndexByUuid = null
    }
}
