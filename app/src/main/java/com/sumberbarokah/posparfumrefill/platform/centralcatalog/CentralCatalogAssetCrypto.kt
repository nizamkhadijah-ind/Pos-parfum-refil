package com.sumberbarokah.posparfumrefill.platform.centralcatalog

import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogDecryptor
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogItem
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogKeyMaterial
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogMetadata
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import org.json.JSONException
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Dekriptor AES-256-GCM murni untuk aset katalog pusat tertanam T15.
 *
 * Jaminan keamanan:
 * - Tidak memuat key produksi maupun key debug hardcoded.
 * - Memverifikasi SHA-256 ciphertext, AAD, IV 12-byte, tag GCM 128-bit,
 *   SHA-256 plaintext, versi katalog, dan jumlah record/kolom.
 * - Tidak menulis plaintext ke disk atau mencetak isi parfum/key ke log.
 */
class CentralCatalogAssetCrypto : CentralCatalogDecryptor {

    override fun decryptAndParse(
        ciphertextBytes: ByteArray,
        metadata: CentralCatalogMetadata,
        keyMaterial: CentralCatalogKeyMaterial
    ): DomainResult<List<CentralCatalogItem>> {
        if (ciphertextBytes.isEmpty()) {
            return corrupt("Data aset katalog terenkripsi kosong.")
        }
        if (metadata.columnCount != EXPECTED_COLUMN_COUNT || metadata.recordCount <= 0) {
            return corrupt("Metadata struktur aset katalog tidak valid.")
        }
        if (keyMaterial.keyBytes.size != KEY_LENGTH_BYTES) {
            return corrupt("Panjang kunci dekripsi katalog tidak valid.")
        }
        if (keyMaterial.catalogVersion != metadata.catalogVersion) {
            return corrupt("Versi kunci katalog tidak sesuai dengan versi aset yang tertanam.")
        }
        val actualCipherSha = sha256Hex(ciphertextBytes)
        if (!actualCipherSha.equals(metadata.ciphertextSha256, ignoreCase = true)) {
            return corrupt("Checksum aset katalog terenkripsi tidak cocok (indikasi modifikasi).")
        }
        if (!actualCipherSha.equals(keyMaterial.assetSha256, ignoreCase = true)) {
            return corrupt("Checksum kunci tidak sesuai dengan aset katalog yang tertanam.")
        }

        val ivBytes = try {
            Base64.getDecoder().decode(metadata.ivBase64)
        } catch (_: IllegalArgumentException) {
            return corrupt("Parameter IV aset katalog rusak.")
        }
        if (ivBytes.size != IV_LENGTH_BYTES) {
            return corrupt("Panjang IV aset katalog tidak sesuai.")
        }

        val aadBytes = metadata.aadUtf8.toByteArray(StandardCharsets.UTF_8)
        val plaintextBytes: ByteArray = try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(keyMaterial.keyBytes, ALGORITHM_AES),
                GCMParameterSpec(GCM_TAG_BITS, ivBytes)
            )
            cipher.updateAAD(aadBytes)
            cipher.doFinal(ciphertextBytes)
        } catch (_: GeneralSecurityException) {
            return corrupt("Autentikasi AES-256-GCM gagal. Aset katalog tidak dapat dibuka.")
        }

        return try {
            val actualPlainSha = sha256Hex(plaintextBytes)
            if (!actualPlainSha.equals(metadata.plaintextSha256, ignoreCase = true)) {
                return corrupt("Checksum integritas data katalog setelah dekripsi tidak cocok.")
            }

            val root = JSONObject(String(plaintextBytes, StandardCharsets.UTF_8))
            val payloadVersion = root.optString("catalog_version", "")
            val payloadCount = root.optInt("record_count", -1)
            val payloadCols = root.optInt("column_count", -1)
            if (payloadVersion != metadata.catalogVersion ||
                payloadCount != metadata.recordCount ||
                payloadCols != EXPECTED_COLUMN_COUNT
            ) {
                return corrupt("Struktur header isi katalog tidak sesuai metadata.")
            }

            val array = root.getJSONArray("items")
            if (array.length() != metadata.recordCount) {
                return corrupt("Jumlah record katalog tidak sesuai metadata.")
            }

            val items = ArrayList<CentralCatalogItem>(array.length())
            val seenUuids = HashSet<String>(array.length() * 2)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val itemUuid = obj.getString("uuid").trim()
                val code = obj.getString("code").trim()
                if (itemUuid.isEmpty() || !seenUuids.add(itemUuid)) {
                    return corrupt("Identitas UUID duplikat atau kosong terdeteksi pada aset katalog.")
                }
                items += CentralCatalogItem(
                    id = itemUuid,
                    centralCatalogCode = code,
                    brand = obj.optString("brand", ""),
                    name = obj.optString("name", ""),
                    gender = obj.optString("gender", ""),
                    fragranceFamily = obj.optString("family", ""),
                    topNotes = obj.optString("top", ""),
                    middleNotes = obj.optString("middle", ""),
                    baseNotes = obj.optString("base", ""),
                    overallNotes = obj.optString("overall", ""),
                    seasonRecommendation = obj.optString("season", ""),
                    timeOfDayRecommendation = obj.optString("time", ""),
                    catalogVersion = payloadVersion
                )
            }
            DomainResult.Success(items)
        } catch (_: JSONException) {
            corrupt("Format payload katalog terenkripsi rusak.")
        } finally {
            plaintextBytes.fill(0)
        }
    }

    private fun corrupt(message: String): DomainResult.Failure = DomainResult.Failure(
        code = ErrorCode.CATALOG_ASSET_CORRUPT,
        safeMessage = message,
        retryable = false
    )

    companion object {
        const val EXPECTED_COLUMN_COUNT = 11
        private const val ALGORITHM_AES = "AES"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_LENGTH_BYTES = 32
        private const val IV_LENGTH_BYTES = 12
        private const val GCM_TAG_BITS = 128

        fun parseMetadataJson(rawJson: String): DomainResult<CentralCatalogMetadata> {
            return try {
                val obj = JSONObject(rawJson)
                val meta = CentralCatalogMetadata(
                    schemaVersion = obj.getInt("schema_version"),
                    catalogVersion = obj.getString("catalog_version"),
                    environment = obj.getString("environment"),
                    recordCount = obj.getInt("record_count"),
                    columnCount = obj.getInt("column_count"),
                    ivBase64 = obj.getString("iv_b64"),
                    aadUtf8 = obj.getString("aad"),
                    plaintextSha256 = obj.getString("plaintext_sha256"),
                    ciphertextSha256 = obj.getString("ciphertext_sha256"),
                    ciphertextBytes = obj.getLong("ciphertext_bytes")
                )
                DomainResult.Success(meta)
            } catch (_: JSONException) {
                DomainResult.Failure(
                    code = ErrorCode.CATALOG_ASSET_CORRUPT,
                    safeMessage = "Metadata aset katalog tidak valid atau rusak.",
                    retryable = false
                )
            }
        }

        fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            val hex = StringBuilder(digest.size * 2)
            for (b in digest) {
                val v = b.toInt() and 0xFF
                hex.append(HEX[v ushr 4])
                hex.append(HEX[v and 0x0F])
            }
            return hex.toString()
        }

        private val HEX = charArrayOf(
            '0', '1', '2', '3', '4', '5', '6', '7', '8', '9',
            'a', 'b', 'c', 'd', 'e', 'f'
        )
    }
}
