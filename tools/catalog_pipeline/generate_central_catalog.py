#!/usr/bin/env python3
"""
T15 Central Catalog Regeneration & AES-256-GCM Encryption Pipeline.

Cleanly separates 5 stages:
  1. Read CSV sources (UTF-8 BOM safe):
       - Primary: Katalog_Pusat (strictly 11 columns)
       - Supporting reference (read-only, NEVER merged): Kamus_Notes (strictly 4 columns)
  2. Validate headers, column counts, PMTX-###### codes, empty fields, and duplicate groups.
     Halts with non-zero exit code and JSON report on any structural validation failure.
  3. Reconcile & persist stable UUID manifest (PMTX-###### -> permanent UUID).
     Attribute edits (Brand/Name/Notes/etc.) NEVER regenerate UUIDs.
     Use --reset-manifest for explicit full UUID regeneration from scratch.
     Duplicate PMTX codes or malformed IDs halt for manual reconciliation.
  4. Encrypt compact JSON payload with AES-256-GCM (random 12-byte IV, 128-bit tag,
     bound AAD = catalogVersion|environment|recordCount|plaintextSha256) using JDK AesGcmCli.
     No permanent plaintext catalog copy is written.
  5. Emit encrypted .enc asset + metadata JSON (+ optional DEBUG-only Kotlin key constant
     when explicitly building the DEBUG simulation asset).
"""

from __future__ import annotations

import argparse
import csv
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import uuid
from collections import Counter, defaultdict
from dataclasses import dataclass
from datetime import datetime, timezone
from pathlib import Path
from typing import Dict, List, Optional, Tuple

EXPECTED_CATALOG_HEADERS = [
    "ID Parfum",
    "Brand",
    "Nama Parfum",
    "Gender",
    "Karakter / Keluarga Aroma",
    "Top Notes",
    "Middle Notes",
    "Base Notes",
    "Keseluruhan Notes",
    "Rekomendasi Musim",
    "Waktu Pemakaian",
]

EXPECTED_DICTIONARY_HEADERS = [
    "Nama Notes Asli",
    "Terjemahan Bahasa Indonesia",
    "Frekuensi Kemunculan",
    "Status",
]

PMTX_REGEX = re.compile(r"^PMTX-\d{6}$")
PAYLOAD_SCHEMA_VERSION = 1


class PipelineValidationError(Exception):
    """Raised when structural CSV or identity manifest validation fails."""


@dataclass
class ValidationReport:
    catalog_csv: str
    catalog_record_count: int
    catalog_column_count: int
    catalog_bom_present: bool
    empty_counts: Dict[str, int]
    whitespace_issues: int
    gender_distribution: Dict[str, int]
    notes_presence_matrix: Dict[str, int]
    duplicate_brand_name_groups: List[Dict[str, object]]
    duplicate_brand_name_gender_groups: List[Dict[str, object]]
    missing_all_notes_codes: List[str]
    missing_family_codes: List[str]
    kamus_notes_csv: Optional[str]
    kamus_notes_record_count: Optional[int]
    kamus_notes_column_count: Optional[int]
    kamus_notes_bom_present: Optional[bool]
    kamus_notes_empty_translation: Optional[int]
    kamus_notes_filled_translation: Optional[int]
    kamus_notes_duplicate_terms: Optional[int]
    kamus_notes_invalid_frequency: Optional[int]
    kamus_notes_status_counts: Optional[Dict[str, int]]
    manifest_reset: bool
    removed_manifest_codes: List[str]
    newly_assigned_codes: int
    preserved_existing_codes: int
    errors: List[str]
    warnings: List[str]

    def to_dict(self) -> Dict[str, object]:
        return {
            "catalog_csv": self.catalog_csv,
            "catalog_record_count": self.catalog_record_count,
            "catalog_column_count": self.catalog_column_count,
            "catalog_bom_present": self.catalog_bom_present,
            "empty_counts": self.empty_counts,
            "whitespace_issues": self.whitespace_issues,
            "gender_distribution": self.gender_distribution,
            "notes_presence_matrix": self.notes_presence_matrix,
            "duplicate_brand_name_groups": self.duplicate_brand_name_groups,
            "duplicate_brand_name_gender_groups": self.duplicate_brand_name_gender_groups,
            "missing_all_notes_codes": self.missing_all_notes_codes,
            "missing_family_codes": self.missing_family_codes,
            "kamus_notes_csv": self.kamus_notes_csv,
            "kamus_notes_record_count": self.kamus_notes_record_count,
            "kamus_notes_column_count": self.kamus_notes_column_count,
            "kamus_notes_bom_present": self.kamus_notes_bom_present,
            "kamus_notes_empty_translation": self.kamus_notes_empty_translation,
            "kamus_notes_filled_translation": self.kamus_notes_filled_translation,
            "kamus_notes_duplicate_terms": self.kamus_notes_duplicate_terms,
            "kamus_notes_invalid_frequency": self.kamus_notes_invalid_frequency,
            "kamus_notes_status_counts": self.kamus_notes_status_counts,
            "manifest_reset": self.manifest_reset,
            "removed_manifest_codes": self.removed_manifest_codes,
            "newly_assigned_codes": self.newly_assigned_codes,
            "preserved_existing_codes": self.preserved_existing_codes,
            "errors": self.errors,
            "warnings": self.warnings,
            "separated_sources_confirmed": True,
        }


# --- Stage 1: Read CSV Sources ---

def _detect_bom(path: Path) -> bool:
    raw = path.read_bytes()
    return raw.startswith(b"\xef\xbb\xbf")


def read_csv_rows(path: Path) -> Tuple[List[str], List[Tuple[int, List[str]]], bool]:
    if not path.is_file():
        raise PipelineValidationError(f"CSV file not found: {path}")
    bom_present = _detect_bom(path)
    with path.open("r", encoding="utf-8-sig", newline="") as f:
        reader = csv.reader(f)
        try:
            header = next(reader)
        except StopIteration as exc:
            raise PipelineValidationError(f"CSV file is empty: {path}") from exc
        rows: List[Tuple[int, List[str]]] = []
        for idx, row in enumerate(reader, start=2):
            rows.append((idx, row))
    return header, rows, bom_present


# --- Stage 2: Validate Primary Catalog & Supporting Dictionary ---

def validate_catalog(
    catalog_path: Path,
) -> Tuple[List[Dict[str, str]], Dict[str, object]]:
    header, rows, bom_present = read_csv_rows(catalog_path)
    errors: List[str] = []
    warnings: List[str] = []

    if len(header) != len(EXPECTED_CATALOG_HEADERS) or header != EXPECTED_CATALOG_HEADERS:
        errors.append(
            f"Invalid Katalog_Pusat header: expected {len(EXPECTED_CATALOG_HEADERS)} cols "
            f"{EXPECTED_CATALOG_HEADERS}, got {len(header)} cols {header}"
        )
        return [], {
            "bom_present": bom_present,
            "column_count": len(header),
            "errors": errors,
            "warnings": warnings,
        }

    if not rows:
        errors.append("Katalog_Pusat contains 0 data rows.")
        return [], {
            "bom_present": bom_present,
            "column_count": len(header),
            "errors": errors,
            "warnings": warnings,
        }

    seen_codes: Dict[str, int] = {}
    empty_counts: Dict[str, int] = {col: 0 for col in EXPECTED_CATALOG_HEADERS}
    whitespace_issues = 0
    gender_counter: Counter[str] = Counter()
    notes_matrix: Counter[str] = Counter()
    by_brand_name: Dict[Tuple[str, str], List[str]] = defaultdict(list)
    by_brand_name_gender: Dict[Tuple[str, str, str], List[str]] = defaultdict(list)
    missing_all_notes: List[str] = []
    missing_family: List[str] = []
    parsed_records: List[Dict[str, str]] = []

    for line_no, row in rows:
        if len(row) != len(EXPECTED_CATALOG_HEADERS):
            errors.append(
                f"Row {line_no}: expected {len(EXPECTED_CATALOG_HEADERS)} columns, got {len(row)}."
            )
            continue

        record: Dict[str, str] = {}
        for col_name, value in zip(EXPECTED_CATALOG_HEADERS, row):
            if value != value.strip():
                whitespace_issues += 1
            record[col_name] = value
            if value.strip() == "":
                empty_counts[col_name] += 1

        code = record["ID Parfum"]
        if not PMTX_REGEX.match(code):
            errors.append(
                f"Row {line_no}: invalid ID Parfum '{code}' (expected ^PMTX-\\d{{6}}$)."
            )
            continue
        if code in seen_codes:
            errors.append(
                f"Row {line_no}: duplicate ID Parfum '{code}' (first seen on row {seen_codes[code]}). "
                "Manual identity reconciliation required."
            )
            continue
        seen_codes[code] = line_no

        if record["Brand"].strip() == "":
            errors.append(f"Row {line_no} ({code}): Brand is empty.")
        if record["Nama Parfum"].strip() == "":
            errors.append(f"Row {line_no} ({code}): Nama Parfum is empty.")
        if record["Gender"].strip() == "":
            errors.append(f"Row {line_no} ({code}): Gender is empty.")

        gender_counter[record["Gender"].strip().lower()] += 1

        has_top = bool(record["Top Notes"].strip())
        has_mid = bool(record["Middle Notes"].strip())
        has_base = bool(record["Base Notes"].strip())
        has_all = bool(record["Keseluruhan Notes"].strip())
        sig = (
            f"T={int(has_top)},M={int(has_mid)},B={int(has_base)},K={int(has_all)}"
        )
        notes_matrix[sig] += 1

        if not (has_top or has_mid or has_base or has_all):
            missing_all_notes.append(code)
        if not record["Karakter / Keluarga Aroma"].strip():
            missing_family.append(code)

        bn_key = (record["Brand"].strip().lower(), record["Nama Parfum"].strip().lower())
        bng_key = (bn_key[0], bn_key[1], record["Gender"].strip().lower())
        by_brand_name[bn_key].append(code)
        by_brand_name_gender[bng_key].append(code)

        parsed_records.append(record)

    dup_bn = [
        {"brand": k[0], "name": k[1], "codes": v}
        for k, v in sorted(by_brand_name.items())
        if len(v) > 1
    ]
    dup_bng = [
        {"brand": k[0], "name": k[1], "gender": k[2], "codes": v}
        for k, v in sorted(by_brand_name_gender.items())
        if len(v) > 1
    ]

    if dup_bng:
        warnings.append(
            f"{len(dup_bng)} duplicate (Brand, Nama, Gender) groups flagged for manual curation (not auto-merged)."
        )
    if missing_all_notes:
        warnings.append(
            f"{len(missing_all_notes)} records have no aroma notes in any notes column."
        )
    if missing_family:
        warnings.append(
            f"{len(missing_family)} records have empty Karakter / Keluarga Aroma."
        )

    stats: Dict[str, object] = {
        "bom_present": bom_present,
        "column_count": len(header),
        "empty_counts": empty_counts,
        "whitespace_issues": whitespace_issues,
        "gender_distribution": dict(sorted(gender_counter.items())),
        "notes_presence_matrix": dict(sorted(notes_matrix.items())),
        "duplicate_brand_name_groups": dup_bn,
        "duplicate_brand_name_gender_groups": dup_bng,
        "missing_all_notes_codes": missing_all_notes,
        "missing_family_codes": missing_family,
        "errors": errors,
        "warnings": warnings,
    }
    return parsed_records, stats


def validate_dictionary_readonly(dict_path: Path) -> Dict[str, object]:
    """Read-only validation of Kamus_Notes CSV (4 columns). NEVER merged into central catalog."""
    header, rows, bom_present = read_csv_rows(dict_path)
    errors: List[str] = []
    warnings: List[str] = []

    if len(header) != len(EXPECTED_DICTIONARY_HEADERS) or header != EXPECTED_DICTIONARY_HEADERS:
        errors.append(
            f"Invalid Kamus_Notes header: expected {len(EXPECTED_DICTIONARY_HEADERS)} cols "
            f"{EXPECTED_DICTIONARY_HEADERS}, got {len(header)} cols {header}"
        )
        return {
            "bom_present": bom_present,
            "column_count": len(header),
            "record_count": 0,
            "empty_translation": 0,
            "filled_translation": 0,
            "duplicate_terms": 0,
            "invalid_frequency": 0,
            "status_counts": {},
            "errors": errors,
            "warnings": warnings,
        }

    seen_terms = set()
    dup_terms = 0
    empty_translation = 0
    filled_translation = 0
    invalid_frequency = 0
    status_counter: Counter[str] = Counter()

    for line_no, row in rows:
        if len(row) != len(EXPECTED_DICTIONARY_HEADERS):
            errors.append(
                f"Kamus_Notes row {line_no}: expected {len(EXPECTED_DICTIONARY_HEADERS)} columns, got {len(row)}."
            )
            continue
        term = row[0].strip().lower()
        if term in seen_terms:
            dup_terms += 1
        seen_terms.add(term)

        translation = row[1].strip()
        if translation:
            filled_translation += 1
        else:
            empty_translation += 1

        freq_raw = row[2].strip()
        if freq_raw and not freq_raw.isdigit():
            invalid_frequency += 1

        status_counter[row[3].strip()] += 1

    if empty_translation > 0:
        warnings.append(
            f"Kamus_Notes has {empty_translation} untranslated entries (kept strictly separate as reference only)."
        )
    if invalid_frequency > 0:
        warnings.append(
            f"Kamus_Notes has {invalid_frequency} entries with non-integer Frekuensi Kemunculan (source kept unchanged)."
        )

    return {
        "bom_present": bom_present,
        "column_count": len(header),
        "record_count": len(rows),
        "empty_translation": empty_translation,
        "filled_translation": filled_translation,
        "duplicate_terms": dup_terms,
        "invalid_frequency": invalid_frequency,
        "status_counts": dict(sorted(status_counter.items())),
        "errors": errors,
        "warnings": warnings,
    }


# --- Stage 3: Persistent UUID Manifest ---

def load_or_create_manifest(manifest_path: Path) -> Dict[str, str]:
    if not manifest_path.is_file():
        return {}
    raw = json.loads(manifest_path.read_text(encoding="utf-8"))
    if not isinstance(raw, dict) or "identities" not in raw:
        raise PipelineValidationError(f"Corrupt UUID manifest structure: {manifest_path}")
    identities = raw["identities"]
    if not isinstance(identities, dict):
        raise PipelineValidationError(f"Corrupt UUID manifest identities map: {manifest_path}")
    seen_uuids = set()
    validated: Dict[str, str] = {}
    for code, item_uuid in identities.items():
        if not isinstance(code, str) or not PMTX_REGEX.match(code):
            raise PipelineValidationError(f"Invalid PMTX code in manifest: {code}")
        if not isinstance(item_uuid, str):
            raise PipelineValidationError(f"Invalid UUID in manifest for {code}")
        parsed = uuid.UUID(item_uuid)
        canonical = str(parsed)
        if canonical in seen_uuids:
            raise PipelineValidationError(f"Duplicate UUID {canonical} in manifest.")
        seen_uuids.add(canonical)
        validated[code] = canonical
    return validated


def _extract_existing_uuids_lenient(manifest_path: Path) -> set[str]:
    """Reads any previously stored UUID strings purely to prevent accidental reuse during --reset-manifest."""
    if not manifest_path.is_file():
        return set()
    try:
        raw = json.loads(manifest_path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError):
        return set()
    if not isinstance(raw, dict):
        return set()
    identities = raw.get("identities")
    if not isinstance(identities, dict):
        return set()
    result: set[str] = set()
    for val in identities.values():
        if isinstance(val, str):
            try:
                result.add(str(uuid.UUID(val)))
            except ValueError:
                continue
    return result


def reconcile_uuids(
    records: List[Dict[str, str]],
    existing_manifest: Dict[str, str],
    forbidden_uuids: Optional[set[str]] = None,
) -> Tuple[Dict[str, str], List[Dict[str, str]], int, int, List[str]]:
    """
    Assign permanent UUIDs keyed STRICTLY by ID Parfum (PMTX-###### code).
    Attribute edits (Brand/Nama/Notes/Gender/etc.) never change existing UUIDs.
    Removed codes are retained in the manifest and reported for reconciliation.
    """
    updated = dict(existing_manifest)
    used_uuids = set(updated.values())
    if forbidden_uuids:
        used_uuids.update(forbidden_uuids)
    newly_assigned = 0
    preserved = 0
    items_payload: List[Dict[str, str]] = []
    present_codes = set()

    for rec in records:
        code = rec["ID Parfum"]
        present_codes.add(code)
        if code in updated:
            item_uuid = updated[code]
            preserved += 1
        else:
            candidate = str(uuid.uuid4())
            while candidate in used_uuids:
                candidate = str(uuid.uuid4())
            updated[code] = candidate
            used_uuids.add(candidate)
            item_uuid = candidate
            newly_assigned += 1

        # Strictly 11 columns from Katalog_Pusat + permanent uuid
        items_payload.append(
            {
                "uuid": item_uuid,
                "code": rec["ID Parfum"],
                "brand": rec["Brand"],
                "name": rec["Nama Parfum"],
                "gender": rec["Gender"],
                "family": rec["Karakter / Keluarga Aroma"],
                "top": rec["Top Notes"],
                "middle": rec["Middle Notes"],
                "base": rec["Base Notes"],
                "overall": rec["Keseluruhan Notes"],
                "season": rec["Rekomendasi Musim"],
                "time": rec["Waktu Pemakaian"],
            }
        )

    removed_codes = sorted(code for code in existing_manifest.keys() if code not in present_codes)
    return updated, items_payload, newly_assigned, preserved, removed_codes


def save_manifest(manifest_path: Path, catalog_version: str, identities: Dict[str, str]) -> None:
    manifest_path.parent.mkdir(parents=True, exist_ok=True)
    doc = {
        "schema_version": PAYLOAD_SCHEMA_VERSION,
        "last_catalog_version": catalog_version,
        "updated_at": datetime.now(timezone.utc).isoformat(),
        "total_identities": len(identities),
        "identities": dict(sorted(identities.items())),
    }
    manifest_path.write_text(json.dumps(doc, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


# --- Stage 4: AES-256-GCM Encryption via JDK AesGcmCli ---

def ensure_aes_cli_compiled(script_dir: Path, build_dir: Path) -> Path:
    java_src = script_dir / "AesGcmCli.java"
    if not java_src.is_file():
        raise PipelineValidationError(f"Missing helper source: {java_src}")
    build_dir.mkdir(parents=True, exist_ok=True)
    class_file = build_dir / "AesGcmCli.class"
    if not class_file.is_file() or class_file.stat().st_mtime < java_src.stat().st_mtime:
        subprocess.run(
            ["javac", "-d", str(build_dir), str(java_src)],
            check=True,
        )
    return build_dir


def generate_aes256_key_b64(classpath: Path) -> str:
    proc = subprocess.run(
        ["java", "-cp", str(classpath), "AesGcmCli", "genkey"],
        check=True,
        capture_output=True,
        text=True,
    )
    return proc.stdout.strip()


def encrypt_payload_aes_gcm(
    classpath: Path,
    plaintext_bytes: bytes,
    out_enc_path: Path,
    key_b64: str,
    aad_utf8: str,
) -> Tuple[str, str]:
    """Encrypts plaintext bytes to out_enc_path. Returns (iv_b64, ciphertext_sha256)."""
    with tempfile.NamedTemporaryFile(delete=False) as tmp:
        tmp_path = Path(tmp.name)
        tmp.write(plaintext_bytes)
    try:
        proc = subprocess.run(
            [
                "java",
                "-cp",
                str(classpath),
                "AesGcmCli",
                "encrypt",
                str(tmp_path),
                str(out_enc_path),
                key_b64,
                aad_utf8,
            ],
            check=True,
            capture_output=True,
            text=True,
        )
        iv_b64 = proc.stdout.strip()
        ciphertext_sha256 = hashlib.sha256(out_enc_path.read_bytes()).hexdigest()
        return iv_b64, ciphertext_sha256
    finally:
        if tmp_path.exists():
            # Overwrite temp plaintext buffer before unlinking
            size = tmp_path.stat().st_size
            with tmp_path.open("r+b") as wf:
                wf.write(b"\x00" * size)
                wf.flush()
            tmp_path.unlink(missing_ok=True)


def decrypt_payload_aes_gcm(
    classpath: Path,
    enc_path: Path,
    key_b64: str,
    iv_b64: str,
    aad_utf8: str,
) -> bytes:
    with tempfile.NamedTemporaryFile(delete=False) as tmp:
        tmp_path = Path(tmp.name)
    try:
        subprocess.run(
            [
                "java",
                "-cp",
                str(classpath),
                "AesGcmCli",
                "decrypt",
                str(enc_path),
                str(tmp_path),
                key_b64,
                iv_b64,
                aad_utf8,
            ],
            check=True,
            capture_output=True,
            text=True,
        )
        return tmp_path.read_bytes()
    finally:
        if tmp_path.exists():
            size = tmp_path.stat().st_size
            with tmp_path.open("r+b") as wf:
                wf.write(b"\x00" * size)
                wf.flush()
            tmp_path.unlink(missing_ok=True)


def write_debug_key_kotlin_file(
    kotlin_out_path: Path,
    key_b64: str,
    metadata: Dict[str, object],
    asset_relative_path: str,
    meta_relative_path: str,
) -> None:
    """Writes DEBUG-only key/metadata provider strictly inside src/debug."""
    norm = str(kotlin_out_path).replace("\\", "/")
    if "/src/debug/" not in norm:
        raise PipelineValidationError(
            f"Refusing to write DEBUG key material outside src/debug/: {kotlin_out_path}"
        )
    kotlin_out_path.parent.mkdir(parents=True, exist_ok=True)
    content = f"""package com.sumberbarokah.posparfumrefill.platform.centralcatalog

/**
 * AUTO-GENERATED OLEH tools/catalog_pipeline/generate_central_catalog.py.
 * KHUSUS BUILD DEBUG — JANGAN PERNAH DISALIN KE src/main ATAU src/release.
 *
 * Kunci konten ini hanya dipakai oleh simulator T04-D khusus DEBUG dan bukan kunci produksi.
 */
internal object DebugCentralCatalogKeyMaterial {{
    const val ASSET_PATH: String = "{asset_relative_path}"
    const val META_PATH: String = "{meta_relative_path}"
    const val CATALOG_VERSION: String = "{metadata['catalog_version']}"
    const val ENVIRONMENT: String = "{metadata['environment']}"
    const val SCHEMA_VERSION: Int = {metadata['schema_version']}
    const val RECORD_COUNT: Int = {metadata['record_count']}
    const val COLUMN_COUNT: Int = {metadata['column_count']}
    const val PLAINTEXT_SHA256: String = "{metadata['plaintext_sha256']}"
    const val CIPHERTEXT_SHA256: String = "{metadata['ciphertext_sha256']}"
    const val IV_BASE64: String = "{metadata['iv_b64']}"
    const val AAD_UTF8: String = "{metadata['aad']}"
    const val DEBUG_ONLY_CONTENT_KEY_B64: String = "{key_b64}"
}}
"""
    kotlin_out_path.write_text(content, encoding="utf-8")


# --- Main Orchestration ---

def run_pipeline(args: argparse.Namespace) -> int:
    script_dir = Path(__file__).resolve().parent
    catalog_path = Path(args.catalog_csv).resolve()
    dict_path = Path(args.dictionary_csv).resolve() if args.dictionary_csv else None
    manifest_path = Path(args.manifest).resolve()
    out_dir = Path(args.out_dir).resolve()
    report_path = Path(args.report_out).resolve() if args.report_out else (out_dir / "validation_report.json")
    environment = args.environment.strip().lower()
    if environment not in {"debug", "production"}:
        raise PipelineValidationError(f"Invalid environment '{environment}'. Use debug or production.")

    # Stage 1 & 2: Validate sources
    records, cat_stats = validate_catalog(catalog_path)
    all_errors: List[str] = list(cat_stats["errors"])  # type: ignore[arg-type]
    all_warnings: List[str] = list(cat_stats["warnings"])  # type: ignore[arg-type]

    dict_stats: Optional[Dict[str, object]] = None
    if dict_path is not None:
        dict_stats = validate_dictionary_readonly(dict_path)
        all_errors.extend(dict_stats["errors"])  # type: ignore[arg-type]
        all_warnings.extend(dict_stats["warnings"])  # type: ignore[arg-type]

    if all_errors:
        if args.debug_kotlin_out:
            kt_out = Path(args.debug_kotlin_out).resolve()
            if "/src/debug/" in str(kt_out).replace("\\", "/") and kt_out.exists():
                kt_out.unlink(missing_ok=True)
        report_path.parent.mkdir(parents=True, exist_ok=True)
        fail_report = {
            "status": "FAILED",
            "errors": all_errors,
            "warnings": all_warnings,
            "catalog_csv": str(catalog_path),
            "kamus_notes_csv": str(dict_path) if dict_path else None,
        }
        report_path.write_text(json.dumps(fail_report, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
        print("VALIDATION FAILED:", file=sys.stderr)
        for err in all_errors:
            print(f"  - {err}", file=sys.stderr)
        return 1

    # Stage 3: UUID Manifest Reconciliation
    if args.reset_manifest:
        forbidden_uuids = _extract_existing_uuids_lenient(manifest_path)
        existing_manifest = {}
    else:
        forbidden_uuids = None
        existing_manifest = load_or_create_manifest(manifest_path)
    updated_manifest, items_payload, newly_assigned, preserved, removed_codes = reconcile_uuids(
        records, existing_manifest, forbidden_uuids=forbidden_uuids
    )
    if args.reset_manifest:
        all_warnings.append(
            f"UUID manifest reset requested: {newly_assigned} fresh unique UUIDs assigned from scratch."
        )
    if removed_codes:
        all_warnings.append(
            f"{len(removed_codes)} previously manifested IDs are absent in this CSV (retained in manifest for reconciliation)."
        )

    payload_obj = {
        "schema_version": PAYLOAD_SCHEMA_VERSION,
        "catalog_version": args.catalog_version,
        "record_count": len(items_payload),
        "column_count": len(EXPECTED_CATALOG_HEADERS),
        "items": items_payload,
    }
    plaintext_bytes = json.dumps(payload_obj, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    plaintext_sha256 = hashlib.sha256(plaintext_bytes).hexdigest()

    # Build Validation Report
    report = ValidationReport(
        catalog_csv=catalog_path.name,
        catalog_record_count=len(records),
        catalog_column_count=int(cat_stats["column_count"]),  # type: ignore[arg-type]
        catalog_bom_present=bool(cat_stats["bom_present"]),
        empty_counts=cat_stats["empty_counts"],  # type: ignore[arg-type]
        whitespace_issues=int(cat_stats["whitespace_issues"]),  # type: ignore[arg-type]
        gender_distribution=cat_stats["gender_distribution"],  # type: ignore[arg-type]
        notes_presence_matrix=cat_stats["notes_presence_matrix"],  # type: ignore[arg-type]
        duplicate_brand_name_groups=cat_stats["duplicate_brand_name_groups"],  # type: ignore[arg-type]
        duplicate_brand_name_gender_groups=cat_stats["duplicate_brand_name_gender_groups"],  # type: ignore[arg-type]
        missing_all_notes_codes=cat_stats["missing_all_notes_codes"],  # type: ignore[arg-type]
        missing_family_codes=cat_stats["missing_family_codes"],  # type: ignore[arg-type]
        kamus_notes_csv=dict_path.name if dict_path else None,
        kamus_notes_record_count=int(dict_stats["record_count"]) if dict_stats else None,  # type: ignore[arg-type]
        kamus_notes_column_count=int(dict_stats["column_count"]) if dict_stats else None,  # type: ignore[arg-type]
        kamus_notes_bom_present=bool(dict_stats["bom_present"]) if dict_stats else None,
        kamus_notes_empty_translation=int(dict_stats["empty_translation"]) if dict_stats else None,  # type: ignore[arg-type]
        kamus_notes_filled_translation=int(dict_stats["filled_translation"]) if dict_stats else None,  # type: ignore[arg-type]
        kamus_notes_duplicate_terms=int(dict_stats["duplicate_terms"]) if dict_stats else None,  # type: ignore[arg-type]
        kamus_notes_invalid_frequency=int(dict_stats["invalid_frequency"]) if dict_stats else None,  # type: ignore[arg-type]
        kamus_notes_status_counts=dict_stats["status_counts"] if dict_stats else None,  # type: ignore[arg-type]
        manifest_reset=bool(args.reset_manifest),
        removed_manifest_codes=removed_codes,
        newly_assigned_codes=newly_assigned,
        preserved_existing_codes=preserved,
        errors=[],
        warnings=all_warnings,
    )

    if args.validate_only:
        report_path.parent.mkdir(parents=True, exist_ok=True)
        report_path.write_text(json.dumps(report.to_dict(), indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
        print(f"VALIDATION PASSED ({len(records)} records, 11 cols). Report: {report_path}")
        return 0

    # Stage 4: Encrypt AES-256-GCM
    tmp_classes_dir = Path(tempfile.mkdtemp(prefix="pos_aes_cli_"))
    try:
        classpath = ensure_aes_cli_compiled(script_dir, tmp_classes_dir)
        key_b64: Optional[str] = None
        if args.key_b64:
            key_b64 = args.key_b64.strip()
        elif args.key_env:
            key_b64 = os.environ.get(args.key_env, "").strip()
        elif environment == "debug" and args.generate_debug_key:
            key_b64 = generate_aes256_key_b64(classpath)
        if not key_b64:
            raise PipelineValidationError(
                "Encryption key required (--key-b64, --key-env, or --generate-debug-key for debug only)."
            )

        out_dir.mkdir(parents=True, exist_ok=True)
        enc_filename = f"central_catalog_{environment}.enc"
        meta_filename = f"central_catalog_{environment}_meta.json"
        enc_path = out_dir / enc_filename
        meta_path = out_dir / meta_filename
        aad_utf8 = f"{args.catalog_version}|{environment}|{len(items_payload)}|{plaintext_sha256}"

        iv_b64, ciphertext_sha256 = encrypt_payload_aes_gcm(
            classpath=classpath,
            plaintext_bytes=plaintext_bytes,
            out_enc_path=enc_path,
            key_b64=key_b64,
            aad_utf8=aad_utf8,
        )

        # Round-trip self-check before committing manifest
        roundtrip_bytes = decrypt_payload_aes_gcm(
            classpath=classpath,
            enc_path=enc_path,
            key_b64=key_b64,
            iv_b64=iv_b64,
            aad_utf8=aad_utf8,
        )
        if hashlib.sha256(roundtrip_bytes).hexdigest() != plaintext_sha256:
            enc_path.unlink(missing_ok=True)
            raise PipelineValidationError("AES-GCM round-trip checksum mismatch!")

        # Stage 5: Save Manifest, Metadata, Report, and optional DEBUG Kotlin constant
        save_manifest(manifest_path, args.catalog_version, updated_manifest)

        metadata = {
            "schema_version": PAYLOAD_SCHEMA_VERSION,
            "catalog_version": args.catalog_version,
            "environment": environment,
            "record_count": len(items_payload),
            "column_count": len(EXPECTED_CATALOG_HEADERS),
            "cipher": "AES/GCM/NoPadding",
            "key_bits": 256,
            "tag_bits": 128,
            "iv_b64": iv_b64,
            "aad": aad_utf8,
            "plaintext_sha256": plaintext_sha256,
            "ciphertext_sha256": ciphertext_sha256,
            "ciphertext_bytes": enc_path.stat().st_size,
            "generated_at": datetime.now(timezone.utc).isoformat(),
            "kamus_notes_record_count": dict_stats["record_count"] if dict_stats else None,
            "kamus_notes_column_count": dict_stats["column_count"] if dict_stats else None,
            "warnings_count": len(all_warnings),
        }
        meta_path.write_text(json.dumps(metadata, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

        report_path.parent.mkdir(parents=True, exist_ok=True)
        report_path.write_text(json.dumps(report.to_dict(), indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

        if args.debug_kotlin_out:
            if environment != "debug":
                raise PipelineValidationError("--debug-kotlin-out is strictly forbidden for non-debug builds.")
            write_debug_key_kotlin_file(
                kotlin_out_path=Path(args.debug_kotlin_out).resolve(),
                key_b64=key_b64,
                metadata=metadata,
                asset_relative_path=f"central_catalog/{enc_filename}",
                meta_relative_path=f"central_catalog/{meta_filename}",
            )

        print(
            f"SUCCESS: Generated {enc_filename} ({metadata['ciphertext_bytes']} bytes, "
            f"{metadata['record_count']} records, 11 cols, sha256={ciphertext_sha256[:12]}...)"
        )
        return 0
    finally:
        shutil.rmtree(tmp_classes_dir, ignore_errors=True)


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="T15 Central Catalog Regeneration & Encryption Pipeline")
    parser.add_argument("--catalog-csv", required=True, help="Path to Katalog_Pusat CSV (11 columns).")
    parser.add_argument("--dictionary-csv", default=None, help="Optional path to Kamus_Notes CSV (4 cols, read-only reference).")
    parser.add_argument("--manifest", required=True, help="Path to persistent UUID manifest JSON.")
    parser.add_argument("--reset-manifest", action="store_true", help="Discard previous manifest entries and generate fresh unique UUIDs for all catalog IDs.")
    parser.add_argument("--out-dir", required=True, help="Output directory for encrypted .enc asset & metadata.")
    parser.add_argument("--report-out", default=None, help="Output path for validation report JSON.")
    parser.add_argument("--catalog-version", required=True, help="Semantic version tag for this catalog build.")
    parser.add_argument("--environment", choices=["debug", "production"], default="debug")
    parser.add_argument("--key-b64", default=None, help="Base64 256-bit AES key (external secret injection).")
    parser.add_argument("--key-env", default=None, help="Environment variable holding Base64 256-bit AES key.")
    parser.add_argument("--generate-debug-key", action="store_true", help="Generate random DEBUG-only key.")
    parser.add_argument("--debug-kotlin-out", default=None, help="Optional output path strictly under src/debug/ for DebugCentralCatalogKeyMaterial.kt.")
    parser.add_argument("--validate-only", action="store_true", help="Run validation and manifest check without encrypting.")
    return parser


def main() -> int:
    parser = build_parser()
    args = parser.parse_args()
    try:
        return run_pipeline(args)
    except PipelineValidationError as exc:
        print(f"PIPELINE ERROR: {exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
