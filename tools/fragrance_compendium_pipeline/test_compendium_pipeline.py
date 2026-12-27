#!/usr/bin/env python3
"""Unit tests for the development-only T21/T22-KB original Local Fragrance Compendium pipeline."""

from __future__ import annotations

import json
import sqlite3
import tempfile
import unittest
from pathlib import Path

import build_compendium_asset as builder


def _sample_valid_payload() -> dict:
    return {
        "sources": [
            {
                "source_id": "src-chem-test",
                "publisher_or_contributor": "Synthetic Test Chemistry Registry",
                "title": "Test Chemistry Entry",
                "dataset_or_edition": "Ed 1",
                "version_or_date": "2026-12-01",
                "source_identifier": "TEST-ID-001",
                "source_url": None,
                "license_name": "CC0-1.0",
                "usage_rights_status": "ALLOWED",
                "reviewed_at": "2026-12-27T00:00:00Z",
            },
            {
                "source_id": "src-olf-test",
                "publisher_or_contributor": "Synthetic Test Olfactory Panel",
                "title": "Internal Lab Panel Notes",
                "dataset_or_edition": "Lab Run 1",
                "version_or_date": "2026-12-15",
                "source_identifier": "LAB-01",
                "source_url": "https://example.org/lab-01",
                "license_name": "Project Original",
                "usage_rights_status": "ALLOWED",
                "reviewed_at": "2026-12-27T00:00:00Z",
            },
        ],
        "materials": [
            {
                "material_id": "mat-test-1",
                "preferred_name": "Test Material Alpha",
                "material_type": "AROMA_CHEMICAL",
                "chemical_identity_status": "VERIFIED",
                "record_status": "ACTIVE",
            }
        ],
        "material_names": [
            {
                "id": "nm-1",
                "material_id": "mat-test-1",
                "name": "Test Material Alpha",
                "language": "en",
                "name_type": "PREFERRED",
                "verification_status": "VERIFIED",
            },
            {
                "id": "nm-2",
                "material_id": "mat-test-1",
                "name": "Alpha Syn",
                "language": "en",
                "name_type": "SYNONYM",
                "verification_status": "VERIFIED",
            },
        ],
        "claims": [
            {
                "claim_id": "clm-1",
                "material_id": "mat-test-1",
                "claim_type": "CHEMICAL_IDENTITY",
                "claim_value": "Formula C10H18O (fixture only)",
                "claim_status": "VERIFIED",
                "reviewed_at": "2026-12-27T00:00:00Z",
            },
            {
                "claim_id": "clm-2",
                "material_id": "mat-test-1",
                "claim_type": "OLFACTORY_CHARACTER",
                "claim_value": "Conflicting fixture description",
                "claim_status": "CONFLICT",
                "reviewed_at": "2026-12-27T00:00:00Z",
            },
        ],
        "claim_evidence": [
            {
                "evidence_id": "ev-1",
                "claim_id": "clm-1",
                "source_id": "src-chem-test",
                "locator": "Row 1",
                "evidence_note": "Unit test fixture only",
                "access_date": "2026-12-27",
                "verification_status": "VERIFIED",
            },
            {
                "evidence_id": "ev-2",
                "claim_id": "clm-2",
                "source_id": "src-olf-test",
                "locator": "Note A",
                "evidence_note": "Conflict fixture",
                "access_date": "2026-12-27",
                "verification_status": "CONFLICT",
            },
        ],
    }


class CompendiumPipelineTest(unittest.TestCase):

    def test_builds_valid_empty_asset(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            out_dir = Path(tmp) / "out"
            rc = builder.main([
                "--out-dir", str(out_dir),
                "--dataset-version", "0.0.0-empty",
                "--release-status", "EMPTY_DRAFT",
                "--created-at", "2026-12-27T00:00:00Z",
                "--allow-empty",
            ])
            self.assertEqual(rc, 0)
            db_file = out_dir / builder.DB_FILE_NAME
            meta_file = out_dir / builder.META_FILE_NAME
            self.assertTrue(db_file.is_file())
            self.assertTrue(meta_file.is_file())

            meta = json.loads(meta_file.read_text(encoding="utf-8"))
            self.assertEqual(meta["material_count"], 0)
            self.assertEqual(meta["release_status"], "EMPTY_DRAFT")
            self.assertEqual(meta["db_sha256"], builder.compute_file_sha256(db_file))

            conn = sqlite3.connect(str(db_file))
            try:
                tables = {r[0] for r in conn.execute("SELECT name FROM sqlite_master WHERE type='table'")}
                self.assertTrue({
                    "kb_dataset_metadata",
                    "kb_material",
                    "kb_material_name",
                    "kb_claim",
                    "kb_source",
                    "kb_claim_evidence",
                }.issubset(tables))
                row = conn.execute("SELECT content_hash, release_status FROM kb_dataset_metadata").fetchone()
                self.assertEqual(row[0], meta["content_hash"])
                self.assertEqual(row[1], "EMPTY_DRAFT")
            finally:
                conn.close()

    def test_rejects_disallowed_rights_and_iff_sources(self) -> None:
        for bad_rights in ["PENDING_REVIEW", "METADATA_ONLY", "NOT_ALLOWED"]:
            payload = _sample_valid_payload()
            payload["sources"][0]["usage_rights_status"] = bad_rights
            with self.assertRaises(builder.CompendiumValidationError):
                builder.validate_compendium_payload(payload, "d1", "1.0.0", "DRAFT", allow_empty=False)

        for bad_pub in ["IFF", "International Flavors & Fragrances, Inc."]:
            payload = _sample_valid_payload()
            payload["sources"][0]["publisher_or_contributor"] = bad_pub
            with self.assertRaises(builder.CompendiumValidationError):
                builder.validate_compendium_payload(payload, "d1", "1.0.0", "DRAFT", allow_empty=False)

    def test_rejects_missing_provenance_and_orphan_claims(self) -> None:
        no_id_url = _sample_valid_payload()
        no_id_url["sources"][0]["source_identifier"] = None
        no_id_url["sources"][0]["source_url"] = None
        with self.assertRaises(builder.CompendiumValidationError):
            builder.validate_compendium_payload(no_id_url, "d1", "1.0.0", "DRAFT", allow_empty=False)

        orphan_claim = _sample_valid_payload()
        orphan_claim["claim_evidence"] = [orphan_claim["claim_evidence"][0]]
        with self.assertRaises(builder.CompendiumValidationError):
            builder.validate_compendium_payload(orphan_claim, "d1", "1.0.0", "DRAFT", allow_empty=False)

    def test_rejects_pubchem_for_olfactory_and_duplicate_materials(self) -> None:
        pubchem_olf = _sample_valid_payload()
        pubchem_olf["sources"][1]["publisher_or_contributor"] = "NCBI PubChem"
        with self.assertRaises(builder.CompendiumValidationError):
            builder.validate_compendium_payload(pubchem_olf, "d1", "1.0.0", "DRAFT", allow_empty=False)

        dup_mat = _sample_valid_payload()
        dup_mat["materials"].append({
            "material_id": "mat-test-2",
            "preferred_name": "  test material alpha ",
            "material_type": "AROMA_CHEMICAL",
            "chemical_identity_status": "UNKNOWN",
            "record_status": "DRAFT",
        })
        with self.assertRaises(builder.CompendiumValidationError):
            builder.validate_compendium_payload(dup_mat, "d1", "1.0.0", "DRAFT", allow_empty=False)

    def test_rejects_safety_claim_types_and_preserves_conflict_status(self) -> None:
        bad_type = _sample_valid_payload()
        bad_type["claims"][0]["claim_type"] = "SAFE_DOSE"
        with self.assertRaises(builder.CompendiumValidationError):
            builder.validate_compendium_payload(bad_type, "d1", "1.0.0", "DRAFT", allow_empty=False)

        valid = builder.validate_compendium_payload(_sample_valid_payload(), "d1", "1.0.0", "DRAFT", allow_empty=False)
        statuses = {c["claim_id"]: c["claim_status"] for c in valid["claims"]}
        self.assertEqual(statuses["clm-2"], "CONFLICT")

    def test_rejects_non_json_input_and_empty_without_flag(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            fake_pdf = Path(tmp) / "source.pdf"
            fake_pdf.write_bytes(b"%PDF-1.4")
            self.assertEqual(
                builder.main(["--input-json", str(fake_pdf), "--out-dir", str(Path(tmp) / "out")]),
                2,
            )
            self.assertEqual(
                builder.main(["--out-dir", str(Path(tmp) / "out")]),
                2,
            )


if __name__ == "__main__":
    unittest.main()
