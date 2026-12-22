package com.sumberbarokah.posparfumrefill.platform.centralcatalog

import android.content.Context
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogAssetSource
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogMetadata
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode

/**
 * Implementasi KHUSUS RELEASE untuk aset katalog pusat terenkripsi.
 *
 * Isolasi Keamanan:
 * - Tidak memuat aset debug, key debug, maupun label simulasi.
 * - Fail-closed hingga trust anchor & aset produksi resmi Platform Administrator disediakan.
 */
object PlatformCentralCatalogEnvironment {

    fun createAssetSource(
        @Suppress("UNUSED_PARAMETER") context: Context
    ): CentralCatalogAssetSource = object : CentralCatalogAssetSource {
        override val isAssetAvailableForBuild: Boolean = false
        override val isDebugCatalogSimulation: Boolean = false

        override fun readMetadata(): DomainResult<CentralCatalogMetadata> =
            DomainResult.Failure(
                code = ErrorCode.LICENSE_TRUST_UNAVAILABLE,
                safeMessage = "Aset katalog pusat resmi untuk build ini belum tersedia.",
                retryable = false
            )

        override fun readCiphertextBytes(): DomainResult<ByteArray> =
            DomainResult.Failure(
                code = ErrorCode.LICENSE_TRUST_UNAVAILABLE,
                safeMessage = "Aset katalog pusat resmi untuk build ini belum tersedia.",
                retryable = false
            )
    }
}
