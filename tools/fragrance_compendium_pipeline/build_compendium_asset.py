#!/usr/bin/env python3
"""
T21/T22-KB Development-Only Importer, Validator & Asset Builder
untuk Local Fragrance Compendium orisinal milik proyek.

Aturan ketat:
- Hanya membangun schema 6 tabel sesuai docs/03-DATABASE-SCHEMA.md Addendum T21/T22-KB.
- Bukan ekstraksi/salinan IFF, TGSC, atau database komersial pihak lain.
- Menolak file PDF/HTML mentah sebagai input.
- Menolak sumber IFF / International Flavors & Fragrances sebagai provenance konten.
- Menolak sumber dengan usage_rights_status selain ALLOWED (PENDING_REVIEW, METADATA_ONLY, NOT_ALLOWED).
- Menolak record dengan provenance tidak memadai atau klaim tanpa evidence sah.
- Menolak penggunaan PubChem sebagai bukti OLFACTORY_CHARACTER / ODOR_FAMILY.
- Mempertahankan status CONFLICT dan INCOMPLETE secara eksplisit.
- Mengizinkan pembuatan asset kosong yang valid (`EMPTY_DRAFT`) bila belum ada sumber sah.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import re
import sqlite3
import sys
import unicodedata
from datetime import datetime, timezone
from pathlib import Path
from typing import Any, Dict, List, Optional, Set, Tuple

SCHEMA_VERSION = 1
DEFAULT_DATASET_ID = "pos-parfum-fragrance-compendium"
DB_FILE_NAME = "fragrance_compendium.db"
META_FILE_NAME = "fragrance_compendium_meta.json"

VALID_RELEASE_STATUSES = {"EMPTY_DRAFT", "DRAFT", "INTERNAL_REVIEW", "RELEASED"}
VALID_MATERIAL_TYPES = {
    "NATURAL_EXTRACT",
    "AROMA_CHEMICAL",
    "ACCORD_CONCEPT",
    "RESINOID_OR_ABSOLUTE",
    "OTHER",
}
VALID_CHEMICAL_IDENTITY_STATUSES = {"VERIFIED", "INCOMPLETE", "CONFLICT", "UNKNOWN"}
VALID_RECORD_STATUSES = {"ACTIVE", "DRAFT", "INCOMPLETE", "CONFLICT", "ARCHIVED"}
VALID_NAME_TYPES = {
    "PREFERRED",
    "SYNONYM",
    "INCI",
    "BOTANICAL",
    "IUPAC",
    "COMMON",
    "LOCAL_NAME",
}
VALID_CLAIM_TYPES = {
    "CHEMICAL_IDENTITY",
    "OLFACTORY_CHARACTER",
    "ODOR_FAMILY",
    "PERFUMERY_FUNCTION",
    "OTHER",
}
VALID_CLAIM_STATUSES = {"VERIFIED", "INCOMPLETE", "CONFLICT", "UNREVIEWED"}
VALID_RIGHTS_STATUSES = {"ALLOWED", "METADATA_ONLY", "PENDING_REVIEW", "NOT_ALLOWED"}
VALID_VERIFICATION_STATUSES = {"VERIFIED", "INCOMPLETE", "CONFLICT", "UNREVIEWED"}

IFF_WORD_RE = re.compile(r"\biff\b", re.IGNORECASE)
WHITESPACE_RE = re.compile(r"\s+")

SCHEMA_SQL_STATEMENTS = [
    """
    CREATE TABLE IF NOT EXISTS kb_dataset_metadata (
        dataset_id TEXT PRIMARY KEY NOT NULL CHECK(LENGTH(TRIM(dataset_id)) > 0),
        dataset_version TEXT NOT NULL CHECK(LENGTH(TRIM(dataset_version)) > 0),
        schema_version INTEGER NOT NULL CHECK(schema_version >= 1),
        created_at TEXT NOT NULL CHECK(LENGTH(TRIM(created_at)) > 0),
        content_hash TEXT NOT NULL CHECK(LENGTH(TRIM(content_hash)) = 64),
        release_status TEXT NOT NULL CHECK(release_status IN ('EMPTY_DRAFT', 'DRAFT', 'INTERNAL_REVIEW', 'RELEASED'))
    )
    """,
    """
    CREATE TABLE IF NOT EXISTS kb_material (
        material_id TEXT PRIMARY KEY NOT NULL CHECK(LENGTH(TRIM(material_id)) > 0),
        preferred_name TEXT NOT NULL CHECK(LENGTH(TRIM(preferred_name)) > 0),
        material_type TEXT NOT NULL CHECK(material_type IN ('NATURAL_EXTRACT', 'AROMA_CHEMICAL', 'ACCORD_CONCEPT', 'RESINOID_OR_ABSOLUTE', 'OTHER')),
        chemical_identity_status TEXT NOT NULL CHECK(chemical_identity_status IN ('VERIFIED', 'INCOMPLETE', 'CONFLICT', 'UNKNOWN')),
        record_status TEXT NOT NULL CHECK(record_status IN ('ACTIVE', 'DRAFT', 'INCOMPLETE', 'CONFLICT', 'ARCHIVED'))
    )
    """,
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
    """,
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
    """,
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
    """,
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
    """,
]

INDEX_SQL_STATEMENTS = [
    "CREATE INDEX IF NOT EXISTS idx_kb_material_preferred_name ON kb_material(preferred_name COLLATE NOCASE, material_id)",
    "CREATE INDEX IF NOT EXISTS idx_kb_material_type_status ON kb_material(material_type, record_status)",
    "CREATE INDEX IF NOT EXISTS idx_kb_material_name_normalized ON kb_material_name(normalized_name, verification_status, material_id)",
    "CREATE INDEX IF NOT EXISTS idx_kb_material_name_material ON kb_material_name(material_id, verification_status)",
    "CREATE INDEX IF NOT EXISTS idx_kb_claim_material_type ON kb_claim(material_id, claim_type, claim_status)",
    "CREATE INDEX IF NOT EXISTS idx_kb_source_rights ON kb_source(usage_rights_status)",
    "CREATE INDEX IF NOT EXISTS idx_kb_claim_evidence_claim ON kb_claim_evidence(claim_id, verification_status)",
    "CREATE INDEX IF NOT EXISTS idx_kb_claim_evidence_source ON kb_claim_evidence(source_id)",
]


class CompendiumValidationError(Exception):
    """Raised when compendium input fails schema, provenance, duplicate, or rights validation."""


def normalize_name(raw: str) -> str:
    trimmed = raw.strip()
    if not trimmed:
        return ""
    decomposed = unicodedata.normalize("NFKD", trimmed)
    stripped = "".join(ch for ch in decomposed if not unicodedata.combining(ch))
    return WHITESPACE_RE.sub(" ", stripped).lower()


def clean_required(obj: Dict[str, Any], key: str, ctx: str) -> str:
    val = obj.get(key)
    if not isinstance(val, str) or not val.strip():
        raise CompendiumValidationError(f"{ctx}: field wajib '{key}' kosong atau bukan string.")
    return val.strip()


def clean_optional(obj: Dict[str, Any], key: str) -> Optional[str]:
    val = obj.get(key)
    if val is None:
        return None
    if not isinstance(val, str):
        raise CompendiumValidationError(f"Field '{key}' harus string atau null.")
    stripped = val.strip()
    return stripped if stripped else None


def is_iff_publisher(publisher: str) -> bool:
    norm = normalize_name(publisher)
    return (
        "international flavors & fragrances" in norm
        or "international flavors and fragrances" in norm
        or bool(IFF_WORD_RE.search(norm))
    )


def is_pubchem_source(source: Dict[str, Any]) -> bool:
    pub = normalize_name(source["publisher_or_contributor"])
    title = normalize_name(source["title"])
    url = normalize_name(source.get("source_url") or "")
    return "pubchem" in pub or "pubchem" in title or "pubchem.ncbi.nlm.nih.gov" in url


def compute_canonical_content_hash(payload: Dict[str, List[Dict[str, Any]]]) -> str:
    canonical_obj = {
        "materials": sorted(payload["materials"], key=lambda r: r["material_id"]),
        "material_names": sorted(payload["material_names"], key=lambda r: r["id"]),
        "claims": sorted(payload["claims"], key=lambda r: r["claim_id"]),
        "sources": sorted(payload["sources"], key=lambda r: r["source_id"]),
        "claim_evidence": sorted(payload["claim_evidence"], key=lambda r: r["evidence_id"]),
    }
    encoded = json.dumps(canonical_obj, sort_keys=True, separators=(",", ":"), ensure_ascii=False).encode("utf-8")
    return hashlib.sha256(encoded).hexdigest()


def compute_file_sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as fh:
        while True:
            chunk = fh.read(16 * 1024)
            if not chunk:
                break
            digest.update(chunk)
    return digest.hexdigest()


def validate_compendium_payload(
    raw: Dict[str, Any],
    dataset_id: str,
    dataset_version: str,
    release_status: str,
    allow_empty: bool,
) -> Dict[str, List[Dict[str, Any]]]:
    if release_status not in VALID_RELEASE_STATUSES:
        raise CompendiumValidationError(f"release_status tidak valid: '{release_status}'.")
    if not dataset_id.strip():
        raise CompendiumValidationError("dataset_id wajib diisi.")
    if not dataset_version.strip():
        raise CompendiumValidationError("dataset_version wajib diisi.")

    materials_in = raw.get("materials", [])
    names_in = raw.get("material_names", [])
    claims_in = raw.get("claims", [])
    sources_in = raw.get("sources", [])
    evidence_in = raw.get("claim_evidence", [])

    for label, coll in [
        ("materials", materials_in),
        ("material_names", names_in),
        ("claims", claims_in),
        ("sources", sources_in),
        ("claim_evidence", evidence_in),
    ]:
        if not isinstance(coll, list):
            raise CompendiumValidationError(f"Bagian '{label}' harus berupa array JSON.")

    if not materials_in and not allow_empty:
        raise CompendiumValidationError("Dataset kosong ditolak kecuali flag --allow-empty diberikan.")

    if not materials_in and (names_in or claims_in or evidence_in):
        raise CompendiumValidationError("Terdapat nama/klaim/evidence yatim padahal materials kosong.")

    # 1. Validasi sources: hak ALLOWED, bukan IFF, provenance memadai
    sources: List[Dict[str, Any]] = []
    source_by_id: Dict[str, Dict[str, Any]] = {}
    for idx, src in enumerate(sources_in):
        ctx = f"sources[{idx}]"
        if not isinstance(src, dict):
            raise CompendiumValidationError(f"{ctx} harus object JSON.")
        source_id = clean_required(src, "source_id", ctx)
        if source_id in source_by_id:
            raise CompendiumValidationError(f"{ctx}: duplikat source_id '{source_id}'.")

        publisher = clean_required(src, "publisher_or_contributor", ctx)
        if is_iff_publisher(publisher):
            raise CompendiumValidationError(
                f"{ctx}: sumber IFF ('{publisher}') dilarang menjadi provenance/sumber konten Compendium orisinal."
            )

        rights = clean_required(src, "usage_rights_status", ctx).upper()
        if rights not in VALID_RIGHTS_STATUSES:
            raise CompendiumValidationError(f"{ctx}: usage_rights_status tidak valid '{rights}'.")
        if rights != "ALLOWED":
            raise CompendiumValidationError(
                f"{ctx}: sumber '{source_id}' memiliki usage_rights_status='{rights}'. Hanya ALLOWED yang diizinkan masuk asset rilis."
            )

        source_identifier = clean_optional(src, "source_identifier")
        source_url = clean_optional(src, "source_url")
        if not source_identifier and not source_url:
            raise CompendiumValidationError(
                f"{ctx}: provenance tidak memadai — minimal salah satu 'source_identifier' atau 'source_url' wajib diisi."
            )
        if source_url and not (source_url.startswith("https://") or source_url.startswith("http://")):
            raise CompendiumValidationError(f"{ctx}: source_url harus diawali http:// atau https://.")

        reviewed_at = clean_required(src, "reviewed_at", ctx)
        row = {
            "source_id": source_id,
            "publisher_or_contributor": publisher,
            "title": clean_required(src, "title", ctx),
            "dataset_or_edition": clean_required(src, "dataset_or_edition", ctx),
            "version_or_date": clean_required(src, "version_or_date", ctx),
            "source_identifier": source_identifier,
            "source_url": source_url,
            "license_name": clean_required(src, "license_name", ctx),
            "usage_rights_status": rights,
            "reviewed_at": reviewed_at,
        }
        source_by_id[source_id] = row
        sources.append(row)

    # 2. Validasi materials: identitas unik, cek duplikasi preferred_name + material_type
    materials: List[Dict[str, Any]] = []
    material_ids: Set[str] = set()
    preferred_keys: Set[Tuple[str, str]] = set()
    for idx, mat in enumerate(materials_in):
        ctx = f"materials[{idx}]"
        if not isinstance(mat, dict):
            raise CompendiumValidationError(f"{ctx} harus object JSON.")
        material_id = clean_required(mat, "material_id", ctx)
        if material_id in material_ids:
            raise CompendiumValidationError(f"{ctx}: duplikat material_id '{material_id}'.")

        preferred_name = clean_required(mat, "preferred_name", ctx)
        material_type = clean_required(mat, "material_type", ctx).upper()
        if material_type not in VALID_MATERIAL_TYPES:
            raise CompendiumValidationError(f"{ctx}: material_type tidak valid '{material_type}'.")

        chem_status = clean_required(mat, "chemical_identity_status", ctx).upper()
        if chem_status not in VALID_CHEMICAL_IDENTITY_STATUSES:
            raise CompendiumValidationError(f"{ctx}: chemical_identity_status tidak valid '{chem_status}'.")

        record_status = clean_required(mat, "record_status", ctx).upper()
        if record_status not in VALID_RECORD_STATUSES:
            raise CompendiumValidationError(f"{ctx}: record_status tidak valid '{record_status}'.")

        dedupe_key = (normalize_name(preferred_name), material_type)
        if dedupe_key in preferred_keys:
            raise CompendiumValidationError(
                f"{ctx}: potensi duplikasi identitas bahan '{preferred_name}' dengan tipe '{material_type}'."
            )
        preferred_keys.add(dedupe_key)
        material_ids.add(material_id)
        materials.append({
            "material_id": material_id,
            "preferred_name": preferred_name,
            "material_type": material_type,
            "chemical_identity_status": chem_status,
            "record_status": record_status,
        })

    # 3. Validasi material_names
    material_names: List[Dict[str, Any]] = []
    name_ids: Set[str] = set()
    name_dedupe: Set[Tuple[str, str, str, str]] = set()
    materials_with_preferred_name: Set[str] = set()
    for idx, name_row in enumerate(names_in):
        ctx = f"material_names[{idx}]"
        if not isinstance(name_row, dict):
            raise CompendiumValidationError(f"{ctx} harus object JSON.")
        row_id = clean_required(name_row, "id", ctx)
        if row_id in name_ids:
            raise CompendiumValidationError(f"{ctx}: duplikat id '{row_id}'.")
        material_id = clean_required(name_row, "material_id", ctx)
        if material_id not in material_ids:
            raise CompendiumValidationError(f"{ctx}: referensi material_id '{material_id}' tidak ditemukan.")
        raw_name = clean_required(name_row, "name", ctx)
        norm_name = normalize_name(raw_name)
        language = clean_optional(name_row, "language")
        name_type = clean_required(name_row, "name_type", ctx).upper()
        if name_type not in VALID_NAME_TYPES:
            raise CompendiumValidationError(f"{ctx}: name_type tidak valid '{name_type}'.")
        ver_status = clean_required(name_row, "verification_status", ctx).upper()
        if ver_status not in VALID_VERIFICATION_STATUSES:
            raise CompendiumValidationError(f"{ctx}: verification_status tidak valid '{ver_status}'.")

        dedupe_key = (material_id, norm_name, (language or "").lower(), name_type)
        if dedupe_key in name_dedupe:
            raise CompendiumValidationError(
                f"{ctx}: duplikat nama '{raw_name}' untuk material '{material_id}'."
            )
        name_dedupe.add(dedupe_key)
        name_ids.add(row_id)
        if name_type == "PREFERRED" and ver_status == "VERIFIED":
            materials_with_preferred_name.add(material_id)
        material_names.append({
            "id": row_id,
            "material_id": material_id,
            "name": raw_name,
            "normalized_name": norm_name,
            "language": language,
            "name_type": name_type,
            "verification_status": ver_status,
        })

    # Pastikan setiap material yang memiliki nama tetap punya minimal 1 PREFERRED terverifikasi
    for mat in materials:
        if material_names and mat["material_id"] not in materials_with_preferred_name:
            raise CompendiumValidationError(
                f"Material '{mat['material_id']}' wajib memiliki minimal satu entri kb_material_name bertipe PREFERRED dengan verification_status=VERIFIED."
            )

    # 4. Validasi claims
    claims: List[Dict[str, Any]] = []
    claim_by_id: Dict[str, Dict[str, Any]] = {}
    for idx, clm in enumerate(claims_in):
        ctx = f"claims[{idx}]"
        if not isinstance(clm, dict):
            raise CompendiumValidationError(f"{ctx} harus object JSON.")
        claim_id = clean_required(clm, "claim_id", ctx)
        if claim_id in claim_by_id:
            raise CompendiumValidationError(f"{ctx}: duplikat claim_id '{claim_id}'.")
        material_id = clean_required(clm, "material_id", ctx)
        if material_id not in material_ids:
            raise CompendiumValidationError(f"{ctx}: referensi material_id '{material_id}' tidak ditemukan.")
        claim_type = clean_required(clm, "claim_type", ctx).upper()
        if claim_type not in VALID_CLAIM_TYPES:
            raise CompendiumValidationError(f"{ctx}: claim_type '{claim_type}' tidak diizinkan (termasuk larangan klaim keselamatan essential oil).")
        claim_value = clean_optional(clm, "claim_value")
        claim_status = clean_required(clm, "claim_status", ctx).upper()
        if claim_status not in VALID_CLAIM_STATUSES:
            raise CompendiumValidationError(f"{ctx}: claim_status tidak valid '{claim_status}'.")
        if claim_status == "VERIFIED" and not claim_value:
            raise CompendiumValidationError(f"{ctx}: klaim VERIFIED wajib memiliki claim_value yang tidak kosong.")
        reviewed_at = clean_optional(clm, "reviewed_at")

        row = {
            "claim_id": claim_id,
            "material_id": material_id,
            "claim_type": claim_type,
            "claim_value": claim_value,
            "claim_status": claim_status,
            "reviewed_at": reviewed_at,
        }
        claim_by_id[claim_id] = row
        claims.append(row)

    # 5. Validasi claim_evidence
    claim_evidence: List[Dict[str, Any]] = []
    evidence_ids: Set[str] = set()
    evidence_count_by_claim: Dict[str, int] = {cid: 0 for cid in claim_by_id}
    for idx, ev in enumerate(evidence_in):
        ctx = f"claim_evidence[{idx}]"
        if not isinstance(ev, dict):
            raise CompendiumValidationError(f"{ctx} harus object JSON.")
        evidence_id = clean_required(ev, "evidence_id", ctx)
        if evidence_id in evidence_ids:
            raise CompendiumValidationError(f"{ctx}: duplikat evidence_id '{evidence_id}'.")
        claim_id = clean_required(ev, "claim_id", ctx)
        if claim_id not in claim_by_id:
            raise CompendiumValidationError(f"{ctx}: referensi claim_id '{claim_id}' tidak ditemukan.")
        source_id = clean_required(ev, "source_id", ctx)
        if source_id not in source_by_id:
            raise CompendiumValidationError(f"{ctx}: referensi source_id '{source_id}' tidak ditemukan.")
        locator = clean_required(ev, "locator", ctx)
        evidence_note = clean_optional(ev, "evidence_note")
        access_date = clean_required(ev, "access_date", ctx)
        ver_status = clean_required(ev, "verification_status", ctx).upper()
        if ver_status not in VALID_VERIFICATION_STATUSES:
            raise CompendiumValidationError(f"{ctx}: verification_status tidak valid '{ver_status}'.")

        claim = claim_by_id[claim_id]
        source = source_by_id[source_id]
        if claim["claim_type"] in {"OLFACTORY_CHARACTER", "ODOR_FAMILY"} and is_pubchem_source(source):
            raise CompendiumValidationError(
                f"{ctx}: PubChem ('{source_id}') dilarang menjadi bukti untuk klaim '{claim['claim_type']}'."
            )

        evidence_ids.add(evidence_id)
        evidence_count_by_claim[claim_id] += 1
        claim_evidence.append({
            "evidence_id": evidence_id,
            "claim_id": claim_id,
            "source_id": source_id,
            "locator": locator,
            "evidence_note": evidence_note,
            "access_date": access_date,
            "verification_status": ver_status,
        })

    # Setiap klaim wajib memiliki minimal 1 evidence sah (provenance dapat ditelusuri).
    for cid, cnt in evidence_count_by_claim.items():
        if cnt < 1:
            raise CompendiumValidationError(f"Klaim '{cid}' tidak memiliki evidence sumber yang sah.")

    return {
        "materials": materials,
        "material_names": material_names,
        "claims": claims,
        "sources": sources,
        "claim_evidence": claim_evidence,
    }


def write_compendium_asset(
    validated: Dict[str, List[Dict[str, Any]]],
    out_dir: Path,
    dataset_id: str,
    dataset_version: str,
    release_status: str,
    created_at: Optional[str] = None,
) -> Dict[str, Any]:
    out_dir.mkdir(parents=True, exist_ok=True)
    db_path = out_dir / DB_FILE_NAME
    meta_path = out_dir / META_FILE_NAME
    if db_path.exists():
        db_path.unlink()

    ts = created_at or datetime.now(timezone.utc).replace(microsecond=0).isoformat().replace("+00:00", "Z")
    content_hash = compute_canonical_content_hash(validated)

    conn = sqlite3.connect(str(db_path))
    try:
        conn.execute("PRAGMA foreign_keys = ON")
        for stmt in SCHEMA_SQL_STATEMENTS:
            conn.execute(stmt)
        for stmt in INDEX_SQL_STATEMENTS:
            conn.execute(stmt)

        conn.execute(
            """
            INSERT INTO kb_dataset_metadata (
                dataset_id, dataset_version, schema_version, created_at, content_hash, release_status
            ) VALUES (?, ?, ?, ?, ?, ?)
            """,
            (dataset_id, dataset_version, SCHEMA_VERSION, ts, content_hash, release_status),
        )
        conn.executemany(
            """
            INSERT INTO kb_source (
                source_id, publisher_or_contributor, title, dataset_or_edition, version_or_date,
                source_identifier, source_url, license_name, usage_rights_status, reviewed_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            [
                (
                    s["source_id"],
                    s["publisher_or_contributor"],
                    s["title"],
                    s["dataset_or_edition"],
                    s["version_or_date"],
                    s["source_identifier"],
                    s["source_url"],
                    s["license_name"],
                    s["usage_rights_status"],
                    s["reviewed_at"],
                )
                for s in validated["sources"]
            ],
        )
        conn.executemany(
            """
            INSERT INTO kb_material (
                material_id, preferred_name, material_type, chemical_identity_status, record_status
            ) VALUES (?, ?, ?, ?, ?)
            """,
            [
                (
                    m["material_id"],
                    m["preferred_name"],
                    m["material_type"],
                    m["chemical_identity_status"],
                    m["record_status"],
                )
                for m in validated["materials"]
            ],
        )
        conn.executemany(
            """
            INSERT INTO kb_material_name (
                id, material_id, name, normalized_name, language, name_type, verification_status
            ) VALUES (?, ?, ?, ?, ?, ?, ?)
            """,
            [
                (
                    n["id"],
                    n["material_id"],
                    n["name"],
                    n["normalized_name"],
                    n["language"],
                    n["name_type"],
                    n["verification_status"],
                )
                for n in validated["material_names"]
            ],
        )
        conn.executemany(
            """
            INSERT INTO kb_claim (
                claim_id, material_id, claim_type, claim_value, claim_status, reviewed_at
            ) VALUES (?, ?, ?, ?, ?, ?)
            """,
            [
                (
                    c["claim_id"],
                    c["material_id"],
                    c["claim_type"],
                    c["claim_value"],
                    c["claim_status"],
                    c["reviewed_at"],
                )
                for c in validated["claims"]
            ],
        )
        conn.executemany(
            """
            INSERT INTO kb_claim_evidence (
                evidence_id, claim_id, source_id, locator, evidence_note, access_date, verification_status
            ) VALUES (?, ?, ?, ?, ?, ?, ?)
            """,
            [
                (
                    e["evidence_id"],
                    e["claim_id"],
                    e["source_id"],
                    e["locator"],
                    e["evidence_note"],
                    e["access_date"],
                    e["verification_status"],
                )
                for e in validated["claim_evidence"]
            ],
        )
        conn.commit()
        check = conn.execute("PRAGMA integrity_check(1)").fetchone()
        if not check or str(check[0]).lower() != "ok":
            raise CompendiumValidationError("SQLite integrity_check gagal setelah penulisan DB.")
        fk_errors = conn.execute("PRAGMA foreign_key_check").fetchall()
        if fk_errors:
            raise CompendiumValidationError(f"Pelanggaran foreign key terdeteksi: {fk_errors}")
        conn.execute("VACUUM")
    finally:
        conn.close()

    db_sha256 = compute_file_sha256(db_path)
    meta_obj = {
        "dataset_id": dataset_id,
        "dataset_version": dataset_version,
        "schema_version": SCHEMA_VERSION,
        "created_at": ts,
        "content_hash": content_hash,
        "db_sha256": db_sha256,
        "release_status": release_status,
        "material_count": len(validated["materials"]),
        "name_count": len(validated["material_names"]),
        "claim_count": len(validated["claims"]),
        "source_count": len(validated["sources"]),
        "evidence_count": len(validated["claim_evidence"]),
        "db_size_bytes": db_path.stat().st_size,
    }
    meta_path.write_text(json.dumps(meta_obj, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    return meta_obj


def main(argv: Optional[List[str]] = None) -> int:
    parser = argparse.ArgumentParser(
        description="T21/T22-KB Original Local Fragrance Compendium Builder (Dev-only)"
    )
    parser.add_argument("--input-json", type=Path, help="Input JSON terstruktur (bukan PDF/HTML).")
    parser.add_argument("--out-dir", type=Path, required=True, help="Direktori output asset.")
    parser.add_argument("--dataset-id", default=DEFAULT_DATASET_ID)
    parser.add_argument("--dataset-version", default="0.0.0-empty")
    parser.add_argument("--release-status", default="EMPTY_DRAFT")
    parser.add_argument("--created-at", default=None)
    parser.add_argument("--allow-empty", action="store_true")
    args = parser.parse_args(argv)

    if args.input_json is None:
        if not args.allow_empty:
            print("ERROR: --input-json wajib diisi kecuali dengan --allow-empty.", file=sys.stderr)
            return 2
        raw_payload: Dict[str, Any] = {
            "materials": [],
            "material_names": [],
            "claims": [],
            "sources": [],
            "claim_evidence": [],
        }
    else:
        if args.input_json.suffix.lower() != ".json":
            print(f"ERROR: Hanya input .json terstruktur yang diterima, bukan '{args.input_json.suffix}'.", file=sys.stderr)
            return 2
        raw_payload = json.loads(args.input_json.read_text(encoding="utf-8"))

    try:
        validated = validate_compendium_payload(
            raw=raw_payload,
            dataset_id=args.dataset_id,
            dataset_version=args.dataset_version,
            release_status=args.release_status.upper(),
            allow_empty=args.allow_empty,
        )
        meta = write_compendium_asset(
            validated=validated,
            out_dir=args.out_dir,
            dataset_id=args.dataset_id,
            dataset_version=args.dataset_version,
            release_status=args.release_status.upper(),
            created_at=args.created_at,
        )
    except CompendiumValidationError as exc:
        print(f"VALIDATION_ERROR: {exc}", file=sys.stderr)
        return 1

    print(json.dumps(meta, indent=2, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
