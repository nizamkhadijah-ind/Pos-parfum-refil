#!/usr/bin/env python3
"""
T21/T22-KB Development-Only IFF 14th Edition Knowledge Importer & Normalizer.

Aturan ketat:
- Hanya menerima sumber utama IFF, 14th Edition Fragrance Ingredients Perfumer's Compendium.
- Menolak file PDF mentah atau salinan teks berhak cipta massal.
- Mempertahankan provenance penuh per sumber/record (publisher, edition, locator, dataset_version,
  verification_status, rights_status).
- Field yang kosong tetap NULL (tidak ada fabrikasi/tebakan).
- Mode 'distribution' wajib hak distribusi eksplisit; record PENDING_REVIEW, NOT_ALLOWED, dan UNREVIEWED
  diblokir dari asset rilis.
"""

from __future__ import annotations

import argparse
import csv
import hashlib
import json
import re
import sqlite3
import sys
import uuid
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

ROOM_SCHEMA_VERSION = 1
ROOM_IDENTITY_HASH = "4dab50625b5fa7d9af44d1c3df93fdfc"
IFF_NAMESPACE_UUID = uuid.UUID("7f3b5c12-4e7a-4b11-9d2a-8c61d4e90114")

VALID_RIGHTS_STATUSES = {
    "PENDING_REVIEW",
    "METADATA_ONLY",
    "LICENSED_FOR_DISTRIBUTION",
    "PUBLIC_FACTS_ONLY",
    "NOT_ALLOWED",
}
DISTRIBUTION_ALLOWED_RIGHTS = {
    "LICENSED_FOR_DISTRIBUTION",
    "PUBLIC_FACTS_ONLY",
    "METADATA_ONLY",
}
PROSE_ALLOWED_RIGHTS = {
    "LICENSED_FOR_DISTRIBUTION",
}
VALID_VERIFICATION_STATUSES = {
    "UNREVIEWED",
    "VERIFIED",
    "CONFLICT",
    "INCOMPLETE",
}

EXPECTED_CSV_HEADERS = [
    "id",
    "source_id",
    "ingredient_name",
    "synonyms",
    "olfactive_description",
    "odor_family",
    "perfumery_usage",
    "note_impact",
    "chemical_identity",
    "source_locator",
    "verification_status",
    "record_version",
]

MAX_SINGLE_TEXT_FIELD_CHARS = 2000


class KnowledgeImportError(Exception):
    """Raised when input, provenance, rights, or schema validation fails."""


@dataclass
class KnowledgeSourceSpec:
    id: str
    publisher: str
    document_title: str
    edition: str
    source_version: Optional[str]
    rights_status: str
    source_locator: Optional[str]
    reviewed_at: Optional[int]
    dataset_version: str


@dataclass
class KnowledgeItemRow:
    id: str
    source_id: str
    ingredient_name: str
    synonyms: Optional[str]
    olfactive_description: Optional[str]
    odor_family: Optional[str]
    perfumery_usage: Optional[str]
    note_impact: Optional[str]
    chemical_identity: Optional[str]
    source_locator: Optional[str]
    verification_status: str
    record_version: int


@dataclass
class ImportValidationReport:
    mode: str
    dataset_version: Optional[str]
    source_count: int
    total_input_rows: int
    accepted_rows: int
    rejected_rows: int
    duplicate_rows: int
    conflict_rows: int
    incomplete_rows: int
    verified_rows: int
    unreviewed_rows: int
    errors: List[str] = field(default_factory=list)
    warnings: List[str] = field(default_factory=list)

    def to_dict(self) -> Dict[str, Any]:
        return {
            "mode": self.mode,
            "dataset_version": self.dataset_version,
            "source_count": self.source_count,
            "total_input_rows": self.total_input_rows,
            "accepted_rows": self.accepted_rows,
            "rejected_rows": self.rejected_rows,
            "duplicate_rows": self.duplicate_rows,
            "conflict_rows": self.conflict_rows,
            "incomplete_rows": self.incomplete_rows,
            "verified_rows": self.verified_rows,
            "unreviewed_rows": self.unreviewed_rows,
            "errors": self.errors,
            "warnings": self.warnings,
        }


def normalize_nullable_text(raw: Any, max_len: int = MAX_SINGLE_TEXT_FIELD_CHARS) -> Optional[str]:
    if raw is None:
        return None
    text = re.sub(r"\s+", " ", str(raw).strip())
    if not text:
        return None
    if len(text) > max_len:
        raise KnowledgeImportError(
            f"Text field exceeds max length ({len(text)} > {max_len}); bulk verbatim copy is forbidden."
        )
    return text


def normalize_synonyms(raw: Any) -> Optional[str]:
    text = normalize_nullable_text(raw)
    if text is None:
        return None
    seen: set[str] = set()
    cleaned: List[str] = []
    for part in re.split(r"[;|]|(?<!\d),(?!\d)", text):
        token = re.sub(r"\s+", " ", part.strip())
        if not token:
            continue
        key = token.lower()
        if key not in seen:
            seen.add(key)
            cleaned.append(token)
    return "; ".join(cleaned) if cleaned else None


def validate_uuid_or_derive(raw_id: Any, source_id: str, ingredient_name: str, locator: Optional[str]) -> str:
    cleaned = normalize_nullable_text(raw_id, max_len=128)
    if cleaned is not None:
        try:
            return str(uuid.UUID(cleaned))
        except ValueError as exc:
            raise KnowledgeImportError(f"Invalid UUID id '{cleaned}' for '{ingredient_name}'.") from exc
    seed = f"iff14|{source_id}|{ingredient_name.lower()}|{(locator or '').lower()}"
    return str(uuid.uuid5(IFF_NAMESPACE_UUID, seed))


def validate_and_parse_sources(raw_sources: List[Dict[str, Any]], mode: str) -> Dict[str, KnowledgeSourceSpec]:
    if not raw_sources:
        raise KnowledgeImportError("At least one fragrance_knowledge_source entry is required.")

    sources: Dict[str, KnowledgeSourceSpec] = {}
    dataset_versions: set[str] = set()

    for idx, entry in enumerate(raw_sources):
        src_id_raw = normalize_nullable_text(entry.get("id"), max_len=128)
        if src_id_raw is None:
            raise KnowledgeImportError(f"Source[{idx}] missing id UUID.")
        try:
            src_id = str(uuid.UUID(src_id_raw))
        except ValueError as exc:
            raise KnowledgeImportError(f"Source[{idx}] has non-UUID id '{src_id_raw}'.") from exc
        if src_id in sources:
            raise KnowledgeImportError(f"Duplicate source UUID '{src_id}'.")

        publisher = normalize_nullable_text(entry.get("publisher"), max_len=120)
        if publisher is None or publisher.lower() != "iff":
            raise KnowledgeImportError(
                f"Source[{idx}] publisher '{publisher}' rejected. Only IFF is approved for MVP."
            )
        publisher = "IFF"

        doc_title = normalize_nullable_text(entry.get("document_title"), max_len=300)
        if doc_title is None:
            raise KnowledgeImportError(f"Source[{idx}] missing document_title.")

        edition = normalize_nullable_text(entry.get("edition"), max_len=120)
        if edition is None or "14th" not in edition.lower():
            raise KnowledgeImportError(
                f"Source[{idx}] edition '{edition}' rejected. Only IFF 14th Edition is approved."
            )

        rights = (normalize_nullable_text(entry.get("rights_status"), max_len=64) or "").upper()
        if rights not in VALID_RIGHTS_STATUSES:
            raise KnowledgeImportError(f"Source[{idx}] invalid rights_status '{rights}'.")

        if mode == "distribution" and rights not in DISTRIBUTION_ALLOWED_RIGHTS:
            raise KnowledgeImportError(
                f"Source[{idx}] rights_status '{rights}' is forbidden in distribution APK assets."
            )

        dataset_version = normalize_nullable_text(entry.get("dataset_version"), max_len=64)
        if dataset_version is None:
            raise KnowledgeImportError(f"Source[{idx}] missing dataset_version.")
        dataset_versions.add(dataset_version)

        source_version = normalize_nullable_text(entry.get("source_version"), max_len=64)
        source_locator = normalize_nullable_text(entry.get("source_locator"), max_len=240)
        reviewed_raw = entry.get("reviewed_at")
        reviewed_at: Optional[int] = None
        if reviewed_raw is not None and str(reviewed_raw).strip() != "":
            try:
                reviewed_at = int(reviewed_raw)
            except ValueError as exc:
                raise KnowledgeImportError(f"Source[{idx}] invalid reviewed_at '{reviewed_raw}'.") from exc

        sources[src_id] = KnowledgeSourceSpec(
            id=src_id,
            publisher=publisher,
            document_title=doc_title,
            edition=edition,
            source_version=source_version,
            rights_status=rights,
            source_locator=source_locator,
            reviewed_at=reviewed_at,
            dataset_version=dataset_version,
        )

    if len(dataset_versions) != 1:
        raise KnowledgeImportError(
            f"All sources in one build must share one dataset_version, found: {sorted(dataset_versions)}."
        )

    return sources


def load_raw_items(items_path: Path) -> List[Dict[str, Any]]:
    suffix = items_path.suffix.lower()
    if suffix == ".pdf":
        raise KnowledgeImportError(
            "Raw PDF files are strictly forbidden in the importer pipeline. Provide curated CSV or JSONL only."
        )
    if suffix == ".jsonl":
        rows: List[Dict[str, Any]] = []
        with items_path.open("r", encoding="utf-8-sig") as f:
            for line_no, line in enumerate(f, start=1):
                stripped = line.strip()
                if not stripped:
                    continue
                try:
                    obj = json.loads(stripped)
                except json.JSONDecodeError as exc:
                    raise KnowledgeImportError(f"Malformed JSONL on line {line_no}: {exc}") from exc
                if not isinstance(obj, dict):
                    raise KnowledgeImportError(f"JSONL line {line_no} must be a JSON object.")
                rows.append(obj)
        return rows
    if suffix == ".csv":
        with items_path.open("r", encoding="utf-8-sig", newline="") as f:
            reader = csv.DictReader(f)
            headers = reader.fieldnames or []
            if headers != EXPECTED_CSV_HEADERS:
                raise KnowledgeImportError(
                    f"CSV headers mismatch. Expected {EXPECTED_CSV_HEADERS}, got {headers}."
                )
            return [dict(row) for row in reader]
    raise KnowledgeImportError(f"Unsupported items file extension '{suffix}'. Expected .csv or .jsonl.")


def validate_and_normalize_items(
    raw_items: List[Dict[str, Any]],
    sources: Dict[str, KnowledgeSourceSpec],
    mode: str,
    strip_protected_prose_for_metadata_only: bool = False,
) -> Tuple[List[KnowledgeItemRow], ImportValidationReport]:
    dataset_version = next(iter(sources.values())).dataset_version
    report = ImportValidationReport(
        mode=mode,
        dataset_version=dataset_version,
        source_count=len(sources),
        total_input_rows=len(raw_items),
        accepted_rows=0,
        rejected_rows=0,
        duplicate_rows=0,
        conflict_rows=0,
        incomplete_rows=0,
        verified_rows=0,
        unreviewed_rows=0,
    )

    accepted: List[KnowledgeItemRow] = []
    seen_ids: set[str] = set()
    seen_name_per_source: Dict[Tuple[str, str], str] = {}

    for idx, raw in enumerate(raw_items):
        row_label = f"Row[{idx}]"
        try:
            source_id_raw = normalize_nullable_text(raw.get("source_id"), max_len=128)
            if source_id_raw is None:
                raise KnowledgeImportError(f"{row_label} missing source_id.")
            try:
                source_id = str(uuid.UUID(source_id_raw))
            except ValueError as exc:
                raise KnowledgeImportError(f"{row_label} invalid source_id UUID '{source_id_raw}'.") from exc
            if source_id not in sources:
                raise KnowledgeImportError(f"{row_label} references unknown source_id '{source_id}'.")
            source = sources[source_id]

            ingredient_name = normalize_nullable_text(raw.get("ingredient_name"), max_len=240)
            if ingredient_name is None:
                raise KnowledgeImportError(f"{row_label} missing ingredient_name.")

            item_locator = normalize_nullable_text(raw.get("source_locator"), max_len=240)
            effective_locator = item_locator or source.source_locator
            if mode == "distribution" and effective_locator is None:
                raise KnowledgeImportError(
                    f"{row_label} ('{ingredient_name}') missing source_locator for distribution provenance."
                )

            item_id = validate_uuid_or_derive(raw.get("id"), source_id, ingredient_name, item_locator)
            if item_id in seen_ids:
                report.duplicate_rows += 1
                raise KnowledgeImportError(f"{row_label} duplicate UUID '{item_id}'.")

            verification_status = (
                normalize_nullable_text(raw.get("verification_status"), max_len=32) or ""
            ).upper()
            if verification_status not in VALID_VERIFICATION_STATUSES:
                raise KnowledgeImportError(
                    f"{row_label} invalid verification_status '{verification_status}'."
                )

            if mode == "distribution" and verification_status == "UNREVIEWED":
                raise KnowledgeImportError(
                    f"{row_label} ('{ingredient_name}') has verification_status=UNREVIEWED and cannot enter distribution asset."
                )

            name_key = (source_id, ingredient_name.lower())
            if name_key in seen_name_per_source and verification_status != "CONFLICT":
                report.duplicate_rows += 1
                raise KnowledgeImportError(
                    f"{row_label} duplicate ingredient_name '{ingredient_name}' for source '{source_id}' "
                    f"(mark as CONFLICT only when recording conflicting entries with distinct locators)."
                )

            rv_raw = raw.get("record_version", 1)
            try:
                record_version = int(rv_raw)
            except (TypeError, ValueError) as exc:
                raise KnowledgeImportError(f"{row_label} invalid record_version '{rv_raw}'.") from exc
            if record_version <= 0:
                raise KnowledgeImportError(f"{row_label} record_version must be > 0, got {record_version}.")

            synonyms = normalize_synonyms(raw.get("synonyms"))
            olfactive_desc = normalize_nullable_text(raw.get("olfactive_description"))
            odor_family = normalize_nullable_text(raw.get("odor_family"), max_len=160)
            perfumery_usage = normalize_nullable_text(raw.get("perfumery_usage"))
            note_impact = normalize_nullable_text(raw.get("note_impact"), max_len=240)
            chemical_identity = normalize_nullable_text(raw.get("chemical_identity"), max_len=320)

            if source.rights_status not in PROSE_ALLOWED_RIGHTS:
                has_prose = any(x is not None for x in (olfactive_desc, perfumery_usage, note_impact))
                if has_prose:
                    if strip_protected_prose_for_metadata_only:
                        olfactive_desc = None
                        perfumery_usage = None
                        note_impact = None
                        report.warnings.append(
                            f"{row_label} ('{ingredient_name}'): stripped descriptive fields under {source.rights_status} rights."
                        )
                    else:
                        raise KnowledgeImportError(
                            f"{row_label} ('{ingredient_name}') contains descriptive prose under {source.rights_status} rights; "
                            f"only LICENSED_FOR_DISTRIBUTION allows descriptive text."
                        )

            seen_ids.add(item_id)
            seen_name_per_source[name_key] = item_id

            if verification_status == "VERIFIED":
                report.verified_rows += 1
            elif verification_status == "CONFLICT":
                report.conflict_rows += 1
            elif verification_status == "INCOMPLETE":
                report.incomplete_rows += 1
            elif verification_status == "UNREVIEWED":
                report.unreviewed_rows += 1

            accepted.append(
                KnowledgeItemRow(
                    id=item_id,
                    source_id=source_id,
                    ingredient_name=ingredient_name,
                    synonyms=synonyms,
                    olfactive_description=olfactive_desc,
                    odor_family=odor_family,
                    perfumery_usage=perfumery_usage,
                    note_impact=note_impact,
                    chemical_identity=chemical_identity,
                    source_locator=item_locator,
                    verification_status=verification_status,
                    record_version=record_version,
                )
            )
        except KnowledgeImportError as err:
            report.rejected_rows += 1
            report.errors.append(str(err))

    report.accepted_rows = len(accepted)
    if report.errors:
        raise KnowledgeImportError("\n".join(report.errors))
    if not accepted:
        raise KnowledgeImportError("No valid fragrance knowledge items found.")

    return accepted, report


def build_sqlite_database(
    out_db_path: Path,
    out_meta_path: Path,
    sources: Dict[str, KnowledgeSourceSpec],
    items: List[KnowledgeItemRow],
) -> Dict[str, Any]:
    out_db_path.parent.mkdir(parents=True, exist_ok=True)
    if out_db_path.exists():
        out_db_path.unlink()

    conn = sqlite3.connect(str(out_db_path))
    try:
        conn.execute("PRAGMA foreign_keys = ON;")
        conn.execute("PRAGMA journal_mode = DELETE;")
        conn.execute("PRAGMA page_size = 4096;")

        # Match Room 1.json DDL 1-to-1
        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS `fragrance_knowledge_source` (
                `id` TEXT NOT NULL,
                `publisher` TEXT NOT NULL,
                `document_title` TEXT NOT NULL,
                `edition` TEXT NOT NULL,
                `source_version` TEXT,
                `rights_status` TEXT NOT NULL CHECK (`rights_status` IN ('PENDING_REVIEW','METADATA_ONLY','LICENSED_FOR_DISTRIBUTION','PUBLIC_FACTS_ONLY','NOT_ALLOWED')),
                `source_locator` TEXT,
                `reviewed_at` INTEGER,
                `dataset_version` TEXT NOT NULL,
                PRIMARY KEY(`id`)
            )
            """
        )
        conn.execute(
            "CREATE INDEX IF NOT EXISTS `index_fragrance_knowledge_source_publisher_edition` "
            "ON `fragrance_knowledge_source` (`publisher`, `edition`)"
        )
        conn.execute(
            "CREATE INDEX IF NOT EXISTS `index_fragrance_knowledge_source_rights_status` "
            "ON `fragrance_knowledge_source` (`rights_status`)"
        )
        conn.execute(
            "CREATE INDEX IF NOT EXISTS `index_fragrance_knowledge_source_dataset_version` "
            "ON `fragrance_knowledge_source` (`dataset_version`)"
        )

        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS `fragrance_knowledge_item` (
                `id` TEXT NOT NULL,
                `source_id` TEXT NOT NULL,
                `ingredient_name` TEXT NOT NULL COLLATE NOCASE,
                `synonyms` TEXT COLLATE NOCASE,
                `olfactive_description` TEXT,
                `odor_family` TEXT COLLATE NOCASE,
                `perfumery_usage` TEXT,
                `note_impact` TEXT,
                `chemical_identity` TEXT,
                `source_locator` TEXT,
                `verification_status` TEXT NOT NULL CHECK (`verification_status` IN ('UNREVIEWED','VERIFIED','CONFLICT','INCOMPLETE')),
                `record_version` INTEGER NOT NULL CHECK (`record_version` > 0),
                PRIMARY KEY(`id`),
                FOREIGN KEY(`source_id`) REFERENCES `fragrance_knowledge_source`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
            )
            """
        )
        conn.execute(
            "CREATE INDEX IF NOT EXISTS `index_fragrance_knowledge_item_source_id` "
            "ON `fragrance_knowledge_item` (`source_id`)"
        )
        conn.execute(
            "CREATE INDEX IF NOT EXISTS `index_fragrance_knowledge_item_ingredient_name` "
            "ON `fragrance_knowledge_item` (`ingredient_name`)"
        )
        conn.execute(
            "CREATE INDEX IF NOT EXISTS `index_fragrance_knowledge_item_odor_family` "
            "ON `fragrance_knowledge_item` (`odor_family`)"
        )
        conn.execute(
            "CREATE INDEX IF NOT EXISTS `index_fragrance_knowledge_item_verification_status` "
            "ON `fragrance_knowledge_item` (`verification_status`)"
        )

        conn.execute("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)")
        conn.execute(
            "INSERT OR REPLACE INTO room_master_table (id, identity_hash) VALUES(42, ?)",
            (ROOM_IDENTITY_HASH,),
        )

        for s in sources.values():
            conn.execute(
                """
                INSERT INTO fragrance_knowledge_source (
                    id, publisher, document_title, edition, source_version,
                    rights_status, source_locator, reviewed_at, dataset_version
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                    s.id,
                    s.publisher,
                    s.document_title,
                    s.edition,
                    s.source_version,
                    s.rights_status,
                    s.source_locator,
                    s.reviewed_at,
                    s.dataset_version,
                ),
            )

        for item in items:
            conn.execute(
                """
                INSERT INTO fragrance_knowledge_item (
                    id, source_id, ingredient_name, synonyms, olfactive_description,
                    odor_family, perfumery_usage, note_impact, chemical_identity,
                    source_locator, verification_status, record_version
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                    item.id,
                    item.source_id,
                    item.ingredient_name,
                    item.synonyms,
                    item.olfactive_description,
                    item.odor_family,
                    item.perfumery_usage,
                    item.note_impact,
                    item.chemical_identity,
                    item.source_locator,
                    item.verification_status,
                    item.record_version,
                ),
            )

        # Runtime defense-in-depth read-only triggers
        for table in ("fragrance_knowledge_source", "fragrance_knowledge_item"):
            for op in ("INSERT", "UPDATE", "DELETE"):
                conn.execute(
                    f"""
                    CREATE TRIGGER IF NOT EXISTS trg_ro_{table}_{op.lower()}
                    BEFORE {op} ON {table}
                    BEGIN
                        SELECT RAISE(ABORT, 'READ_ONLY_KNOWLEDGE_DATABASE');
                    END
                    """
                )

        conn.execute("ANALYZE;")
        conn.commit()
    finally:
        conn.close()

    # Compact to remove unused freelist pages after ANALYZE
    conn_v = sqlite3.connect(str(out_db_path))
    try:
        conn_v.execute("VACUUM;")
        conn_v.commit()
    finally:
        conn_v.close()

    db_sha256 = hashlib.sha256(out_db_path.read_bytes()).hexdigest()
    first_source = next(iter(sources.values()))
    meta = {
        "schema_version": ROOM_SCHEMA_VERSION,
        "room_identity_hash": ROOM_IDENTITY_HASH,
        "dataset_version": first_source.dataset_version,
        "publisher": first_source.publisher,
        "edition": first_source.edition,
        "source_count": len(sources),
        "item_count": len(items),
        "db_sha256": db_sha256,
        "db_size_bytes": out_db_path.stat().st_size,
    }
    out_meta_path.write_text(json.dumps(meta, indent=2), encoding="utf-8")
    return meta


def run_import(
    sources_json: Path,
    items_file: Path,
    out_db: Path,
    out_meta: Path,
    report_out: Optional[Path] = None,
    mode: str = "staging",
    confirm_distribution_rights: bool = False,
    strip_protected_prose_for_metadata_only: bool = False,
) -> Dict[str, Any]:
    if mode not in {"staging", "distribution"}:
        raise KnowledgeImportError(f"Unsupported mode '{mode}'.")
    if mode == "distribution" and not confirm_distribution_rights:
        raise KnowledgeImportError(
            "Distribution build blocked: --confirm-distribution-rights is required after legal/copyright verification."
        )

    raw_sources_payload = json.loads(sources_json.read_text(encoding="utf-8"))
    if isinstance(raw_sources_payload, dict):
        raw_sources = [raw_sources_payload]
    elif isinstance(raw_sources_payload, list):
        raw_sources = raw_sources_payload
    else:
        raise KnowledgeImportError("sources_json must be a JSON object or array of source objects.")

    sources = validate_and_parse_sources(raw_sources, mode=mode)
    raw_items = load_raw_items(items_file)
    items, report = validate_and_normalize_items(
        raw_items=raw_items,
        sources=sources,
        mode=mode,
        strip_protected_prose_for_metadata_only=strip_protected_prose_for_metadata_only,
    )
    meta = build_sqlite_database(out_db, out_meta, sources, items)

    if report_out is not None:
        report_out.parent.mkdir(parents=True, exist_ok=True)
        report_out.write_text(json.dumps(report.to_dict(), indent=2), encoding="utf-8")

    return {"meta": meta, "report": report.to_dict()}


def main(argv: Optional[List[str]] = None) -> int:
    parser = argparse.ArgumentParser(description="T21/T22-KB IFF 14th Edition Importer & Normalizer (Dev-only)")
    parser.add_argument("--sources-json", required=True, type=Path)
    parser.add_argument("--items-file", required=True, type=Path)
    parser.add_argument("--out-db", required=True, type=Path)
    parser.add_argument("--out-meta", required=True, type=Path)
    parser.add_argument("--report-out", type=Path, default=None)
    parser.add_argument("--mode", choices=["staging", "distribution"], default="staging")
    parser.add_argument("--confirm-distribution-rights", action="store_true")
    parser.add_argument("--strip-protected-prose-for-metadata-only", action="store_true")
    args = parser.parse_args(argv)

    try:
        summary = run_import(
            sources_json=args.sources_json,
            items_file=args.items_file,
            out_db=args.out_db,
            out_meta=args.out_meta,
            report_out=args.report_out,
            mode=args.mode,
            confirm_distribution_rights=args.confirm_distribution_rights,
            strip_protected_prose_for_metadata_only=args.strip_protected_prose_for_metadata_only,
        )
        print(json.dumps(summary, indent=2))
        return 0
    except KnowledgeImportError as err:
        print(f"IMPORT VALIDATION FAILED: {err}", file=sys.stderr)
        return 2


if __name__ == "__main__":
    raise SystemExit(main())
