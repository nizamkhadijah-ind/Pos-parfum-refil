package com.sumberbarokah.posparfumrefill.platform.centralcatalog

import android.content.Context
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogAssetSource
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogMetadata
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import java.io.IOException

/**
 * Implementasi KHUSUS DEBUG untuk aset katalog pusat terenkripsi.
 *
 * Batas keamanan:
 * - Hanya ada di source set `src/debug` (tidak ikut terkompilasi ke APK RELEASE).
 * - Tidak melakukan bypass entitlement; kunci hanya diberikan ke alur QR terverifikasi T04-D.
 */
object PlatformCentralCatalogEnvironment {

    fun createAssetSource(context: Context): CentralCatalogAssetSource =
        object : CentralCatalogAssetSource {
            private val appContext = context.applicationContext

            override val isAssetAvailableForBuild: Boolean = true
            override val isDebugCatalogSimulation: Boolean = true
            override val simulationBadgeText: String =
                "SIMULASI DEBUG — BUKAN LISENSI PRODUKSI"

            override fun readMetadata(): DomainResult<CentralCatalogMetadata> {
                return try {
                    val raw = appContext.assets.open(DebugCentralCatalogKeyMaterial.META_PATH)
                        .bufferedReader(Charsets.UTF_8)
                        .use { it.readText() }
                    CentralCatalogAssetCrypto.parseMetadataJson(raw)
                } catch (_: IOException) {
                    DomainResult.Failure(
                        code = ErrorCode.CATALOG_ASSET_CORRUPT,
                        safeMessage = "File metadata katalog pusat DEBUG tidak ditemukan.",
                        retryable = false
                    )
                }
            }

            override fun readCiphertextBytes(): DomainResult<ByteArray> {
                return try {
                    val bytes = appContext.assets.open(DebugCentralCatalogKeyMaterial.ASSET_PATH)
                        .use { it.readBytes() }
                    DomainResult.Success(bytes)
                } catch (_: IOException) {
                    DomainResult.Failure(
                        code = ErrorCode.CATALOG_ASSET_CORRUPT,
                        safeMessage = "File aset katalog pusat terenkripsi DEBUG tidak ditemukan.",
                        retryable = false
                    )
                }
            }
        }
}
