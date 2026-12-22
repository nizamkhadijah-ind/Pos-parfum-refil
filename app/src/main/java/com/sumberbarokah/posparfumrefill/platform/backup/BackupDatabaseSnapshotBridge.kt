package com.sumberbarokah.posparfumrefill.platform.backup

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.migration.DatabaseMigrations
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import com.sumberbarokah.posparfumrefill.platform.security.database.DatabaseKeyManager
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File
import java.security.SecureRandom

/**
 * Jembatan snapshot & re-enkripsi database terisolasi.
 * - Produksi (`SqlCipherSnapshotBridge`): menggunakan `sqlcipher_export` dengan kunci sementara
 *   256-bit acak sehingga tidak pernah meninggalkan salinan database plaintext di disk.
 * - Pengujian JVM/Robolectric: dapat menyediakan implementasi SQLite uji di `src/test`.
 */
interface DatabaseSnapshotBridge {
    /**
     * Membuat salinan konsisten database aktif ke `targetFile` yang dienkripsi memakai
     * `ephemeralKeyBytes` (32 byte acak untuk backup terenkripsi).
     */
    fun exportConsistentSnapshot(
        activeDatabase: PosParfumDatabase,
        targetFile: File,
        ephemeralKeyBytes: ByteArray
    ): DomainResult<Unit>

    /**
     * Membuka berkas staging database secara terisolasi (bukan database aktif) untuk validasi
     * & opsional penonaktifan binding perangkat bila fingerprint berbeda.
     */
    fun openStagingDatabase(
        stagingFile: File,
        stagingKeyBytes: ByteArray
    ): DomainResult<SupportSQLiteDatabase>

    /**
     * Memigrasikan staging DB versi lama secara eksplisit dan non-destruktif sebelum validasi.
     */
    fun migrateStagingIfNeeded(
        stagingDb: SupportSQLiteDatabase,
        targetVersion: Int = DatabaseMigrations.CURRENT_SCHEMA_VERSION
    ): DomainResult<Int>

    /**
     * Menyiapkan berkas database akhir yang siap di-swap ke path aktif (di produksi di-re-encrypt
     * menggunakan kunci Android Keystore perangkat lokal dari `DatabaseKeyManager`).
     */
    fun prepareForActiveSwap(
        stagingFile: File,
        stagingKeyBytes: ByteArray,
        outputFile: File,
        localDeviceKeyBytes: ByteArray
    ): DomainResult<Unit>

    /**
     * Menghasilkan kunci sementara acak 256-bit untuk satu snapshot backup.
     */
    fun generateSnapshotKey(): ByteArray
}

class SqlCipherSnapshotBridge(
    private val context: Context,
    private val secureRandom: SecureRandom = SecureRandom()
) : DatabaseSnapshotBridge {

    override fun generateSnapshotKey(): ByteArray =
        ByteArray(DatabaseKeyManager.DATABASE_KEY_LENGTH_BYTES).also { secureRandom.nextBytes(it) }

    override fun exportConsistentSnapshot(
        activeDatabase: PosParfumDatabase,
        targetFile: File,
        ephemeralKeyBytes: ByteArray
    ): DomainResult<Unit> {
        if (ephemeralKeyBytes.size != DatabaseKeyManager.DATABASE_KEY_LENGTH_BYTES) {
            return DomainResult.Failure(
                code = ErrorCode.BACKUP_INVALID,
                safeMessage = "Panjang kunci snapshot sementara tidak valid.",
                retryable = false
            )
        }
        return try {
            targetFile.parentFile?.mkdirs()
            if (targetFile.exists()) SecureFileWiper.wipeAndDelete(targetFile)

            val db = activeDatabase.openHelper.writableDatabase
            // Checkpoint WAL safely without blocking concurrent readers unnecessarily
            db.query("PRAGMA wal_checkpoint(PASSIVE)").use { cursor ->
                if (cursor.moveToFirst()) {
                    // read result to finish statement
                }
            }

            val hexKey = bytesToHex(ephemeralKeyBytes)
            val escapedPath = escapeSqlLiteral(targetFile.canonicalPath)
            db.execSQL("ATTACH DATABASE '$escapedPath' AS backup_snap KEY \"x'$hexKey'\"")
            try {
                db.query("SELECT sqlcipher_export('backup_snap')").use { cursor ->
                    while (cursor.moveToNext()) {
                        // consume export result
                    }
                }
                val userVersion = db.version
                db.execSQL("PRAGMA backup_snap.user_version = $userVersion")
            } finally {
                try {
                    db.execSQL("DETACH DATABASE backup_snap")
                } catch (_: Throwable) {
                }
            }

            if (!targetFile.exists() || targetFile.length() <= 0L) {
                SecureFileWiper.wipeAndDelete(targetFile)
                return DomainResult.Failure(
                    code = ErrorCode.BACKUP_INVALID,
                    safeMessage = "Snapshot database tidak berhasil dibuat.",
                    retryable = true
                )
            }
            DomainResult.Success(Unit)
        } catch (ex: SQLiteException) {
            SecureFileWiper.wipeAndDelete(targetFile)
            if (BackupIoErrors.isStorageFull(ex)) {
                DomainResult.Failure(
                    code = ErrorCode.STORAGE_FULL,
                    safeMessage = "Ruang penyimpanan penuh saat membuat snapshot database.",
                    retryable = true
                )
            } else {
                DomainResult.Failure(
                    code = ErrorCode.BACKUP_INVALID,
                    safeMessage = "Gagal membuat snapshot terenkripsi database aktif.",
                    retryable = true
                )
            }
        } catch (ex: Exception) {
            SecureFileWiper.wipeAndDelete(targetFile)
            if (BackupIoErrors.isStorageFull(ex)) {
                DomainResult.Failure(
                    code = ErrorCode.STORAGE_FULL,
                    safeMessage = "Ruang penyimpanan penuh saat membuat snapshot database.",
                    retryable = true
                )
            } else {
                DomainResult.Failure(
                    code = ErrorCode.BACKUP_INVALID,
                    safeMessage = "Gagal membuat snapshot database. Database aktif tetap aman.",
                    retryable = true
                )
            }
        }
    }

    override fun openStagingDatabase(
        stagingFile: File,
        stagingKeyBytes: ByteArray
    ): DomainResult<SupportSQLiteDatabase> {
        return try {
            val keyCopy = stagingKeyBytes.copyOf()
            val factory: SupportSQLiteOpenHelper.Factory = SupportOpenHelperFactory(keyCopy)
            val currentVersion = readRawUserVersion(stagingFile, stagingKeyBytes)
            val helper = factory.create(
                SupportSQLiteOpenHelper.Configuration.builder(context.applicationContext)
                    .name(stagingFile.canonicalPath)
                    .callback(object : SupportSQLiteOpenHelper.Callback(currentVersion) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            // Never create empty DB during staging restore
                            throw IllegalStateException("STAGING_DB_MISSING")
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                            // Handled explicitly in migrateStagingIfNeeded
                        }

                        override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                            throw IllegalStateException("STAGING_SCHEMA_NEWER_THAN_APP")
                        }

                        override fun onOpen(db: SupportSQLiteDatabase) {
                            db.execSQL("PRAGMA foreign_keys = ON")
                        }
                    })
                    .build()
            )
            DomainResult.Success(helper.writableDatabase)
        } catch (_: Exception) {
            DomainResult.Failure(
                code = ErrorCode.RESTORE_VALIDATION_FAILED,
                safeMessage = "Database pada backup tidak dapat dibuka untuk validasi staging.",
                retryable = false
            )
        }
    }

    override fun migrateStagingIfNeeded(
        stagingDb: SupportSQLiteDatabase,
        targetVersion: Int
    ): DomainResult<Int> {
        return runExplicitStagingMigrations(stagingDb, targetVersion)
    }

    override fun prepareForActiveSwap(
        stagingFile: File,
        stagingKeyBytes: ByteArray,
        outputFile: File,
        localDeviceKeyBytes: ByteArray
    ): DomainResult<Unit> {
        var stagingDb: SupportSQLiteDatabase? = null
        return try {
            val openRes = openStagingDatabase(stagingFile, stagingKeyBytes)
            if (openRes is DomainResult.Failure) return openRes
            stagingDb = (openRes as DomainResult.Success).data

            outputFile.parentFile?.mkdirs()
            if (outputFile.exists()) SecureFileWiper.wipeAndDelete(outputFile)

            val localHex = bytesToHex(localDeviceKeyBytes)
            val escapedOut = escapeSqlLiteral(outputFile.canonicalPath)
            stagingDb.execSQL("ATTACH DATABASE '$escapedOut' AS swap_target KEY \"x'$localHex'\"")
            try {
                stagingDb.query("SELECT sqlcipher_export('swap_target')").use { cursor ->
                    while (cursor.moveToNext()) {
                        // consume export result
                    }
                }
                val v = stagingDb.version
                stagingDb.execSQL("PRAGMA swap_target.user_version = $v")
            } finally {
                try {
                    stagingDb.execSQL("DETACH DATABASE swap_target")
                } catch (_: Throwable) {
                }
            }
            DomainResult.Success(Unit)
        } catch (ex: Exception) {
            SecureFileWiper.wipeAndDelete(outputFile)
            if (BackupIoErrors.isStorageFull(ex)) {
                DomainResult.Failure(
                    code = ErrorCode.STORAGE_FULL,
                    safeMessage = "Ruang penyimpanan penuh saat menyiapkan database hasil pemulihan.",
                    retryable = true
                )
            } else {
                DomainResult.Failure(
                    code = ErrorCode.RESTORE_VALIDATION_FAILED,
                    safeMessage = "Gagal mengenkripsi ulang database staging ke kunci perangkat lokal.",
                    retryable = false
                )
            }
        } finally {
            try {
                stagingDb?.close()
            } catch (_: Throwable) {
            }
        }
    }

    private fun readRawUserVersion(stagingFile: File, stagingKeyBytes: ByteArray): Int {
        // Fallback opening via direct SupportOpenHelperFactory version 1 to inspect PRAGMA user_version
        val keyCopy = stagingKeyBytes.copyOf()
        val factory = SupportOpenHelperFactory(keyCopy)
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context.applicationContext)
                .name(stagingFile.canonicalPath)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        throw IllegalStateException("STAGING_DB_MISSING")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        return helper.use { h ->
            h.readableDatabase.query("PRAGMA user_version").use { cursor ->
                if (cursor.moveToFirst()) maxOf(1, cursor.getInt(0)) else 1
            }
        }
    }

    companion object {
        fun runExplicitStagingMigrations(
            stagingDb: SupportSQLiteDatabase,
            targetVersion: Int = DatabaseMigrations.CURRENT_SCHEMA_VERSION
        ): DomainResult<Int> {
            val currentVersion = stagingDb.version
            if (currentVersion > targetVersion) {
                return DomainResult.Failure(
                    code = ErrorCode.RESTORE_VALIDATION_FAILED,
                    safeMessage = "Versi skema backup (v$currentVersion) lebih baru dari aplikasi ini (v$targetVersion). Perbarui aplikasi terlebih dahulu.",
                    retryable = false
                )
            }
            if (currentVersion == targetVersion) {
                return DomainResult.Success(currentVersion)
            }

            var cursorVersion = currentVersion
            val byStart = DatabaseMigrations.ALL_MIGRATIONS.associateBy { it.startVersion }
            stagingDb.beginTransaction()
            return try {
                while (cursorVersion < targetVersion) {
                    val migration = byStart[cursorVersion]
                        ?: return DomainResult.Failure(
                            code = ErrorCode.MIGRATION_FAILED,
                            safeMessage = "Jalur migrasi dari skema v$cursorVersion ke v$targetVersion tidak tersedia.",
                            retryable = false
                        )
                    migration.migrate(stagingDb)
                    cursorVersion = migration.endVersion
                }
                stagingDb.version = cursorVersion
                stagingDb.setTransactionSuccessful()
                DomainResult.Success(cursorVersion)
            } catch (_: Exception) {
                DomainResult.Failure(
                    code = ErrorCode.MIGRATION_FAILED,
                    safeMessage = "Migrasi staging database dari v$currentVersion ke v$targetVersion gagal. Database aktif tidak diubah.",
                    retryable = false
                )
            } finally {
                stagingDb.endTransaction()
            }
        }

        private fun escapeSqlLiteral(value: String): String = value.replace("'", "''")

        private fun bytesToHex(bytes: ByteArray): String {
            val hex = StringBuilder(bytes.size * 2)
            for (b in bytes) {
                val v = b.toInt() and 0xFF
                hex.append(HEX_CHARS[v ushr 4])
                hex.append(HEX_CHARS[v and 0x0F])
            }
            return hex.toString()
        }

        private val HEX_CHARS = charArrayOf(
            '0', '1', '2', '3', '4', '5', '6', '7', '8', '9',
            'a', 'b', 'c', 'd', 'e', 'f'
        )
    }
}
