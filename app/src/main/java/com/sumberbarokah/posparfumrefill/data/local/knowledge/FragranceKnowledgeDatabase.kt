package com.sumberbarokah.posparfumrefill.data.local.knowledge

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Database Room khusus untuk Local Fragrance Knowledge Engine (IFF 14th Edition).
 *
 * Arsitektur terpisah penuh dari PosParfumDatabase:
 * - Tidak menyimpan tenant_id, harga, stok, transaksi, pelanggan, atau formula.
 * - Bersifat read-only pada runtime (PRAGMA query_only = ON + DAO read-only).
 * - Pembaruan dataset dilakukan eksplisit melalui versi asset/migrasi data, bukan edit runtime.
 */
@Database(
    entities = [
        FragranceKnowledgeSourceEntity::class,
        FragranceKnowledgeItemEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class FragranceKnowledgeDatabase : RoomDatabase() {
    abstract fun fragranceKnowledgeDao(): FragranceKnowledgeDao

    companion object {
        const val DATABASE_NAME = "fragrance_knowledge.db"
        const val ASSET_DIRECTORY = "fragrance_knowledge"
        const val ASSET_DB_PATH = "$ASSET_DIRECTORY/fragrance_knowledge.db"
        const val ASSET_META_PATH = "$ASSET_DIRECTORY/fragrance_knowledge_meta.json"

        fun createReadOnlyCallback(): Callback = object : Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) {
                super.onOpen(db)
                db.execSQL("PRAGMA foreign_keys = ON")
                db.execSQL("PRAGMA query_only = ON")
            }
        }
    }
}
