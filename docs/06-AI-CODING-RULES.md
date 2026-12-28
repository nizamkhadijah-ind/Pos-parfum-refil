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

## 2.1 Identitas Android dan Migrasi Package Resmi

Identitas target POS Parfum:
- `applicationId = com.sumberbarokah.parfummatrix`
- `namespace = com.sumberbarokah.posparfumrefill`
- Root Kotlin package = `com.sumberbarokah.posparfumrefill`

Saat Task migrasi identitas dijalankan:
- Ubah applicationId, namespace, dan deklarasi package Kotlin secara konsisten; telusuri seluruh source set main/debug/release, test/androidTest, manifest, import, R, BuildConfig, dan konfigurasi build.
- Pertahankan nama class, alur bisnis, database name/schema/version, Room migrations, product_id, tenant_id, license/QR contract, signing trust, serta behavior aplikasi.
- Jangan mengubah nama tabel/kolom, application data key, database encryption key derivation, atau mekanisme backup/restore tanpa bukti bahwa perubahan identitas mengharuskannya; perubahan data compatibility harus dilaporkan dan disetujui terpisah.
- Jangan membuat alias package, wrapper, atau duplikasi class hanya untuk mempertahankan package lama kecuali diperlukan oleh kontrak eksternal yang terbukti.
- Cari seluruh kemunculan package lama dan pastikan tidak ada referensi kode aktif yang tertinggal; bedakan string historis/dokumentasi dari referensi runtime.
- Build dan uji DEBUG serta RELEASE. Periksa merged manifest dan isi APK agar applicationId, namespace/generated references, serta pemisahan DEBUG/RELEASE tetap benar.
- ApplicationId baru diperlakukan Android sebagai paket berbeda. Jangan mengklaim instalasi lama otomatis diperbarui atau datanya otomatis berpindah.
- Jika package lama menjadi bagian binding QR, signature, atau integrasi eksternal, hentikan dan laporkan; jangan mengubah product_id atau payload diam-diam.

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
- Ikuti satuan biaya secara ketat: `COST_SCALE = 1_000_000` mikro-Rupiah per Rupiah hanya untuk rate `unit_cost_scaled` per ml/PCS. `acquisition_cost_total`, `remaining_acquisition_cost_total`, seluruh delta koreksi, HPP, dan `stock_batch_allocation.allocated_cost_total` adalah Rupiah integer. Dilarang mencampur atau mengonversi satuan secara implisit.
- Alokasi FIFO parsial wajib memakai integer arithmetic dan rumus pada Schema; alokasi terakhir mengambil seluruh sisa nilai modal. Jangan memakai `unit_cost_scaled` sebagai total biaya batch atau menjumlahkan snapshot rate untuk menghitung HPP.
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
- Opsi **Cuci Botol Gratis** (T07) tampil per baris botol/refill sesuai status aktif dan takaran tetap ml/botol dari `methanol_wash_config` OWNER, selalu gratis tanpa harga layanan.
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


## 11. Protokol Konteks Permanen dan Pindah Akun AI Studio

### 11.1 Prinsip dasar

1. AI Studio tidak boleh mengandalkan memory, system instruction, chat history, atau pengaturan akun untuk mengetahui konteks proyek.
2. Percakapan AI Studio pada satu akun dianggap terpisah sepenuhnya dari akun dan percakapan lain.
3. Sumber kebenaran lintas akun adalah repository GitHub pada branch yang ditetapkan, delapan dokumen baku di folder `docs/`, serta kondisi kode aktual pada commit terbaru.
4. Jangan menganggap ringkasan percakapan sebagai pengganti dokumen atau kode aktual.
5. Jangan mengklaim telah membaca repository/dokumen, menjalankan build, test, atau memeriksa Git jika tindakan tersebut tidak benar-benar dilakukan.
6. Tidak boleh membuat file konteks, instruksi, handoff, atau dokumentasi kesembilan. Konteks kerja lintas akun disampaikan melalui prompt dan laporan estafet yang dapat disalin pengguna.

### 11.2 Prosedur wajib saat memulai di akun atau chat baru

Sebelum mengubah file apa pun, AI Studio wajib:

1. Mengidentifikasi repository, branch, dan Task ID yang disebut dalam prompt.
2. Membaca delapan dokumen `docs/01-PRD.md` sampai `docs/08-TEST-CHECKLIST.md` dari repository/berkas yang benar-benar tersedia.
3. Jika akses repository tidak tersedia, meminta pengguna menyediakan dokumen dan kondisi kode yang diperlukan. Jangan menebak isi dokumen atau mulai implementasi berdasarkan asumsi.
4. Memeriksa commit/working tree dan kode aktual; identifikasi apakah pekerjaan task tersebut sudah pernah dilakukan, sedang berlangsung, atau belum dimulai.
5. Membandingkan kondisi aktual dengan Roadmap dan laporan estafet sebelumnya jika diberikan. Kode dan commit aktual mengalahkan klaim ringkasan yang tidak terbukti.
6. Melaporkan secara singkat: repository/branch/commit yang diperiksa, Task ID, status awal, dokumen yang berhasil dibaca, serta hambatan akses.
7. Jika ada perubahan lokal pengguna yang belum diamankan, jangan menimpa, membuang, reset, checkout paksa, atau membersihkannya.

### 11.3 Prosedur ketika berpindah akun

Saat pengguna akan melanjutkan pekerjaan pada akun Google lain:

1. Selesaikan atau hentikan pekerjaan pada batas aman; jangan meninggalkan perubahan setengah jadi tanpa melaporkannya.
2. Keluarkan **LAPORAN ESTAFET AI STUDIO** sesuai format pada bagian 11.4 di akhir respons.
3. Sebutkan dengan tegas apakah perubahan sudah di-commit/push atau masih lokal. Jangan mengarang SHA commit.
4. Pengguna menyalin laporan estafet tersebut ke akun baru bersama prompt tugas lanjutan.
5. AI Studio pada akun baru wajib menjalankan prosedur 11.2 dan memverifikasi ulang repository. Laporan estafet hanya petunjuk navigasi, bukan bukti bahwa kode sudah ada.
6. Jika pekerjaan belum di-commit, jelaskan risiko kehilangan perubahan ketika sesi/perangkat berganti dan sarankan mengamankan perubahan terlebih dahulu. Jangan melakukan commit/push tanpa izin.
7. Jangan mengulang pekerjaan yang sudah ada. Periksa commit dan file aktual, lalu lanjutkan hanya bagian yang belum terpenuhi.

### 11.4 Format wajib LAPORAN ESTAFET AI STUDIO

Di akhir setiap task atau ketika pengguna meminta pindah akun, keluarkan satu blok teks/Markdown yang siap disalin dengan struktur berikut. Isi hanya fakta yang terverifikasi; tulis "belum diperiksa" atau "tidak tersedia" jika memang demikian.

```text
LAPORAN ESTAFET AI STUDIO
Project: POS-Parfum-Refill
Repository: zaraparfumbwi/POS-Parfum-refill
Branch: [branch aktual]
Task ID: [T00/T01/dst.]
Status: [BELUM DIMULAI / BERJALAN / SELESAI MENUNGGU VERIFIKASI / GAGAL]
Commit terakhir yang diperiksa: [SHA atau belum diperiksa]
Commit hasil task: [SHA atau BELUM DI-COMMIT]
Working tree: [bersih / ada perubahan lokal / tidak diperiksa]
Dokumen yang dibaca: [daftar dokumen aktual]
File dibuat/diubah/dihapus: [daftar dan alasan]
Pekerjaan yang selesai: [ringkas dan faktual]
Acceptance criteria: [terpenuhi/tidak + bukti]
Build/test: [perintah, hasil aktual, atau tidak dijalankan]
Masalah BLOCKER/CRITICAL: [daftar atau tidak ditemukan]
Risiko/catatan: [daftar atau tidak ada]
Langkah berikutnya: [satu langkah sesuai Roadmap]
Instruksi untuk akun berikutnya: Periksa ulang repository dan dokumen terbaru sebelum mengubah kode. Jangan menganggap laporan ini sebagai bukti kondisi repository.
```

Laporan ini bukan dokumen proyek baru dan tidak boleh disimpan sebagai file tambahan di repository.

## 12. Standar Penyusunan Prompt oleh ChatGPT

Bagian ini mengikat ChatGPT sebagai arsitek dan penyusun prompt. Setiap prompt implementasi/perbaikan untuk AI Studio wajib mengikuti aturan berikut.

### 12.1 Sumber dan persiapan prompt

1. Gunakan Task ID dan urutan dari `07-TASK-ROADMAP.md`; jangan melompati prasyarat atau mengerjakan task berikutnya.
2. Sebelum membuat prompt, periksa dokumen terkait dan kondisi repository terbaru bila akses GitHub tersedia. Jangan mengarang struktur file, status branch, commit, build, atau hasil pengujian.
3. Jika dokumen saling bertentangan atau informasi penting tidak tersedia, hentikan dan tanyakan hal yang paling menentukan; jangan menutup kekosongan dengan asumsi.
4. Prompt harus merujuk hanya pada dokumen dan bagian yang relevan untuk task. AI Studio tetap diwajibkan membaca dokumen lengkap sesuai bagian 11, tetapi prompt tidak perlu menyalin isi seluruh dokumen.
5. Jangan mengubah scope atau acceptance criteria atas inisiatif sendiri. Usulan tambahan dicatat sebagai Backlog V2 melalui perubahan PRD yang disetujui pengguna.
6. Satu prompt = satu Task ID atau satu putaran perbaikan terarah untuk task yang sama.

### 12.2 Format baku setiap prompt

Setiap prompt harus memiliki empat bagian wajib dan urutan tetap:

1. **[KONTEKS PROYEK & REFERENSI docs/]** — nama proyek, repository, branch, Task ID, status/prasyarat, serta dokumen dan bagian yang menjadi acuan.
2. **[TUGAS SPESIFIK]** — satu tujuan yang terukur, pekerjaan yang termasuk scope, target file dari Roadmap, dan hal yang tidak boleh disentuh.
3. **[ATURAN KETAT (06-AI-CODING-RULES.md)]** — wajib membaca/mematuhi dokumen 06; sertakan larangan paling relevan seperti menjaga perubahan pengguna, tidak menambah scope/dependency, keamanan, migrasi, dan larangan mengarang hasil.
4. **[KRITERIA SELESAI (07-TASK-ROADMAP.md)]** — salin/rumuskan acceptance criteria task secara setia, perintah build/test yang relevan, dan format laporan hasil.

Prompt juga wajib menyatakan: jangan lanjut ke Task ID berikutnya; jangan commit/push kecuali diminta; laporkan blocker sebelum mengambil keputusan yang mengubah kontrak atau scope.

### 12.3 Efisiensi token tanpa kehilangan konteks

- Utamakan instruksi padat, kalimat imperatif, daftar target file, dan acceptance criteria terukur.
- Jangan menyalin ulang seluruh PRD, schema, atau aturan umum ke setiap prompt.
- Gunakan referensi path dokumen dan heading/section yang spesifik; minta AI Studio membaca sumber tersebut dari repository atau lampiran yang benar-benar tersedia.
- Jangan menggunakan frasa "ikuti dokumen" sebagai satu-satunya spesifikasi. Sebutkan bagian yang relevan dan hasil yang harus dicapai.
- Hindari pengulangan aturan yang sama. Pertahankan empat bagian wajib pada 12.2, tetapi ringkas isi tiap bagian.
- Jika konteks tidak dapat diakses AI Studio, prompt harus menginstruksikan AI Studio berhenti dan meminta berkas yang diperlukan, bukan menebak.
- Prompt perbaikan hanya memuat temuan Blocker/Critical yang terbukti, lokasi masalah, perilaku yang diharapkan, batas file, dan kriteria verifikasi ulang. Jangan meminta refactor luas.

### 12.4 Format laporan yang wajib diminta dalam setiap prompt

AI Studio harus mengakhiri pekerjaan dengan:
- Task ID dan status: selesai / belum selesai / terhambat.
- Ringkasan perubahan per file.
- Acceptance criteria satu per satu beserta bukti.
- Perintah build/test yang benar-benar dijalankan dan hasilnya.
- Error atau blocker/critical yang tersisa.
- Status branch, commit SHA, dan working tree hanya jika benar-benar diperiksa.
- **LAPORAN ESTAFET AI STUDIO** sesuai bagian 11.4 agar pekerjaan dapat dilanjutkan oleh akun lain.

### 12.5 Tanggung jawab ChatGPT setelah menerima hasil AI Studio

1. Cocokkan hasil dengan Task ID, target file, dan acceptance criteria Roadmap.
2. Audit hanya kegagalan acceptance criteria, crash/build error, keamanan fatal, kerusakan data, pelanggaran kontrak/schema, atau perubahan di luar scope yang berisiko. Catat isu minor tanpa menahan kelulusan.
3. Maksimal satu putaran audit dan satu pemeriksaan perbaikan untuk setiap task.
4. Jika LULUS, nyatakan `[LULUS]`, minta pengguna membuat Git commit sebagai checkpoint, lalu lanjut hanya setelah checkpoint/status repository jelas.
5. Jika BLOCKER/CRITICAL, buat satu prompt perbaikan terarah dengan empat bagian baku pada 12.2. Jangan memperluas audit ke isu minor.
6. Jangan menyatakan task lulus, commit berhasil, atau pengujian berhasil tanpa bukti yang tersedia.
7. Pertahankan format prompt yang sama meskipun percakapan ChatGPT atau akun AI Studio berganti. Repository dan dokumen terbaru tetap menjadi acuan.

## 13. Checklist Ringkas Sebelum Prompt Dikirim

- [ ] Task ID benar dan prasyarat terpenuhi.
- [ ] Dokumen dan kondisi repository terbaru telah diperiksa, atau keterbatasan akses dinyatakan.
- [ ] Prompt memakai empat bagian baku 12.2.
- [ ] Target file dan batas perubahan jelas.
- [ ] Acceptance criteria sesuai Roadmap.
- [ ] Tidak ada permintaan task tambahan atau scope creep.
- [ ] Instruksi laporan hasil dan laporan estafet disertakan.
- [ ] Prompt dapat digunakan pada akun AI Studio lain tanpa mengandalkan memory akun sebelumnya.

## Addendum — Aturan Koding Katalog dan Identitas Parfum

Aturan ini mengikat seluruh implementasi katalog dan mengesampingkan instruksi lama yang bertentangan.

1. Workbook katalog pusat wajib tepat 11 kolom sesuai `docs/01-PRD.md`; jangan menambah kolom PMTX kedua.
2. Nilai kolom `ID Parfum` harus berupa `PMTX` + enam digit. Nomor urut file sumber lama tidak digunakan sebagai ID final.
3. UUID database adalah PK permanen; PMTX hanya kode sekunder; jangan gunakan PMTX sebagai PK/FK.
4. Simpan source identity/source version sebagai metadata internal sinkronisasi, bukan kolom workbook atau UI.
5. Jangan implementasikan alias, nama tampilan lokal, atau tahun rilis untuk standar katalog MVP; jangan membuat alias otomatis.
6. Harga, stok, status aktif, resep, pembelian, batch, dan supplier merupakan data operasional toko yang terpisah dari katalog pusat.
7. Jangan pernah menimpa data operasional/histori ketika mengimpor pembaruan pusat. Sinkronisasi wajib idempotent.
8. `Harga Belum Diatur` adalah filter item lokal aktif yang harga/ml validnya belum tersedia; NULL bukan nol dan transaksi harus ditolak.
9. Semua relasi database menggunakan UUID. Perubahan/re-alokasi kode PMTX lokal tidak boleh mengubah relasi atau histori.

## Addendum — Aturan Keamanan Katalog Tertanam Premium

- Dilarang menanam AES key, private signing key, secret, atau kunci dekripsi katalog sebagai konstanta/resource/plaintext di APK.
- Gunakan AES-256-GCM untuk asset katalog terenkripsi; nonce/IV harus unik untuk setiap operasi enkripsi sesuai batas algoritme dan tag autentikasi wajib diverifikasi.
- Kunci katalog yang diterima dari alur QR harus berasal dari payload terverifikasi Shared License Core dan dilindungi Android Keystore saat tersimpan.
- Jangan membuat tabel, entitlement, QR, atau mekanisme lisensi kedua yang terpisah dari Shared License Core.
- Jangan meminta QR pada setiap app launch. Gunakan otorisasi lokal terverifikasi selama masa Premium yang berlaku.
- Jangan menulis plaintext katalog ke file permanen, log, crash report, analytics, atau debug output. Batasi plaintext selama pemakaian dan bersihkan buffer sementara bila secara teknis memungkinkan.
- Gagal verifikasi tanda tangan, GCM tag, binding tenant/device/product, masa berlaku, atau versi katalog harus fail-closed untuk katalog pusat tanpa menghapus data toko.
- Jangan mengklaim enkripsi menjamin anti-ekstraksi mutlak; jangan menambahkan obfuscation/anti-root kompleks tanpa tugas dan kriteria roadmap.


## Addendum — Isolasi Simulasi Langganan dan Kunci Katalog DEBUG

- Gunakan simulator T04-D yang sudah ada; dilarang membuat jalur bypass Premium baru atau memodifikasi aturan entitlement produksi agar pengujian mudah.
- Semua kode simulator, private signing key DEBUG, test entitlement, dan test catalog decryption key wajib berada di source set/build variant DEBUG saja.
- Dilarang menaruh debug key, debug entitlement, atau flag bypass dalam src/main, src/release, resource bersama, BuildConfig RELEASE, atau kode yang dapat dipanggil dari RELEASE.
- Debug asset harus terpisah dari production asset dan dienkripsi dengan material uji khusus DEBUG. Jangan menggunakan debug content key untuk mengenkripsi asset produksi.
- APK RELEASE wajib menyertakan ciphertext + metadata katalog produksi terenkripsi untuk akses offline. Content key produksi hanya diterima dari QR lisensi resmi bertanda tangan, diverifikasi melalui trust registry, lalu dibungkus Android Keystore; dilarang menanam content key ke APK/source/resource/BuildConfig.
- Build RELEASE tetap fail-closed bila trust anchor resmi, QR valid, entitlement, atau material kunci produksi belum tersedia. Tidak boleh fallback ke debug key, unsigned payload, atau entitlement hardcoded.
- Jalur DEBUG wajib melewati signature verifier, challenge/expiry, anti-replay, binding product/tenant/device, entitlement evaluator, dan autentikasi AES-GCM yang sama. Hanya sumber trust/key provisioning yang berbeda dan diisolasi.
- Tampilkan indikator permanen yang jelas pada UI/status diagnostik: SIMULASI DEBUG — BUKAN LISENSI PRODUKSI.
- Jangan log plaintext katalog, key, payload rahasia, PIN, atau material sensitif. Jangan menulis hasil dekripsi ke file permanen.
- Jangan mengklaim RELEASE siap menerima lisensi produksi sebelum integrasi Platform Administrator App dan public key resmi benar-benar tersedia serta diuji.

## Addendum — Implementasi Demo untuk Katalog T15

- Jangan membatasi katalog dengan kondisi `paid Premium` saja. Gunakan capability Premium hasil entitlement evaluator.
- Demo 14 hari yang masih aktif wajib dianggap memiliki capability Premium untuk katalog pusat.
- Jangan membuat key, asset, simulator, atau jalur verifikasi khusus Demo. Gunakan mekanisme entitlement dan enkripsi yang sama dengan Premium berbayar.
- Tambahkan test untuk Demo aktif, Demo expired, offline selama Demo aktif, dan isolasi tenant. Jangan mengubah durasi Demo atau grace period.

 
## Addendum Aturan Integrasi AI Cloud — 2026-12-26

- Dilarang memanggil Gemini/OpenRouter/provider langsung dari Android. Android hanya memanggil AI Gateway HTTPS.
- Dilarang menanam provider API key/secret di source, APK, resources, BuildConfig, local properties, .env client, database, test fixture release, atau log. Jangan meminta pengguna toko memasukkan API key pribadi.
- Gateway wajib memverifikasi autentikasi, tenant/device binding, role, entitlement, input schema, ukuran request, rate limit dan usage cap sebelum memanggil provider.
- Jangan mengirim PII pelanggan, data transaksi, pembayaran, stok, harga modal, HPP, backup, atau data yang tidak diperlukan.
- Notes hanya boleh berasal dari katalog/database/referensi yang dikirim. AI tidak boleh mengarang notes yang hilang; tandai missing_data.
- Respons harus JSON sesuai kontrak; parse dan validasi tipe, daftar ID bahan, jumlah komponen, rasio integer, total 100%, panjang teks, dan disclaimer. Tolak respons malformed, bahan asing, angka di luar rentang, atau total tidak valid. Jangan simpan respons mentah yang gagal.
- Semua hasil ditandai sebagai saran AI/inferensi; wajib ada persetujuan eksplisit sebelum penyimpanan formula.
- T22 dilarang menghasilkan batas dosis aman, klaim aman untuk kulit/rute paparan, kontraindikasi, diagnosis, atau klaim terapi. Warning sumber tidak lengkap/konflik selalu dipertahankan.
- Timeout, offline, quota, rate limit, provider error, invalid response, dan entitlement failure harus memiliki state/error yang jelas; tidak boleh crash atau memblokir POS.
- Jangan menambah dependency/backend call pada startup, login, transaksi, checkout, atau fungsi POS lain.
- Jangan mengubah tabel katalog pusat, transaksi, harga, stok, HPP, cart, checkout, atau refill_recipe dari alur AI.
- Provider/model dipilih server-side; jangan izinkan client memilih endpoint/model bebas. Jangan aktifkan provider cadangan otomatis tanpa persetujuan privasi/biaya.

## Addendum Aturan Implementasi Local Fragrance Knowledge Engine — Multi-Source — 2026-12-26

- IFF 14th Edition Fragrance Ingredients Perfumer’s Compendium bukan sumber data utama dan tidak boleh disalin/diekstrak ke dataset aplikasi.
- IFF hanya boleh menjadi referensi cakupan internal (`SCOPE_REFERENCE`). Dilarang bulk extraction, scraping, menyalin daftar kandidat terkurasi, deskripsi, tabel, ilustrasi, atau struktur/seleksi khas IFF ke repository, asset, APK, maupun payload Gateway.
- Kandidat bahan harus ditemukan/diverifikasi secara independen melalui sumber yang sah. Pencantuman nama di IFF tidak boleh menjadi satu-satunya bukti/provenance record.
- PubChem dapat digunakan untuk identitas kimia/identifier; jangan gunakan PubChem sebagai bukti deskripsi aroma. Klaim olfaktori harus memiliki sumber olfaktori/ilmiah yang sesuai.
- TGSC atau database komersial lain tidak boleh di-scrape/disalin tanpa izin eksplisit. Periksa lisensi, provenance kontributor, penggunaan komersial, dan redistribusi offline per sumber/dataset.
- Jangan parafrasa dekat deskripsi sumber. Deskripsi aplikasi harus ditulis independen dari beberapa bukti yang sah. Jangan mengarang fakta atau mengisi field kosong dengan AI/fuzzy match.
- Simpan provenance dan hak penggunaan per sumber serta per klaim. Satu sumber tidak otomatis mendukung seluruh field suatu bahan. Tandai CONFLICT/INCOMPLETE jika bukti berbeda/tidak cukup.
- Sumber berstatus PENDING_REVIEW, METADATA_ONLY, atau NOT_ALLOWED tidak boleh menyumbang konten deskriptif ke asset produksi. Bila hak redistribusi tidak jelas, tahan record dari rilis.
- Fragrance knowledge adalah referensi bahan baku, bukan katalog parfum jadi dan bukan database keselamatan essential oil.
- T21 product notes tetap berasal dari katalog produk. Knowledge bahan baku tidak boleh mengisi missing notes.
- T22 safety hanya dari sumber keselamatan terpisah yang relevan; jangan menghasilkan dosis/batas aman dari fragrance knowledge.
- Gunakan database read-only, query terbatas/lazy, dan jangan memuat seluruh dataset ke RAM atau menambah vector database besar pada MVP.
- AI Gateway hanya menerima konteks terpilih yang diizinkan dengan provenance. Jangan mengirim dump dataset atau konten yang hak pemrosesannya tidak jelas.
- Ukur asset size, cold-start, query latency, dan peak memory pada perangkat target 4 GB; jangan mengarang estimasi performa.
