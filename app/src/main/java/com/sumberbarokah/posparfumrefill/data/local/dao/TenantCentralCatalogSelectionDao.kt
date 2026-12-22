package com.sumberbarokah.posparfumrefill.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sumberbarokah.posparfumrefill.data.local.entity.LocalFragranceProfileEntity
import com.sumberbarokah.posparfumrefill.data.local.entity.TenantCentralCatalogSelectionEntity

@Dao
interface TenantCentralCatalogSelectionDao {

    @Query(
        """
        SELECT * FROM tenant_central_catalog_selection
        WHERE tenant_id = :tenantId
        ORDER BY updated_at DESC, central_catalog_item_uuid ASC
        """
    )
    suspend fun getAllByTenant(tenantId: String): List<TenantCentralCatalogSelectionEntity>

    @Query(
        """
        SELECT * FROM tenant_central_catalog_selection
        WHERE tenant_id = :tenantId AND is_selected = 1
        ORDER BY selected_at DESC, central_catalog_item_uuid ASC
        """
    )
    suspend fun getSelectedByTenant(tenantId: String): List<TenantCentralCatalogSelectionEntity>

    @Query(
        """
        SELECT * FROM tenant_central_catalog_selection
        WHERE tenant_id = :tenantId AND central_catalog_item_uuid = :itemUuid
        LIMIT 1
        """
    )
    suspend fun getByTenantAndUuid(
        tenantId: String,
        itemUuid: String
    ): TenantCentralCatalogSelectionEntity?

    @Query(
        """
        SELECT COUNT(*) FROM tenant_central_catalog_selection
        WHERE tenant_id = :tenantId AND is_selected = 1
        """
    )
    suspend fun countSelectedByTenant(tenantId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TenantCentralCatalogSelectionEntity)

    @Query(
        """
        SELECT * FROM local_fragrance_profile
        WHERE tenant_id = :tenantId AND central_catalog_item_id = :centralCatalogUuid
        LIMIT 1
        """
    )
    suspend fun getFragranceProfileByCentralUuid(
        tenantId: String,
        centralCatalogUuid: String
    ): LocalFragranceProfileEntity?

    @Query(
        """
        SELECT * FROM local_fragrance_profile
        WHERE tenant_id = :tenantId AND central_catalog_item_id IS NOT NULL
        """
    )
    suspend fun getAllLinkedCentralProfiles(tenantId: String): List<LocalFragranceProfileEntity>
}
