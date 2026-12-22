#!/usr/bin/env python3
"""Unit tests for the T15 central catalog regeneration & encryption pipeline."""

from __future__ import annotations

import csv
import json
import subprocess
import sys
import tempfile
import unittest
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
            "PMTX000001",
            "Brand A",
            "Parfum Satu",
            "unisex",
            "Fresh",
            "Bergamot",
            "Lavender",
            "Musk",
            "",
            "Siang",
            "Pagi",
        ],
        [
            "PMTX000002",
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
        ["Bergamot", "Bergamot", "Top", "Terjemahan awal — perlu tinjauan", ""],
        ["Oud", "", "Base", "Belum diterjemahkan / perlu tinjauan", ""],
    ]


class CatalogPipelineTest(unittest.TestCase):
    def setUp(self) -> None:
        self.tmp = Path(tempfile.mkdtemp(prefix="t15_pipe_test_"))
        self.cat_csv = self.tmp / "Katalog_Pusat.csv"
        self.dict_csv = self.tmp / "Kamus_Aroma.csv"
        self.manifest = self.tmp / "manifest.json"
        self.out_dir = self.tmp / "out"
        self.report_path = self.tmp / "report.json"

    def tearDown(self) -> None:
        import shutil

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

    def test_valid_regeneration_keeps_uuids_stable_across_attribute_edits(self) -> None:
        _write_csv(self.cat_csv, pipe.EXPECTED_CATALOG_HEADERS, _sample_catalog_rows())
        _write_csv(self.dict_csv, pipe.EXPECTED_DICTIONARY_HEADERS, _sample_dict_rows())

        debug_kt = self.tmp / "app/src/debug/java/com/sumberbarokah/posparfumrefill/platform/centralcatalog/DebugCentralCatalogKeyMaterial.kt"
        res1 = self._run_cli([
            "--catalog-version", "1.0.0",
            "--environment", "debug",
            "--generate-debug-key",
            "--debug-kotlin-out", str(debug_kt),
        ])
        self.assertEqual(res1.returncode, 0, res1.stderr)
        manifest1 = json.loads(self.manifest.read_text(encoding="utf-8"))["identities"]
        self.assertEqual(len(manifest1), 2)

        meta1 = json.loads((self.out_dir / "central_catalog_debug_meta.json").read_text(encoding="utf-8"))
        self.assertEqual(meta1["record_count"], 2)
        self.assertEqual(meta1["column_count"], 11)
        self.assertEqual(meta1["kamus_aroma_record_count"], 2)
        self.assertEqual(meta1["kamus_aroma_column_count"], 5)

        kt_text = debug_kt.read_text(encoding="utf-8")
        for required_const in (
            'const val META_PATH: String = "central_catalog/central_catalog_debug_meta.json"',
            'const val ASSET_PATH: String = "central_catalog/central_catalog_debug.enc"',
            'const val CATALOG_VERSION: String = "1.0.0"',
            f'const val CIPHERTEXT_SHA256: String = "{meta1["ciphertext_sha256"]}"',
            "const val DEBUG_ONLY_CONTENT_KEY_B64: String =",
        ):
            self.assertIn(required_const, kt_text)

        # Edit Brand, Name, and Notes while preserving PMTX codes -> UUID MUST stay identical
        edited = _sample_catalog_rows()
        edited[0][1] = "Brand A Corrected"
        edited[0][2] = "Parfum Satu Revised"
        edited[0][5] = "Lemon, Mint"
        _write_csv(self.cat_csv, pipe.EXPECTED_CATALOG_HEADERS, edited)

        res2 = self._run_cli(["--catalog-version", "1.1.0", "--environment", "debug", "--generate-debug-key"])
        self.assertEqual(res2.returncode, 0, res2.stderr)
        manifest2 = json.loads(self.manifest.read_text(encoding="utf-8"))["identities"]
        self.assertEqual(manifest1, manifest2)

        report2 = json.loads(self.report_path.read_text(encoding="utf-8"))
        self.assertTrue(report2["separated_sources_confirmed"])
        self.assertEqual(report2["preserved_existing_codes"], 2)
        self.assertEqual(report2["newly_assigned_codes"], 0)
        self.assertEqual(report2["catalog_record_count"], 2)

    def test_malformed_header_halts_pipeline(self) -> None:
        bad_header = pipe.EXPECTED_CATALOG_HEADERS + ["Extra Col"]
        _write_csv(self.cat_csv, bad_header, [r + ["x"] for r in _sample_catalog_rows()])
        _write_csv(self.dict_csv, pipe.EXPECTED_DICTIONARY_HEADERS, _sample_dict_rows())

        res = self._run_cli(["--catalog-version", "1.0.0", "--environment", "debug", "--generate-debug-key"])
        self.assertNotEqual(res.returncode, 0)
        self.assertFalse((self.out_dir / "central_catalog_debug.enc").exists())
        report = json.loads(self.report_path.read_text(encoding="utf-8"))
        self.assertEqual(report["status"], "FAILED")

    def test_duplicate_pmtx_code_halts_for_manual_reconciliation(self) -> None:
        rows = _sample_catalog_rows()
        rows[1][0] = "PMTX000001"
        _write_csv(self.cat_csv, pipe.EXPECTED_CATALOG_HEADERS, rows)
        _write_csv(self.dict_csv, pipe.EXPECTED_DICTIONARY_HEADERS, _sample_dict_rows())

        res = self._run_cli(["--catalog-version", "1.0.0", "--environment", "debug", "--generate-debug-key"])
        self.assertNotEqual(res.returncode, 0)
        self.assertIn("duplicate ID Parfum", res.stderr)

    def test_kamus_aroma_never_merged_and_refuses_debug_kotlin_in_production(self) -> None:
        _write_csv(self.cat_csv, pipe.EXPECTED_CATALOG_HEADERS, _sample_catalog_rows())
        _write_csv(self.dict_csv, pipe.EXPECTED_DICTIONARY_HEADERS, _sample_dict_rows())

        res = self._run_cli([
            "--catalog-version", "1.0.0",
            "--environment", "production",
            "--key-b64", "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
            "--debug-kotlin-out", str(self.tmp / "src/debug/Foo.kt"),
        ])
        self.assertNotEqual(res.returncode, 0)

    def test_aes_gcm_tamper_and_wrong_aad_rejected(self) -> None:
        classes_dir = self.tmp / "classes"
        cp = pipe.ensure_aes_cli_compiled(PIPELINE_DIR, classes_dir)
        key = pipe.generate_aes256_key_b64(cp)
        enc = self.tmp / "test.enc"
        aad = "v1|debug|2|abc"
        iv, _ = pipe.encrypt_payload_aes_gcm(cp, b'{"items":[]}', enc, key, aad)

        # Valid decrypt
        self.assertEqual(pipe.decrypt_payload_aes_gcm(cp, enc, key, iv, aad), b'{"items":[]}')

        # Wrong AAD fails
        with self.assertRaises(subprocess.CalledProcessError):
            pipe.decrypt_payload_aes_gcm(cp, enc, key, iv, "v1|production|2|abc")

        # Tampered ciphertext fails
        tampered = bytearray(enc.read_bytes())
        tampered[0] ^= 0x01
        enc.write_bytes(bytes(tampered))
        with self.assertRaises(subprocess.CalledProcessError):
            pipe.decrypt_payload_aes_gcm(cp, enc, key, iv, aad)


if __name__ == "__main__":
    unittest.main()
