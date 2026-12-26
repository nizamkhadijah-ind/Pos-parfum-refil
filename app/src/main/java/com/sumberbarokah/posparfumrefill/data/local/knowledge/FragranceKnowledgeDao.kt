package com.sumberbarokah.posparfumrefill.data.local.knowledge

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Query

data class FragranceKnowledgeJoinedRow(
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "source_id") val sourceId: String,
    @ColumnInfo(name = "ingredient_name") val ingredientName: String,
    @ColumnInfo(name = "synonyms") val synonyms: String?,
    @ColumnInfo(name = "olfactive_description") val olfactiveDescription: String?,
    @ColumnInfo(name = "odor_family") val odorFamily: String?,
    @ColumnInfo(name = "perfumery_usage") val perfumeryUsage: String?,
    @ColumnInfo(name = "note_impact") val noteImpact: String?,
    @ColumnInfo(name = "chemical_identity") val chemicalIdentity: String?,
    @ColumnInfo(name = "item_locator") val itemLocator: String?,
    @ColumnInfo(name = "verification_status") val verificationStatus: String,
    @ColumnInfo(name = "record_version") val recordVersion: Int,
    @ColumnInfo(name = "publisher") val publisher: String,
    @ColumnInfo(name = "document_title") val documentTitle: String,
    @ColumnInfo(name = "edition") val edition: String,
    @ColumnInfo(name = "source_version") val sourceVersion: String?,
    @ColumnInfo(name = "rights_status") val rightsStatus: String,
    @ColumnInfo(name = "source_locator") val sourceLocator: String?,
    @ColumnInfo(name = "reviewed_at") val reviewedAt: Long?,
    @ColumnInfo(name = "dataset_version") val datasetVersion: String
)

/**
 * DAO read-only untuk Local Fragrance Knowledge Engine (IFF 14th Edition).
 * Tidak menyediakan operasi tulis (@Insert, @Update, @Delete).
 */
@Dao
interface FragranceKnowledgeDao {

    @Query("SELECT * FROM fragrance_knowledge_source ORDER BY dataset_version DESC, id ASC LIMIT :limit OFFSET :offset")
    suspend fun listSources(limit: Int, offset: Int): List<FragranceKnowledgeSourceEntity>

    @Query("SELECT DISTINCT dataset_version FROM fragrance_knowledge_source ORDER BY dataset_version ASC")
    suspend fun listDatasetVersions(): List<String>

    @Query(
        """
        SELECT COUNT(*) FROM fragrance_knowledge_item i
        INNER JOIN fragrance_knowledge_source s ON s.id = i.source_id
        WHERE LOWER(TRIM(s.publisher)) = 'iff'
          AND LOWER(TRIM(s.edition)) LIKE '%14th%'
          AND s.rights_status IN ('LICENSED_FOR_DISTRIBUTION', 'PUBLIC_FACTS_ONLY', 'METADATA_ONLY')
          AND (:includeUnreviewed = 1 OR i.verification_status != 'UNREVIEWED')
        """
    )
    suspend fun countQueryableItems(includeUnreviewed: Int): Int

    @Query(
        """
        SELECT
            i.id AS id,
            i.source_id AS source_id,
            i.ingredient_name AS ingredient_name,
            i.synonyms AS synonyms,
            CASE WHEN UPPER(TRIM(s.rights_status)) = 'LICENSED_FOR_DISTRIBUTION' THEN i.olfactive_description ELSE NULL END AS olfactive_description,
            i.odor_family AS odor_family,
            CASE WHEN UPPER(TRIM(s.rights_status)) = 'LICENSED_FOR_DISTRIBUTION' THEN i.perfumery_usage ELSE NULL END AS perfumery_usage,
            CASE WHEN UPPER(TRIM(s.rights_status)) = 'LICENSED_FOR_DISTRIBUTION' THEN i.note_impact ELSE NULL END AS note_impact,
            i.chemical_identity AS chemical_identity,
            i.source_locator AS item_locator,
            i.verification_status AS verification_status,
            i.record_version AS record_version,
            s.publisher AS publisher,
            s.document_title AS document_title,
            s.edition AS edition,
            s.source_version AS source_version,
            s.rights_status AS rights_status,
            s.source_locator AS source_locator,
            s.reviewed_at AS reviewed_at,
            s.dataset_version AS dataset_version
        FROM fragrance_knowledge_item i
        INNER JOIN fragrance_knowledge_source s ON s.id = i.source_id
        WHERE LOWER(TRIM(s.publisher)) = 'iff'
          AND LOWER(TRIM(s.edition)) LIKE '%14th%'
          AND s.rights_status IN ('LICENSED_FOR_DISTRIBUTION', 'PUBLIC_FACTS_ONLY', 'METADATA_ONLY')
          AND (:includeUnreviewed = 1 OR i.verification_status != 'UNREVIEWED')
          AND (
              :hasOdorFamily = 0
              OR (i.odor_family IS NOT NULL AND LOWER(i.odor_family) LIKE :odorFamilyPattern ESCAPE '\')
          )
          AND (
              :hasQuery = 0
              OR LOWER(i.ingredient_name) LIKE :containsPattern ESCAPE '\'
              OR (i.synonyms IS NOT NULL AND LOWER(i.synonyms) LIKE :containsPattern ESCAPE '\')
          )
        ORDER BY
            CASE
                WHEN :hasQuery = 0 THEN 0
                WHEN LOWER(i.ingredient_name) = :exactQuery THEN 0
                WHEN LOWER(i.ingredient_name) LIKE :prefixPattern ESCAPE '\' THEN 1
                WHEN LOWER(i.ingredient_name) LIKE :containsPattern ESCAPE '\' THEN 2
                ELSE 3
            END ASC,
            i.ingredient_name ASC,
            i.id ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun searchItems(
        hasQuery: Int,
        exactQuery: String,
        prefixPattern: String,
        containsPattern: String,
        hasOdorFamily: Int,
        odorFamilyPattern: String,
        includeUnreviewed: Int,
        limit: Int,
        offset: Int
    ): List<FragranceKnowledgeJoinedRow>

    @Query(
        """
        SELECT
            i.id AS id,
            i.source_id AS source_id,
            i.ingredient_name AS ingredient_name,
            i.synonyms AS synonyms,
            CASE WHEN UPPER(TRIM(s.rights_status)) = 'LICENSED_FOR_DISTRIBUTION' THEN i.olfactive_description ELSE NULL END AS olfactive_description,
            i.odor_family AS odor_family,
            CASE WHEN UPPER(TRIM(s.rights_status)) = 'LICENSED_FOR_DISTRIBUTION' THEN i.perfumery_usage ELSE NULL END AS perfumery_usage,
            CASE WHEN UPPER(TRIM(s.rights_status)) = 'LICENSED_FOR_DISTRIBUTION' THEN i.note_impact ELSE NULL END AS note_impact,
            i.chemical_identity AS chemical_identity,
            i.source_locator AS item_locator,
            i.verification_status AS verification_status,
            i.record_version AS record_version,
            s.publisher AS publisher,
            s.document_title AS document_title,
            s.edition AS edition,
            s.source_version AS source_version,
            s.rights_status AS rights_status,
            s.source_locator AS source_locator,
            s.reviewed_at AS reviewed_at,
            s.dataset_version AS dataset_version
        FROM fragrance_knowledge_item i
        INNER JOIN fragrance_knowledge_source s ON s.id = i.source_id
        WHERE LOWER(TRIM(s.publisher)) = 'iff'
          AND LOWER(TRIM(s.edition)) LIKE '%14th%'
          AND s.rights_status IN ('LICENSED_FOR_DISTRIBUTION', 'PUBLIC_FACTS_ONLY', 'METADATA_ONLY')
          AND (:includeUnreviewed = 1 OR i.verification_status != 'UNREVIEWED')
          AND i.odor_family IS NOT NULL
          AND LOWER(i.odor_family) LIKE :odorFamilyPattern ESCAPE '\'
        ORDER BY i.ingredient_name ASC, i.id ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun searchByOdorFamily(
        odorFamilyPattern: String,
        includeUnreviewed: Int,
        limit: Int,
        offset: Int
    ): List<FragranceKnowledgeJoinedRow>

    @Query(
        """
        SELECT
            i.id AS id,
            i.source_id AS source_id,
            i.ingredient_name AS ingredient_name,
            i.synonyms AS synonyms,
            CASE WHEN UPPER(TRIM(s.rights_status)) = 'LICENSED_FOR_DISTRIBUTION' THEN i.olfactive_description ELSE NULL END AS olfactive_description,
            i.odor_family AS odor_family,
            CASE WHEN UPPER(TRIM(s.rights_status)) = 'LICENSED_FOR_DISTRIBUTION' THEN i.perfumery_usage ELSE NULL END AS perfumery_usage,
            CASE WHEN UPPER(TRIM(s.rights_status)) = 'LICENSED_FOR_DISTRIBUTION' THEN i.note_impact ELSE NULL END AS note_impact,
            i.chemical_identity AS chemical_identity,
            i.source_locator AS item_locator,
            i.verification_status AS verification_status,
            i.record_version AS record_version,
            s.publisher AS publisher,
            s.document_title AS document_title,
            s.edition AS edition,
            s.source_version AS source_version,
            s.rights_status AS rights_status,
            s.source_locator AS source_locator,
            s.reviewed_at AS reviewed_at,
            s.dataset_version AS dataset_version
        FROM fragrance_knowledge_item i
        INNER JOIN fragrance_knowledge_source s ON s.id = i.source_id
        WHERE i.id = :id
          AND LOWER(TRIM(s.publisher)) = 'iff'
          AND LOWER(TRIM(s.edition)) LIKE '%14th%'
          AND s.rights_status IN ('LICENSED_FOR_DISTRIBUTION', 'PUBLIC_FACTS_ONLY', 'METADATA_ONLY')
        LIMIT 1
        """
    )
    suspend fun getItemById(id: String): FragranceKnowledgeJoinedRow?

    @Query(
        """
        SELECT DISTINCT i.odor_family
        FROM fragrance_knowledge_item i
        INNER JOIN fragrance_knowledge_source s ON s.id = i.source_id
        WHERE i.odor_family IS NOT NULL
          AND TRIM(i.odor_family) != ''
          AND LOWER(TRIM(s.publisher)) = 'iff'
          AND LOWER(TRIM(s.edition)) LIKE '%14th%'
          AND s.rights_status IN ('LICENSED_FOR_DISTRIBUTION', 'PUBLIC_FACTS_ONLY', 'METADATA_ONLY')
          AND i.verification_status != 'UNREVIEWED'
        ORDER BY i.odor_family ASC
        LIMIT :limit
        """
    )
    suspend fun listOdorFamilies(limit: Int): List<String>
}
