#!/usr/bin/env python3
"""Unit tests for the development-only T21/T22-KB IFF knowledge importer."""

from __future__ import annotations

import csv
import json
import sqlite3
import tempfile
import unittest
from pathlib import Path

import sys

PIPELINE_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(PIPELINE_DIR))

import import_iff_knowledge as imp  # noqa: E402


class IffKnowledgePipelineTest(unittest.TestCase):
    def setUp(self) -> None:
        self.tmp = Path(tempfile.mkdtemp(prefix="iff_kb_pipe_"))
        self.sources_json = self.tmp / "sources.json"
        self.items_csv = self.tmp / "items.csv"
        self.items_jsonl = self.tmp / "items.jsonl"
        self.out_db = self.tmp / "fragrance_knowledge.db"
        self.out_meta = self.tmp / "fragrance_knowledge_meta.json"
        self.report_json = self.tmp / "report.json"

    def tearDown(self) -> None:
        import shutil

        shutil.rmtree(self.tmp, ignore_errors=True)

    def _write_sources(self, rights: str = "PUBLIC_FACTS_ONLY", publisher: str = "IFF", edition: str = "14th Edition") -> str:
        src_id = "11111111-1111-4111-8111-111111111111"
        payload = [
            {
                "id": src_id,
                "publisher": publisher,
                "document_title": "Fragrance Ingredients Perfumer’s Compendium",
                "edition": edition,
                "source_version": "14",
                "rights_status": rights,
                "source_locator": "Section A",
                "reviewed_at": 1800000000000,
                "dataset_version": "iff-14th-test-1.0.0",
            }
        ]
        self.sources_json.write_text(json.dumps(payload), encoding="utf-8")
        return src_id

    def _write_csv_items(self, rows: list[list[str]]) -> None:
        with self.items_csv.open("w", encoding="utf-8-sig", newline="") as f:
            writer = csv.writer(f)
            writer.writerow(imp.EXPECTED_CSV_HEADERS)
            writer.writerows(rows)

    def test_valid_import_normalizes_preserves_nulls_and_enforces_readonly_triggers(self) -> None:
        src_id = self._write_sources(rights="PUBLIC_FACTS_ONLY")
        self._write_csv_items(
            [
                [
                    "",
                    src_id,
                    "Linalool   Synthetic",
                    "linalool;  3,7-dimethylocta-1,6-dien-3-ol ; linalool",
                    "",
                    "Floral",
                    "",
                    "Top",
                    "CAS 78-70-6",
                    "p. 101",
                    "VERIFIED",
                    "1",
                ],
                [
                    "22222222-2222-4222-8222-222222222222",
                    src_id,
                    "Iso E Super",
                    "",
                    "",
                    "Woody",
                    "",
                    "",
                    "",
                    "p. 88",
                    "INCOMPLETE",
                    "1",
                ],
            ]
        )
        result = imp.run_import(
            sources_json=self.sources_json,
            items_file=self.items_csv,
            out_db=self.out_db,
            out_meta=self.out_meta,
            report_out=self.report_json,
            mode="distribution",
            confirm_distribution_rights=True,
        )
        self.assertEqual(2, result["meta"]["item_count"])
        self.assertEqual(imp.ROOM_IDENTITY_HASH, result["meta"]["room_identity_hash"])

        conn = sqlite3.connect(str(self.out_db))
        try:
            rows = conn.execute(
                "SELECT ingredient_name, synonyms, olfactive_description, verification_status FROM fragrance_knowledge_item ORDER BY ingredient_name"
            ).fetchall()
            self.assertEqual(2, len(rows))
            # Blank olfactive_description kept strictly NULL
            self.assertIsNone(rows[0][2])
            self.assertEqual("INCOMPLETE", rows[0][3])
            self.assertEqual("Linalool Synthetic", rows[1][0])
            self.assertEqual("linalool; 3,7-dimethylocta-1,6-dien-3-ol", rows[1][1])

            # Runtime read-only triggers reject INSERT/UPDATE/DELETE
            with self.assertRaises(sqlite3.IntegrityError):
                conn.execute("DELETE FROM fragrance_knowledge_item")
        finally:
            conn.close()

    def test_rejects_second_compendium_publisher_pdf_and_unlicensed_distribution(self) -> None:
        self._write_sources(rights="PUBLIC_FACTS_ONLY", publisher="OtherPublisher")
        self._write_csv_items([])
        with self.assertRaises(imp.KnowledgeImportError):
            imp.run_import(self.sources_json, self.items_csv, self.out_db, self.out_meta)

        src_id = self._write_sources(rights="NOT_ALLOWED", publisher="IFF")
        self._write_csv_items([[ "", src_id, "Bergamot", "", "", "Citrus", "", "", "", "p. 1", "VERIFIED", "1" ]])
        with self.assertRaises(imp.KnowledgeImportError):
            imp.run_import(
                self.sources_json,
                self.items_csv,
                self.out_db,
                self.out_meta,
                mode="distribution",
                confirm_distribution_rights=True,
            )

        fake_pdf = self.tmp / "compendium.pdf"
        fake_pdf.write_bytes(b"%PDF-1.4")
        self._write_sources(rights="PUBLIC_FACTS_ONLY", publisher="IFF")
        with self.assertRaises(imp.KnowledgeImportError):
            imp.run_import(self.sources_json, fake_pdf, self.out_db, self.out_meta)

    def test_rejects_duplicate_unless_conflict_and_enforces_metadata_only_prose_rule(self) -> None:
        src_id = self._write_sources(rights="METADATA_ONLY")
        self._write_csv_items(
            [
                ["", src_id, "Ambrox", "", "Protected verbatim prose", "Amber", "", "", "", "p. 10", "VERIFIED", "1"]
            ]
        )
        with self.assertRaises(imp.KnowledgeImportError):
            imp.run_import(
                self.sources_json,
                self.items_csv,
                self.out_db,
                self.out_meta,
                mode="distribution",
                confirm_distribution_rights=True,
            )

        # Stripping prose under METADATA_ONLY leaves only metadata + NULL prose
        res = imp.run_import(
            self.sources_json,
            self.items_csv,
            self.out_db,
            self.out_meta,
            mode="distribution",
            confirm_distribution_rights=True,
            strip_protected_prose_for_metadata_only=True,
        )
        self.assertEqual(1, res["meta"]["item_count"])
        conn = sqlite3.connect(str(self.out_db))
        try:
            prose = conn.execute("SELECT olfactive_description FROM fragrance_knowledge_item").fetchone()[0]
            self.assertIsNone(prose)
        finally:
            conn.close()

        # Duplicate non-CONFLICT ingredient rejected
        self._write_sources(rights="PUBLIC_FACTS_ONLY")
        self._write_csv_items(
            [
                ["", src_id, "Cedrol", "", "", "Woody", "", "", "", "p. 10", "VERIFIED", "1"],
                ["", src_id, "cedrol", "", "", "Woody", "", "", "", "p. 11", "VERIFIED", "1"],
            ]
        )
        with self.assertRaises(imp.KnowledgeImportError):
            imp.run_import(self.sources_json, self.items_csv, self.out_db, self.out_meta)


if __name__ == "__main__":
    unittest.main()
