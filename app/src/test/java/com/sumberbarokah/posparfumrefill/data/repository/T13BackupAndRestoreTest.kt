package com.sumberbarokah.posparfumrefill.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.sumberbarokah.posparfumrefill.domain.backup.BackupTrigger
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.platform.backup.BackupArchiveCrypto
import com.sumberbarokah.posparfumrefill.platform.backup.LocalBackupGenerationStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.SecureRandom

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class T13BackupAndRestoreTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.noBackupFilesDir, "backups").deleteRecursively()
        File(context.noBackupFilesDir, "backup_security").deleteRecursively()
    }

    @After
    fun tearDown() {
        File(context.noBackupFilesDir, "backups").deleteRecursively()
        File(context.noBackupFilesDir, "backup_security").deleteRecursively()
    }

    @Test
    fun testCryptoRoundTripAndTamper() {
        val crypto = BackupArchiveCrypto()
        val setupRes = crypto.generateRecoveryKeySetup("rk-test-1")
        assertTrue(setupRes is DomainResult.Success)
        val setup = (setupRes as DomainResult.Success).data
        val displayChars = setup.oneTimeDisplayKey
        val displayKeyStr = String(displayChars)

        val envelope = setup.envelope
        val dummyPayload = "SQLITE FORMAT 3 DUMMY DATA".toByteArray()
        val dek = ByteArray(32).also { SecureRandom().nextBytes(it) }

        val archiveRes = crypto.encryptArchive(
            envelope = envelope,
            backupId = "backup-001",
            tenantId = "tenant-1",
            deviceFingerprintHash = "fp-hash",
            appVersion = "1.0.0",
            schemaVersion = 6,
            createdAtEpochMillis = 1_768_000_000_000L,
            trigger = BackupTrigger.MANUAL,
            changeWatermark = "wm-1",
            fileName = "backup-001.posbak",
            ephemeralDbKey = dek,
            databaseBytes = dummyPayload
        )
        assertTrue(archiveRes is DomainResult.Success)
        val (metaCreated, archiveBytes) = (archiveRes as DomainResult.Success).data

        val metaRes = crypto.readMetadataOnly(archiveBytes)
        assertTrue(metaRes is DomainResult.Success)
        val meta = (metaRes as DomainResult.Success).data
        assertEquals("backup-001", meta.backupId)
        assertEquals("tenant-1", meta.tenantId)

        val decryptRes = crypto.decryptAndVerifyArchive(archiveBytes, displayKeyStr.toCharArray())
        assertTrue(decryptRes is DomainResult.Success)
        val payload = (decryptRes as DomainResult.Success).data
        assertEquals("backup-001", payload.metadata.backupId)
        assertTrue(dummyPayload.contentEquals(payload.databaseBytes))
        payload.wipe()

        val wrongRes = crypto.decryptAndVerifyArchive(archiveBytes, "WRONG-KEY-0000-0000".toCharArray())
        assertTrue(wrongRes is DomainResult.Failure)
        assertEquals(ErrorCode.BACKUP_INVALID, (wrongRes as DomainResult.Failure).code)

        val tampered = archiveBytes.copyOf()
        tampered[tampered.size - 10] = (tampered[tampered.size - 10].toInt() xor 0xFF).toByte()
        val tamperRes = crypto.decryptAndVerifyArchive(tampered, displayKeyStr.toCharArray())
        assertTrue(tamperRes is DomainResult.Failure)
    }

    @Test
    fun testLocalBackupGenerationStoreRotation() {
        val crypto = BackupArchiveCrypto()
        val store = LocalBackupGenerationStore(
            backupDir = File(context.noBackupFilesDir, "backups_rot"),
            stagingDir = File(context.noBackupFilesDir, "staging_rot"),
            crypto = crypto,
            maxGenerations = 3
        )
        store.backupDir.deleteRecursively()
        store.backupDir.mkdirs()

        val setup = (crypto.generateRecoveryKeySetup("rk-rot") as DomainResult.Success).data
        val envelope = setup.envelope
        val dek = ByteArray(32).also { SecureRandom().nextBytes(it) }

        for (i in 1..4) {
            val encryptRes = crypto.encryptArchive(
                envelope = envelope,
                backupId = "b-$i",
                tenantId = "tenant-1",
                deviceFingerprintHash = "fp",
                appVersion = "1.0.0",
                schemaVersion = 6,
                createdAtEpochMillis = 1_768_000_000_000L + i * 1000L,
                trigger = BackupTrigger.MANUAL,
                changeWatermark = "wm-$i",
                fileName = "b-$i.posbak",
                ephemeralDbKey = dek,
                databaseBytes = "DB-CONTENT-$i".toByteArray()
            )
            assertTrue(encryptRes is DomainResult.Success)
            val (meta, archive) = (encryptRes as DomainResult.Success).data

            val writeRes = store.writeVerifiedGeneration(meta, archive)
            assertTrue(writeRes is DomainResult.Success)
        }

        val list = store.listValidGenerations()
        assertEquals(3, list.size)
        assertFalse(list.any { it.backupId == "b-1" })
        assertTrue(list.any { it.backupId == "b-4" })
    }
}
