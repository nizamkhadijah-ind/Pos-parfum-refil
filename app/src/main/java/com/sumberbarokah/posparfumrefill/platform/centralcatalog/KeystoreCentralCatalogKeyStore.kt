package com.sumberbarokah.posparfumrefill.platform.centralcatalog

import android.content.Context
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogKeyMaterial
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogKeyStore
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.platform.security.AndroidKeystoreKeyProtector
import com.sumberbarokah.posparfumrefill.platform.security.LocalKeyProtector
import com.sumberbarokah.posparfumrefill.platform.security.ProtectedKeyMaterial
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.Base64

/**
 * Penyimpanan material kunci dekripsi katalog pusat per tenant di `noBackupFilesDir`,
 * seluruh byte kunci dibungkus menggunakan Android Keystore (AES-256-GCM non-exportable).
 */
class KeystoreCentralCatalogKeyStore(
    context: Context,
    private val protector: LocalKeyProtector = AndroidKeystoreKeyProtector(keyAlias = KEYSTORE_ALIAS),
    private val storageFile: File = File(context.noBackupFilesDir, KEY_STORE_FILENAME)
) : CentralCatalogKeyStore {

    private val lock = Any()

    override fun saveKey(material: CentralCatalogKeyMaterial): DomainResult<Unit> = synchronized(lock) {
        if (material.keyBytes.size != 32 || material.catalogVersion.isBlank() || material.assetSha256.isBlank()) {
            return DomainResult.Failure(
                code = ErrorCode.VALIDATION_ERROR,
                safeMessage = "Material kunci katalog pusat tidak lengkap.",
                retryable = false
            )
        }
        val wrapped = protector.protect(material.keyBytes)
        if (wrapped is DomainResult.Failure) return wrapped
        val protected = (wrapped as DomainResult.Success).data

        return try {
            val root = readRootLocked()
            val entry = JSONObject()
                .put("catalog_version", material.catalogVersion)
                .put("asset_sha256", material.assetSha256)
                .put("iv_b64", Base64.getEncoder().encodeToString(protected.iv))
                .put("ct_b64", Base64.getEncoder().encodeToString(protected.ciphertext))
            root.put(material.tenantId.value, entry)
            writeRootLocked(root)
            DomainResult.Success(Unit)
        } catch (_: IOException) {
            DomainResult.Failure(
                code = ErrorCode.STORAGE_FULL,
                safeMessage = "Gagal menyimpan perlindungan kunci katalog lokal.",
                retryable = true
            )
        } catch (_: JSONException) {
            DomainResult.Failure(
                code = ErrorCode.CATALOG_ASSET_CORRUPT,
                safeMessage = "Gagal memperbarui penyimpanan kunci katalog lokal.",
                retryable = false
            )
        }
    }

    override fun loadKey(tenantId: TenantId): DomainResult<CentralCatalogKeyMaterial?> = synchronized(lock) {
        val root = try {
            readRootLocked()
        } catch (_: IOException) {
            return DomainResult.Failure(
                code = ErrorCode.CATALOG_ASSET_CORRUPT,
                safeMessage = "Gagal membaca penyimpanan kunci katalog lokal.",
                retryable = false
            )
        } catch (_: JSONException) {
            return DomainResult.Failure(
                code = ErrorCode.CATALOG_ASSET_CORRUPT,
                safeMessage = "Data penyimpanan kunci katalog lokal rusak.",
                retryable = false
            )
        }

        val entry = root.optJSONObject(tenantId.value) ?: return DomainResult.Success(null)
        return try {
            val catalogVersion = entry.getString("catalog_version")
            val assetSha256 = entry.getString("asset_sha256")
            val iv = Base64.getDecoder().decode(entry.getString("iv_b64"))
            val ct = Base64.getDecoder().decode(entry.getString("ct_b64"))
            when (val unwrapped = protector.unprotect(ProtectedKeyMaterial(iv = iv, ciphertext = ct))) {
                is DomainResult.Failure -> DomainResult.Failure(
                    code = ErrorCode.CATALOG_ASSET_CORRUPT,
                    safeMessage = "Gagal membuka kunci katalog dari Android Keystore.",
                    retryable = false
                )
                is DomainResult.Success -> DomainResult.Success(
                    CentralCatalogKeyMaterial(
                        tenantId = tenantId,
                        catalogVersion = catalogVersion,
                        assetSha256 = assetSha256,
                        keyBytes = unwrapped.data
                    )
                )
            }
        } catch (_: Exception) {
            DomainResult.Failure(
                code = ErrorCode.CATALOG_ASSET_CORRUPT,
                safeMessage = "Struktur kunci katalog terproteksi rusak.",
                retryable = false
            )
        }
    }

    override fun clearKey(tenantId: TenantId?) = synchronized(lock) {
        try {
            if (tenantId == null) {
                storageFile.delete()
                return
            }
            val root = readRootLocked()
            if (root.has(tenantId.value)) {
                root.remove(tenantId.value)
                writeRootLocked(root)
            }
        } catch (_: Exception) {
            // Best-effort purge
        }
    }

    private fun readRootLocked(): JSONObject {
        if (!storageFile.exists()) return JSONObject()
        val text = storageFile.readText(Charsets.UTF_8)
        if (text.isBlank()) return JSONObject()
        return JSONObject(text)
    }

    private fun writeRootLocked(root: JSONObject) {
        storageFile.parentFile?.mkdirs()
        val tmp = File(storageFile.parentFile, "${storageFile.name}.tmp")
        tmp.writeText(root.toString(), Charsets.UTF_8)
        if (!tmp.renameTo(storageFile)) {
            storageFile.writeText(root.toString(), Charsets.UTF_8)
            tmp.delete()
        }
    }

    companion object {
        const val KEYSTORE_ALIAS = "pos_parfum_central_catalog_key_wrapper"
        const val KEY_STORE_FILENAME = "central_catalog_keys.enc.json"
    }
}
