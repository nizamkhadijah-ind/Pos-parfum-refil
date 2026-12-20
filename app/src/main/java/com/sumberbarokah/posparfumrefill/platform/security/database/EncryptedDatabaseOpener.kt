package com.sumberbarokah.posparfumrefill.platform.security.database

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteOpenHelper
import com.sumberbarokah.posparfumrefill.data.local.database.PosParfumDatabase
import com.sumberbarokah.posparfumrefill.data.local.migration.DatabaseMigrations
import com.sumberbarokah.posparfumrefill.domain.result.DomainResult
import com.sumberbarokah.posparfumrefill.domain.result.ErrorCode
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File

/**
 * Loader library native SQLCipher yang dapat diganti untuk lingkungan pengujian JVM.
 */
fun interface SqlCipherLibraryLoader {
    fun load(): DomainResult<Unit>
}

class DefaultSqlCipherLibraryLoader : SqlCipherLibraryLoader {
    @Volatile
    private var loaded = false

    override fun load(): DomainResult<Unit> {
        if (loaded) return DomainResult.Success(Unit)
        return try {
            synchronized(this) {
                if (!loaded) {
                    System.loadLibrary("sqlcipher")
                    loaded = true
                }
            }
            DomainResult.Success(Unit)
        } catch (_: UnsatisfiedLinkError) {
            DomainResult.Failure(
                code = ErrorCode.UNKNOWN_ERROR,
                safeMessage = "Komponen enkripsi database tidak tersedia pada perangkat.",
                retryable = false
            )
        } catch (_: SecurityException) {
            DomainResult.Failure(
                code = ErrorCode.UNKNOWN_ERROR,
                safeMessage = "Akses ke komponen enkripsi database ditolak.",
                retryable = false
            )
        }
    }
}

/**
 * Konfigurasi non-rahasia hasil pembukaan database terenkripsi.
 */
data class DatabaseSecurityDescriptor(
    val databaseName: String,
    val schemaVersion: Int,
    val keystoreAlias: String,
    val cipherDescription: String
)

/**
 * Pembuka database Room terenkripsi dengan SQLCipher + kunci dari Android Keystore.
 *
 * Aturan keamanan keras:
 * - Tidak pernah menggunakan fallbackToDestructiveMigration().
 * - Selalu mengaktifkan foreign keys (PRAGMA foreign_keys = ON).
 * - Memaksa pembukaan & verifikasi app_metadata segera agar error Keystore/kunci/migrasi
 *   terdeteksi sebagai DomainResult.Failure terkontrol.
 * - Tidak pernah menghapus, memotong, atau mengganti file database lama saat terjadi kegagalan.
 */
class EncryptedDatabaseOpener(
    private val context: Context,
    private val keyManager: DatabaseKeyManager = DatabaseKeyManager(
        keyStore = NoBackupFileDatabaseKeyStore(context)
    ),
    private val databaseName: String = PosParfumDatabase.DATABASE_NAME,
    private val libraryLoader: SqlCipherLibraryLoader = DefaultSqlCipherLibraryLoader(),
    private val migrations: Array<Migration> = DatabaseMigrations.ALL_MIGRATIONS,
    private val openHelperFactoryProvider: (ByteArray) -> SupportSQLiteOpenHelper.Factory = { key ->
        // SupportOpenHelperFactory clears the provided byte array automatically after opening.
        SupportOpenHelperFactory(key)
    }
) {

    fun open(): DomainResult<PosParfumDatabase> {
        val dbFile: File = context.getDatabasePath(databaseName)
        val databaseExists = dbFile.exists() && dbFile.length() > 0L

        val loadResult = libraryLoader.load()
        if (loadResult is DomainResult.Failure) {
            return loadResult
        }

        val keyResult = keyManager.resolveDatabaseKey(databaseExists = databaseExists)
        if (keyResult is DomainResult.Failure) {
            return keyResult
        }
        val keyBytes = (keyResult as DomainResult.Success).data

        var database: PosParfumDatabase? = null
        return try {
            val factory = openHelperFactoryProvider(keyBytes)
            database = Room.databaseBuilder(
                context.applicationContext,
                PosParfumDatabase::class.java,
                databaseName
            )
                .openHelperFactory(factory)
                .addMigrations(*migrations)
                .addCallback(PosParfumDatabase.createIntegrityCallback())
                .build()

            // Force open immediately so Keystore/wrong-key/corruption/migration errors surface safely.
            val writable = database.openHelper.writableDatabase
            writable.query("SELECT `value` FROM app_metadata WHERE `key` = '${DatabaseMigrations.METADATA_KEY_SCHEMA_VERSION}' LIMIT 1").use { cursor ->
                if (!cursor.moveToFirst()) {
                    throw IllegalStateException("app_metadata schema_version missing")
                }
            }
            DomainResult.Success(database)
        } catch (ex: IllegalStateException) {
            safeClose(database)
            wipeKeyIfNeeded(keyBytes)
            val isMigrationError = ex.message?.contains("migration", ignoreCase = true) == true ||
                ex.message?.contains("cannot verify the data integrity", ignoreCase = true) == true ||
                ex.message?.contains("schema_version", ignoreCase = true) == true
            if (isMigrationError) {
                DomainResult.Failure(
                    code = ErrorCode.MIGRATION_FAILED,
                    safeMessage = "Migrasi database gagal. Database lama dipertahankan tanpa perubahan.",
                    retryable = false
                )
            } else {
                DomainResult.Failure(
                    code = ErrorCode.DATABASE_WRITE_FAILED,
                    safeMessage = "Gagal membuka database terenkripsi. Database lama dipertahankan.",
                    retryable = false
                )
            }
        } catch (_: SQLiteException) {
            safeClose(database)
            wipeKeyIfNeeded(keyBytes)
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Database terenkripsi tidak dapat dibuka atau kunci tidak sesuai. Database lama dipertahankan.",
                retryable = false
            )
        } catch (_: RuntimeException) {
            safeClose(database)
            wipeKeyIfNeeded(keyBytes)
            DomainResult.Failure(
                code = ErrorCode.DATABASE_WRITE_FAILED,
                safeMessage = "Terjadi kesalahan saat menginisialisasi database terenkripsi.",
                retryable = false
            )
        }
    }

    fun descriptor(): DatabaseSecurityDescriptor = DatabaseSecurityDescriptor(
        databaseName = databaseName,
        schemaVersion = DatabaseMigrations.CURRENT_SCHEMA_VERSION,
        keystoreAlias = DatabaseKeyManager.KEY_ALIAS,
        cipherDescription = DatabaseKeyManager.CIPHER_DESCRIPTION
    )

    private fun safeClose(database: PosParfumDatabase?) {
        try {
            database?.close()
        } catch (_: Throwable) {
            // Do not mask primary failure or touch database file on disk.
        }
    }

    private fun wipeKeyIfNeeded(keyBytes: ByteArray) {
        keyBytes.fill(0)
    }
}
