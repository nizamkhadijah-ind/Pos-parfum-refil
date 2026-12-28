package com.sumberbarokah.posparfumrefill.platform.centralcatalog

import android.content.Context
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogAssetSource
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogMetadata
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import java.io.IOException

/**
 * Implementasi RELEASE untuk katalog pusat terenkripsi yang tertanam.
 *
 * Katalog dan metadata produksi ikut di APK RELEASE. Kunci konten TIDAK ikut APK:
 * kunci diberikan oleh QR lisensi resmi bertanda tangan dan disimpan melalui Android Keystore.
 */
object PlatformCentralCatalogEnvironment {
    private const val ASSET_PATH = "central_catalog/central_catalog_production.enc"
    private const val META_PATH = "central_catalog/central_catalog_production_meta.json"

    fun createAssetSource(context: Context): CentralCatalogAssetSource {
        val appContext = context.applicationContext
        return object : CentralCatalogAssetSource {
            override val isAssetAvailableForBuild: Boolean = true
            override val isDebugCatalogSimulation: Boolean = false

            override fun readMetadata(): DomainResult<CentralCatalogMetadata> = try {
                val raw = appContext.assets.open(META_PATH)
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                CentralCatalogAssetCrypto.parseMetadataJson(raw)
            } catch (_: IOException) {
                DomainResult.Failure(
                    code = ErrorCode.CATALOG_ASSET_CORRUPT,
                    safeMessage = "Metadata katalog pusat produksi tidak ditemukan.",
                    retryable = false
                )
            }

            override fun readCiphertextBytes(): DomainResult<ByteArray> = try {
                DomainResult.Success(appContext.assets.open(ASSET_PATH).use { it.readBytes() })
            } catch (_: IOException) {
                DomainResult.Failure(
                    code = ErrorCode.CATALOG_ASSET_CORRUPT,
                    safeMessage = "Aset katalog pusat produksi tidak ditemukan.",
                    retryable = false
                )
            }
        }
    }
}
