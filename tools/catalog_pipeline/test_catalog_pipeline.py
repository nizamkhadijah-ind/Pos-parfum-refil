#!/usr/bin/env python3
"""Unit tests for the T15 central catalog regeneration & encryption pipeline."""

from __future__ import annotations

import csv
import hashlib
import json
import shutil
import subprocess
import sys
import tempfile
import unittest
import uuid
from datetime import datetime, timezone
from pathlib import Path

PIPELINE_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(PIPELINE_DIR))

import generate_central_catalog as pipe  # noqa: E402


def _write_csv(path: Path, header: list[str], rows: list[list[str]], bom: bool = True) -> None:
    encoding = "utf-8-sig" if bom else "utf-8"
    with path.open("w", encoding=encoding, newline="") as f:
        writer = csv.writer(f)
        writer.writerow(header)
        writer.writerows(rows)


def _sample_catalog_rows() -> list[list[str]]:
    return [
        [
            "PMTX-000001",
            "Brand A",
            "Parfum Satu",
            "unisex",
            "Fresh | Citrus",
            "Bergamot",
            "Lavender",
            "Musk",
            "",
            "Siang",
            "Pagi",
        ],
        [
            "PMTX-000002",
            "Brand B",
            "Parfum Dua",
            "female",
            "Floral",
            "Rose",
            "Jasmine",
            "Amber",
            "Rose, Jasmine, Amber",
            "Panas",
            "Malam",
        ],
    ]


def _sample_dict_rows() -> list[list[str]]:
    return [
        ["Bergamot", "Bergamot", "42", "Terjemahan awal — perlu tinjauan"],
        ["Oud", "", "15", "Belum diterjemahkan / perlu tinjauan"],
    ]


class CatalogPipelineTest(unittest.TestCase):
    def setUp(self) -> None:
        self.tmp = Path(tempfile.mkdtemp(prefix="t15_pipe_test_"))
        self.cat_csv = self.tmp / "Katalog_Pusat.csv"
        self.dict_csv = self.tmp / "Kamus_Notes.csv"
        self.manifest = self.tmp / "manifest.json"
        self.out_dir = self.tmp / "out"
        self.report_path = self.tmp / "report.json"

    def tearDown(self) -> None:
        shutil.rmtree(self.tmp, ignore_errors=True)

    def _run_cli(self, extra_args: list[str]) -> subprocess.CompletedProcess[str]:
        cmd = [
            sys.executable,
            str(PIPELINE_DIR / "generate_central_catalog.py"),
            "--catalog-csv",
            str(self.cat_csv),
            "--dictionary-csv",
            str(self.dict_csv),
            "--manifest",
            str(self.manifest),
            "--out-dir",
            str(self.out_dir),
            "--report-out",
            str(self.report_path),
            *extra_args,
        ]
        return subprocess.run(cmd, capture_output=True, text=True)

    def test_valid_regeneration_keeps_uuids_stable_and_preserves_11_columns_verbatim(self) -> None:
        sample_rows = _sample_catalog_rows()
        _write_csv(self.cat_csv, pipe.EXPECTED_CATALOG_HEADERS, sample_rows)
        _write_csv(self.dict_csv, pipe.EXPECTED_DICTIONARY_HEADERS, _sample_dict_rows())

        debug_kt = self.tmp / "app/src/debug/java/com/sumberbarokah/posparfumrefill/platform/centralcatalog/DebugCentralCatalogKeyMaterial.kt"
        res1 = self._run_cli([
            "--catalog-version", "2.0.0",
            "--environment", "debug",
            "--generate-debug-key",
            "--debug-kotlin-out", str(debug_kt),
        ])
        self.assertEqual(res1.returncode, 0, res1.stderr)

        manifest1 = json.loads(self.manifest.read_text(encoding="utf-8"))["identities"]
        self.assertEqual(set(manifest1.keys()), {"PMTX-000001", "PMTX-000002"})
        self.assertEqual(len(set(manifest1.values())), 2)

        enc_path = self.out_dir / "central_catalog_debug.enc"
        meta1 = json.loads((self.out_dir / "central_catalog_debug_meta.json").read_text(encoding="utf-8"))
        self.assertEqual(meta1["record_count"], 2)
        self.assertEqual(meta1["column_count"], 11)
        self.assertEqual(meta1["kamus_notes_record_count"], 2)
        self.assertEqual(meta1["kamus_notes_column_count"], 4)
        self.assertEqual(meta1["ciphertext_sha256"], hashlib.sha256(enc_path.read_bytes()).hexdigest())

        kt_text = debug_kt.read_text(encoding="utf-8")
        for required_const in (
            'const val META_PATH: String = "central_catalog/central_catalog_debug_meta.json"',
            'const val ASSET_PATH: String = "central_catalog/central_catalog_debug.enc"',
            'const val CATALOG_VERSION: String = "2.0.0"',
            f'const val CIPHERTEXT_SHA256: String = "{meta1["ciphertext_sha256"]}"',
            "const val DEBUG_ONLY_CONTENT_KEY_B64: String =",
        ):
            self.assertIn(required_const, kt_text)

        # Extract key and decrypt payload to assert exact 11-column preservation & zero dictionary merge
        key_line = [ln for ln in kt_text.splitlines() if "DEBUG_ONLY_CONTENT_KEY_B64" in ln][0]
        key_b64 = key_line.split('"')[1]
        classes_dir = self.tmp / "classes"
        cp = pipe.ensure_aes_cli_compiled(PIPELINE_DIR, classes_dir)
        plaintext = pipe.decrypt_payload_aes_gcm(cp, enc_path, key_b64, meta1["iv_b64"], meta1["aad"])
        payload = json.loads(plaintext.decode("utf-8"))

        self.assertEqual(payload["record_count"], 2)
        self.assertEqual(payload["column_count"], 11)
        expected_item_keys = {
            "uuid",
            "code",
            "brand",
            "name",
            "gender",
            "family",
            "top",
            "middle",
            "base",
            "overall",
            "season",
            "time",
        }
        for raw_row, item in zip(sample_rows, payload["items"]):
            self.assertEqual(set(item.keys()), expected_item_keys)
            self.assertEqual(item["uuid"], manifest1[raw_row[0]])
            self.assertEqual(item["code"], raw_row[0])
            self.assertEqual(item["brand"], raw_row[1])
            self.assertEqual(item["name"], raw_row[2])
            self.assertEqual(item["gender"], raw_row[3])
            self.assertEqual(item["family"], raw_row[4])
            self.assertEqual(item["top"], raw_row[5])
            self.assertEqual(item["middle"], raw_row[6])
            self.assertEqual(item["base"], raw_row[7])
            self.assertEqual(item["overall"], raw_row[8])
            self.assertEqual(item["season"], raw_row[9])
            self.assertEqual(item["time"], raw_row[10])

        # Edit Brand, Name, and Notes while preserving PMTX-###### codes -> UUID MUST stay identical
        edited = _sample_catalog_rows()
        edited[0][1] = "Brand A Corrected"
        edited[0][2] = "Parfum Satu Revised"
        edited[0][5] = "Lemon, Mint"
        _write_csv(self.cat_csv, pipe.EXPECTED_CATALOG_HEADERS, edited)

        res2 = self._run_cli(["--catalog-version", "2.1.0", "--environment", "debug", "--generate-debug-key"])
        self.assertEqual(res2.returncode, 0, res2.stderr)
        manifest2 = json.loads(self.manifest.read_text(encoding="utf-8"))["identities"]
        self.assertEqual(manifest1, manifest2)

        report2 = json.loads(self.report_path.read_text(encoding="utf-8"))
        self.assertTrue(report2["separated_sources_confirmed"])
        self.assertFalse(report2["manifest_reset"])
        self.assertEqual(report2["preserved_existing_codes"], 2)
        self.assertEqual(report2["newly_assigned_codes"], 0)
        self.assertEqual(report2["kamus_notes_column_count"], 4)
        self.assertEqual(report2["kamus_notes_empty_translation"], 1)
        self.assertEqual(report2["kamus_notes_filled_translation"], 1)
        self.assertEqual(report2["kamus_notes_invalid_frequency"], 0)

    def test_reset_manifest_replaces_old_3000_style_ids_with_fresh_unique_uuids(self) -> None:
        old_uuids = [str(uuid.uuid4()), str(uuid.uuid4())]
        legacy_manifest = {
            "schema_version": 1,
            "last_catalog_version": "2026.12.22-dev.1",
            "updated_at": datetime.now(timezone.utc).isoformat(),
            "total_identities": 2,
            "identities": {
                "PMTX000001": old_uuids[0],
                "PMTX000002": old_uuids[1],
            },
        }
        self.manifest.write_text(json.dumps(legacy_manifest, indent=2), encoding="utf-8")

        _write_csv(self.cat_csv, pipe.EXPECTED_CATALOG_HEADERS, _sample_catalog_rows())
        _write_csv(self.dict_csv, pipe.EXPECTED_DICTIONARY_HEADERS, _sample_dict_rows())

        # Without --reset-manifest, legacy PMTX000001 keys in manifest are rejected
        res_fail = self._run_cli(["--catalog-version", "2.0.0", "--environment", "debug", "--generate-debug-key"])
        self.assertNotEqual(res_fail.returncode, 0)
        self.assertIn("Invalid PMTX code in manifest", res_fail.stderr)

        # With --reset-manifest, manifest is wiped and fresh unique UUIDs generated with zero reuse
        res_ok = self._run_cli([
            "--catalog-version", "2.0.0",
            "--environment", "debug",
            "--generate-debug-key",
            "--reset-manifest",
        ])
        self.assertEqual(res_ok.returncode, 0, res_ok.stderr)
        new_manifest = json.loads(self.manifest.read_text(encoding="utf-8"))
        self.assertEqual(new_manifest["total_identities"], 2)
        new_ids = new_manifest["identities"]
        self.assertEqual(set(new_ids.keys()), {"PMTX-000001", "PMTX-000002"})
        self.assertEqual(set(new_ids.values()).intersection(set(old_uuids)), set())

        report = json.loads(self.report_path.read_text(encoding="utf-8"))
        self.assertTrue(report["manifest_reset"])
        self.assertEqual(report["newly_assigned_codes"], 2)
        self.assertEqual(report["preserved_existing_codes"], 0)

    def test_pmtx_hyphenated_id_validation_rejects_malformed_ids(self) -> None:
        self.assertIsNotNone(pipe.PMTX_REGEX.match("PMTX-000001"))
        self.assertIsNotNone(pipe.PMTX_REGEX.match("PMTX-004577"))
        for bad_id in ("PMTX000001", "PMTX-12345", "PMTX-1234567", "pmtx-000001", "PMTX-ABCDEF", ""):
            self.assertIsNone(pipe.PMTX_REGEX.match(bad_id), f"Should reject {bad_id!r}")

        rows = _sample_catalog_rows()
        rows[0][0] = "PMTX000001"
        _write_csv(self.cat_csv, pipe.EXPECTED_CATALOG_HEADERS, rows)
        _write_csv(self.dict_csv, pipe.EXPECTED_DICTIONARY_HEADERS, _sample_dict_rows())

        res = self._run_cli(["--catalog-version", "2.0.0", "--environment", "debug", "--generate-debug-key"])
        self.assertNotEqual(res.returncode, 0)
        self.assertIn("^PMTX-\\d{6}$", res.stderr)
        self.assertFalse((self.out_dir / "central_catalog_debug.enc").exists())

    def test_malformed_catalog_and_legacy_5col_dictionary_headers_halt_pipeline(self) -> None:
        bad_header = pipe.EXPECTED_CATALOG_HEADERS + ["Extra Col"]
        _write_csv(self.cat_csv, bad_header, [r + ["x"] for r in _sample_catalog_rows()])
        _write_csv(self.dict_csv, pipe.EXPECTED_DICTIONARY_HEADERS, _sample_dict_rows())

        res = self._run_cli(["--catalog-version", "2.0.0", "--environment", "debug", "--generate-debug-key"])
        self.assertNotEqual(res.returncode, 0)
        self.assertFalse((self.out_dir / "central_catalog_debug.enc").exists())
        report = json.loads(self.report_path.read_text(encoding="utf-8"))
        self.assertEqual(report["status"], "FAILED")

        # Old 5-column Kamus_Aroma header must be rejected
        old_dict_header = ["Nama Asli", "Padanan Indonesia", "Kategori Ditemukan", "Status", "Catatan"]
        _write_csv(self.cat_csv, pipe.EXPECTED_CATALOG_HEADERS, _sample_catalog_rows())
        _write_csv(self.dict_csv, old_dict_header, [["Bergamot", "Bergamot", "Top", "Status", ""]])

        res_old_dict = self._run_cli(["--catalog-version", "2.0.0", "--environment", "debug", "--generate-debug-key"])
        self.assertNotEqual(res_old_dict.returncode, 0)
        self.assertIn("Invalid Kamus_Notes header", res_old_dict.stderr)
        self.assertFalse((self.out_dir / "central_catalog_debug.enc").exists())

    def test_duplicate_pmtx_code_halts_for_manual_reconciliation(self) -> None:
        rows = _sample_catalog_rows()
        rows[1][0] = "PMTX-000001"
        _write_csv(self.cat_csv, pipe.EXPECTED_CATALOG_HEADERS, rows)
        _write_csv(self.dict_csv, pipe.EXPECTED_DICTIONARY_HEADERS, _sample_dict_rows())

        res = self._run_cli(["--catalog-version", "2.0.0", "--environment", "debug", "--generate-debug-key"])
        self.assertNotEqual(res.returncode, 0)
        self.assertIn("duplicate ID Parfum", res.stderr)

    def test_dictionary_non_integer_frequency_warns_without_mutating(self) -> None:
        _write_csv(self.cat_csv, pipe.EXPECTED_CATALOG_HEADERS, _sample_catalog_rows())
        _write_csv(
            self.dict_csv,
            pipe.EXPECTED_DICTIONARY_HEADERS,
            [["Bergamot", "Bergamot", "1,024", "Terjemahan awal"]],
        )
        res = self._run_cli(["--catalog-version", "2.0.0", "--environment", "debug", "--validate-only"])
        self.assertEqual(res.returncode, 0, res.stderr)
        report = json.loads(self.report_path.read_text(encoding="utf-8"))
        self.assertEqual(report["kamus_notes_invalid_frequency"], 1)

    def test_scale_4577_catalog_and_1034_dictionary_round_trip(self) -> None:
        cat_rows = [
            [
                f"PMTX-{i:06d}",
                f"Brand {(i % 25) + 1}",
                f"Parfum {i}",
                ("female", "male", "unisex")[i % 3],
                "Fresh",
                "Bergamot",
                "Jasmine",
                "Musk",
                "",
                "Siang",
                "Pagi",
            ]
            for i in range(1, 4578)
        ]
        dict_rows = [
            [f"Note {i}", "" if i % 2 == 0 else f"Catatan {i}", str(i), "Belum ditinjau"]
            for i in range(1, 1035)
        ]
        _write_csv(self.cat_csv, pipe.EXPECTED_CATALOG_HEADERS, cat_rows, bom=False)
        _write_csv(self.dict_csv, pipe.EXPECTED_DICTIONARY_HEADERS, dict_rows, bom=False)

        res = self._run_cli([
            "--catalog-version", "2.0.0-scale-test",
            "--environment", "debug",
            "--generate-debug-key",
            "--reset-manifest",
        ])
        self.assertEqual(res.returncode, 0, res.stderr)
        manifest = json.loads(self.manifest.read_text(encoding="utf-8"))
        self.assertEqual(manifest["total_identities"], 4577)
        self.assertEqual(len(set(manifest["identities"].values())), 4577)
        self.assertIn("PMTX-000001", manifest["identities"])
        self.assertIn("PMTX-004577", manifest["identities"])

        meta = json.loads((self.out_dir / "central_catalog_debug_meta.json").read_text(encoding="utf-8"))
        self.assertEqual(meta["record_count"], 4577)
        self.assertEqual(meta["column_count"], 11)
        self.assertEqual(meta["kamus_notes_record_count"], 1034)
        self.assertEqual(meta["kamus_notes_column_count"], 4)

    def test_refuses_debug_kotlin_in_production_and_outside_src_debug(self) -> None:
        _write_csv(self.cat_csv, pipe.EXPECTED_CATALOG_HEADERS, _sample_catalog_rows())
        _write_csv(self.dict_csv, pipe.EXPECTED_DICTIONARY_HEADERS, _sample_dict_rows())

        res_prod = self._run_cli([
            "--catalog-version", "2.0.0",
            "--environment", "production",
            "--key-b64", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
            "--debug-kotlin-out", str(self.tmp / "src/debug/Foo.kt"),
        ])
        self.assertNotEqual(res_prod.returncode, 0)

        res_main = self._run_cli([
            "--catalog-version", "2.0.0",
            "--environment", "debug",
            "--generate-debug-key",
            "--debug-kotlin-out", str(self.tmp / "src/main/Foo.kt"),
        ])
        self.assertNotEqual(res_main.returncode, 0)

    def test_aes_gcm_tamper_and_wrong_aad_rejected(self) -> None:
        classes_dir = self.tmp / "classes"
        cp = pipe.ensure_aes_cli_compiled(PIPELINE_DIR, classes_dir)
        key = pipe.generate_aes256_key_b64(cp)
        enc = self.tmp / "test.enc"
        aad = "v2|debug|2|abc"
        iv, _ = pipe.encrypt_payload_aes_gcm(cp, b'{"items":[]}', enc, key, aad)

        self.assertEqual(pipe.decrypt_payload_aes_gcm(cp, enc, key, iv, aad), b'{"items":[]}')

        with self.assertRaises(subprocess.CalledProcessError):
            pipe.decrypt_payload_aes_gcm(cp, enc, key, iv, "v2|production|2|abc")

        tampered = bytearray(enc.read_bytes())
        tampered[0] ^= 0x01
        enc.write_bytes(bytes(tampered))
        with self.assertRaises(subprocess.CalledProcessError):
            pipe.decrypt_payload_aes_gcm(cp, enc, key, iv, aad)


if __name__ == "__main__":
    unittest.main()
