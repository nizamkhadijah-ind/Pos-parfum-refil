package com.sumberbarokah.posparfumrefill.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sumberbarokah.posparfumrefill.data.local.entity.MethanolWashConfigEntity

/**
 * DAO khusus tabel methanol_wash_config.
 * Seluruh query dibatasi tenant_id aktif untuk menjamin isolasi antar-tenant.
 */
@Dao
interface MethanolWashConfigDao {
    @Query(
        """
        SELECT * FROM methanol_wash_config
        WHERE tenant_id = :tenantId
        LIMIT 1
        """
    )
    suspend fun getByTenant(tenantId: String): MethanolWashConfigEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: MethanolWashConfigEntity)

    @Update
    suspend fun update(entity: MethanolWashConfigEntity): Int
}
