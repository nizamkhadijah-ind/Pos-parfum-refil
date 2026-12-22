package com.sumberbarokah.posparfumrefill.platform.centralcatalog

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.domain.centralcatalog.CentralCatalogKeyMaterial
import com.sumberbarokah.posparfumrefill.domain.model.TenantId
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.platform.security.LocalKeyProtector
import com.sumberbarokah.posparfumrefill.platform.security.ProtectedKeyMaterial
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CentralCatalogCryptoAndAssetTest {

    private fun resolveAppDir(): File {
        val candidates = listOf(File("."), File("app"))
        return candidates.firstOrNull { File(it, "src/debug/assets").isDirectory }
            ?: error("Cannot locate app/src/debug/assets from ${File(".").absolutePath}")
    }

    private fun testKeyProtector(): LocalKeyProtector = object : LocalKeyProtector {
        private val key: SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        override fun protect(plaintextSecret: ByteArray): DomainResult<ProtectedKeyMaterial> {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            return DomainResult.Success(ProtectedKeyMaterial(cipher.iv, cipher.doFinal(plaintextSecret)))
        }
        override fun unprotect(protectedMaterial: ProtectedKeyMaterial): DomainResult<ByteArray> {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, protectedMaterial.iv))
            return DomainResult.Success(cipher.doFinal(protectedMaterial.ciphertext))
        }
    }

    @Test
    fun debugEncryptedAsset_decrypts3000RecordsWith11Columns_andRejectsTamperOrWrongKey() {
        val appDir = resolveAppDir()
        val encBytes = File(appDir, "src/debug/assets/${DebugCentralCatalogKeyMaterial.ASSET_PATH}").readBytes()
        val metaJson = File(appDir, "src/debug/assets/${DebugCentralCatalogKeyMaterial.META_PATH}").readText()

        val metaResult = CentralCatalogAssetCrypto.parseMetadataJson(metaJson)
        assertTrue(metaResult is DomainResult.Success)
        val meta = (metaResult as DomainResult.Success).data
        assertEquals(3000, meta.recordCount)
        assertEquals(11, meta.columnCount)

        val crypto = CentralCatalogAssetCrypto()
        val validKeyBytes = Base64.getDecoder().decode(DebugCentralCatalogKeyMaterial.DEBUG_ONLY_CONTENT_KEY_B64)
        val validKey = CentralCatalogKeyMaterial(
            tenantId = TenantId("tenant-1"),
            catalogVersion = meta.catalogVersion,
            assetSha256 = meta.ciphertextSha256,
            keyBytes = validKeyBytes.copyOf()
        )

        val decrypted = crypto.decryptAndParse(encBytes, meta, validKey)
        assertTrue("Expected decryption success: $decrypted", decrypted is DomainResult.Success)
        val items = (decrypted as DomainResult.Success).data
        assertEquals(3000, items.size)
        assertEquals(3000, items.map { it.id }.toSet().size)
        assertTrue(items.all { it.brand.isNotBlank() && it.name.isNotBlank() && it.centralCatalogCode.startsWith("PMTX") })

        // Tampered ciphertext rejected
        val tampered = encBytes.copyOf().also { it[it.size / 2] = (it[it.size / 2].toInt() xor 0xFF).toByte() }
        val tamperRes = crypto.decryptAndParse(tampered, meta, validKey)
        assertTrue(tamperRes is DomainResult.Failure)
        assertEquals(ErrorCode.CATALOG_ASSET_CORRUPT, (tamperRes as DomainResult.Failure).code)

        // Wrong key rejected
        val wrongKeyBytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val wrongKey = validKey.copy(keyBytes = wrongKeyBytes)
        val wrongKeyRes = crypto.decryptAndParse(encBytes, meta, wrongKey)
        assertTrue(wrongKeyRes is DomainResult.Failure)
        assertEquals(ErrorCode.CATALOG_ASSET_CORRUPT, (wrongKeyRes as DomainResult.Failure).code)

        // Version mismatch rejected
        val wrongVerKey = validKey.copy(catalogVersion = "9.9.9-wrong", keyBytes = validKeyBytes.copyOf())
        val wrongVerRes = crypto.decryptAndParse(encBytes, meta, wrongVerKey)
        assertTrue(wrongVerRes is DomainResult.Failure)
        assertEquals(ErrorCode.CATALOG_ASSET_CORRUPT, (wrongVerRes as DomainResult.Failure).code)

        // Checksum mismatch rejected
        val wrongShaKey = validKey.copy(assetSha256 = "0".repeat(64), keyBytes = validKeyBytes.copyOf())
        val wrongShaRes = crypto.decryptAndParse(encBytes, meta, wrongShaKey)
        assertTrue(wrongShaRes is DomainResult.Failure)
        assertEquals(ErrorCode.CATALOG_ASSET_CORRUPT, (wrongShaRes as DomainResult.Failure).code)
    }

    @Test
    fun keystoreCentralCatalogKeyStore_wrapsKeyMaterialWithoutPlaintextExposureOnDisk() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val file = File(context.noBackupFilesDir, "test_t15_keys.enc.json").apply { delete() }
        val store = KeystoreCentralCatalogKeyStore(
            context = context,
            protector = testKeyProtector(),
            storageFile = file
        )

        val rawKey = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val rawKeyB64 = Base64.getEncoder().encodeToString(rawKey)
        val material = CentralCatalogKeyMaterial(
            tenantId = TenantId("tenant-A"),
            catalogVersion = "2026.12.22-dev.1",
            assetSha256 = "a".repeat(64),
            keyBytes = rawKey.copyOf()
        )
        assertTrue(store.saveKey(material) is DomainResult.Success)
        assertTrue(file.exists())
        // Disk file MUST NOT contain raw Base64 key bytes
        assertFalse(file.readText().contains(rawKeyB64))
        // toString MUST redact key bytes
        assertFalse(material.toString().contains(rawKeyB64))

        val loaded = store.loadKey(TenantId("tenant-A"))
        assertTrue(loaded is DomainResult.Success)
        val loadedMaterial = (loaded as DomainResult.Success).data
        assertNotNull(loadedMaterial)
        assertTrue(rawKey.contentEquals(loadedMaterial!!.keyBytes))
        assertEquals(null, (store.loadKey(TenantId("tenant-B")) as DomainResult.Success).data)

        store.clearKey(TenantId("tenant-A"))
        assertEquals(null, (store.loadKey(TenantId("tenant-A")) as DomainResult.Success).data)
        file.delete()
    }

    @Test
    fun mainAndReleaseSourceSets_doNotContainDebugCatalogAssetOrKey() {
        val appDir = resolveAppDir()
        listOf(File(appDir, "src/main"), File(appDir, "src/release")).forEach { root ->
            if (!root.exists()) return@forEach
            root.walkTopDown().filter { it.isFile }.forEach { file ->
                assertFalse(
                    "Debug catalog asset leaked into ${file.path}",
                    file.name.contains("central_catalog_debug")
                )
                assertFalse(
                    "Debug key material leaked into ${file.path}",
                    file.name.contains("DebugCentralCatalogKeyMaterial")
                )
                val text = file.readText()
                assertFalse(
                    "DEBUG_ONLY_CONTENT_KEY_B64 leaked into ${file.path}",
                    text.contains("DEBUG_ONLY_CONTENT_KEY_B64")
                )
            }
        }
    }
}
