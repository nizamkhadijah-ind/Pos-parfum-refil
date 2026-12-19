# 06 — AI CODING RULES
# POS-PARFUM-REFILL

**Status:** Fase 4 — aturan kerja implementasi AI Studio.  
**Sumber kebenaran:** `docs/01-PRD.md` → `02-ARCHITECTURE.md` → `03-DATABASE-SCHEMA.md` → `04-UI-UX-DESIGN.md` → `05-API-CONTRACT.md`.  
**Pelaksana kode:** Google AI Studio. ChatGPT bertindak sebagai arsitek, penyusun prompt, dan auditor blocker/critical.

## 1. Hierarki Dokumen dan Larangan Mengubah Scope

1. `01-PRD.md` adalah sumber kebenaran kebutuhan, aturan bisnis, user flow, dan batas MVP.
2. `02-ARCHITECTURE.md` menetapkan keputusan teknis selama tidak bertentangan dengan PRD.
3. `03-DATABASE-SCHEMA.md` menetapkan tabel, kolom, relasi, constraint, dan aturan migrasi.
4. `04-UI-UX-DESIGN.md` menetapkan layar, navigasi, komponen, state, dan design system.
5. `05-API-CONTRACT.md` menetapkan kontrak internal antarlayer, operasi, input/output, dan error.
6. `06-AI-CODING-RULES.md` mengatur cara implementasi; `07-TASK-ROADMAP.md` mengatur urutan tugas; `08-TEST-CHECKLIST.md` menjadi skenario verifikasi.
7. Jika ada konflik, hentikan bagian yang terdampak dan laporkan nama dokumen, bagian, serta konflik. Jangan memilih aturan sendiri dan jangan mengubah PRD diam-diam.
8. Fitur baru yang belum disetujui tidak boleh dibuat. Catat sebagai usulan Backlog V2, bukan implementasi.
9. Jangan mulai tugas berikutnya sebelum acceptance criteria tugas berjalan terpenuhi.

## 2. Protokol Sebelum Mengubah Kode

Sebelum setiap tugas:
- Baca seluruh dokumen yang relevan, minimal PRD, Architecture, Database Schema, UI/UX, API Contract, Roadmap, dan Test Checklist.
- Periksa struktur repository, branch aktif, status working tree, package/namespace, applicationId, versi Gradle/AGP/Kotlin, dependency yang sudah digunakan, dan pola kode yang ada.
- Jangan mengasumsikan file, package, module, library, atau konfigurasi. Gunakan yang benar-benar ada.
- Laporkan rencana file yang akan dibuat/diubah sebelum melakukan perubahan.
- Batasi perubahan pada target file tugas di Roadmap. Jika perlu menyentuh file lain, jelaskan alasan dan minta persetujuan terlebih dahulu.
- Jangan menimpa perubahan pengguna yang belum di-commit.

## 3. Aturan Struktur dan Kualitas Kode

- Gunakan Kotlin, Android native, Jetpack Compose, MVVM/UDF, Room/SQLite sesuai Architecture.
- Pertahankan pemisahan Presentation, Domain, Data, dan Platform.
- UI tidak mengakses DAO/database langsung.
- Aturan bisnis, validasi, otorisasi, perhitungan harga, resep, diskon, FIFO, dan checkout berada di Domain/use case.
- Repository menjadi batas akses data; DAO hanya di Data layer.
- Jangan menambah Gradle module, framework, library, service, atau abstraction berlapis tanpa kebutuhan nyata.
- Gunakan nama entity/kolom/status sesuai Database Schema dan kontrak API. Jangan membuat duplikasi model yang memiliki makna bisnis sama.
- Hindari fungsi raksasa, global mutable state, duplikasi kalkulasi, dan magic number. Ekstrak hanya abstraksi yang benar-benar membantu pengujian/pemeliharaan.
- Semua operasi yang menyentuh transaksi, pembayaran, stok, FIFO, refund, dan audit harus konsisten atomik sesuai kontrak.
- Gunakan integer Rupiah dan integer ml/PCS untuk nilai yang dipersistenkan. Jangan gunakan Float/Double untuk uang atau kuantitas ml final.
- Resep menerima integer persen 0–100 dengan total tepat 100. Volume komponen menggunakan Largest Remainder sesuai PRD.
- Snapshot historis tidak boleh berubah saat master harga, resep, pelanggan, atau profil toko berubah.

## 4. Keamanan dan Privasi

- PIN/password tidak pernah disimpan atau dicatat sebagai plaintext. Gunakan KDF/hash + salt sesuai Architecture.
- Kunci database dan kunci perangkat dilindungi Android Keystore.
- Database POS wajib terenkripsi saat tersimpan; jangan membuat database plaintext sementara yang tertinggal.
- Private signing key platform, root key, recovery key OWNER, dan secret tidak boleh ditanam di APK POS, source code, log, atau repository.
- Jangan menulis secret ke `.env.example`; placeholder konfigurasi non-rahasia saja.
- Semua use case memvalidasi tenant aktif, user, role, permission, device binding, dan entitlement sesuai operasi.
- Default deny. Menyembunyikan tombol bukan pengganti pemeriksaan otorisasi di Domain.
- Query dan mutasi tenant-scoped harus memastikan tenant aktif; jangan menerima tenant_id bebas dari UI.
- Jangan log data pelanggan berlebihan, credential, PIN, token, private key, signature rahasia, atau isi backup.
- Validasi input dari UI, file, QR, database, dan perangkat eksternal; jangan mempercayai payload yang belum diverifikasi.
- Kesalahan tidak boleh membuka data tenant lain atau menurunkan proteksi database.

## 5. Database, Migrasi, dan Integritas

- Gunakan Room migration eksplisit. `fallbackToDestructiveMigration` dilarang untuk database pengguna.
- Jangan mengubah atau menghapus histori transaksi, payment, refund, inventory ledger, FIFO allocation, dan audit log.
- Koreksi data historis menggunakan reversal/adjustment yang memiliki referensi dan alasan.
- Semua FK tenant-scoped memakai composite tenant relation sebagaimana schema.
- Aktifkan foreign key enforcement dan uji constraint.
- Checkout harus idempotent. ID yang sama dengan payload berbeda ditolak.
- Kegagalan tulis, database penuh, force close, reboot, atau proses mati tidak boleh menghasilkan transaksi/payment/stok parsial.
- Backup/restore harus terenkripsi, integrity-verified, diuji pada staging DB, dan tidak boleh mengganti database aktif sebelum semua validasi lolos.
- Perubahan schema wajib memperbarui schema version dan migration test; jangan menambah versi schema pada tenant.

## 6. Penanganan Error dan Offline

- Gunakan error code yang ditetapkan API Contract; pesan UI singkat, aman, dan dapat ditindaklanjuti.
- Jangan menelan exception atau menganggap operasi berhasil sebelum commit terkonfirmasi.
- Retry hanya untuk operasi yang idempotent atau setelah status sebelumnya direkonsiliasi.
- Operasi POS dasar harus berjalan offline sesuai entitlement terakhir yang valid.
- Perubahan jam mundur yang mencurigakan mengikuti kebijakan clock anomaly; jangan mengakali blokir lisensi.
- Printer gagal tidak membatalkan transaksi settled.
- Stok kurang selalu menolak checkout secara utuh; persetujuan batas pemakaian tidak boleh mengizinkan stok negatif.
- Transfer/QRIS dicatat manual; jangan membuat verifikasi bank atau gateway yang tidak ada dalam MVP.

## 7. Aturan UI/UX

- Ikuti design system dan wireframe 04-UI-UX-DESIGN.md.
- Semua loading, empty, error, offline, disabled, dan success state harus dirancang.
- Tombol yang sedang memproses tidak boleh menerima submit ganda.
- Form angka ml hanya menerima bilangan bulat; harga Rupiah integer.
- Tampilkan rincian komponen yang ditagihkan dan gratis secara jelas tanpa membuka harga modal kepada CASHIER.
- Layanan cuci botol metanol tampil per baris botol/refill; takaran dan harga layanan dibaca dari konfigurasi OWNER.
- Gunakan aksesibilitas, target sentuh minimal 48 dp, dan layout adaptif HP/tablet.
- Jangan memasukkan data dummy ke database operasional atau menampilkan angka contoh sebagai data nyata.

## 8. Batas Perubahan per Tugas

Setiap prompt hanya mengerjakan satu Task ID dari `07-TASK-ROADMAP.md`.
- Jangan mengerjakan task berikutnya sebagai bonus.
- Jangan merapikan file yang tidak terkait.
- Jangan mengubah nama tabel/kolom, enum, signature kontrak, atau entitlement di luar tugas.
- Jangan menghapus kode lama hanya karena tampak tidak terpakai; telusuri referensi dan laporkan.
- Jangan menambahkan dependency tanpa alasan, dampak ukuran APK, dan persetujuan.
- Jangan membuat file dokumentasi tambahan di luar delapan file baku dalam `docs/`.

## 9. Build, Test, dan Checkpoint Git

Untuk setiap task:
1. Jalankan build/test yang relevan dan laporkan perintah serta hasil aktual.
2. Tambahkan/ubah unit test, DAO test, migration test, atau UI test sesuai acceptance criteria.
3. Jangan mengklaim test/build sukses bila tidak dijalankan atau gagal.
4. Tampilkan ringkasan file berubah, alasan, hasil test, dan risiko yang tersisa.
5. Jangan push/commit otomatis kecuali instruksi task/pengguna mengizinkan; setelah status LULUS, minta pengguna membuat Git commit sebagai checkpoint.
6. Jika ada error, laporkan log relevan yang sudah disanitasi.

## 10. Definition of Done Umum

Task hanya selesai jika:
- Semua acceptance criteria Task ID pada Roadmap terpenuhi.
- Tidak ada crash/blocker pada alur terkait.
- Build dan test relevan berhasil atau keterbatasan pengujian dinyatakan jujur.
- Tidak ada pelanggaran schema/API/otorisasi/tenant isolation.
- Perubahan terbatas pada scope task.
- Tidak ada data historis yang hilang/berubah.
- Ringkasan file dan hasil verifikasi tersedia.

Dokumen ini mengikat seluruh implementasi AI Studio. Jika instruksi prompt bertentangan dengan dokumen ini, hentikan dan minta klarifikasi; jangan memilih sendiri.
