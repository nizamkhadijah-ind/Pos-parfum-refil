package com.sumberbarokah.posparfumrefill.data.local.knowledge.compendium

/**
 * Kontrak DDL SQLite 6 tabel untuk Local Fragrance Compendium orisinal proyek (T21/T22-KB).
 * Sepenuhnya terpisah dari `PosParfumDatabase` (tanpa tenant_id, harga, stok, transaksi, atau formula).
 */
object CompendiumDatabaseContract {
    const val TABLE_DATASET_METADATA = "kb_dataset_metadata"
    const val TABLE_MATERIAL = "kb_material"
    const val TABLE_MATERIAL_NAME = "kb_material_name"
    const val TABLE_CLAIM = "kb_claim"
    const val TABLE_SOURCE = "kb_source"
    const val TABLE_CLAIM_EVIDENCE = "kb_claim_evidence"

    val REQUIRED_TABLES: Set<String> = setOf(
        TABLE_DATASET_METADATA,
        TABLE_MATERIAL,
        TABLE_MATERIAL_NAME,
        TABLE_CLAIM,
        TABLE_SOURCE,
        TABLE_CLAIM_EVIDENCE
    )

    val CREATE_TABLE_STATEMENTS: List<String> = listOf(
        """
        CREATE TABLE IF NOT EXISTS kb_dataset_metadata (
            dataset_id TEXT PRIMARY KEY NOT NULL CHECK(LENGTH(TRIM(dataset_id)) > 0),
            dataset_version TEXT NOT NULL CHECK(LENGTH(TRIM(dataset_version)) > 0),
            schema_version INTEGER NOT NULL CHECK(schema_version >= 1),
            created_at TEXT NOT NULL CHECK(LENGTH(TRIM(created_at)) > 0),
            content_hash TEXT NOT NULL CHECK(LENGTH(TRIM(content_hash)) = 64),
            release_status TEXT NOT NULL CHECK(release_status IN ('EMPTY_DRAFT', 'DRAFT', 'INTERNAL_REVIEW', 'RELEASED'))
        )
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS kb_material (
            material_id TEXT PRIMARY KEY NOT NULL CHECK(LENGTH(TRIM(material_id)) > 0),
            preferred_name TEXT NOT NULL CHECK(LENGTH(TRIM(preferred_name)) > 0),
            material_type TEXT NOT NULL CHECK(material_type IN ('NATURAL_EXTRACT', 'AROMA_CHEMICAL', 'ACCORD_CONCEPT', 'RESINOID_OR_ABSOLUTE', 'OTHER')),
            chemical_identity_status TEXT NOT NULL CHECK(chemical_identity_status IN ('VERIFIED', 'INCOMPLETE', 'CONFLICT', 'UNKNOWN')),
            record_status TEXT NOT NULL CHECK(record_status IN ('ACTIVE', 'DRAFT', 'INCOMPLETE', 'CONFLICT', 'ARCHIVED'))
        )
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS kb_material_name (
            id TEXT PRIMARY KEY NOT NULL CHECK(LENGTH(TRIM(id)) > 0),
            material_id TEXT NOT NULL,
            name TEXT NOT NULL CHECK(LENGTH(TRIM(name)) > 0),
            normalized_name TEXT NOT NULL CHECK(LENGTH(TRIM(normalized_name)) > 0),
            language TEXT,
            name_type TEXT NOT NULL CHECK(name_type IN ('PREFERRED', 'SYNONYM', 'INCI', 'BOTANICAL', 'IUPAC', 'COMMON', 'LOCAL_NAME')),
            verification_status TEXT NOT NULL CHECK(verification_status IN ('VERIFIED', 'INCOMPLETE', 'CONFLICT', 'UNREVIEWED')),
            FOREIGN KEY (material_id) REFERENCES kb_material(material_id) ON DELETE RESTRICT
        )
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS kb_claim (
            claim_id TEXT PRIMARY KEY NOT NULL CHECK(LENGTH(TRIM(claim_id)) > 0),
            material_id TEXT NOT NULL,
            claim_type TEXT NOT NULL CHECK(claim_type IN ('CHEMICAL_IDENTITY', 'OLFACTORY_CHARACTER', 'ODOR_FAMILY', 'PERFUMERY_FUNCTION', 'OTHER')),
            claim_value TEXT,
            claim_status TEXT NOT NULL CHECK(claim_status IN ('VERIFIED', 'INCOMPLETE', 'CONFLICT', 'UNREVIEWED')),
            reviewed_at TEXT,
            FOREIGN KEY (material_id) REFERENCES kb_material(material_id) ON DELETE RESTRICT
        )
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS kb_source (
            source_id TEXT PRIMARY KEY NOT NULL CHECK(LENGTH(TRIM(source_id)) > 0),
            publisher_or_contributor TEXT NOT NULL CHECK(LENGTH(TRIM(publisher_or_contributor)) > 0),
            title TEXT NOT NULL CHECK(LENGTH(TRIM(title)) > 0),
            dataset_or_edition TEXT NOT NULL CHECK(LENGTH(TRIM(dataset_or_edition)) > 0),
            version_or_date TEXT NOT NULL CHECK(LENGTH(TRIM(version_or_date)) > 0),
            source_identifier TEXT,
            source_url TEXT,
            license_name TEXT NOT NULL CHECK(LENGTH(TRIM(license_name)) > 0),
            usage_rights_status TEXT NOT NULL CHECK(usage_rights_status IN ('ALLOWED', 'METADATA_ONLY', 'PENDING_REVIEW', 'NOT_ALLOWED')),
            reviewed_at TEXT,
            CHECK (
                (source_identifier IS NOT NULL AND LENGTH(TRIM(source_identifier)) > 0)
                OR (source_url IS NOT NULL AND LENGTH(TRIM(source_url)) > 0)
            )
        )
        """.trimIndent(),
        """
        CREATE TABLE IF NOT EXISTS kb_claim_evidence (
            evidence_id TEXT PRIMARY KEY NOT NULL CHECK(LENGTH(TRIM(evidence_id)) > 0),
            claim_id TEXT NOT NULL,
            source_id TEXT NOT NULL,
            locator TEXT NOT NULL CHECK(LENGTH(TRIM(locator)) > 0),
            evidence_note TEXT,
            access_date TEXT NOT NULL CHECK(LENGTH(TRIM(access_date)) > 0),
            verification_status TEXT NOT NULL CHECK(verification_status IN ('VERIFIED', 'INCOMPLETE', 'CONFLICT', 'UNREVIEWED')),
            FOREIGN KEY (claim_id) REFERENCES kb_claim(claim_id) ON DELETE RESTRICT,
            FOREIGN KEY (source_id) REFERENCES kb_source(source_id) ON DELETE RESTRICT
        )
        """.trimIndent()
    )

    val CREATE_INDEX_STATEMENTS: List<String> = listOf(
        "CREATE INDEX IF NOT EXISTS idx_kb_material_preferred_name ON kb_material(preferred_name COLLATE NOCASE, material_id)",
        "CREATE INDEX IF NOT EXISTS idx_kb_material_type_status ON kb_material(material_type, record_status)",
        "CREATE INDEX IF NOT EXISTS idx_kb_material_name_normalized ON kb_material_name(normalized_name, verification_status, material_id)",
        "CREATE INDEX IF NOT EXISTS idx_kb_material_name_material ON kb_material_name(material_id, verification_status)",
        "CREATE INDEX IF NOT EXISTS idx_kb_claim_material_type ON kb_claim(material_id, claim_type, claim_status)",
        "CREATE INDEX IF NOT EXISTS idx_kb_source_rights ON kb_source(usage_rights_status)",
        "CREATE INDEX IF NOT EXISTS idx_kb_claim_evidence_claim ON kb_claim_evidence(claim_id, verification_status)",
        "CREATE INDEX IF NOT EXISTS idx_kb_claim_evidence_source ON kb_claim_evidence(source_id)"
    )
}
