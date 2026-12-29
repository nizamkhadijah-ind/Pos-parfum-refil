# 02 — SYSTEM ARCHITECTURE
# POS-PARFUM-REFILL & SHARED PLATFORM

**Status:** Fase 2 selesai; **Consistency Gate: GATE PASSED**. Bagian 33 menjadi baseline arsitektur POS. Detail Platform Administrator App dan Shared License Core tetap menjadi desain terpisah; Database Schema POS disusun berdasarkan PRD dan Bagian 33.  
**Repository aktif POS:** `nizamkhadijah-ind/Pos-parfum-refil`  
**Branch pengembangan:** `main`  
**Repository sumber/cadangan:** `zaraparfumbwi/POS-Parfum-refill` (tidak otomatis tersinkron; bukan target commit/CI/pengembangan aktif).  
**Branch:** `main`  
**Dokumen induk:** `docs/01-PRD.md`  
**Cakupan:** POS Parfum, Platform Administrator App, Shared License Core, dan evolusi Shared Backend Platform  
**Prinsip utama:** Offline-first, server-optional pada tahap awal, multi-product-ready, domain terisolasi

---

## 1. Tujuan dan Keputusan Arsitektur

Dokumen ini menetapkan arsitektur untuk POS Parfum sekaligus mendefinisikan standar platform bersama yang akan menjadi rujukan integrasi Laundry Management dan produk lain pada masa depan.

Arsitektur mencakup dua aplikasi Android yang berbeda:

1. **POS Parfum App** — aplikasi operasional milik tenant/toko.
2. **Platform Administrator App** — aplikasi privat milik pemilik platform untuk mendaftarkan produk/tenant, mengelola paket, mencatat pembayaran, dan menerbitkan lisensi.

Keduanya bukan satu APK dan tidak berbagi hak akses administratif. Keduanya berkomunikasi pada tahap awal melalui pertukaran QR bertanda tangan secara langsung, tanpa server pusat.

Dokumen ini berada di repository POS Parfum sebagai rujukan arsitektur bersama. Hal tersebut tidak berarti kode POS Parfum dan Platform Administrator App harus digabung menjadi satu aplikasi atau satu basis kode. Implementasi, package ID, database, distribusi APK, dan siklus rilis kedua aplikasi harus terpisah. Penempatan repository kode masing-masing ditetapkan saat roadmap implementasi; dokumen platform tetap menjadi kontrak bersama.

### 1.1 Keputusan yang sudah disepakati

- Tahap awal berjalan tanpa server pusat dan tanpa biaya VPS wajib.
- Operasional POS bersifat offline-first.
- Aktivasi, demo, pembayaran terverifikasi manual, perpanjangan, dan pemindahan perangkat memakai alur QR langsung antara pelanggan dan administrator.
- Platform Administrator App hanya digunakan pada satu perangkat Android utama pada tahap awal.
- Perangkat administrator pengganti ditangani melalui prosedur pemulihan, bukan multi-admin aktif.
- Satu Platform Administrator App melayani POS Parfum, Laundry Management, dan produk masa depan.
- Pendaftaran produk baru hanya dilakukan manual oleh pemilik platform.
- Setiap produk mempunyai `product_id` permanen dan unik.
- Setiap toko mempunyai `tenant_id` terpisah untuk setiap produk, walaupun pemiliknya sama.
- MVP POS Parfum membatasi satu perangkat aktif per tenant.
- Lisensi terikat pada produk, tenant, perangkat, paket, entitlement, dan masa berlaku.
- Perpanjangan sebelum kedaluwarsa menambahkan durasi ke sisa masa aktif.
- QR lisensi harus idempotent: pemindaian ulang tidak boleh menggandakan masa aktif.
- Pencabutan lisensi pada sistem offline tidak menjamin penghentian seketika pada perangkat yang tidak menerima informasi pencabutan.
- Perubahan waktu perangkat yang mencurigakan mengunci transaksi baru sementara; data dan ekspor tetap tersedia.
- Pembayaran langganan diverifikasi manual oleh administrator; tidak ada payment gateway pada tahap awal.
- Paket, harga, durasi, dan entitlement dikelola per produk. Kebijakan POS Parfum tidak otomatis berlaku untuk Laundry atau produk lain.
- Backup database administrator dibuat otomatis secara lokal setelah perubahan administratif penting; ekspor terenkripsi ke media eksternal tetap diperlukan.
- Root Signing Key disimpan offline dan terpisah; tidak digunakan untuk penandatanganan lisensi harian.
- Administrator Signing Key digunakan aplikasi administrator dan dilindungi Android Keystore.
- Aplikasi pelanggan hanya memegang public key untuk verifikasi; private signing key tidak pernah ditanam pada aplikasi pelanggan.

### 1.2 Keputusan yang belum final

Hal berikut tidak boleh dianggap sudah diputuskan hanya karena muncul sebagai rekomendasi:

- Framework backend masa depan.
- Provider VPS/hosting dan spesifikasi server.
- Struktur fisik database masa depan (satu cluster atau beberapa cluster).
- Detail protokol sinkronisasi dan API final.
- Format final payload QR dan algoritme tanda tangan setelah tinjauan implementasi keamanan.
- Kebijakan final fitur Paket Biasa dan Premium; pemetaan fitur ditentukan menjelang finalisasi produk.
- Kebijakan anti-abuse demo yang memerlukan identitas lintas perangkat/tenant lebih kuat.
- Package ID, nama aplikasi final, dan repository kode Platform Administrator App.

---

## 2. Peta Ekosistem

```text
                  SHARED PLATFORM STANDARDS
       (identity, product registry, license, entitlement,
        signing trust, tenant/device identity, audit contract)
                              |
             +----------------+----------------+
             |                |                |
        POS PARFUM         LAUNDRY          PRODUCT N
        Android App       Android App       Future App
             |                |                |
             +------- QR / License Contract --+
                              |
                 PLATFORM ADMINISTRATOR APP
                   (one platform owner app)
                              |
                Local encrypted admin database
                Offline signing and QR issuance
                              |
                  Future Shared Backend API
                   (optional later evolution)
```

Platform Administrator App bukan dashboard pelanggan dan bukan aplikasi kasir. Ia adalah alat administrasi privat pemilik platform.

Shared platform menyediakan kontrak dan mekanisme bersama. Setiap produk tetap memiliki domain bisnis, data transaksi, paket, entitlement, dan aturan operasional sendiri.

### 2.1 Batas tanggung jawab

| Komponen | Tanggung jawab | Tidak boleh mengambil alih |
|---|---|---|
| POS Parfum App | Transaksi, katalog toko, pengguna toko, data operasional POS | Penerbitan private signing key platform |
| Platform Administrator App | Registrasi produk/tenant, paket, pembayaran manual, penerbitan/pencabutan lisensi, pemulihan, audit platform | Transaksi harian dan data operasional toko |
| Shared License Core | Kontrak identitas, format lisensi, verifikasi, entitlement, aturan perangkat | Logika transaksi parfum atau laundry |
| Product Adapter | Pemetaan paket/entitlement dan integrasi per produk | Mengubah identitas atau kebijakan produk lain |
| Shared Backend masa depan | Sinkronisasi, otoritas status pusat, distribusi katalog/konfigurasi, administrasi terpusat | Menggabungkan domain transaksi produk menjadi satu domain campuran |

---

## 3. Arsitektur Aplikasi POS Parfum

### 3.1 Pola aplikasi

Gunakan Android native dengan pola berlapis yang sederhana dan dapat diuji:

- **Presentation:** Jetpack Compose, screen, UI state, navigation.
- **Domain:** use case, aturan transaksi, entitlement, validasi, dan model bisnis.
- **Data:** repository, Room DAO, local data source, QR/license data source, dan kelak remote data source.
- **Platform:** Android Keystore, kamera/QR, Bluetooth printing, file export, dan backup.

UI tidak boleh mengakses Room DAO secara langsung. Aturan bisnis penting tidak boleh hanya ditempatkan di ViewModel atau disembunyikan melalui UI.

### 3.1.1 Identitas resmi aplikasi POS Android

Identitas Android dan package kode POS Parfum ditetapkan sebagai berikut:

| Properti | Nilai |
|---|---|
| Android `applicationId` | `com.sumberbarokah.parfummatrix` |
| Gradle `namespace` | `com.sumberbarokah.posparfumrefill` |
| Root Kotlin package | `com.sumberbarokah.posparfumrefill` |

Ketentuan:
- `applicationId` adalah identitas paket instalasi Android dan digunakan untuk identitas distribusi aplikasi.
- `namespace` menjadi namespace generated `R` dan `BuildConfig`; root Kotlin package diselaraskan dengan namespace.
- Seluruh deklarasi `package`, import internal, referensi `R`/`BuildConfig`, manifest class name, konfigurasi test, dan konfigurasi build yang relevan harus konsisten setelah migrasi.
- Mengganti applicationId menghasilkan identitas instalasi Android yang berbeda dari paket lama; jangan menjanjikan upgrade langsung atau migrasi data otomatis dari paket lama.
- Perubahan package/namespace tidak mengubah `product_id`, tenant_id, device binding, license payload, database schema, maupun signing trust. Jangan mengubah kontrak lisensi kecuali ditemukan bukti eksplisit bahwa package ID menjadi bagian binding; laporkan konflik sebelum mengubahnya.
- Identitas Platform Administrator App tetap terpisah dan belum ditetapkan oleh keputusan ini.

### 3.2 Stack yang ditetapkan

| Area | Teknologi/keputusan |
|---|---|
| Bahasa | Kotlin |
| UI | Jetpack Compose |
| Arsitektur UI | MVVM/UDF dengan state yang eksplisit |
| Database lokal | Room di atas SQLite |
| Background work | WorkManager bila ada pekerjaan terjadwal/tertunda; jangan dipakai untuk pekerjaan sinkron yang harus selesai saat itu juga |
| Dependency injection | Pilih implementasi sederhana dan konsisten saat bootstrap; jangan menambah framework tanpa kebutuhan |
| QR | Android camera/QR scanning dan generator QR yang mendukung payload terstruktur |
| Keamanan kunci perangkat | Android Keystore |
| File/struk | Android Storage Access Framework dan mekanisme share/print platform |
| Jaringan masa depan | HTTPS API; tidak diwajibkan untuk operasi MVP offline |
| Format uang | Integer Rupiah (bukan floating point) |
| Kuantitas volume | Integer ml untuk seluruh nilai operasional dan snapshot; kalkulasi antara boleh berpresisi lebih tinggi sebelum pembulatan final |

Versi dependency dan konfigurasi build ditetapkan ketika proyek kode dibuat. Dokumen ini tidak mengunci nomor versi library yang dapat cepat usang.

### Persyaratan perangkat untuk aktivasi aman v2

- Build Release wajib membuat POS QR Request v2 menggunakan stable ECDSA P-256 dan request ECDH P-256 di Android Keystore.
- Pembuatan ECDH non-exportable menggunakan `PURPOSE_AGREE_KEY`, sehingga aktivasi v2 membutuhkan Android 12 (API 31) atau lebih baru dan Android Keystore yang mendukung P-256 ECDH.
- Pada Release, provider/key/metadata yang tidak tersedia harus menghasilkan error yang jelas; dilarang fallback diam-diam ke QR v1.
- QR v1/plaintext catalog key hanya diizinkan pada simulator DEBUG terisolasi, tidak pada APK Release.
- Aplikasi tetap dapat berjalan untuk operasi POS offline pada perangkat yang lebih lama, tetapi aktivasi/renewal platform v2 tidak tersedia sampai perangkat mendukung persyaratan tersebut.

### 3.3 Lapisan dan alur data

1. Compose mengirim intent pengguna ke ViewModel.
2. ViewModel memanggil use case.
3. Use case memvalidasi aturan bisnis dan hak akses.
4. Repository membaca/menulis database lokal melalui transaksi Room.
5. UI menerima state hasil operasi.
6. Operasi yang mengubah data penting harus tersimpan secara atomik dan menghasilkan audit record sesuai kebutuhan.
7. Jika nanti server tersedia, repository dapat menggunakan remote data source dan outbox tanpa mengubah aturan domain inti secara menyeluruh.

### 3.4 Offline-first

- Database lokal adalah sumber operasional utama POS pada tahap awal.
- Transaksi tidak boleh bergantung pada koneksi internet.
- Semua perubahan transaksi penting disimpan lokal secara transaksional.
- Status lisensi dan entitlement terakhir yang diterima disimpan lokal bersama metadata validasi.
- Seluruh katalog pusat tertanam sebagai asset offline read-only; pilihan tenant disimpan sebagai relasi UUID lokal sesuai entitlement.
- Dataset MVP berisi 3.000 record dan dibundel di APK; tidak ada proses download katalog saat runtime.
- Ketika jaringan tidak tersedia, aplikasi tidak boleh menampilkan seolah-olah validasi server baru saja berhasil.
- Fitur yang memang membutuhkan server pada masa depan harus memiliki state offline, retry, dan pesan kegagalan yang eksplisit.
- Jangan menghapus data toko ketika lisensi, demo, atau langganan berakhir.

### 3.5 Penyimpanan dan isolasi tenant

MVP awal hanya satu tenant dan satu perangkat aktif per instalasi, tetapi setiap record domain toko tetap harus membawa konteks tenant yang relevan atau terikat secara konsisten pada database tenant.

Ketentuan:
- Tenant ID dibuat/ditetapkan melalui alur registrasi administrator dan aktivasi QR.
- Tenant ID tidak boleh berasal dari nama toko atau nomor WhatsApp.
- Query dan operasi repository harus dibatasi ke tenant aktif.
- Pergantian tenant tidak boleh sekadar mengganti label UI; konteks database dan sesi harus dibersihkan/dikunci dengan aman.
- Identitas transaksi harus stabil dan tidak bergantung pada nomor urut lokal saja.
- Identitas record stabil boleh mendukung ekspansi masa depan, tetapi sinkronisasi multi-perangkat bukan kebutuhan MVP dan hanya dipertimbangkan sebagai V2 opsional paling akhir.
- Tidak boleh ada query lintas tenant tanpa otorisasi eksplisit.

### 3.6 Hak akses pengguna toko

- Pemilik toko dan kasir adalah aktor berbeda.
- Pemeriksaan izin dilakukan pada use case/domain, bukan hanya dengan menyembunyikan tombol.
- Pembatalan transaksi mengikuti aturan PRD: persetujuan pemilik, PIN pemilik, dan alasan wajib.
- PIN tidak disimpan sebagai teks biasa.
- Aktivitas sensitif dicatat pada audit trail.
- Hak administrator platform tidak boleh tersedia di aplikasi POS.

---

## 4. Arsitektur Platform Administrator App

### 4.1 Peran dan batas aplikasi

Platform Administrator App adalah aplikasi Android privat untuk pemilik platform. Aplikasi ini menjadi alat administrasi lintas produk, bukan aplikasi khusus POS Parfum.

Satu aplikasi ini mengelola:
- Registry produk.
- Registrasi tenant per produk.
- Perangkat yang terdaftar.
- Paket dan harga per produk.
- Kebijakan subscription dan entitlement per produk.
- Pencatatan pembayaran manual.
- Penerbitan demo dan lisensi berbayar.
- Perpanjangan, pencabutan, dan pemindahan perangkat.
- Riwayat penerbitan dan audit.
- Backup dan prosedur pemulihan.

Aplikasi Laundry dan produk berikutnya menggunakan mekanisme bersama yang sama, tetapi tetap memiliki Product Adapter serta kebijakan produk masing-masing.

### 4.2 Stack

| Area | Teknologi/keputusan |
|---|---|
| Bahasa | Kotlin |
| UI | Jetpack Compose |
| Database | Room/SQLite |
| Penyimpanan kunci perangkat | Android Keystore |
| Autentikasi utama | PIN administrator |
| Autentikasi tambahan | Biometrik opsional jika perangkat mendukung |
| Komunikasi awal | QR dua arah, tanpa internet |
| Backup | Backup lokal otomatis terenkripsi dan ekspor eksternal terenkripsi |
| Audit | Catatan append-oriented untuk aktivitas administratif penting |

### 4.3 Perangkat administrator

- Tahap awal hanya satu perangkat Android utama.
- Aplikasi tidak mengaktifkan beberapa administrator independen.
- Akses aplikasi memerlukan PIN.
- Biometrik adalah opsi tambahan, bukan syarat wajib.
- Tindakan sensitif meminta autentikasi ulang.
- Percobaan PIN salah dibatasi dan memicu penguncian sementara.
- PIN tidak disimpan dalam bentuk teks biasa.
- Database administrator harus dilindungi saat tersimpan.
- Kehilangan perangkat ditangani melalui pemulihan terotorisasi memakai Root Signing Key dan backup data.
- Penggantian perangkat administrator tidak boleh membuat identitas platform atau product_id berubah.

### 4.4 Modul logis

- **Admin Access:** PIN, biometrik opsional, session lock.
- **Product Registry:** identitas dan metadata produk.
- **Tenant Registry:** toko dan identitas tenant per produk.
- **Device Registry:** perangkat aktif, riwayat perangkat, dan status pencabutan.
- **Plan & Entitlement Manager:** konfigurasi per produk.
- **Payment Ledger:** pembayaran yang sudah diverifikasi manual.
- **License Issuer:** membuat payload dan tanda tangan lisensi.
- **QR Exchange:** membaca request QR dan menampilkan response QR.
- **Revocation & Transfer:** pencabutan dan pemindahan perangkat.
- **Audit Ledger:** riwayat tindakan administratif.
- **Backup & Recovery:** backup terenkripsi, ekspor, dan pemulihan.
- **Product Adapters:** aturan spesifik POS Parfum, Laundry, dan produk masa depan.

### 4.5 Backup dan pemulihan

Backup database lokal dibuat otomatis setelah perubahan penting, minimal:
- Registrasi produk/tenant.
- Penerbitan demo/lisensi.
- Perpanjangan.
- Pencabutan.
- Pemindahan perangkat.
- Perubahan paket/entitlement.
- Perubahan konfigurasi keamanan.

Ketentuan:
- Backup internal pada perangkat yang sama bukan perlindungan jika perangkat hilang/rusak.
- Administrator harus dapat mengekspor backup terenkripsi ke USB/media offline.
- Kode/frasa pemulihan tidak boleh disimpan bersama backup.
- Material Root Signing Key disimpan terpisah dari backup database.
- Prosedur pemulihan diuji sebelum aplikasi administrator dianggap siap produksi.
- Android Keystore key yang non-exportable tidak dapat diasumsikan ikut pulih hanya dengan menyalin database.
- Perangkat pengganti membuat Administrator Signing Key baru dan memperoleh sertifikat/otorisasi baru dari Root Signing Key.
- Riwayat penerbitan lisensi harus dapat dipulihkan dari backup; bila ada gap backup, sistem harus menandai ketidakpastian dan tidak mengarang status.

---

## 5. Shared Platform Core dan Multi-Product Model

Shared Platform Core adalah standar bersama, bukan gabungan semua logika bisnis aplikasi.

### 5.1 Identitas platform

Setiap instalasi platform memiliki identitas platform yang stabil. Identitas ini tidak sama dengan identitas pemilik, produk, tenant, perangkat, atau lisensi.

### 5.2 Product Registry

Setiap produk harus didaftarkan manual oleh pemilik platform sebelum dapat menerbitkan lisensi.

Setiap produk mempunyai:
- `product_id` permanen dan unik.
- Nama produk dan metadata.
- Identitas aplikasi/versi yang diizinkan sebagai metadata kompatibilitas.
- Product Adapter.
- Daftar paket dan entitlement milik produk.
- Versi kontrak lisensi yang didukung.

Contoh ID konseptual:
- `POS_PARFUM`
- `LAUNDRY_MANAGEMENT`
- `PRODUCT_<UNIQUE_CODE>`

Contoh di atas adalah pola identitas, bukan perintah untuk menggunakan nama tersebut sebagai package ID Android. Mengubah nama tampilan atau package name tidak otomatis mengubah product_id. Migrasi identitas produk harus menjadi operasi terotorisasi dan tercatat.

### 5.3 Tenant Registry

- Tenant adalah satu entitas usaha dalam satu produk.
- Satu pemilik dapat mempunyai beberapa tenant.
- Pemilik yang sama pada POS Parfum dan Laundry tetap memiliki tenant berbeda.
- Tenant ID adalah UUID/ID acak stabil, bukan nomor telepon atau nama toko.
- Data tenant satu produk tidak boleh bercampur dengan tenant produk lain.
- Tidak ada asumsi cabang lintas produk.

### 5.4 Device Registry

- Device ID adalah identitas instalasi/perangkat yang didaftarkan, bukan IMEI atau serial hardware yang sensitif.
- Identitas instalasi dibuat secara acak dan disimpan dengan perlindungan yang sesuai.
- Lisensi terikat pada device identity yang didaftarkan.
- Reset data/reinstall dapat mengubah identitas instalasi dan memerlukan prosedur pemindahan/pemulihan.
- Satu tenant POS Parfum hanya memiliki satu perangkat aktif pada MVP Utama.
- Dukungan beberapa perangkat per tenant berada di V2 opsional (T20), bukan MVP Lanjutan. Tidak boleh menambah kompleksitas atau ketergantungan sinkronisasi ke implementasi saat ini.

### 5.5 Product Adapter

Product Adapter menerjemahkan kontrak bersama menjadi aturan tiap produk, meliputi:
- Kode dan versi produk.
- Daftar paket produk.
- Feature entitlement produk.
- Aturan masa berlaku dan grace/recovery.
- Batas perangkat.
- Kebijakan migrasi versi lisensi.

Adapter POS Parfum tidak boleh mengasumsikan paket atau aturan Laundry. Product Adapter Laundry dapat memiliki model credit, quota, atau subscription yang berbeda selama tetap memenuhi kontrak identitas, tanda tangan, audit, dan verifikasi bersama.

---

## 6. Shared License Core

### 6.1 Tujuan

Shared License Core menangani penerbitan dan verifikasi bukti lisensi yang dapat dipakai oleh banyak produk tanpa mencampur domain transaksi.

### 6.2 Data konseptual lisensi

Lisensi minimal mengikat:
- `license_id`
- `platform_id`
- `product_id`
- `tenant_id`
- `device_id`
- `plan_id`
- `license_sequence`
- `issued_at`
- `valid_from`
- `valid_until`
- `entitlement_version` atau referensi entitlement
- `request_id` / `redemption_id`
- `key_id`
- `license_schema_version`
- `signature`
Payload lisensi harus kanonis sebelum ditandatangani. Implementasi harus menggunakan format serialisasi yang deterministik agar perubahan urutan properti tidak mengubah makna atau menggagalkan verifikasi.

Jangan memasukkan data pribadi berlebihan ke QR. QR hanya membawa data minimum untuk verifikasi dan proses aktivasi.

### 6.3 Tanda tangan digital

- Gunakan algoritme tanda tangan digital modern yang tersedia dan teruji pada Android serta implementasi backend masa depan.
- Algoritme dan parameter final ditetapkan saat implementasi security design; jangan membuat algoritme kriptografi sendiri.
- POS hanya memerlukan public key untuk memverifikasi signature.
- Private signing key tidak boleh berada pada APK pelanggan.
- Verifikasi harus memeriksa signature, product_id, tenant_id, device_id, periode berlaku, sequence, versi skema, dan key_id.
- Lisensi yang signature-nya gagal harus ditolak.
- Lisensi produk lain harus ditolak walaupun signature valid.
- Lisensi tenant/perangkat lain harus ditolak.
- Error verifikasi tidak boleh menghapus data pengguna.

### 6.4 Hierarki kunci

**Root Signing Key**
- Otoritas kepercayaan tertinggi.
- Dibuat dan disimpan secara offline pada media/perangkat terpisah.
- Tidak digunakan untuk menandatangani setiap lisensi harian.
- Digunakan untuk mengotorisasi Administrator Signing Key, rotasi, dan pemulihan.
- Backup Root Signing Key dienkripsi dan disimpan terpisah; recovery secret tidak disimpan bersama media backup.
- Akses dibatasi kepada pemilik platform.

**Administrator Signing Key**
- Digunakan Platform Administrator App untuk menandatangani lisensi.
- Dibuat pada perangkat administrator dan dilindungi Android Keystore.
- Sebisa mungkin non-exportable.
- Memiliki sertifikat/otorisasi yang ditandatangani Root Signing Key.
- Memiliki key_id dan masa/versi otorisasi.
- Dapat diganti melalui prosedur pemulihan.

**Product Verification Public Keys**
- Public key/chain yang diperlukan untuk memverifikasi tanda tangan disediakan kepada aplikasi pelanggan.
- Public key dapat ditanam pada build awal dan diperbarui melalui mekanisme rotasi yang tervalidasi.
- Tidak ada private key penerbit di aplikasi pelanggan.

### 6.5 Rotasi dan pencabutan kunci

- Setiap kunci memiliki key_id unik.
- Aplikasi pelanggan dapat mengenali lebih dari satu public key selama masa transisi.
- Rotasi harus menyediakan periode kompatibilitas agar lisensi sah yang sudah diterbitkan tidak langsung rusak.
- Pencabutan key dicatat dan didistribusikan melalui QR atau sinkronisasi masa depan.
- Pada mode offline, perangkat yang tidak menerima daftar pencabutan tidak dapat mengetahui pencabutan baru secara instan.
- Root key compromise adalah insiden kritis yang memerlukan prosedur pemulihan trust; tidak cukup dengan mengganti satu file konfigurasi.

### 6.6 Batas keamanan offline

Tanda tangan digital membuktikan bahwa lisensi diterbitkan oleh pihak tepercaya dan payload tidak diubah. Tanda tangan digital **tidak** membuktikan bahwa jam perangkat benar, bahwa pembayaran benar-benar diterima, atau bahwa lisensi belum dicabut di tempat lain.

Karena tidak ada server pusat pada tahap awal:
- Status pencabutan tidak dapat dipaksakan secara real-time ke perangkat offline.
- Penggunaan ulang trial oleh identitas berbeda tidak dapat dicegah sempurna secara global.
- Pemilik perangkat yang memanipulasi jam sistem dapat meningkatkan risiko penyalahgunaan.
- Backup database tenant yang dipulihkan ke instalasi lain harus tetap ditolak jika device binding tidak cocok.
- Keamanan offline adalah mitigasi berlapis, bukan jaminan anti-pembajakan mutlak.

---

## 7. QR Exchange dan Alur Lisensi Offline

### 7.1 Pola dua arah

QR digunakan sebagai media pertukaran data, bukan sebagai bukti pembayaran.

**Aplikasi pelanggan → Administrator**
- POS membuat QR request berisi challenge acak, request_id, product_id, tenant_id, device_id, jenis permintaan, versi aplikasi/kontrak, dan metadata lisensi saat ini yang diperlukan.
- Administrator memindai QR.
- Administrator memeriksa kecocokan produk, tenant, perangkat, status, serta riwayat.
- Administrator memverifikasi pembayaran secara manual jika permintaan berbayar.
- Administrator membuat QR response yang berisi lisensi atau instruksi status bertanda tangan.

**Administrator → Aplikasi pelanggan**
- POS memindai response QR.
- POS memverifikasi signature dan semua binding.
- POS memeriksa sequence dan request_id.
- POS menyimpan perubahan lisensi secara atomik.
- POS menampilkan hasil aktivasi/perpanjangan.

QR request bukan otorisasi. QR response hanya diterima jika signature dan konteksnya valid.

### 7.2 Registrasi tenant dan aktivasi awal

1. Administrator mendaftarkan produk terlebih dahulu.
2. Administrator mencatat data toko: nama toko, nama pemilik, WhatsApp, alamat opsional.
3. Platform membuat tenant_id permanen untuk produk tersebut.
4. POS menghasilkan request QR untuk aktivasi perangkat.
5. Administrator memindai request, menghubungkannya dengan tenant yang didaftarkan, dan mengotorisasi device_id.
6. Administrator menerbitkan QR aktivasi.
7. POS memverifikasi dan menyimpan identitas tenant/perangkat serta lisensi.
8. Registrasi dan penerbitan dicatat pada audit administrator.

Tenant POS Parfum dan tenant Laundry selalu terpisah walaupun data pemiliknya sama.

### 7.3 Demo gratis 14 hari

- Demo diterbitkan manual melalui Platform Administrator App.
- Demo memberikan entitlement Premium penuh selama 14 hari.
- Demo tidak otomatis berubah menjadi langganan berbayar.
- Waktu mulai dan berakhir ditetapkan administrator dan disimpan dalam lisensi.
- POS menampilkan sisa masa demo berdasarkan waktu/status yang tersedia.
- Setelah demo berakhir, entitlement Premium dari demo dihentikan jika tidak ada langganan Premium berbayar aktif.
- Data tidak dihapus.
- Riwayat demo dicatat untuk mengurangi penerbitan berulang.

Tanpa server pusat, pencegahan demo berulang lintas perangkat atau lintas identitas tidak dapat dijamin sempurna. Administrator harus memeriksa riwayat lokal dan identitas toko sebelum menerbitkan demo.

### 7.4 Pembayaran dan penerbitan lisensi

1. Pelanggan membayar tunai atau transfer.
2. Administrator memeriksa penerimaan pembayaran secara manual.
3. Administrator memilih produk, tenant, paket, dan durasi.
4. Administrator mencatat nominal, tanggal, metode, dan referensi pembayaran bila ada.
5. Administrator menerbitkan QR lisensi.
6. POS memindai, memverifikasi, dan menerapkan lisensi.
7. Payment record dan license issuance record disimpan terpisah serta saling direferensikan.

Penerbitan lisensi tidak boleh dianggap sebagai bukti otomatis bahwa transfer bank sudah diterima. Konfirmasi pembayaran adalah tanggung jawab administrator.

### 7.5 Perpanjangan

- Jika lisensi masih aktif, durasi baru ditambahkan pada valid_until yang sedang berlaku.
- Jika sudah kedaluwarsa, durasi baru dihitung dari waktu mulai baru yang ditetapkan administrator.
- Administrator harus membaca status lisensi saat ini melalui QR request sebelum menentukan tanggal akhir baru.
- Response membawa valid_until absolut dan license_sequence baru; jangan mengirim instruksi relatif “tambah 30 hari” yang dapat dieksekusi berulang.
- POS menerapkan response secara idempotent.
- Pemindaian ulang QR yang sama tidak boleh memperpanjang lagi.
- Sequence yang lebih rendah atau sama dengan sequence aktif ditolak atau diperlakukan sebagai replay identik tanpa efek samping.
- Administrator mencatat request_id/redemption_id yang sudah diproses.

Jika administrator tidak memperoleh status lisensi terbaru dari perangkat pelanggan, administrator tidak boleh mengasumsikan sisa masa aktif. Proses harus meminta request QR baru atau melakukan verifikasi manual yang terdokumentasi.

### 7.6 Pemindahan perangkat

- Satu tenant POS Parfum hanya memiliki satu perangkat aktif pada MVP Utama.
- Perangkat lama yang masih tersedia membuat request pemindahan melalui QR.
- Jika perangkat lama hilang/rusak, administrator melakukan verifikasi pemilik toko.
- Administrator mencatat pencabutan perangkat lama dan menerbitkan lisensi untuk perangkat baru.
- Device ID lama masuk status revoked pada database administrator.
- Perangkat baru memperoleh device binding baru.
- Perangkat lama yang offline mungkin tetap berjalan sampai lisensi berakhir atau menerima informasi pencabutan saat kembali berkomunikasi.
- Administrator tidak boleh mengklaim pencabutan real-time pada perangkat yang tidak terhubung.

### 7.7 Penanganan QR gagal

Kasus yang harus ditangani:
- QR rusak/tidak terbaca.
- QR kedaluwarsa.
- Request ID tidak dikenal.
- QR untuk produk lain.
- Tenant atau device tidak cocok.
- Signature tidak valid.
- Sequence lama/replay.
- Lisensi sudah dicabut menurut data yang tersedia.
- Versi kontrak tidak didukung.
- Data request tidak cocok dengan catatan administrator.

Kegagalan harus menampilkan alasan yang aman dan dapat dipahami, tidak mengubah lisensi aktif, dan tidak menghapus data toko.

---

## 8. Subscription dan Entitlement per Produk

### 8.1 Shared mechanism, separate policy

Platform menyediakan mekanisme umum:
- Product registry.
- Plan registry.
- Subscription/license record.
- Entitlement evaluation.
- Device binding.
- Masa berlaku.
- Audit dan pembayaran.

Setiap produk menentukan kebijakan sendiri melalui Product Adapter. Jangan hardcode paket POS Parfum sebagai aturan global platform.

### 8.2 POS Parfum

Ketentuan dari PRD dan keputusan lanjutan:
- Paket Biasa dan Premium berbayar.
- Masing-masing dapat memiliki periode bulanan/tahunan.
- Demo Premium 14 hari.
- Harga dan konfigurasi paket dikelola melalui Platform Administrator App.
- Perubahan harga/paket tidak mengubah lisensi yang sudah diterbitkan.
- Daftar final fitur Biasa/Premium ditentukan pada finalisasi produk.
- Feature entitlement bersifat granular dan dapat berubah melalui konfigurasi yang kompatibel.
- Langganan berakhir: transaksi baru dikunci.
- Grace period 30 hari: lihat dan ekspor riwayat/laporan.
- Setelah itu Recovery Mode: perpanjangan dan ekspor backup.
- Data tidak dihapus.
- Katalog pusat dan fitur Premium dikunci ketika Premium tidak aktif, termasuk offline.

### 8.3 Laundry dan produk masa depan

- Laundry dapat menggunakan model subscription, credit/quota, atau mekanisme lain sesuai dokumen produknya.
- Shared core tidak boleh memaksa semua produk memakai model paket POS Parfum.
- Product Adapter menentukan cara entitlement dihitung dan diterapkan.
- Produk baru harus memiliki product_id, adapter, skema paket, entitlement, dan versi kontrak yang disetujui sebelum diterbitkan lisensinya.

---

## 9. Perlindungan Waktu dan Status Offline

Tanpa server, tidak ada sumber waktu tepercaya yang selalu tersedia. Karena itu, sistem menerapkan mitigasi dan menyatakan keterbatasannya.

### 9.1 Data waktu

POS menyimpan:
- Waktu issued_at/valid_from/valid_until dari lisensi bertanda tangan.
- Waktu valid terakhir yang diamati.
- Metadata pemeriksaan waktu terakhir.
- Status anomali waktu.
- License sequence terakhir.

### 9.2 Deteksi anomali

- Perubahan jam mundur yang tidak wajar dibanding catatan terakhir ditandai.
- Jika tersedia, gunakan monotonic clock selama boot yang sama sebagai sinyal tambahan; jangan menganggapnya tetap valid setelah reboot.
- Ketika perangkat kembali online pada fase masa depan, waktu/status dapat divalidasi server.
- Deteksi anomali tidak boleh menghapus transaksi atau data.
- Jika manipulasi waktu dicurigai, transaksi baru dikunci sementara sampai lisensi diverifikasi ulang melalui QR administrator.
- Riwayat, ekspor data, dan proses pemulihan tetap tersedia.

### 9.3 Batas jaminan

Pengguna yang mengendalikan perangkat dan memiliki kemampuan memodifikasi sistem operasi dapat mengakali sebagian pemeriksaan offline. Kebijakan ini meningkatkan biaya penyalahgunaan, tetapi bukan perlindungan absolut. Jangan memasarkan mekanisme ini sebagai lisensi anti-pembajakan yang tidak dapat ditembus.

---

## 10. Backup, Audit, dan Integritas Data

### 10.1 POS Parfum

- Backup data toko harus tersedia dan tidak bergantung pada status langganan.
- Ekspor/backup tidak boleh menghapus data sumber.
- Transaksi dan pembatalan harus dapat ditelusuri.
- Perubahan data penting dicatat sesuai kebutuhan domain.
- Restore harus memvalidasi integritas, versi schema, tenant binding, dan device/license policy.
- Backup tenant tidak boleh menjadi jalan untuk mengkloning lisensi ke perangkat lain.

### 10.2 Platform Administrator

- Backup lokal otomatis setelah perubahan administratif penting.
- Ekspor eksternal terenkripsi ke media offline.
- Recovery secret dan Root Signing Key disimpan terpisah.
- Audit mencatat aktor, waktu, tindakan, target, alasan bila diperlukan, request ID, dan hasil.
- Pembayaran dan penerbitan lisensi adalah record berbeda.
- Perubahan paket tidak boleh menulis ulang histori pembelian lama.
- Penghapusan record audit tidak boleh menjadi operasi normal.

---

## 11. Evolusi ke Shared Backend Platform

### 11.1 Prinsip migrasi

Tahap awal tidak membutuhkan server pusat. Arsitektur tetap disiapkan agar server dapat ditambahkan ketika jumlah produk, tenant, perangkat, atau kebutuhan sinkronisasi meningkat.

Penambahan server tidak boleh mengharuskan desain ulang total aplikasi, tetapi tetap mungkin memerlukan migrasi data, perubahan protokol, dan pembaruan aplikasi yang terencana.

### 11.2 Tahapan

**Tahap A — Offline platform**
- POS Parfum berjalan lokal.
- Platform Administrator App menyimpan registry dan ledger lokal.
- Aktivasi/perpanjangan melalui QR.
- Tidak ada biaya server wajib.

**Tahap B — Shared backend diperkenalkan**
- Deploy API pusat.
- Sinkronisasi registry produk, tenant, perangkat, subscription, entitlement, audit, dan status pencabutan.
- Validasi waktu dan status lisensi online.
- QR offline tetap dapat menjadi fallback sesuai kebijakan.
- Data transaksi produk tetap berada dalam domain produk.

**Tahap C — Ekspansi multi-device (opsional, V2/T20 paling akhir)**
- Hanya dijalankan jika kebutuhan multi-device benar-benar disetujui.
- Sinkronisasi beberapa perangkat per tenant dan konflik data memerlukan backend, kontrak, serta kebijakan keamanan tersendiri.
- Tidak menjadi prasyarat MVP offline satu perangkat atau fitur V2 lainnya.
- Batas domain tetap dijaga.

### 11.3 Rekomendasi backend masa depan

Rekomendasi awal adalah **modular monolith API-first**, bukan microservices sejak awal.

Alasan:
- Lebih mudah dioperasikan dan dipantau oleh tim kecil.
- Shared core dapat dipisahkan sebagai modul.
- Product domain tetap memiliki batas yang tegas.
- Deployment dan debugging lebih sederhana.
- Dapat dipisah menjadi layanan tersendiri jika skala dan kebutuhan nyata membenarkannya.

Kandidat teknologi database server adalah PostgreSQL. Ini rekomendasi arsitektur, bukan keputusan final implementasi sampai kebutuhan operasional dan hosting ditetapkan.

### 11.4 Pemisahan domain dan database

- Platform Core menyimpan registry produk, tenant, subscription, entitlement, lisensi, perangkat, pembayaran, dan audit platform.
- Product Domain POS Parfum menyimpan data operasional parfum.
- Product Domain Laundry menyimpan data operasional laundry.
- Tidak boleh ada foreign key lintas database.
- Relasi antar-domain menggunakan ID stabil dan API/kontrak.
- Pada tahap awal, database lokal setiap aplikasi terpisah.
- Pada backend masa depan, pemisahan dapat dimulai secara logis dalam satu cluster PostgreSQL, dengan database/schema dan kredensial sesuai kebutuhan isolasi.
- Jangan memecah menjadi banyak server/database fisik sebelum ada kebutuhan kapasitas, keamanan, atau operasi yang nyata.

### 11.5 Hosting dan biaya

- Tidak ada biaya VPS wajib pada Tahap A karena server belum digunakan.
- Ketika Tahap B dimulai, hosting/server akan menimbulkan biaya operasional sesuai provider, spesifikasi, backup, domain, trafik, dan pemeliharaan.
- Self-managed VPS adalah kandidat target yang direkomendasikan untuk kontrol jangka panjang, tetapi provider dan ukuran belum diputuskan.
- Desain harus menghindari ketergantungan yang tidak perlu pada satu provider agar migrasi memungkinkan.
- Jangan membeli VPS sebelum ada kebutuhan server yang jelas dan anggaran operasional disetujui.

### 11.6 API dan sinkronisasi masa depan

- API harus versioned, misalnya prefix `/v1`.
- HTTPS wajib.
- Autentikasi perangkat dan otorisasi tenant harus eksplisit.
- Request mutasi yang dapat diulang harus mendukung idempotency key.
- Operasi offline disimpan melalui pola outbox lokal bila sinkronisasi diperlukan.
- Retry menggunakan backoff dan tidak membuat transaksi ganda.
- Server harus memvalidasi product_id, tenant_id, device_id, subscription, entitlement, dan hak akses.
- API contract final disusun pada dokumen `05-API-CONTRACT.md`; jangan mengarang endpoint final di tahap ini.

---

## 12. Keamanan Minimum dan Ancaman Utama

| Ancaman | Mitigasi arsitektur | Batas yang harus dipahami |
|---|---|---|
| Lisensi dipalsukan | Digital signature dan public-key verification | Kunci penerbit yang bocor tetap insiden kritis |
| Lisensi dipakai produk lain | product_id binding | Implementasi harus memeriksa binding di domain |
| Lisensi dipindah tenant/perangkat | tenant_id dan device_id binding | Reset/reinstall memerlukan recovery |
| QR diputar ulang | request_id, redemption ledger, sequence, valid_until absolut | Restore database lama dapat mengurangi jaminan lokal |
| Jam perangkat dimundurkan | last-known time, anomali, QR revalidation | Tidak ada waktu tepercaya sempurna tanpa server |
| Tablet administrator hilang | backup terenkripsi dan root recovery | Backup yang tidak pernah diekspor tetap ikut hilang |
| Root key bocor | penyimpanan offline, akses terbatas, backup terpisah | Root compromise memerlukan rotasi trust |
| Database admin diubah | proteksi penyimpanan, audit, backup | Offline local admin tidak kebal manipulasi perangkat |
| Tenant data bocor | tenant scoping dan isolasi repository | Wajib diuji, tidak cukup hanya mengandalkan UI |
| Private key masuk APK | larangan private key pada client app | Build/repository harus diperiksa |
| Trial diterbitkan berulang | riwayat admin dan kebijakan manual | Tanpa server tidak ada deduplikasi global sempurna |
| Pencabutan tidak sampai | status revoked lokal dan sinkronisasi/QR berikutnya | Perangkat offline tidak menerima revocation instan |

---

## 13. Prinsip Struktur Kode
Struktur berikut adalah batas logis, bukan kewajiban membuat banyak Gradle module sejak hari pertama. Mulai dari modul/package yang sederhana; pecah menjadi Gradle module hanya jika dependensi dan build membutuhkan.

### 13.1 POS Parfum App

```text
app/
  presentation/
    navigation/
    screens/
    components/
    state/
  domain/
    model/
    usecase/
    repository/
    entitlement/
  data/
    local/
      database/
      dao/
      entity/
    repository/
    license/
    backup/
  platform/
    security/
    qr/
    printing/
    export/
```

### 13.2 Platform Administrator App

```text
admin-app/
  presentation/
  domain/
    product/
    tenant/
    subscription/
    license/
    payment/
    recovery/
  data/
    local/
    repository/
    audit/
    backup/
  platform/
    security/
    keystore/
    qr/
    signing/
  adapters/
    pos-parfum/
    laundry/
```

Folder tersebut adalah gambaran logis untuk codebase masing-masing. Jangan menggabungkan dua aplikasi menjadi satu APK hanya karena ditampilkan dalam satu dokumen arsitektur.

### 13.3 Kontrak bersama

Kontrak bersama perlu mempunyai versi dan test vector yang konsisten:
- Product ID registry rules.
- Tenant/device identity rules.
- License payload schema.
- Signature verification rules.
- QR request/response schema.
- Entitlement contract.
- Error code contract.
- Key rotation/recovery contract.

Kontrak dapat dipublikasikan sebagai spesifikasi dan test vector bersama. Hindari menyalin implementasi kriptografi secara manual ke banyak produk tanpa pengujian kompatibilitas.

---

## 14. Environment dan Konfigurasi

Tahap offline tidak membutuhkan konfigurasi server untuk menjalankan POS.

Variabel berikut hanya relevan saat backend masa depan diperkenalkan dan merupakan nama konseptual yang perlu diselaraskan dengan implementasi:

| Variabel | Fungsi | Tahap |
|---|---|---|
| `PLATFORM_API_BASE_URL` | Base URL Shared Backend API | Future server |
| `PLATFORM_API_VERSION` | Versi API yang digunakan | Future server |
| `PLATFORM_ENVIRONMENT` | Identitas environment | Future server |
| `PLATFORM_PRODUCT_ID` | Identitas produk build/adapter | Build configuration |
| `LICENSE_SCHEMA_VERSION` | Versi payload lisensi | Offline dan server |
| `LICENSE_PUBLIC_KEY_SET_VERSION` | Versi kumpulan public key | Offline dan server |

Ketentuan:
- Tidak ada private signing key dalam `.env`, source code, atau APK pelanggan.
- Secret server tidak boleh masuk repository.
- `.env.example` hanya berisi placeholder non-rahasia bila backend mulai dibuat.
- Product ID bukan rahasia, tetapi harus ditetapkan dan divalidasi.
- Environment offline tidak boleh gagal hanya karena `PLATFORM_API_BASE_URL` belum tersedia.

---

## 15. Keputusan yang Harus Diturunkan ke Dokumen Lain

Dokumen berikutnya harus mengikuti arsitektur ini:

- `03-DATABASE-SCHEMA.md`: pisahkan tabel lokal POS Parfum dan data konseptual Platform Administrator/Shared Core; tandai mana yang benar-benar masuk database POS, database Admin, dan backend masa depan. Jangan mencampur tabel transaksi produk dengan tabel platform.
- `04-UI-UX-DESIGN.md`: desain layar POS Parfum; layar Platform Administrator dapat dijelaskan sebagai aplikasi terpisah/rujukan platform, dengan prioritas implementasi ditetapkan pada roadmap.
- `05-API-CONTRACT.md`: tahap offline QR contract dan API masa depan harus dibedakan; jangan membuat endpoint seolah server sudah ada.
- `06-AI-CODING-RULES.md`: larangan private key di client, tenant scoping, idempotensi, audit, dan batas file.
- `07-TASK-ROADMAP.md`: urutan implementasi harus memasukkan integrasi lisensi dan kebutuhan minimal Platform Administrator sebelum aktivasi pelanggan dapat diuji end-to-end.
- `08-TEST-CHECKLIST.md`: uji QR valid/tidak valid/replay, product/tenant/device mismatch, expiry, time rollback, backup/recovery, offline, dan migrasi.

---

## 16. Risiko dan Catatan Keputusan Terbuka

1. **Konflik alur PRD:** PRD bagian 8.1 masih menggambarkan pendaftaran tenant dan aktivasi demo seolah dilakukan otomatis oleh aplikasi. Keputusan terbaru menetapkan registrasi tenant dan penerbitan demo melalui Platform Administrator App dengan QR. PRD perlu diselaraskan sebelum Consistency Gate.
2. **Demo anti-abuse:** satu kali demo per tenant dapat dicatat administrator, tetapi tanpa server tidak ada pencegahan global sempurna terhadap tenant/identitas palsu.
3. **Waktu offline:** penguncian transaksi karena manipulasi waktu harus dirancang agar tidak menyebabkan kehilangan data atau lockout permanen.
4. **Root key recovery:** prosedur pembuatan, backup, pemulihan, rotasi, dan uji pemulihan adalah prasyarat sebelum penerbitan lisensi produksi.
5. **QR kapasitas:** payload QR harus dijaga tetap ringkas; bila data terlalu besar, gunakan encoding/kompresi yang teruji atau pecah alur, tanpa mengorbankan signature dan integritas.
6. **Administrator App dependency:** aktivasi pelanggan memerlukan administrator app. Roadmap harus mengembangkan jalur minimum admin lebih awal agar alur end-to-end dapat diuji, walaupun fitur administrasi lanjutan dapat menyusul.
7. **Katalog pusat:** hak distribusi dan kualitas data harus diselesaikan sebelum katalog dikomersialkan.
8. **Server masa depan:** backend dan VPS belum dibangun atau dibeli. Jangan membuat klaim bahwa validasi server sudah tersedia pada tahap offline.

---

## 17. Status Dokumen

Dokumen ini menetapkan baseline arsitektur konseptual dan keputusan lintas produk. Dokumen belum menjadi izin untuk mulai coding.

Status Fase 2 tetap berjalan sampai `03-DATABASE-SCHEMA.md` selesai. Setelah seluruh delapan dokumen baku tersedia, lakukan tepat satu Consistency Gate sesuai aturan proyek. Setiap konflik antara PRD dan arsitektur harus diperbaiki pada dokumen sumber terkait sebelum Gate dinyatakan lulus.


---

## 18. Keputusan Terperinci Platform Administrator App — Disepakati

Bagian ini merekam keputusan rinci yang disepakati setelah baseline awal dokumen. Jika ada uraian umum sebelumnya yang berbeda, keputusan rinci pada bagian ini menjadi acuan terbaru. Bagian ini **bukan** pernyataan bahwa seluruh arsitektur telah selesai.

### 18.1 Identitas administrator dan inisialisasi

- MVP hanya memiliki satu akun Administrator Utama dan satu perangkat administrator aktif.
- Tidak ada pendaftaran administrator mandiri atau multi-admin pada MVP; multi-admin masuk Backlog V2.
- Identitas administrator dibuat melalui inisialisasi pertama yang dikendalikan pemilik platform.
- PIN adalah autentikasi utama; biometrik opsional sebagai kemudahan tambahan, bukan pengganti pemulihan.
- Perangkat administrator terdaftar sebagai perangkat tepercaya.
- Public Key Root ditanam sebagai trust anchor awal dalam aplikasi Administrator App. Private Root Signing Key tidak ditanam di aplikasi.
- Administrator App tidak boleh menerbitkan lisensi sebelum perangkat administrator memperoleh otorisasi Root yang valid.
- Root Key baru hanya dapat dipercaya melalui prosedur rotasi/pemulihan yang tervalidasi.

### 18.2 Root Signing Key dan pemulihan perangkat administrator

- Root Signing Key dibuat dan disimpan offline, terpisah dari perangkat administrator harian.
- Disediakan dua salinan cadangan Root Signing Key terenkripsi pada media penyimpanan yang berbeda.
- Kata sandi/recovery secret disimpan terpisah dari media cadangan.
- Root Signing Key tidak disimpan pada POS pelanggan, tidak dikirim melalui QR, dan tidak digunakan untuk penandatanganan lisensi harian.
- Penggunaan Root Signing Key dibatasi untuk otorisasi perangkat administrator pengganti, penerbitan/pengesahan Administrator Signing Key baru, rotasi/pemulihan otoritas kunci administrator, dan pemulihan ketika kunci administrator utama bermasalah.
- Jika perangkat administrator hilang/rusak, perangkat pengganti memasang Administrator App, membuat Administrator Signing Key baru, memperoleh otorisasi Root, lalu memulihkan backup database terenkripsi.
- Kunci administrator lama dicabut melalui prosedur rotasi/pencabutan. Private key harian lama tidak diekspor atau dipindahkan.
- Root Key lama menandatangani sertifikat Root Key baru. Aplikasi memverifikasi menggunakan trust anchor yang saat itu dipercaya, memperbarui trust anchor aktif, dan menyimpan riwayat versi/status kunci.
- Root Key lama dipertahankan selama masa transisi. Jika Root Key lama hilang atau dicurigai bocor sehingga rotasi berantai tidak dapat dipercaya, pemulihan darurat harus melalui prosedur khusus dan pembaruan APK resmi yang diverifikasi. Jangan menganggap pemulihan darurat dapat dilakukan hanya dengan QR biasa.

### 18.3 Administrator Signing Key dan autentikasi

- Administrator Signing Key dibuat langsung pada Android Keystore di perangkat administrator.
- Private key harus non-exportable bila didukung; hardware-backed Keystore diprioritaskan jika tersedia.
- Private key tidak boleh disimpan dalam database, backup, QR, source code, atau APK pelanggan.
- Penerbitan lisensi memerlukan autentikasi PIN administrator. Pemindahan perangkat dan penerbitan ulang lisensi memerlukan autentikasi ulang.
- PIN minimal 6 digit. Verifier disimpan sebagai hash/KDF dengan salt dan parameter yang sesuai, bukan teks biasa.
- Lima kegagalan PIN berturut-turut memicu lockout sementara. Durasi lockout meningkat jika kesalahan berulang.
- Lockout harus memiliki jalur pemulihan sah dan tidak boleh membuat pemilik terkunci permanen.
- Tindakan sensitif selalu meminta autentikasi ulang sesuai tingkat risikonya.

### 18.4 Database administrator, kunci enkripsi, backup, dan restore

- Database lokal Administrator App dienkripsi saat tersimpan (*encryption at rest*). Kunci enkripsi database dilindungi Android Keystore pada perangkat aktif.
- Kunci enkripsi database dibuat acak dan tidak menggunakan Root Signing Key secara langsung.
- Untuk pemulihan lintas perangkat, tersedia salinan kunci database yang dienkripsi melalui mekanisme recovery key terpisah. Recovery key disimpan offline dan dilindungi kata sandi pemulihan yang disimpan terpisah.
- Perangkat baru hanya boleh membuka kunci pemulihan setelah otorisasi Root Signing Key yang valid.
- Backup dienkripsi sebelum disimpan ke media eksternal dan tidak memuat private signing key.
- Backup internal pada perangkat yang sama bukan pengganti ekspor ke media eksternal.
- Setiap backup memiliki ID unik, waktu pembuatan, versi aplikasi, dan versi skema database.
- Integritas backup diperiksa menggunakan authenticated encryption dan checksum yang sesuai.
- Simpan minimal tiga generasi backup terakhir. Pembuatan backup baru tidak boleh menimpa satu-satunya backup sebelumnya.
- Sebelum restore, validasi integritas dan kompatibilitas versi wajib dilakukan. Backup yang gagal verifikasi ditolak seluruhnya.
- Restore dilakukan secara atomik. Jika gagal, database aktif sebelumnya harus tetap utuh. Aplikasi tidak boleh diam-diam mengganti database rusak dengan database kosong.
- Backup menyertakan audit log beserta status/hash-chain-nya.
- Prosedur pemulihan harus diuji sebelum Administrator App dinyatakan siap produksi.

### 18.5 Payment Ledger dan License Issuance Ledger

- Catatan pembayaran dan catatan penerbitan lisensi adalah dua record terpisah yang saling terhubung melalui ID referensi.
- Satu pembayaran tidak boleh menghasilkan perpanjangan lisensi ganda.
- Penerbitan ulang lisensi memiliki catatan issuance tersendiri.
- Metode pembayaran manual MVP: tunai, transfer bank, QRIS, dan metode lain dengan keterangan manual. Tidak ada payment gateway.
- Catatan pembayaran memuat nominal, tanggal/waktu, metode, paket, durasi, dan nomor referensi/bukti bila tersedia. Administrator memverifikasi pembayaran secara langsung.
- Pembayaran terverifikasi tidak boleh dihapus. Kesalahan input diperbaiki melalui catatan koreksi dengan alasan wajib.
- Pembatalan/refund menggunakan catatan reversal yang merujuk pembayaran awal.
- Reversal pembayaran tidak otomatis menghapus lisensi yang sudah diterbitkan. Pencabutan atau penyesuaian lisensi merupakan tindakan terpisah, memerlukan autentikasi ulang, dan dicatat di audit log.
- Perubahan paket/harga tidak menulis ulang histori pembelian lama.

### 18.6 Product Registry, Tenant Registry, Plan Registry

**Product Registry**
- Produk didaftarkan manual oleh pemilik platform; produk tidak dapat mendaftarkan dirinya sendiri.
- Setiap produk memiliki Product ID unik permanen, nama, kode produk unik, versi kontrak lisensi, identitas/kunci verifikasi sesuai mekanisme, status aktif/nonaktif, dan tanggal registrasi otomatis.
- Product ID tidak boleh digunakan ulang.
- Produk nonaktif tidak menerima tenant baru atau penerbitan lisensi baru; riwayat lama tetap disimpan.
- Identitas/kunci verifikasi terikat pada produk dan versi kontraknya. Kebijakan lisensi produk tidak boleh diasumsikan seragam.

**Tenant Registry**
- Pendaftaran tenant dilakukan melalui Administrator App.
- Data wajib: Tenant ID otomatis permanen, Product ID, nama toko, nama pemilik, nomor WhatsApp, dan tanggal registrasi otomatis. Alamat opsional.
- Satu pemilik pada produk berbeda mempunyai Tenant ID terpisah.
- Status tenant dipisahkan dari status lisensi:
  - Aktif: tenant terdaftar dan dapat menggunakan produk sesuai lisensi.
  - Dinonaktifkan: penerbitan/perpanjangan lisensi baru diblokir; data dan histori tidak dihapus.
  - Diarsipkan: tidak digunakan lagi; seluruh histori tetap disimpan.
- Lisensi kedaluwarsa tidak otomatis menonaktifkan tenant.

**Package & Plan Registry**
- Paket dikelola per produk; setiap plan memiliki Plan ID, Product ID, nama, harga, durasi, entitlement, status aktif/nonaktif, dan tanggal berlaku.
- Produk dapat memiliki struktur paket berbeda.
- Perubahan harga, durasi, atau entitlement menghasilkan versi paket baru; versi lama tidak dihapus.
- Lisensi menyimpan snapshot ketentuan paket saat diterbitkan.
- Pembelian baru menggunakan versi aktif. Perpanjangan menggunakan versi yang dipilih administrator pada transaksi.
- Paket nonaktif tidak dapat dipilih untuk pembelian baru; histori tetap dipertahankan.

### 18.7 Device Registry dan pemindahan perangkat tenant

- Setiap perangkat memiliki Device ID unik stabil, Tenant ID, Product ID, identitas instalasi/aplikasi, waktu aktivasi pertama, waktu verifikasi lisensi terakhir, status aktif/diganti/dicabut, dan riwayat pemindahan.
- MVP Utama POS Parfum membatasi satu perangkat aktif per tenant.
- Perangkat baru memerlukan otorisasi administrator.
- Jika perangkat lama tersedia, POS lama dapat membuat QR permintaan pemindahan.
- Jika perangkat lama hilang/rusak, administrator memverifikasi langsung identitas pemilik dan nomor WhatsApp terdaftar; tidak memerlukan OTP/server pada MVP.
- Setelah verifikasi, perangkat lama dicabut/diganti dan perangkat baru diotorisasi. Seluruh proses masuk audit log.
- Identitas perangkat untuk produk berbeda tidak boleh saling berbagi.
- Perangkat lama yang offline mungkin tetap beroperasi sampai menerima status pencabutan atau lisensinya berakhir. Jangan mengklaim revocation instan pada perangkat offline.

### 18.8 Protokol QR lintas produk

- Semua produk menggunakan pemisahan QR Request (dibuat aplikasi produk) dan QR Response (dibuat Administrator App).
- QR Request memuat identitas produk, tenant, perangkat, jenis permintaan, Request ID unik, dan challenge acak. Request bukan otorisasi.
- QR Response memuat sekurangnya: schema_version, request_id, license_id, product_id, tenant_id, device_id, plan_id dan versinya, issued_at, valid_from, valid_until, entitlements, sequence_number, key_id, dan signature.
- Response ditandatangani Administrator Signing Key. Aplikasi produk memverifikasi dengan public key tepercaya.
- Signature valid saja tidak cukup: binding produk, tenant, perangkat, request, versi skema, masa berlaku, dan sequence juga harus cocok.
- Request ID hanya diproses satu kali. Respons identik yang telah tercatat ditangani idempoten tanpa efek samping; sequence tidak boleh mundur atau dipakai untuk payload berbeda.
- Penerapan lisensi dilakukan atomik. Kegagalan tidak boleh mengubah lisensi aktif sebelumnya.
- QR berversi, deterministik/kanonis untuk signature, dan memiliki batas ukuran.
- Request kedaluwarsa dibuat ulang. Masa berlaku request direkomendasikan 10 menit; implementasi harus menggunakan waktu pembuatan/expiry yang eksplisit dan tervalidasi.
- Request dibatalkan tidak dapat digunakan kembali.
- Jika response gagal dipindai, Administrator App boleh menampilkan ulang response identik selama masih valid.
- Status proses yang ditampilkan: Menunggu, Berhasil, Gagal, Kedaluwarsa, Dibatalkan.
- Pemindaian response yang telah berhasil diterapkan tidak boleh mengulang transaksi atau memperpanjang lisensi lagi.
- Daftar jenis request standar:
  - `REGISTER_TENANT`
  - `ACTIVATE_TRIAL`
  - `ACTIVATE_LICENSE`
  - `RENEW_LICENSE`
  - `TRANSFER_DEVICE`
  - `REVOKE_DEVICE`
  - `RECOVER_LICENSE`
  - `SYNC_LICENSE_STATUS`
- `REGISTER_TENANT` tetap dikendalikan Administrator App; QR hanya media pertukaran data, bukan pendaftaran mandiri.
- Tidak semua request menghasilkan lisensi baru.

### 18.9 Dashboard, Audit Log, ekspor

**Dashboard Administrator**
- Menampilkan jumlah tenant per produk dan status tenant; demo berjalan; lisensi aktif/mendekati kedaluwarsa/kedaluwarsa/grace period; status perangkat; pembayaran belum diverifikasi; serta aktivitas penerbitan dan pemindahan lisensi terbaru.
- Dashboard bersifat pemantauan dan pintasan. Perubahan tetap melalui prosedur otorisasi.
- Karena Tahap A offline, dashboard hanya mengetahui data yang tercatat pada perangkat administrator; status POS yang offline tidak dapat diketahui real-time.

**Audit Log**
- Mencatat login berhasil/gagal; perubahan tenant; perubahan produk/paket; verifikasi/koreksi/reversal pembayaran; penerbitan/perpanjangan/pencabutan lisensi; aktivasi/pemindahan/pencabutan perangkat; backup/restore; dan rotasi kunci.
- Setiap record berisi waktu, jenis tindakan, objek terkait, hasil, dan alasan jika diperlukan.
- Audit log tidak dapat diedit/dihapus melalui aplikasi; dapat difilter dan diekspor.
- Integritas menggunakan hash chaining dan nomor urut meningkat. Hash record memasukkan hash record sebelumnya.
- Pemeriksaan mendeteksi perubahan/penghapusan; kerusakan rantai memicu peringatan dan pencatatan insiden integritas.
- Backup menyertakan audit log dan status rantai hash.
- Hash chaining adalah deteksi manipulasi, bukan jaminan mutlak terhadap pihak yang menguasai perangkat dan kunci.

**Ekspor**
- Tenant, produk, paket: CSV/XLSX.
- Pembayaran: CSV/XLSX/PDF.
- Lisensi dan perangkat: CSV/XLSX.
- Audit Log: CSV/JSON, termasuk informasi integritas hash chain.
- Laporan aktivitas: PDF.
- Ekspor tidak mengubah data sumber. Data sensitif harus dilindungi.
- Ekspor laporan bukan pengganti backup database terenkripsi. Tidak ada sinkronisasi cloud pada MVP.

### 18.10 Pembaruan aplikasi administrator

- Pembaruan melalui APK resmi pemilik platform dengan versi dan tanda tangan aplikasi yang konsisten.
- Periksa kompatibilitas skema sebelum migrasi; siapkan backup terenkripsi sebelum migrasi berisiko.
- Pembaruan tidak boleh menghapus tenant, pembayaran, lisensi, atau audit log.
- Migrasi gagal harus mempertahankan database sebelumnya dan menyediakan pemulihan.
- Pembaruan Root Trust Anchor hanya melalui rotasi tervalidasi.
- Tidak ada pembaruan otomatis melalui server pada MVP.

### 18.11 Kompatibilitas antarproduk

- Setiap produk mempunyai Product Adapter terpisah dan kontrak berversi.
- Perubahan aturan lisensi satu produk tidak boleh memengaruhi produk lain.
- Produk yang tidak kompatibel dengan versi kontrak tidak diproses untuk penerbitan lisensi.
- Produk baru didaftarkan dan diuji kompatibilitas oleh administrator.
- Shared Core menangani layanan bersama; aturan bisnis khusus tetap berada di Product Domain.
- Model subscription, credit, quota, atau entitlement produk lain tidak boleh dipaksa mengikuti POS Parfum.

### 18.12 Batas penyelesaian arsitektur

Bagian 18 mempertahankan keputusan Platform Administrator App. Bagian 19–33 menetapkan baseline arsitektur POS yang telah diturunkan dari PRD. Instruksi lama yang menyatakan arsitektur POS belum selesai atau melarang penyusunan Database Schema sudah tidak berlaku; status fase mengikuti status dokumen proyek dan keputusan terbaru yang disetujui.

## 19. Model Penjualan Parfum, Resep Racikan, dan Konsumsi Bahan

### 19.1 Prinsip desain
- POS harus mengakomodasi toko parfum dengan pola operasi berbeda tanpa memaksakan satu resep universal.
- Gunakan model katalog + tipe penjualan + resep/Bill of Materials (BOM) yang dikonfigurasi pemilik.
- Harga, stok barang jual, dan konsumsi bahan adalah aspek terpisah. Satu transaksi dapat menghitung harga dari bibit, tetapi mengurangi beberapa bahan inventori.
- Nama resep/label persentase adalah label bebas milik toko. Sistem tidak boleh menafsirkan angka pada nama sebagai komposisi.
- Semua komposisi dan kuantitas harus eksplisit, tervalidasi, dan tersimpan sebagai snapshot pada transaksi.

### 19.2 Tipe penjualan MVP
Jenis item penjualan dibatasi pada lima tipe: REFILL, PURE_SEED, BOTTLE, PERFUME_BAG, dan ACCESSORY. Produk parfum jadi/finished perfume bukan jenis penjualan MVP.
- **Refill/racikan:** kasir memilih aroma dan memasukkan volume isi dalam ml bulat. Sistem menerapkan resep OWNER yang aktif untuk menghitung kebutuhan bibit, alkohol, DPG, dan bahan lain yang diizinkan.
- **Bibit murni:** penjualan bibit tanpa campuran; volume bibit menjadi dasar harga per ml dan konsumsi stok.
- **Botol, tas parfum, dan aksesori:** item PCS dengan harga dan stok masing-masing.

Tipe penjualan ditentukan oleh konfigurasi katalog, bukan ditebak dari nama barang.

### 19.3 Profil resep campuran
- Pemilik dapat membuat, mengubah, menonaktifkan, dan memilih profil resep.
- Setiap profil berisi nama/label, status, basis volume campuran, serta daftar bahan dan kuantitas eksplisit (contoh: 18 ml alkohol + 2 ml DPG untuk 20 ml campuran).
- Toko tanpa DPG menggunakan profil alkohol saja (misalnya 20 ml alkohol untuk 20 ml campuran). Toko dengan DPG dapat memiliki beberapa profil dengan pembagian bahan yang berbeda.
- Bibit murni adalah pilihan tanpa campuran tambahan; bahan campuran bernilai nol.
- Sistem tidak mengunci jumlah bahan pada alkohol/DPG saja. Profil dapat memuat bahan inventori lain yang diizinkan sebagai bahan racikan.
- Kasir memilih profil yang telah diaktifkan pemilik; kasir tidak dapat mengubah komposisi, menambah bahan bebas, atau mengganti batas pemakaian.
- Profil resep yang berubah tidak mengubah transaksi yang telah disimpan. Transaksi menyimpan snapshot versi/nama resep dan kuantitas aktual setiap bahan.

### 19.4 Perhitungan volume, harga, dan HPP
- Volume campuran mengikuti volume isi yang dimasukkan kasir dan tidak boleh melebihi kapasitas botol. Resep OWNER menentukan persentase setiap bahan.
- Harga refill menghitung setiap komponen resep secara terpisah: volume bibit × harga jual bibit/ml, ditambah volume alkohol, DPG, dan/atau fixative × harga jual/ml masing-masing hanya jika OWNER mengaktifkan penagihan bahan tersebut. Harga jual 0 berarti gratis. Harga bahan yang gratis tetap mengurangi stok dan masuk HPP. Cuci botol metanol selalu gratis bagi pelanggan dan tidak menambah grand total; biaya konsumsi metanol hanya masuk HPP internal.
- HPP menghitung biaya bibit, alkohol, DPG, bahan lain, dan kemasan yang benar-benar digunakan berdasarkan biaya per satuan inventori.
- Pemakaian bahan campuran tetap dicatat dan mengurangi stok walaupun bahan tersebut tidak ditagihkan terpisah.
- Harga jual per ml dan harga perolehan bahan disimpan sebagai snapshot yang relevan agar histori transaksi dan laporan lama tidak berubah saat katalog/harga modal diperbarui.
- Volume input penjualan menggunakan bilangan bulat ml pada MVP.
- Input volume kasir dan hasil akhir setiap komponen yang disimpan wajib ml bulat. Kalkulasi antara boleh berpresisi lebih tinggi, lalu gunakan largest remainder untuk membulatkan komponen agar jumlah seluruhnya tepat sama dengan volume campuran. Jangan menolak volume hanya karena hasil antara mengandung pecahan.
- Jangan memakai floating-point untuk uang atau volume yang dipersistenkan; uang dan volume akhir memakai integer.

### 19.5 Batas pemakaian dan kontrol stok
- Setiap bahan dalam resep diperiksa secara individual terhadap stok tersedia dan batas pemakaian otomatis yang ditetapkan pemilik.
- Pemakaian dalam batas yang diizinkan dapat dicatat otomatis saat transaksi disimpan, dengan identitas kasir, resep, jumlah, waktu, dan referensi transaksi.
- Jika pemakaian bahan melewati batas otomatis yang ditetapkan OWNER, checkout ditahan dan dibuat permintaan persetujuan OWNER. Jika stok fisik/batch tidak mencukupi, checkout selalu ditolak; persetujuan tidak boleh membuat stok negatif atau mengesahkan stok fiktif.
- Kasir tidak dapat mengubah profil resep, batas, saldo stok, atau melakukan pengurangan manual untuk melewati kontrol.
- Setiap konsumsi bahan harus menghasilkan catatan pada ledger inventori terpisah; transaksi penjualan hanya mereferensikan pergerakan tersebut.

### 19.6 Batas jenis produk
- Penjualan parfum jadi/finished perfume dan produksi batch parfum jadi/BOM produksi berada di luar MVP.
- Bibit murni tetap mengikuti tipe PURE_SEED dan aturan harga per ml bibit; jangan mengubahnya menjadi SKU parfum jadi.

### 19.7 Larangan dan edge cases
- Jangan menganggap semua toko menggunakan DPG/fixative.
- Jangan mengasumsikan label resep seperti 70%, 50%, atau 30% memiliki arti komposisi universal.
- Jangan menghitung harga refill dari total volume akhir jika kebijakan harga toko adalah harga berdasarkan bibit.
- Jangan mengurangi stok hanya dari perkiraan volume akhir; kurangi berdasarkan komposisi bahan aktual yang dihitung resep.
- Jangan mengizinkan perubahan resep atau harga katalog menulis ulang histori transaksi.
- Jangan menyelesaikan kekurangan stok, kelebihan batas, atau komposisi tidak valid dengan pembulatan, stok negatif, atau persetujuan fiktif.

## 20. Siklus Transaksi, Keranjang, dan Pembayaran

### 20.1 Prinsip transaksi
- Transaksi dibuat dalam satu alur lokal dan tidak membutuhkan internet.
- Setiap transaksi memiliki ID unik stabil, nomor tampilan yang mudah dibaca, waktu perangkat, identitas kasir, sesi kasir, tenant, dan snapshot seluruh item/harga/aturan yang dipakai.
- Nomor tampilan bukan primary identity dan tidak boleh menjadi satu-satunya kunci relasi.
- Perhitungan uang menggunakan integer Rupiah. Volume bisnis yang dipersistenkan menggunakan integer ml bulat; kuantitas barang menggunakan integer PCS.
- Penyimpanan transaksi, detail item, snapshot harga, pembayaran awal, dan perubahan stok terkait harus atomik sejauh berada pada satu database lokal.
- Jika proses simpan gagal, tidak boleh ada transaksi setengah jadi atau stok terpotong tanpa transaksi yang dapat ditelusuri.

### 20.2 Keranjang dan harga
- Keranjang hanya memuat lima tipe item MVP: REFILL, PURE_SEED, BOTTLE, PERFUME_BAG, dan ACCESSORY; tidak ada parfum jadi.
- Setiap baris menyimpan jenis item, referensi katalog, deskripsi snapshot, kuantitas, satuan, harga dasar, diskon bila diizinkan, dan subtotal.
- Harga refill/pure seed dihitung dari volume bibit hasil resep × harga per ml aroma. Tidak ada menu harga berdasarkan ukuran botol; ukuran hanya membatasi kapasitas volume.
- Harga katalog yang berubah setelah transaksi disimpan tidak mengubah transaksi lama.
- Diskon nominal/persentase hanya dapat diberikan sesuai batas dan izin yang dikonfigurasi pemilik. Nilai diskon tidak boleh membuat subtotal negatif.
- Diskon transaksi dan diskon item harus memiliki dasar hitung yang jelas; jangan menerapkan diskon yang sama dua kali.
- Biaya tambahan hanya ditambahkan sebagai baris/komponen eksplisit agar alasan dan dampaknya pada total dapat ditelusuri.

### 20.3 Penyimpanan dan status transaksi
- Transaksi yang telah settled tidak diedit langsung; koreksi finansial/stock mengikuti mekanisme refund atau reversal yang tercatat.
- Keranjang/draft sebelum checkout bukan transaksi resmi dan boleh dibatalkan sesuai hak akses.
- Status transaksi settled atau cancelled disimpan eksplisit. Tidak ada status belum lunas/sebagian karena pembayaran wajib lunas pada checkout.
- Pembatalan atau refund tidak menghapus transaksi, pembayaran, atau ledger stok asal.

### 20.4 Pembayaran MVP
- Transaksi wajib lunas pada saat checkout; tidak ada piutang, cicilan, pembayaran bertahap, atau saldo tagihan terbuka.
- Metode yang didukung: tunai, transfer, dan QRIS. Pembayaran campuran diperbolehkan selama total seluruh metode tepat sama dengan grand total.
- Transfer/QRIS dicatat manual oleh kasir berdasarkan konfirmasi penerimaan yang dilakukan di luar aplikasi; tidak ada gateway atau verifikasi bank otomatis.
- Setiap metode pembayaran dicatat sebagai record terpisah dalam checkout yang sama agar rincian campuran dapat diaudit. Seluruh record pembayaran harus commit atomik bersama transaksi.
- Pembayaran tidak boleh melebihi grand total dan checkout ditolak jika total pembayaran kurang/lebih dari tagihan.

### 20.5 Pembatalan dan refund
- Kasir dapat membatalkan keranjang/transaksi yang belum checkout dan belum settled tanpa PIN/persetujuan OWNER; alasan dan identitas pelaku dicatat sesuai PRD.
- Status checkout PROCESSING atau NEEDS_VERIFICATION harus dipastikan terlebih dahulu sebelum tindakan pembatalan.
- Transaksi settled tidak dihapus atau dibatalkan langsung; pengembalian dana dilakukan sebagai refund oleh OWNER dengan alasan wajib.
- Refund kumulatif tidak boleh melebihi pembayaran asal setelah memperhitungkan refund sebelumnya. Metode dan waktu refund dicatat.

## 21. Sesi Kasir dan Kas Fisik

### 21.1 Pembukaan sesi
- Kasir wajib membuka sesi sebelum transaksi.
- Satu perangkat hanya boleh memiliki satu sesi kas aktif pada satu waktu.
- Sesi diikat pada identitas kasir; kasir berikutnya tidak dapat mulai sebelum sesi sebelumnya ditutup.
- Saldo awal dimasukkan dan dikonfirmasi kasir; nilai nol diperbolehkan.
- Saldo awal tidak dapat diedit setelah sesi dimulai.
- Sesi tetap aktif setelah aplikasi ditutup, crash, perangkat restart, atau baterai habis. Tidak ada auto-close.
- Pemulihan sesi memerlukan validasi pengguna dan izin yang sesuai.

### 21.2 Pergerakan kas
- Pembayaran tunai terkonfirmasi menambah kas fisik.
- Transfer/QRIS/non-tunai tidak menambah laci kas fisik, tetapi tetap dicatat dalam rekap penerimaan sesi.
- Pengeluaran kas laci selama sesi harus diajukan kasir dan disetujui pemilik sebelum uang keluar.
- Pengeluaran menunggu persetujuan tidak mengurangi saldo kas resmi.
- Persetujuan pengeluaran menggunakan PIN pemilik pada perangkat POS; PIN pemilik tidak boleh dibagikan kepada kasir.
- Setiap pengeluaran menyimpan nominal, kategori, alasan, pemohon, penyetuju, waktu, dan sesi terkait.

### 21.3 Penutupan sesi
- Sistem menghitung saldo kas yang diharapkan berdasarkan saldo awal + penerimaan tunai terkonfirmasi - pengeluaran kas yang disetujui.
- Kasir memasukkan jumlah fisik hasil hitung.
- Selisih wajib disertai alasan sebelum sesi ditutup.
- Selisih dicatat sebagai hasil rekonsiliasi, bukan otomatis dianggap kecurangan.
- Penutupan sesi tidak boleh mengubah payment event atau transaksi sumber.

## 22. Katalog, Pengguna, dan Konfigurasi Toko

### 22.1 Katalog lokal
- Katalog lokal menyimpan aroma/bibit serta lima tipe item MVP: REFILL, PURE_SEED, BOTTLE, PERFUME_BAG, dan ACCESSORY. Parfum jadi tidak termasuk.
- Data katalog yang dinonaktifkan tidak dihapus jika pernah direferensikan transaksi.
- Harga jual per aroma dan aturan harga khusus merupakan konfigurasi toko.
- Data pusat yang dipilih untuk digunakan disimpan sebagai referensi katalog terpilih; toko tidak boleh mengubah sumber pusat, tetapi boleh mengatur harga jual toko sesuai hak paket.
- Katalog pusat tersedia offline dari asset aplikasi; entitlement tetap wajib diperiksa.

### 22.2 Pengguna dan hak akses
- Aktor utama: OWNER dan CASHIER.
- Pemilik dapat beroperasi sendiri tanpa membuat akun kasir.
- Izin kasir diberikan per pengguna dengan prinsip default-deny untuk tindakan sensitif.
- Kasir tidak boleh mengubah harga pokok, resep, batas pemakaian bahan, saldo stok, konfigurasi lisensi, atau persetujuan yang menjadi hak pemilik.
- PIN kasir dan PIN pemilik berbeda; PIN pemilik tidak pernah dibagikan.
- Pemilik dapat mereset PIN kasir melalui prosedur autentikasi pemilik.
- Pemeriksaan hak akses dilakukan pada use case/domain dan repository boundary, bukan hanya menyembunyikan kontrol UI.
- Semua tindakan sensitif menyimpan aktor dan waktu.

### 22.3 Konfigurasi toko
- Konfigurasi toko mencakup identitas/tampilan struk, format nomor transaksi, aturan harga, batas diskon, profil resep, satuan inventori, ambang pemakaian bahan, dan preferensi operasional.
- Perubahan konfigurasi yang berdampak pada transaksi berikutnya tidak mengubah snapshot transaksi lama.
- Perubahan konfigurasi sensitif hanya dapat dilakukan pemilik dan masuk audit log.

## 23. Inventori, Penerimaan, Pemakaian, dan Stock Opname

### 23.1 Katalog bahan inventori
- Bahan inventori merupakan entitas terpisah dari barang jual dan dapat memiliki kategori buatan pemilik.
- Item inventori menyimpan nama, kategori, fungsi/deskripsi, satuan dasar, informasi keselamatan, dan catatan.
- Contoh kategori: bibit parfum, pelarut, bahan tambahan, pembersih, kemasan, dan perlengkapan.
- Alkohol, DPG, fixative, metanol pembersih/cuci botol, bibit, botol, tutup, dan sprayer harus dapat dicatat sebagai item inventori berbeda.
- Metanol hanya dicatat untuk fungsi pembersihan botol sesuai layanan yang disetujui; tidak diperlakukan sebagai bahan parfum atau bahan yang aman untuk kulit. Pemakaiannya pada layanan cuci botol adalah konsumsi stok terpisah dari komposisi resep.
- Satuan pembelian dapat berbeda dari satuan dasar stok (misalnya liter ke ml atau kilogram ke gram); konversi harus eksplisit dan tervalidasi.

### 23.2 Ledger stok
- Saldo stok dihitung dari saldo awal dan seluruh pergerakan ledger; tidak boleh diedit langsung.
- Jenis pergerakan minimal: saldo awal, penerimaan disetujui, pemakaian resep, penjualan barang, pengeluaran lain disetujui, koreksi hasil opname, dan reversal.
- Setiap pergerakan menyimpan item, kuantitas, satuan dasar, waktu, aktor, alasan/tujuan, saldo sebelum/sesudah atau informasi yang cukup untuk merekonstruksinya, serta referensi sumber.
- Ledger inventori adalah sumber otoritatif pergerakan stok. Audit log umum hanya mereferensikan peristiwa penting dan tidak menggandakan ledger.
- Pergerakan yang sudah diposting tidak dihapus; kesalahan ditangani dengan reversal/koreksi beralasan.

### 23.3 Saldo awal dan penerimaan stok
- Saldo awal item dicatat OWNER dengan alasan dan jejak audit.
- Pembelian/penerimaan stok dilakukan OWNER melalui satu form/nota yang dapat memuat banyak baris item. Nama pemasok dan nomor/catatan nota opsional; tidak ada alur pengajuan/persetujuan penerimaan terpisah.
- Setelah OWNER menyimpan nota pembelian secara berhasil, setiap baris langsung membentuk batch baru dan menambah stok resmi melalui ledger dalam operasi atomik.
- Harga beli per baris adalah nilai aktual setelah negosiasi/potongan. Biaya tambahan yang langsung terkait perolehan barang bersifat opsional dan dialokasikan proporsional terhadap nilai pembelian baris.
- Catat OWNER sebagai pelaku penerimaan; batch dan ledger tidak boleh dibuat parsial jika penyimpanan nota gagal.

### 23.4 Pemakaian bahan
- Pemakaian resep dalam batas otomatis yang ditetapkan pemilik dapat diposting saat transaksi berhasil disimpan.
- Setiap bahan diperiksa sendiri terhadap stok tersedia dan batas pemakaian. Lolosnya satu bahan tidak berarti bahan lain otomatis lolos.
- Jika stok fisik/batch tidak cukup, checkout langsung ditolak dan tidak ada pengurangan stok. Jika stok cukup tetapi pemakaian satu bahan melampaui batas kasir per sale line, checkout ditahan dan memerlukan persetujuan OWNER sesuai aturan batas pemakaian. Persetujuan tidak dapat mengesahkan stok negatif. Tidak ada pengurangan stok resmi selama menunggu.
- Kasir tidak dapat mengubah batas atau membuat pemakaian manual untuk menghindari kontrol.
- Pemakaian non-resep/keperluan lain memerlukan permintaan dan persetujuan pemilik sebelum stok berkurang.
- Pemakaian yang ditolak tidak boleh menghasilkan pergerakan stok.

### 23.5 Stock opname dan penyesuaian
- Stock opname dapat dilakukan kapan saja oleh pemilik atau pegawai.
- Pegawai boleh memasukkan hasil hitung fisik; koreksi saldo resmi hanya diposting setelah persetujuan pemilik.
- Selisih wajib memiliki alasan dan menyimpan jumlah sistem, jumlah fisik, selisih, pemeriksa, waktu, penyetuju, serta referensi koreksi.
- Penghitungan fisik tidak langsung mengubah saldo stok.
- Riwayat opname dan koreksi tidak dapat dihapus.

## 24. Backup, Pemulihan, dan Batas Operasi Offline POS

### 24.1 Enkripsi, backup POS, dan restore
- Database POS wajib terenkripsi saat tersimpan (*encryption at rest*); database plaintext tidak boleh menjadi penyimpanan operasional atau salinan sementara yang tertinggal.
- Kunci enkripsi database dibuat acak, dilindungi Android Keystore, dan tidak disimpan plaintext di database, log, atau backup.
- Backup otomatis lokal dijalankan paling banyak sekali per hari ketika ada perubahan data sejak backup terakhir; OWNER juga dapat membuat backup manual kapan saja.
- Simpan maksimal tiga generasi backup lokal. Pembuatan generasi baru tidak boleh menimpa backup terakhir yang masih valid sebelum backup baru lolos verifikasi.
- Backup mencakup data tenant, katalog lokal, pengguna/konfigurasi, transaksi, pembayaran, sesi kasir, ledger inventori, audit log, dan metadata yang diperlukan untuk pemulihan.
- Backup dienkripsi, memiliki ID unik, waktu pembuatan, versi aplikasi/skema, tenant binding, serta pemeriksaan integritas authenticated.
- Ekspor laporan bukan backup. OWNER dapat mengekspor backup terenkripsi ke media eksternal; recovery key tidak boleh disimpan bersama file backup.
- Recovery key OWNER dibuat saat inisialisasi, ditampilkan satu kali, dan harus disimpan OWNER secara offline. Aplikasi tidak menyimpan salinan recovery key yang dapat dibaca. Recovery key digunakan untuk membungkus kunci backup yang dapat dipulihkan lintas perangkat; kunci database operasional pada perangkat tetap dilindungi Android Keystore.
- Restore memvalidasi autentisitas/integritas, versi skema, tenant identity, device/license binding, foreign key, dan konsistensi ledger sebelum mengganti database aktif.
- Restore dilakukan melalui staging database dan swap atomik; jika validasi atau proses gagal, database aktif sebelumnya tetap utuh.
- Database rusak, gagal dibuka, atau ruang penyimpanan habis tidak boleh memicu pembuatan database kosong atau penghapusan backup lama.
- Backup yang dipulihkan ke perangkat pengganti hanya memulihkan data; tidak mengaktifkan lisensi atau mengotorisasi perangkat baru. Aktivasi perangkat baru tetap memerlukan QR otorisasi Platform Administrator.

### 24.2 Ketahanan offline dan siklus hidup aplikasi
- Transaksi, pembayaran lokal, sesi kasir, dan inventori yang sudah tersedia tetap berjalan offline sesuai entitlement.
- Operasi checkout harus atomik dan tahan terhadap force close, process kill, reboot, dan aplikasi dibuka ulang; status checkout yang belum pasti harus dipulihkan melalui idempotency key yang sama.
- Jika ruang penyimpanan habis atau penulisan database gagal, checkout ditolak secara utuh dengan pesan yang jelas; tidak boleh ada transaksi, pembayaran, atau pengurangan stok parsial.
- Perubahan jam mundur yang mencurigakan dapat mengunci transaksi baru sementara; riwayat, ekspor, dan pemulihan data tetap tersedia. Revalidasi QR administrator dapat memulihkan status waktu/lisensi.
- Status pencabutan lisensi tidak dapat dijamin instan pada perangkat yang offline.
- Jangan mengimplementasikan sinkronisasi multi-device pada MVP Utama.

### 24.3 Perangkat, pembaruan, dan periferal
- Baseline kompatibilitas awal adalah Android 10 atau lebih baru; kebutuhan RAM dan ruang kosong ditetapkan melalui pengujian perangkat fisik, dengan perangkat kelas 4 GB RAM sebagai target uji minimum, bukan klaim kompatibilitas sebelum lulus.
- Pembaruan APK wajib mempertahankan database pengguna melalui migrasi Room eksplisit. Kegagalan migrasi tidak boleh mengganti database dengan database kosong; aplikasi harus mempertahankan data lama dan menampilkan jalur pemulihan yang aman.
- Kegagalan printer Bluetooth, kertas habis, ekspor PDF, atau aplikasi berbagi tidak membatalkan transaksi yang sudah commit; cetak/ekspor dapat diulang dari riwayat.

### 24.3 Penanganan kegagalan
- Kegagalan penyimpanan, stok tidak cukup, resep tidak valid, pembayaran non-tunai belum terverifikasi, sesi kasir tidak aktif, atau entitlement tidak mengizinkan transaksi harus menghasilkan status dan pesan yang eksplisit.
- Retry tidak boleh menggandakan transaksi, pembayaran, pergerakan stok, atau penggunaan QR.
- Operasi yang memerlukan persetujuan tidak boleh ditampilkan sebagai berhasil sebelum pemilik menyetujuinya.
- Data lokal yang sudah tersimpan tidak boleh hilang hanya karena jaringan putus, lisensi berakhir, atau proses aplikasi dihentikan.

## 25. Batas Implementasi Arsitektur: MVP Utama dan MVP Lanjutan

### 25.1 Prinsip pemisahan
- Arsitektur boleh menetapkan fondasi untuk pengembangan jangka panjang, tetapi implementasi harus mengikuti prioritas MVP pada PRD.
- Fondasi yang wajib agar transaksi refill akurat tidak boleh ditunda jika penundaannya menyebabkan harga, konsumsi bahan, atau histori transaksi tidak dapat dipertanggungjawabkan.
- Fitur analitik dan otomasi lanjutan tidak boleh menghambat POS dasar selesai dan diuji.

### 25.2 Wajib MVP Utama
- Tenant lokal, aktivasi/demo/langganan melalui QR, entitlement, dan satu perangkat aktif per tenant.
- Pengguna OWNER/CASHIER, autentikasi PIN, hak akses dasar, serta sesi kasir.
- Katalog lokal aroma/bibit dan item pendukung yang termasuk lima tipe penjualan MVP.
- Transaksi refill/racikan, bibit murni, botol, tas parfum, dan aksesori.
- Harga per ml bibit per aroma, snapshot harga, keranjang, diskon sesuai batas, pembayaran lunas tunai/non-tunai/campuran, dan struk digital.
- Resep campuran yang dikonfigurasi pemilik, snapshot komposisi, kalkulasi volume, validasi kapasitas, dan pemakaian bahan aktual.
- **Fondasi inventori transaksi wajib MVP Utama:** master item inventori, pembelian/nota OWNER dengan banyak baris, penerimaan per baris menjadi batch/lot, pencatatan biaya tambahan langsung, saldo awal melalui penyesuaian OWNER yang diaudit, inventory ledger append-only, alokasi konsumsi FIFO, perhitungan HPP dari biaya aktual batch, koreksi nota append-only, dan penyesuaian stok OWNER dengan alasan serta audit.
- Seluruh pembelian, penerimaan batch, koreksi biaya, alokasi FIFO, konsumsi, dan penyesuaian stok harus menjaga saldo kuantitas serta nilai modal secara konsisten; stok tidak boleh negatif dan histori ledger/alokasi tidak boleh ditimpa.
- Kontrol batas pemakaian bahan sesuai aturan OWNER; stok tidak cukup menolak checkout secara utuh.
- Pembatalan keranjang sebelum checkout dan refund OWNER untuk transaksi settled, dengan alasan dan audit trail.
- Backup/restore minimum yang aman, operasi offline, serta ekspor/berbagi struk.

### 25.3 MVP Lanjutan
- Stock opname terjadwal/berulang, laporan selisih historis, dan analisis pola pemakaian.
- Pengeluaran stok non-penjualan dengan alur persetujuan/analisis tambahan.
- Kategori inventori kustom yang lebih luas, tanggal kedaluwarsa, stok minimum, rekomendasi pembelian ulang, analisis nilai modal tertahan, dan laporan inventori lanjutan.
- Laporan penjualan/keuangan/operasional yang lebih lengkap dan dashboard analitik.
- Manajemen pelanggan/member dan riwayat pembelian yang lebih lengkap.
- Katalog parfum pusat skala besar dan pencarian lanjutan.
- Multi-perangkat satu tenant beserta sinkronisasi dan resolusi konflik (V2 opsional, T20 paling akhir).
- Promosi/loyalitas dan assistant eksplorasi aroma/essential oil sesuai batas keselamatan serta validasi data.
- Produksi batch parfum jadi/BOM produksi tetap di luar MVP.

### 25.4 Batas penting untuk inventori MVP Utama
- Inventori MVP Utama bukan sekadar saldo dan ledger konsumsi. Fondasinya mencakup pembelian, batch penerimaan, FIFO, HPP, koreksi nota, dan penyesuaian stok OWNER agar setiap transaksi refill memiliki kuantitas serta biaya modal yang dapat ditelusuri.
- Setiap baris penerimaan pembelian menghasilkan batch/lot tersendiri. Batch lama tidak boleh ditimpa oleh pembelian baru.
- Konsumsi bahan mengalokasikan kuantitas ke batch tertua yang masih memiliki saldo. Biaya HPP berasal dari total biaya alokasi FIFO dalam Rupiah integer; aturan presisi unit_cost_scaled, COST_SCALE, pembagian sisa, dan migrasi mengikuti Bagian 33.6 serta 03-DATABASE-SCHEMA.md.
- Koreksi nota dan perubahan nilai modal dilakukan append-only. Nilai biaya yang sudah dialokasikan ke transaksi historis tidak dihitung ulang; koreksi hanya memengaruhi nilai stok yang masih tersisa sesuai kontrak schema/API.
- Penerimaan stok dan penyesuaian stok adalah kewenangan OWNER. Saldo awal dicatat melalui mekanisme penyesuaian yang memiliki alasan dan audit, bukan dengan mengubah saldo langsung.
- Pemakaian resep yang berada dalam batas konfigurasi diposting otomatis bersama transaksi. Pemakaian di atas batas yang diatur OWNER mengikuti alur persetujuan OWNER yang ditetapkan PRD; stok tidak cukup selalu menolak checkout secara utuh.
- Stock opname terjadwal, pengeluaran stok non-penjualan lanjutan, forecasting, rekomendasi pembelian, dan laporan inventori kompleks tidak dibangun pada MVP Utama.
- Jika toko belum memasukkan saldo awal/penerimaan bahan, sistem tidak boleh menganggap stok tersedia tanpa batas. Pemilik harus menginisialisasi saldo melalui proses yang disetujui.
### 25.5 Keputusan implementasi yang ditunda
- Backend, VPS, sinkronisasi cloud, dan multi-device tidak dibangun pada MVP Utama.
- Payment gateway dan verifikasi transfer/QRIS otomatis tidak dibangun; konfirmasi dilakukan manual oleh kasir.
- Integrasi WhatsApp API/otomatisasi pesan tidak dibangun; gunakan share intent dan template pesan.
- Akuntansi penuh, hutang pemasok, payroll, shift/absensi, cabang, dan portal pelanggan tidak masuk MVP Utama.

---

## 26. Onboarding Tenant POS Parfum

### 26.1 Alur registrasi awal yang disepakati
1. Pemilik memasang dan membuka POS Parfum.
2. Pemilik mengisi nama toko, nama pemilik, nomor WhatsApp, dan alamat opsional.
3. POS menyimpan data tersebut sebagai registrasi sementara lokal; data ini belum menjadi tenant resmi.
4. POS membuat QR permintaan registrasi.
5. Administrator memindai QR dan melakukan pemeriksaan.
6. Administrator membuat `tenant_id` permanen dan mengotorisasi perangkat.
7. Administrator menerbitkan demo Premium 14 hari melalui QR response bertanda tangan.
8. POS memverifikasi response, lalu menerapkan identitas tenant dan lisensi secara atomik.
9. Pemilik melanjutkan konfigurasi toko: katalog, resep, bahan, pengguna, dan pengaturan.
10. Transaksi baru hanya dibuka setelah tenant, lisensi, dan persyaratan kesiapan toko terpenuhi.

### 26.2 Ketahanan alur
- Data registrasi sementara harus tetap tersimpan jika aplikasi ditutup, QR gagal dibaca, atau proses perlu diulang.
- Registrasi sementara tidak boleh dianggap sebagai tenant aktif.
- POS tidak boleh mengizinkan transaksi sebelum identitas tenant dan lisensi sah diterapkan.
- QR response harus terikat pada request, product, tenant, dan device yang benar; pemindaian ulang bersifat idempotent.
- Kegagalan aktivasi tidak boleh menghapus data registrasi atau konfigurasi lokal.
- Registrasi tenant dan penerbitan demo tetap dikendalikan administrator; tidak ada aktivasi otomatis tanpa otorisasi.

## 27. Akun Pengguna Toko, PIN, dan Pemulihan Akses

### 27.1 Model akun dan peran MVP
- Peran awal adalah OWNER dan CASHIER.
- Satu toko boleh memiliki beberapa akun CASHIER; setiap akun mempunyai identitas dan PIN unik.
- OWNER boleh mengoperasikan toko tanpa membuat akun CASHIER.
- Setiap transaksi, sesi kasir, pengajuan, persetujuan, dan aktivitas stok harus merekam identitas akun pelaku.
- Akun CASHIER yang dinonaktifkan tidak dapat login, tetapi histori aktivitasnya tetap dipertahankan.
- Akun yang sudah memiliki histori transaksi tidak boleh dihapus permanen; gunakan penonaktifan.
- OWNER dapat membuat, menonaktifkan, dan mereset PIN CASHIER.

### 27.2 Otorisasi
- Terapkan prinsip default-deny: izin harus diberikan secara eksplisit.
- Pemeriksaan hak akses wajib dilakukan pada lapisan domain/use case, bukan hanya dengan menyembunyikan tombol UI.
- CASHIER tidak boleh menyetujui tindakan yang menjadi kewenangan OWNER, mengubah konfigurasi resep/harga dasar, atau mengedit saldo stok secara langsung.
- Tindakan sensitif yang memerlukan persetujuan OWNER harus meminta autentikasi OWNER secara terpisah; PIN OWNER tidak boleh dibagikan kepada CASHIER.
- Setiap persetujuan, penolakan, reset PIN, penonaktifan akun, dan tindakan sensitif dicatat dengan aktor dan waktu.
- Hak administrator platform tidak boleh tersedia pada aplikasi POS.

### 27.3 Kebijakan PIN
- PIN minimal 6 digit.
- PIN tidak boleh disimpan sebagai teks biasa; gunakan password KDF/hash yang sesuai dengan salt unik per akun dan parameter yang dapat diperbarui.
- Terapkan pembatasan percobaan gagal dan penguncian sementara bertahap.
- Jangan menyediakan PIN universal, PIN bawaan yang tetap, atau backdoor.
- Sesi pengguna harus tetap terikat pada identitas akun dan divalidasi kembali saat melanjutkan sesi kasir setelah aplikasi ditutup/restart.

### 27.4 Pemulihan OWNER
- WhatsApp terdaftar dapat menjadi salah satu faktor verifikasi pemulihan, tetapi tidak boleh menjadi satu-satunya bukti kepemilikan.
- Pemulihan harus menggunakan prosedur terotorisasi tambahan yang ditetapkan pada desain keamanan implementasi.
- Pemulihan tidak boleh menghapus data toko, transaksi, ledger, maupun histori audit.
- Perubahan kredensial dan hasil pemulihan harus dicatat dalam audit trail.
- Tidak boleh ada mekanisme pemulihan melalui PIN universal atau akses tersembunyi.

## 28. Mesin Harga dan Snapshot Transaksi

### 28.1 Prinsip harga
- Harga refill/racikan menghitung volume bibit × harga jual bibit/ml, ditambah komponen alkohol, DPG, dan/atau fixative yang OWNER tetapkan untuk ditagihkan berdasarkan harga jual/ml bahan tersebut. Nilai 0 berarti gratis; bahan gratis tetap dicatat sebagai konsumsi stok dan HPP.
- Layanan cuci botol metanol merupakan layanan terpisah dan selalu gratis bagi pelanggan: OWNER hanya mengaktifkan/menonaktifkan fitur serta menetapkan takaran tetap integer ml per botol; tidak ada harga layanan. KASIR dapat memilih layanan untuk masing-masing baris botol/refill; pemakaian metanol dihitung dari takaran × jumlah botol yang dipilih, divalidasi stoknya saat checkout, dicatat terpisah dari resep, dan dialokasikan FIFO sebagai HPP.
- Bibit murni tidak menggunakan kalkulator campuran.
- Botol, tas parfum, dan aksesori memakai harga per PCS. Tidak ada SKU parfum jadi atau menu harga refill berdasarkan ukuran botol.
- Harga uang menggunakan integer Rupiah; volume tersimpan menggunakan integer ml bulat. Hindari floating-point untuk nilai yang dipersistenkan.
- Diskon diterapkan sebagai pengurang nilai tagihan sesuai aturan PRD; total akhir tidak boleh negatif.
- Diskon dan biaya tambahan harus dicatat sebagai komponen eksplisit; hasil akhir tidak boleh negatif.
- Urutan perhitungan, basis diskon, serta kebijakan pembulatan harus konsisten dan ditetapkan sebelum implementasi.

### 28.2 Snapshot dan otorisasi harga
- Saat transaksi disimpan, simpan snapshot harga dasar, kuantitas/volume, komponen biaya, diskon, biaya tambahan, dan total.
- Perubahan harga katalog atau aturan promosi tidak boleh mengubah transaksi lama.
- CASHIER tidak boleh mengubah harga dasar katalog.
- Penyesuaian harga manual, bila diaktifkan untuk peran tertentu, harus memiliki alasan, batas, otorisasi, dan audit; jangan menyediakan jalur edit harga tanpa jejak.
- CASHIER tidak membuat, mengubah, memilih manual, atau memasukkan nominal diskon. Sistem menerapkan otomatis aturan diskon aktif yang dibuat OWNER; diskon mengurangi total dan tidak boleh membuat grand total negatif.

## 29. Promotion Engine

### 29.1 Tujuan dan model
Promotion Engine adalah mesin aturan promosi terpusat pada domain POS. Promosi tidak dibatasi menjadi diskon nominal/persentase; sistem harus dapat mengevaluasi kondisi pemicu dan menghasilkan satu atau lebih benefit yang telah diotorisasi.

Setiap promosi memiliki identitas, nama/deskripsi, status, periode berlaku, kondisi pemicu, cakupan item/pelanggan/transaksi, benefit, batas penggunaan, kuota, prioritas, aturan kombinasi, dan kebijakan ketika hadiah tidak tersedia. Aturan promosi yang telah dipakai harus disimpan sebagai snapshot pada transaksi.

### 29.2 Kondisi pemicu yang perlu didukung
- Nilai subtotal atau total belanja minimum/maksimum.
- Volume refill minimum/maksimum.
- Jumlah item atau kuantitas pembelian.
- Item, aroma/varian, kategori, atau kombinasi produk tertentu.
- Jenis transaksi atau layanan yang memenuhi syarat.
- Pelanggan baru, pelanggan terdaftar, atau kelompok/tingkat member.
- Jumlah kunjungan/transaksi yang memenuhi syarat.
- Hari, tanggal, rentang waktu, jam, atau periode kampanye.
- Kode voucher atau sumber referral pada fase yang mendukungnya.

### 29.3 Benefit yang perlu didukung
- Diskon persentase dan nominal.
- Harga khusus item/aroma/varian/kategori/volume.
- Diskon per item atau seluruh transaksi.
- Buy X Get Y, termasuk gratis item atau aroma lain.
- Bonus volume atau refill gratis dengan batas volume/jenis yang ditentukan.
- Hadiah barang seperti sampel parfum, botol, kantong, aksesori, atau merchandise.
- Paket/bundling dengan harga khusus.
- Voucher untuk transaksi berikutnya.
- Stempel kunjungan/refill, poin, dan reward pelanggan.
- Benefit member dan referral sebagai kemampuan perluasan.

### 29.4 Aturan evaluasi dan kombinasi
- Promosi harus memiliki periode, status, kuota, batas penggunaan per transaksi/pelanggan, dan aturan pengulangan yang eksplisit.
- Promosi dapat dibatasi pada aroma/item tertentu, termasuk kampanye untuk aroma yang lambat terjual atau produk baru.
- Pemilik dapat menentukan apakah benefit boleh digabung dengan promosi lain.
- Dua diskon harga yang bertabrakan pada item/basis yang sama tidak boleh dijumlahkan secara otomatis.
- Gunakan prioritas dan aturan konflik yang deterministik; jangan memilih atau menggabungkan promosi secara acak.
- Jika hadiah habis, ikuti kebijakan yang dikonfigurasi: hentikan benefit, tawarkan alternatif yang telah disetujui, atau tandai tidak memenuhi syarat. Jangan membuat stok negatif atau mengganti hadiah tanpa otorisasi.
- Kasir tidak boleh mengubah aturan promosi atau memaksa benefit yang tidak memenuhi syarat.

### 29.5 Stempel, poin, dan reward
- Reward personal harus dicatat dalam ledger append-oriented, bukan hanya penghitung yang dapat diedit.
- Contoh program: setiap refill yang memenuhi syarat menambah satu stempel; setelah mencapai jumlah yang ditentukan (misalnya 10), pelanggan memperoleh satu hak refill gratis sesuai batas yang ditentukan pemilik.
- Aturan jumlah stempel, transaksi yang memenuhi syarat, aroma/volume yang dikecualikan, benefit penukaran, masa berlaku, dan batas pemakaian dapat dikonfigurasi.- Penukaran reward harus membuat catatan redemption yang terhubung dengan transaksi.
- Pembatalan atau koreksi transaksi harus membuat reversal/adjustment reward; jangan menghapus histori reward.
- Kasir tidak boleh mengubah saldo poin, stempel, voucher, atau hak reward secara langsung.
- Transaksi anonim tetap dapat menerima promosi langsung, tetapi reward personal seperti stempel/poin memerlukan identitas pelanggan yang dapat dikenali secara konsisten.

### 29.6 Dampak inventori dan laporan
- Hadiah barang dan refill gratis harus mencatat konsumsi bahan/kemasan pada ledger inventori sesuai pemakaian aktual.
- Barang hadiah yang keluar dicatat sebagai penggunaan promosi, bukan penjualan normal.
- Benefit gratis tetap mempunyai biaya/HPP untuk laporan profitabilitas promosi.
- Reward yang diterbitkan, digunakan, kedaluwarsa, dibatalkan, atau dikoreksi harus dapat ditelusuri.
- Kegagalan menyimpan transaksi tidak boleh meninggalkan reward atau pengurangan stok yang terpisah dari transaksi sumber.

### 29.7 Tahap implementasi
- Fondasi Promotion Engine dan model aturan generik disiapkan dalam arsitektur sejak awal.
- MVP Utama memprioritaskan diskon nominal/persentase, diskon item/aroma dan minimum belanja/volume, harga khusus yang sederhana, serta hadiah langsung atau bonus refill dengan syarat yang eksplisit.
- Program stempel sederhana dapat dimasukkan MVP Utama hanya jika identitas pelanggan dan ledger reward minimum siap tanpa menghambat transaksi dasar; bila tidak, implementasinya masuk MVP Lanjutan.
- MVP Lanjutan mencakup program loyalitas penuh, poin dan penukaran, voucher kampanye, member bertingkat, referral, aturan kombinasi kompleks, dan analitik efektivitas promosi.
- Otomasi promosi berbasis perilaku pelanggan dan personalisasi lanjutan masuk Backlog V2.
- Pembagian paket Basic/Premium tidak dikunci pada tahap ini; Promotion Engine harus mendukung entitlement per produk/paket tanpa menanam aturan paket secara permanen di mesin inti.

## 30. Ketergantungan Desain Katalog

- Model katalog pusat mengikuti keputusan PRD terbaru: 3.000 record tertanam di APK; pilihan aktif disimpan per tenant.
- Katalog pusat bersifat read-only bagi toko. OWNER Premium hanya dapat mengaktifkan pilihan tenant dan menambahkan baris lokal melalui form; baris lokal dapat diedit OWNER.
- Katalog barang jual dan item bahan inventori tetap entitas berbeda yang terhubung melalui referensi eksplisit bila diperlukan.

## 31. Keranjang, Penyelesaian Transaksi, dan Struk

### 31.1 Model keranjang multi-item
- Satu transaksi dapat berisi beberapa baris item dalam satu struk.
- Satu keranjang boleh mencampur beberapa refill/racikan, bibit murni, botol, tas parfum, dan aksesori yang termasuk tipe penjualan MVP.
- Setiap refill/racikan adalah baris tersendiri dan menyimpan aroma, volume isi, profil resep, komposisi bahan, volume hasil, harga per ml bibit, diskon, serta snapshot aturan yang relevan.
- Setiap jenis item tetap menggunakan aturan harga, stok, dan validasi domainnya sendiri; jangan menyatukan semua jenis item ke satu rumus refill.
- Satu transaksi memiliki satu nomor transaksi, satu total tagihan, dan dapat memiliki beberapa record metode pembayaran dalam checkout yang sama; tidak ada pembayaran pada waktu berbeda untuk melunasi tagihan.

### 31.2 Siklus hidup keranjang
- Keranjang sebelum disimpan hanya berada di memori sesi aktif.
- Keranjang tidak disimpan otomatis sebagai draft dan tidak dipulihkan setelah aplikasi tertutup, crash, restart, atau perangkat kehabisan daya.
- Kasir dapat mengubah/menghapus item atau mengosongkan keranjang sebelum transaksi disimpan tanpa PIN atau persetujuan OWNER.
- Mengosongkan keranjang bukan pembatalan transaksi karena belum ada transaksi resmi; tindakan ini tidak membuat catatan pembatalan, payment event, atau pergerakan stok.
- Tidak ada pembayaran, pemakaian stok, penerbitan reward, atau pencatatan transaksi resmi sebelum proses penyimpanan berhasil.

### 31.3 Penyimpanan atomik dan idempotensi
- Penyimpanan transaksi menerapkan prinsip all-or-nothing melalui satu transaksi database lokal untuk seluruh perubahan yang saling terkait.
- Minimal mencakup header transaksi, detail item, snapshot harga/promosi/resep, payment event yang dikonfirmasi, perubahan ledger stok, dan penerbitan/pemakaian/reversal reward yang terkait.
- Jika salah satu bagian gagal, seluruh perubahan dalam operasi tersebut harus rollback; tidak boleh ada transaksi tanpa detail, pembayaran parsial yang tidak sah, stok terpotong tanpa transaksi, atau reward yatim.
- Kegagalan penyimpanan menampilkan pesan yang jelas dan tidak mengklaim transaksi berhasil. Kasir harus memeriksa riwayat sebelum mencoba ulang untuk mencegah duplikasi.
- Retry operasi yang sama tidak boleh menggandakan transaksi, pembayaran, stok, maupun reward. Gunakan identitas operasi/idempotency yang stabil untuk proses commit.
- Nomor transaksi baru hanya dianggap terpakai ketika transaksi berhasil commit. Kegagalan sebelum commit tidak boleh menghasilkan nomor transaksi yang tampak sebagai transaksi resmi.
- Kegagalan database/storage tidak boleh ditangani dengan menyimpan sebagian data lalu menyelesaikannya diam-diam di latar belakang.

### 31.4 Nomor transaksi
- Nomor transaksi dibuat otomatis oleh sistem; kasir tidak menginput atau mengubahnya.
- Prefix nomor transaksi adalah `TRX`; contoh format tampilan: `TRX-20261217-000123`.
- Format contoh bukan satu-satunya mekanisme jaminan keunikan. Database wajib menjamin constraint unik dan generator harus aman terhadap crash serta percobaan simpan bersamaan.
- Nomor yang sama dipakai pada seluruh salinan struk, cetak ulang, pembagian ulang, dan versi struk hasil koreksi.
- Transaksi baru memperoleh nomor baru. Koreksi atau pembatalan tidak mengubah identitas transaksi asal.
- Jangan menggunakan penghitung di memori sebagai satu-satunya sumber nomor urut.

### 31.5 Pembatalan keranjang, transaksi, dan refund
- Keranjang yang belum disimpan boleh dibuang oleh CASHIER atau OWNER tanpa persetujuan tambahan.
- CASHIER dapat membatalkan keranjang/draft dan transaksi yang belum berhasil checkout/settled tanpa PIN atau persetujuan OWNER. Alasan, identitas pelaku, waktu, dan referensi dicatat; OWNER menerima pemberitahuan lokal/tertunda.
- Jika checkout berstatus PROCESSING atau NEEDS_VERIFICATION, pembatalan ditahan sampai status dipastikan melalui idempotency key yang sama.
- OWNER dapat membatalkan transaksi yang belum settled melalui autentikasi akunnya sendiri.
- Transaksi settled tidak dapat dibatalkan; pengembalian dana dilakukan melalui refund OWNER dengan alasan wajib.
- Transaksi asal tidak dihapus. Karena transaksi belum settled belum mengurangi stok, pembatalannya tidak membuat reversal stok fiktif.
- Jangan menerapkan otorisasi pembatalan transaksi tersimpan pada tindakan membuang keranjang yang belum pernah disimpan.

### 31.6 Identitas pelanggan pada transaksi dan struk
- Pelanggan/member bersifat opsional untuk transaksi; kasir dapat memilih pelanggan terdaftar atau Pelanggan Umum.
- Jika pelanggan terdaftar dipilih, transaksi menyimpan referensi stabil ke identitas pelanggan (`customer_id` konseptual), bukan hanya menyalin nama sebagai identitas relasional.
- Struk untuk pelanggan terdaftar menampilkan minimal nomor member dan nama pelanggan.
- Nomor WhatsApp tidak wajib ditampilkan pada struk; pertimbangkan privasi.
- Untuk transaksi anonim, identitas member tidak ditampilkan dan transaksi dapat diberi label Pelanggan Umum.
- Promosi umum dapat berlaku untuk transaksi anonim. Promosi yang mensyaratkan status/identitas member hanya berlaku jika pelanggan teridentifikasi dan memenuhi syarat.
- Poin/stempel/reward personal hanya diberikan kepada pelanggan yang teridentifikasi secara konsisten. Transaksi anonim tetap dapat menerima benefit langsung yang tidak memerlukan akun pelanggan.
- Riwayat transaksi menyimpan snapshot identitas tampilan pelanggan saat transaksi dibuat agar bukti historis tidak berubah ketika profil pelanggan diperbarui.

### 31.7 Perubahan pelanggan setelah transaksi
- Sebelum transaksi disimpan, CASHIER boleh mengganti atau menghapus pelanggan yang dipilih tanpa persetujuan.
- Setelah transaksi tersimpan, setiap perubahan relasi pelanggan hanya boleh dilakukan langsung oleh OWNER dengan autentikasi OWNER dan alasan wajib; CASHIER tidak memiliki kewenangan untuk mengubah relasi pelanggan pada transaksi tersimpan.
- Simpan identitas pelanggan lama, identitas pelanggan baru (atau status Pelanggan Umum), alasan, OWNER pelaksana, dan waktu perubahan.
- Dampak terhadap promosi, poin, stempel, dan reward dihitung melalui mekanisme koreksi/adjustment yang tercatat; jangan memindahkan saldo atau histori reward secara diam-diam.
- Transaksi asli, snapshot awal, dan seluruh jejak perubahan tetap dapat ditelusuri.

### 31.8 Pembuatan dan format struk
- Setelah transaksi berhasil commit, sistem membuat data struk dari snapshot transaksi yang tersimpan; struk bukan sumber data transaksi yang berdiri sendiri.
- MVP Utama mendukung struk thermal Bluetooth ukuran 58 mm dan 80 mm serta struk PDF digital.
- Format pesan/chat WhatsApp yang menyerupai percakapan masuk MVP Lanjutan.
- Semua format memakai sumber data dan aturan pemformatan nominal yang sama agar total, item, pelanggan, diskon, dan pembayaran konsisten.
- Isi minimal struk: identitas/kontak toko, nomor dan tanggal transaksi, identitas pelanggan (nomor member dan nama jika tersedia), daftar item dan rincian refill yang relevan, harga, diskon/promosi, total tagihan, rincian pembayaran lunas, dan nama kasir.
- Struk menampilkan promosi/benefit yang benar-benar diterapkan pada transaksi, bukan daftar promosi yang sekadar tersedia.
- Format thermal boleh lebih ringkas daripada PDF, tetapi tidak boleh mengubah makna atau nominal.
- Template pesan WhatsApp pada fase MVP Lanjutan tetap menggunakan mekanisme berbagi oleh pengguna; tidak mengasumsikan WhatsApp API atau pengiriman otomatis.

### 31.9 Kegagalan cetak, ekspor, dan pembagian
- Keberhasilan transaksi ditentukan oleh commit database, bukan keberhasilan printer, pembuatan file PDF, atau aplikasi berbagi.
- Kegagalan/putus koneksi printer Bluetooth, kertas habis, kegagalan ekspor PDF, atau kegagalan membuka aplikasi berbagi tidak membatalkan transaksi.
- Kasir dapat membuka kembali transaksi dari riwayat dan mencoba mencetak/mengekspor/membagikan struk lagi.
- Pengulangan cetak/bagi tidak boleh membuat transaksi atau payment event baru.
- Setelah transaksi berhasil disimpan, aplikasi menampilkan halaman hasil transaksi. Jika aplikasi tertutup sebelum struk dicetak/dibagikan, transaksi tetap dapat ditemukan dari riwayat.

### 31.10 Koreksi transaksi dan versi struk
- Struk yang telah diterbitkan tidak boleh diedit langsung.
- Koreksi transaksi mengikuti prosedur koreksi yang memerlukan otorisasi OWNER sebagaimana aturan transaksi tersimpan.
- Setelah koreksi berhasil, sistem menghasilkan versi struk terbaru yang diberi penanda "Telah Dikoreksi".
- Struk versi sebelumnya tetap tersimpan dan dapat ditelusuri; nomor transaksi asal tetap sama.
- Riwayat koreksi memuat alasan, perubahan sebelum/sesudah, pengaju, penyetuju, dan waktu.
- Perubahan pembayaran, stok, promosi, atau reward akibat koreksi harus direpresentasikan dengan payment adjustment/refund/reversal/ledger adjustment yang sesuai, bukan mengedit histori secara diam-diam.


## 32. Profil Pelanggan, Identitas, dan Siklus Hidup CRM

Bagian ini menetapkan arsitektur pelanggan POS Parfum. Implementasi dilakukan bertahap sesuai MVP Utama, MVP Lanjutan, dan Backlog V2. Fondasi relasi dan identitas disiapkan tanpa memaksakan seluruh fitur CRM masuk ke MVP Utama.

### 32.1 Identitas dan nomor pelanggan
- Setiap profil pelanggan memiliki `customer_id` internal yang stabil dan menjadi identitas relasional permanen untuk transaksi, pembayaran terkait, histori, preferensi, formula, serta program pelanggan.
- Nomor pelanggan (`member_number`) adalah identifier tampilan yang dibuat otomatis oleh sistem dengan prefix tetap **`CST`** (mis. `CST000001`) dan wajib unik dalam tenant (`UNIQUE(tenant_id, member_number)`).
- Format **`CST`** bersifat tetap dan tidak dapat diubah OWNER. Tidak tersedia pengaturan prefix, nomor awal, maupun jumlah digit, serta tidak tersedia input nomor bebas atau custom per pelanggan.
- Nomor yang sudah diterbitkan bersifat immutable dan tidak pernah digunakan ulang, termasuk setelah profil dinonaktifkan.
- Generator nomor wajib memakai urutan persisten atomik di dalam transaksi database (bukan `COUNT(*)`), sehingga aman terhadap pembuatan bersamaan, kegagalan penyimpanan (rollback), dan crash; keunikan dijamin oleh constraint database.

### 32.2 Registrasi dan deteksi duplikasi
- Nama pelanggan wajib; nomor WhatsApp dan alamat opsional.
- Pelanggan dapat bertransaksi sebagai Pelanggan Umum tanpa membuat profil.
- Nomor WhatsApp dinormalisasi sebelum pemeriksaan duplikasi sehingga variasi format nomor yang sama tidak dapat lolos.
- Jika nomor WhatsApp yang sudah dinormalisasi telah digunakan oleh profil pelanggan lain pada tenant yang sama, sistem **wajib menolak** penyimpanan tanpa opsi override OWNER.
- Nama yang sama saja tidak cukup untuk menyimpulkan dua profil adalah orang yang sama. Sistem tidak boleh menggabungkan profil otomatis hanya berdasarkan nama atau nomor WhatsApp.
- Consent pemasaran WhatsApp (`whatsapp_marketing_consent`) default `false`, terpisah dari nomor kontak profil maupun kontak transaksi, dan tidak boleh otomatis aktif saat nomor WhatsApp diisi.

### 32.3 Profil dan hak pengelolaan
- Profil dasar T16 mencakup `customer_id`, nomor member `CST...`, nama, WhatsApp opsional (tersimpan ternormalisasi), alamat opsional, consent pemasaran WhatsApp, tanggal bergabung, dan status aktif/nonaktif.
- Pengelolaan profil (tambah, ubah, aktivasi/nonaktif) dan pengaitan transaksi Pelanggan Umum ke profil hanya dilakukan OWNER dan wajib tercatat dalam `audit_log`. KASIR hanya dapat mencari dan memilih profil aktif untuk transaksi POS baru.
- Pengaitan transaksi Pelanggan Umum hanya memperbarui `sale_transaction.customer_id` tanpa mengubah detail transaksi maupun snapshot historis (`customer_member_number_snapshot`, `customer_name_snapshot`, `customer_contact_snapshot`, item, pembayaran, diskon, stok, refund).
- Data preferensi aroma, segmen, penggabungan profil, serta impor/ekspor CSV/XLSX berada pada tahap T19 (bukan bagian T16).
- Data WhatsApp dan informasi pribadi hanya ditampilkan kepada peran yang memerlukannya untuk pelayanan. Ekspor seluruh data pelanggan hanya boleh dilakukan OWNER (T19).

### 32.4 Preferensi aroma dan formula pelanggan
- MVP Lanjutan dapat menyediakan preferensi aroma terstruktur, termasuk keluarga/karakter aroma, intensitas, konteks penggunaan, aroma yang disukai, dan aroma yang dihindari.
- Pelanggan dapat memiliki beberapa formula racikan tersimpan untuk pemesanan ulang.
- Formula pelanggan harus terhubung ke identitas aroma/produk dan versi resep yang valid pada saat formula dibuat.
- Formula menyimpan snapshot komposisi dan versi; perubahan resep katalog atau resep toko tidak boleh diam-diam mengubah formula lama.
- Formula tersimpan bukan transaksi dan tidak otomatis mengurangi stok. Pemakaian formula untuk transaksi baru tetap menjalani validasi harga, stok, resep aktif, dan otorisasi yang berlaku.
- Aroma Finder dasar dapat dikembangkan bertahap pada MVP Lanjutan; rekomendasi prediktif/canggih masuk Backlog V2.

### 32.5 Kategori dan segmentasi pelanggan
- OWNER dapat membuat dan mengelola kategori/segmen pelanggan sesuai kebutuhan toko; kategori tidak dikunci pada daftar tetap.
- Satu pelanggan dapat memiliki lebih dari satu kategori jika diperlukan.
- Penetapan kategori oleh CASHIER hanya diperbolehkan jika OWNER memberikan izin.
- Kategori pelanggan, status aktif/nonaktif, dan keikutsertaan program loyalitas adalah tiga konsep terpisah dan tidak boleh digabung menjadi satu field/status.
- Kategori dapat digunakan Promotion Engine sebagai kondisi kelayakan promosi, tetapi penetapan kategori tidak otomatis memberi diskon atau benefit.
- Pengelolaan kategori dan penetapan pelanggan ditargetkan pada MVP Lanjutan; fondasi relasinya disiapkan sejak desain.
- Segmentasi otomatis berdasarkan pola transaksi/perilaku, termasuk kampanye yang dipicu otomatis, masuk Backlog V2.

### 32.6 Program, promosi, dan loyalitas pelanggan
- Profil pelanggan memiliki bagian tampilan Program & Loyalitas untuk memperlihatkan program yang diikuti, status keikutsertaan, progres stempel, saldo poin, voucher yang tersedia/kedaluwarsa, hadiah, penukaran, dan riwayat aktivitas yang relevan.
- Profil hanya menampilkan status dan hasil program; aturan, periode, kelayakan, kuota, benefit, dan kombinasi promosi tetap dimiliki Promotion Engine.
- Pelanggan tidak otomatis terdaftar pada semua program. Keikutsertaan dan kelayakan mengikuti aturan masing-masing program.
- Stempel, poin, voucher, dan reward personal menggunakan ledger/record transaksi append-oriented; saldo ringkasan bukan satu-satunya sumber kebenaran.
- Penerbitan, penukaran, kedaluwarsa, koreksi, dan pembatalan reward harus dapat ditelusuri. Pembatalan/koreksi transaksi sumber menghasilkan reversal/adjustment, bukan menghapus histori.
- Fitur program loyalitas penuh, poin dan penukaran, voucher pelanggan, member bertingkat, referral, serta analitik promosi ditempatkan bertahap pada MVP Lanjutan sesuai prioritas Promotion Engine.

### 32.7 Riwayat transaksi dan analisis nilai pelanggan
- Riwayat pelanggan mengambil data dari transaksi resmi dan menampilkan status transaksi, detail item/aroma/volume/racikan, promosi, pembayaran, refund, dan pembatalan sesuai hak akses.
- Snapshot transaksi tetap mempertahankan identitas tampilan pelanggan pada saat transaksi dibuat; pembaruan profil tidak menulis ulang bukti historis.
- Ringkasan pelanggan dapat mencakup jumlah transaksi yang memenuhi syarat, nilai pembayaran terealisasi bersih, rata-rata nilai transaksi, pembelian terakhir, aroma yang sering dibeli, dan total volume refill.
- Historical Customer Value dihitung dari nilai transaksi settled setelah refund; transaksi batal tidak dihitung.
- Jangan menyamakan omzet penjualan, kas diterima, dan laba; ketiganya adalah metrik berbeda.
- Predictive Customer Lifetime Value (CLV), prediksi pelanggan berhenti membeli, dan rekomendasi promo berdasarkan perilaku masuk Backlog V2.

### 32.8 Impor dan ekspor pelanggan
- Impor pelanggan dari XLSX dan CSV ditargetkan pada MVP Lanjutan.
- Impor menyediakan pemetaan kolom, pratinjau, validasi, deteksi duplikasi, ringkasan hasil, dan laporan baris gagal.
- Baris valid dapat diproses tanpa memaksa seluruh file gagal akibat satu baris invalid; hasil tiap baris harus dapat ditelusuri dan retry tidak menggandakan profil.
- Nomor pelanggan hasil impor tetap dibuat oleh generator otomatis toko; nomor dari file sumber tidak menjadi nomor pelanggan resmi kecuali kelak ada kebijakan migrasi terpisah yang disetujui.
- Ekspor seluruh data pelanggan hanya boleh dilakukan OWNER dan harus melalui izin/konfirmasi yang sesuai.
- Aktivitas impor/ekspor mencatat aktor, waktu, ringkasan hasil, dan referensi file/proses tanpa menyimpan data pribadi berlebihan ke log.

### 32.9 Persetujuan komunikasi WhatsApp
- Nomor WhatsApp untuk komunikasi operasional transaksi dipisahkan dari persetujuan pemasaran.
- Memberikan nomor WhatsApp tidak berarti pelanggan menyetujui promosi.
- Pada registrasi, pilihan persetujuan promosi ditampilkan sebagai opsi terpisah dan secara default tidak dicentang.
- Penolakan atau tidak mengisi persetujuan tidak menghalangi registrasi maupun transaksi.
- Status persetujuan, waktu, sumber/peristiwa perubahan, dan pencabutan dicatat. Pelanggan dapat mencabut persetujuan kapan saja.
- Sistem tidak boleh mengirim kampanye pemasaran kepada pelanggan yang tidak memiliki persetujuan aktif.
- Pengiriman kampanye tetap bertahap pada MVP Lanjutan/Backlog V2; pada tahap awal, komunikasi yang memang tersedia harus mengikuti mekanisme berbagi yang diprakarsai pengguna dan tidak mengklaim WhatsApp API/otomasi yang belum dibangun.

### 32.10 Penggabungan, penghapusan, dan aktivasi profil
- Penggabungan profil duplikat hanya boleh dilakukan OWNER dengan konfirmasi eksplisit dan alasan wajib.
- Penggabungan mempertahankan seluruh relasi transaksi, pembayaran, ledger stok/reward, voucher, preferensi, formula, dan audit. Tidak ada transaksi historis yang dibuat ulang atau dihapus.
- Nomor pelanggan profil sumber yang digabung tidak boleh dipakai ulang; nomor lama tetap dapat ditelusuri melalui histori/audit dan identitas internal yang dipertahankan sebagai alias/rekam penggabungan.
- Proses penggabungan harus atomik atau menggunakan prosedur pemulihan yang mencegah profil setengah tergabung. Jika ada konflik data/ledger yang tidak dapat direkonsiliasi dengan aman, proses ditolak dan memerlukan penyelesaian OWNER.
- Profil tanpa transaksi/relasi keuangan atau reward dapat dihapus permanen oleh OWNER sesuai validasi dependensi dan kebijakan retensi. Jika profil memiliki transaksi, pembayaran, reward, atau jejak historis yang wajib dipertahankan, profil tidak dihapus; gunakan penonaktifan.
- Profil nonaktif tetap dapat dicari untuk kebutuhan histori tetapi tidak dapat dipilih pada transaksi baru.
- OWNER atau CASHIER dengan izin dapat mengaktifkan kembali profil nonaktif. Nomor pelanggan dan relasi historis tetap sama; aktor dan waktu aktivasi dicatat.
- Penghapusan, penonaktifan, aktivasi kembali, dan penggabungan harus tercatat dalam audit log.

### 32.11 Pencarian pelanggan
- MVP Utama mendukung pencarian offline berdasarkan nomor pelanggan, nama, dan nomor WhatsApp.
- Hasil pencarian menampilkan informasi minimum untuk menghindari salah pilih: nomor pelanggan, nama, dan status aktif/nonaktif.
- Kasir dapat membuka ringkasan profil sebelum memilih pelanggan untuk transaksi.
- Profil nonaktif dapat ditemukan untuk melihat histori tetapi tidak dapat dipilih untuk transaksi baru.
- Pencarian WhatsApp harus mengikuti normalisasi format nomor agar variasi penulisan nomor yang sama tidak menghasilkan profil ganda.

### 32.12 Menghubungkan transaksi anonim dan koreksi relasi pelanggan
- Transaksi yang dibuat sebagai Pelanggan Umum dapat dihubungkan ke profil pelanggan setelah transaksi selesai hanya oleh OWNER; fitur masuk MVP Lanjutan.
- Transaksi yang telah terhubung ke profil pelanggan yang salah hanya dapat dipindahkan ke profil yang benar oleh OWNER; fitur masuk MVP Lanjutan.
- Setiap pengaitan/perubahan wajib mencatat alasan, transaksi, identitas pelanggan sebelumnya/status anonim, identitas pelanggan tujuan, OWNER pelaksana, dan waktu.
- Pengaitan tidak membuat ulang transaksi dan tidak mengubah nilai tagihan, payment event, refund, stok, atau snapshot historis transaksi.
- Dampak terhadap kelayakan promosi dan reward harus dievaluasi melalui adjustment eksplisit. Sistem tidak boleh otomatis memberi reward retroaktif atau memindahkan reward tanpa aturan dan jejak yang sah.
- Transaksi dan relasi sebelumnya tetap dapat ditelusuri melalui audit trail; operasi harus idempotent dan tidak boleh membuat transaksi ganda.

### 32.13 Tahap implementasi
- **MVP Utama:** identitas pelanggan dasar, nomor otomatis dengan format yang dapat diatur OWNER, registrasi cepat dari transaksi, nama wajib/WhatsApp opsional, deteksi duplikasi WhatsApp, pencarian offline berdasarkan nomor/nama/WhatsApp, relasi pelanggan opsional pada transaksi, persetujuan pemasaran default tidak dicentang, serta fondasi identitas/relasi yang stabil.
- **MVP Lanjutan:** catatan pelanggan, preferensi aroma, formula tersimpan dan pemesanan ulang, kategori/segmen yang dikelola OWNER, tampilan Program & Loyalitas, program stempel/poin/voucher, riwayat dan analitik pelanggan, impor XLSX/CSV, ekspor OWNER, penggabungan profil, pengaitan transaksi anonim, serta koreksi relasi pelanggan.
- **Backlog V2:** segmentasi otomatis, predictive CLV, prediksi pelanggan tidak aktif/churn, rekomendasi aroma/promo prediktif, Aroma Passport, dan kampanye personal otomatis.
- Tahap implementasi final harus diselaraskan dengan PRD, Database Schema, UI/UX, API Contract, Roadmap, dan Test Checklist pada Consistency Gate sebelum coding dimulai.


## 33. Baseline Arsitektur POS yang Berlaku — Penyelarasan terhadap PRD

Bagian ini adalah baseline normatif untuk arsitektur POS Parfum dan menjadi acuan ketika bagian sebelumnya memuat istilah/keputusan lama yang tidak lagi sesuai PRD. Bagian ini tidak menghapus desain Platform Administrator App dan Shared License Core, tetapi membatasi dampaknya pada aplikasi POS.

### 33.1 Prioritas dokumen dan batas produk
1. docs/01-PRD.md adalah sumber kebutuhan bisnis. Bagian 33 ini adalah baseline teknis POS yang menurunkan kebutuhan tersebut.
2. Jika bagian 1–32 dokumen ini bertentangan dengan PRD terbaru atau Bagian 33, gunakan PRD/Bagian 33. Ketidaksesuaian lama harus diperbaiki saat penyelarasan akhir dokumen, bukan diteruskan ke implementasi.
3. Aplikasi POS dan Platform Administrator App adalah dua aplikasi Android, dua codebase/build, serta dua database lokal yang terpisah. POS tidak memegang private signing key platform.
4. Tahap MVP berjalan tanpa backend/VPS wajib. Operasional POS menggunakan database lokal; pertukaran lisensi dengan Platform Administrator App melalui QR bertanda tangan.
5. Satu tenant toko independen, bukan cabang. MVP membatasi satu perangkat aktif per tenant. Multi-device/sinkronisasi cloud adalah V2 opsional (T20 paling akhir), bukan bagian MVP Lanjutan.

### 33.2 Stack POS dan struktur aplikasi
- Kotlin + Android native + Jetpack Compose.
- MVVM/UDF; UI hanya mengirim intent dan merender state.
- Domain/use case menjadi tempat aturan bisnis, kalkulasi, validasi izin, checkout, dan entitlement.
- Repository menjadi batas akses data; Room/SQLite menjadi penyimpanan operasional lokal.
- WorkManager hanya untuk pekerjaan tertunda/terjadwal yang aman diulang, bukan untuk transaksi checkout sinkron.
- Android Keystore untuk kunci perangkat dan kunci enkripsi database POS; database terenkripsi saat tersimpan. PIN disimpan memakai KDF/hash dengan salt, bukan plaintext.
- Dependency injection dibuat sesederhana mungkin pada bootstrap; hindari penambahan framework yang tidak diperlukan.
- Struktur package logis: presentation, domain, data/local, data/repository, platform/security, platform/qr, platform/backup, platform/printing, platform/export. Jangan membuat banyak Gradle module sebelum ada kebutuhan nyata.

### 33.3 Data lokal, tenant, dan operasi offline
- Database POS lokal hanya berisi satu tenant aktif pada MVP, tetapi setiap tabel domain menyimpan tenant_id atau terikat ke tenant melalui FK lokal yang wajib.
- Seluruh repository/use case mengambil tenant aktif dari session context tepercaya; jangan menerima tenant_id bebas dari input UI.
- Gunakan UUID untuk identitas record yang perlu stabil lintas perangkat/migrasi. Nomor transaksi yang mudah dibaca adalah nomor tampilan terpisah, bukan primary key.
- Operasi transaksi, pembayaran, konsumsi stok, ledger, dan audit yang saling bergantung wajib berada dalam satu transaksi database atomik.
- Operasi POS dasar tidak boleh memerlukan internet. Data lisensi/entitlement terakhir disimpan lokal dengan metadata validasi dan sequence.
- Seluruh 3.000 record katalog pusat tertanam offline; penggunaan dan halaman manajemen tetap digate oleh entitlement Premium.
- Tidak ada sinkronisasi multi-device pada MVP Utama. Jangan menambahkan antrean sinkronisasi kompleks sebelum backend dan kebijakan konflik disetujui.

### 33.4 Keamanan, peran, dan otorisasi
- Peran minimum toko: OWNER dan CASHIER; administrator platform berada di aplikasi terpisah.
- Setiap kasir memiliki akun dan PIN individual. PIN minimal 6 digit, disimpan dengan KDF/hash + salt; ada lockout progresif untuk kegagalan berulang.
- OWNER membuat, menonaktifkan, dan mereset PIN kasir. Tidak ada akun/PIN bersama atau PIN universal.
- Default deny. CASHIER hanya dapat mencari/memilih katalog dan menjalankan transaksi sesuai izin; harga jual POS hanya-baca. CASHIER tidak dapat membuka/mengubah harga, modal, pembelian, atau inventori.
- OWNER mengelola harga, modal, katalog lokal, pembelian, penerimaan batch, stok, penyesuaian, refund, dan konfigurasi.
- Hak akses kasir dapat dikonfigurasi per akun oleh OWNER; baseline role ditambah permission override individual dengan prinsip deny-by-default. Aksi OWNER-only tidak dapat diberikan kepada CASHIER melalui override.
- Otorisasi ditegakkan pada use case/domain/repository, bukan hanya dengan menyembunyikan tombol.
- Pembatalan oleh CASHIER untuk transaksi yang belum checkout/settled tidak membutuhkan PIN/persetujuan OWNER. Alasan dan identitas pelaku wajib dicatat; OWNER diberi notifikasi lokal/tertunda. OWNER membatalkan menggunakan autentikasi akunnya.
- Transaksi PROCESSING / NEEDS_VERIFICATION tidak boleh dibatalkan sebelum status checkout dipastikan. Transaksi settled hanya melalui refund OWNER.

### 33.5 Mesin harga dan angka
- Semua nilai uang disimpan sebagai integer Rupiah (INTEGER); jangan gunakan REAL, FLOAT, atau DOUBLE untuk uang.
- Semua volume bisnis yang dipersistenkan disimpan sebagai INTEGER ml tanpa pecahan: input volume, hasil akhir komposisi resep, konsumsi stok, dan snapshot transaksi.
- Kalkulasi antara boleh memakai presisi lebih tinggi secara internal, tetapi sebelum disimpan hasil komponen dibulatkan ke ml bulat menggunakan metode largest remainder agar jumlah seluruh komponen tepat sama dengan volume campuran. Aturan pembulatan mengikuti PRD.
- Kuantitas barang satuan disimpan sebagai INTEGER PCS. Satuan dan faktor konversi pembelian ke satuan dasar dicatat eksplisit.
- Harga jual bibit per ml adalah harga toko; harga modal dihitung dari batch pembelian. Keduanya tidak boleh saling menimpa.
- Harga jual alkohol, DPG, dan fixative ditentukan OWNER per ml secara terpisah dari harga modal. Masing-masing dapat ditagihkan atau gratis; harga jual 0 berarti gratis. Kebijakan dan harga efektif disimpan per bahan. Bahan gratis tetap mengurangi stok dan dicatat sebagai HPP.
- Resep menyimpan komposisi eksplisit per bahan. Label resep bukan rumus universal. Transaksi menyimpan snapshot komposisi, volume, harga, dan kebijakan penagihan pada saat checkout.
- Perubahan katalog, harga, atau resep tidak mengubah transaksi historis.

### 33.6 Pembelian, batch, dan valuasi persediaan
- Pembelian dicatat melalui satu form/nota OWNER-only dengan banyak baris. Pemasok dan nomor/catatan nota opsional; tidak ada kolom diskon pemasok terpisah.
- Harga beli per baris adalah harga aktual setelah negosiasi/potongan. Biaya tambahan langsung bersifat opsional dan dialokasikan proporsional terhadap nilai barang; bila hanya satu baris, seluruh biaya tambahan masuk ke baris itu.
- Setiap baris penerimaan menghasilkan batch/lot baru. Harga modal batch lama tidak pernah ditimpa oleh pembelian baru.
- Metode valuasi MVP: FIFO per item/bahan. Konsumsi mengalokasikan kuantitas ke batch tertua yang masih memiliki saldo. Setiap alokasi menyimpan batch, kuantitas, biaya satuan, dan total biaya. Metode ini dipilih karena sistem sudah membutuhkan histori batch dan keterlacakan biaya aktual; jangan mencampur FIFO dengan moving average.
- Satuan biaya konsisten: `COST_SCALE = 1_000_000` mikro-Rupiah per Rupiah. `unit_cost_scaled` dan snapshot sejenis menyimpan biaya satuan dalam mikro-Rupiah per satuan dasar (ml/PCS), dihitung dengan integer arithmetic; nilai tersebut adalah rate presisi, bukan total biaya batch.
- Total biaya batch (`acquisition_cost_total`, `remaining_acquisition_cost_total`) dan biaya setiap alokasi (`allocated_cost_total`) disimpan sebagai integer Rupiah. Jangan menjumlahkan atau mengurangkan kolom `*_scaled` langsung dengan kolom Rupiah.
- Alokasi parsial memakai integer ratio dari `remaining_acquisition_cost_total × quantity_to_allocate / remaining_quantity_before` dengan pembulatan deterministik ke Rupiah; alokasi terakhir batch mengambil seluruh sisa nilai modal. `unit_cost_scaled` hanya rate presisi untuk kalkulasi/tampilan dan tidak menjadi sumber total HPP bila total alokasi batch tersedia.
- HPP transaksi/laporan merupakan jumlah `allocated_cost_total` dalam Rupiah; koreksi biaya tersisa memakai delta Rupiah. Akumulasi seluruh alokasi batch harus sama dengan biaya awal ditambah delta koreksi stok tersisa, tanpa menghitung `consumed_cogs_delta` dua kali.
- Item inventori dapat mencakup bibit, alkohol, DPG, fixative, metanol untuk cuci botol, botol, kantong, dan aksesori. Metanol cuci botol adalah konsumsi layanan terpisah, bukan komponen resep parfum.
- Jika jumlah batch tidak mencukupi, checkout ditolak secara utuh. Tidak ada saldo negatif atau konsumsi parsial.
- Penyesuaian stok dilakukan OWNER melalui form terpisah dengan alasan wajib dan ledger; saldo tidak boleh diedit langsung.

### 33.7 Checkout, pembayaran, dan idempotensi
- Checkout membuat ID unik sebelum proses dan menyimpan hash payload. ID yang sama dengan payload berbeda ditolak.
- Validasi stok terbaru, penyimpanan transaksi final, pembayaran lunas, konsumsi batch/ledger stok, dan audit dilakukan atomik.
- Pembayaran tunai, non-tunai manual (transfer/QRIS), atau campuran diperbolehkan; kasir mencatat metode, nominal, dan referensi/keterangan bila tersedia. Total metode pembayaran harus tepat sama dengan total tagihan dan lunas saat checkout. Tidak ada verifikasi otomatis bank/QRIS atau payment gateway.
- Tidak ada payment gateway, verifikasi bank otomatis, piutang, cicilan, atau pembayaran bertahap.
- Jika hasil checkout tidak pasti, simpan status PROCESSING / NEEDS_VERIFICATION; setelah aplikasi dibuka kembali, periksa menggunakan ID yang sama. Jangan mengirim checkout baru untuk keranjang yang sama sebelum hasil dipastikan.
- Retry idempotent tidak boleh membuat transaksi, pembayaran, pengurangan stok, atau audit finansial ganda.
- OWNER mengatur status aktif fitur cuci botol dan takaran tetap integer ml/botol. Jika aktif, KASIR dapat memilih cuci botol secara independen untuk setiap cart line botol/refill; pilihan default nonaktif dan tidak bergantung pada kapasitas botol. Cuci botol selalu gratis. Halaman pembayaran hanya menampilkan keterangan “Cuci botol gratis”; volume metanol dan HPP tidak ditampilkan. Kebutuhan metanol disimpan sebagai snapshot internal, lalu T09 memvalidasi stok dan memposting konsumsi melalui FIFO/ledger serta HPP secara atomik. Jika stok tidak cukup, seluruh checkout ditolak tanpa perubahan parsial.

### 33.8 Pembatalan, refund, dan audit
- Keranjang sebelum checkout dapat diubah/dihapus tanpa ledger stok.
- Pembatalan transaksi belum settled tidak membuat pengembalian stok karena stok belum dikurangi.
- Refund hanya untuk transaksi settled, dilakukan OWNER, wajib alasan, terhubung ke transaksi asal, dan dibatasi sisa nilai yang belum dikembalikan.
- Refund tidak mengubah atau menghapus transaksi asal. Stok hanya kembali jika barang benar-benar diterima dan layak jual; bahan refill yang sudah digunakan tidak otomatis dikembalikan.
- Record finansial dan ledger tidak dihapus/ditimpa. Koreksi menggunakan reversal/adjustment yang merujuk record asal.
- Audit minimal menyimpan tenant, actor, action, entity, entity ID, waktu, alasan bila wajib, dan ringkasan perubahan yang aman (tanpa PIN/secret).

### 33.9 Lisensi, waktu, dan konfigurasi
- Tahap offline tidak membutuhkan PLATFORM_API_BASE_URL.
- Lisensi QR bertanda tangan diverifikasi dengan public key yang tertanam/terkelola di POS. Private key hanya berada di Platform Administrator App/keystore yang sesuai; root key offline terpisah.
- Waktu lisensi yang diterbitkan administrator menjadi dasar validitas; simpan waktu validasi terakhir, sequence, dan sinyal anomali jam perangkat.
- Perubahan jam mundur yang mencurigakan dapat mengunci transaksi baru sementara, tetapi riwayat, ekspor, dan pemulihan data tetap tersedia. Mitigasi offline bukan jaminan anti-tamper absolut.
- .env bukan tempat menyimpan private key atau secret. Android build memakai konfigurasi build/manifest placeholder untuk nilai non-rahasia; secret server hanya diperlukan ketika backend masa depan dibuat.
- Nama konfigurasi future-server yang diizinkan: PLATFORM_API_BASE_URL, PLATFORM_API_VERSION, PLATFORM_ENVIRONMENT. PLATFORM_PRODUCT_ID, LICENSE_SCHEMA_VERSION, dan LICENSE_PUBLIC_KEY_SET_VERSION adalah konfigurasi build/runtime non-secret, bukan secret .env.

### 33.10 Batas MVP dan keputusan yang tidak boleh dibawa ke implementasi
Ketentuan berikut tidak termasuk MVP Utama dan tidak boleh diaktifkan hanya karena tercantum di bagian lama:
- SKU parfum jadi/produk jadi sebagai jenis penjualan.
- Pembayaran bertahap, cicilan, piutang, atau saldo tagihan terbuka.
- Payment gateway atau verifikasi transfer/QRIS otomatis.
- Multi-device, sinkronisasi cloud, backend, VPS, atau resolusi konflik.
- Produksi batch parfum jadi/BOM produksi.
- Fitur paket Biasa/Premium final yang belum diputuskan.
- Katalog pusat berisi 3.000 record dan seluruhnya tertanam dalam asset aplikasi; pilihan aktif dikelola per tenant.
- Stock opname terstruktur dan laporan selisih historis, yang ditempatkan pada MVP Lanjutan sesuai roadmap PRD.
- Kewajiban PIN/persetujuan OWNER untuk pembatalan kasir atas transaksi belum settled.

### 33.11 Status penyelesaian arsitektur POS
Arsitektur POS untuk Fase 2 menjadi baseline teknis untuk Database Schema. Ketentuan normatif terbaru pada Bagian 24 dan 33 mengatur enkripsi database POS, backup/restore, pemulihan OWNER/perangkat, ketahanan offline, kegagalan penyimpanan, pembaruan aplikasi, printer, dan penyimpanan volume integer ml. Jika bagian lama 1–32 bertentangan dengan keputusan normatif terbaru ini atau PRD, bagian lama harus dibaca ulang dan diselaraskan; jangan meneruskan aturan yang telah digantikan ke implementasi. Detail endpoint diselesaikan di 05-API-CONTRACT.md; layout layar di 04-UI-UX-DESIGN.md; seluruh delapan dokumen tetap diperiksa satu kali pada Consistency Gate setelah lengkap.

## Keputusan Arsitektur Tambahan — Dashboard dan Katalog
- OWNER dan KASIR memakai satu dashboard dengan satu struktur navigasi. ViewModel/use case menerapkan role-based projection; data sensitif OWNER dibatasi juga di lapisan domain/data.
- Dashboard membaca agregasi dari transaksi, refund, dan inventory ledger lokal. Periode default hari ini dan bulan kalender berjalan. Query agregasi harus efisien dan tidak memuat seluruh transaksi ke memori.
- Peringkat aroma menghitung volume ml bibit terjual; transaksi batal/refund mengikuti aturan laporan dan tidak dihitung sebagai penjualan positif tanpa koreksi.
- HPP, margin/laba, biaya, dan nilai stok hanya diproyeksikan untuk OWNER. KASIR menerima DTO ringkasan terbatas.
- UUID adalah primary key permanen item parfum. PMTX + enam digit merupakan kode internal sekunder, bukan relasi database.
- Generator PMTX lokal aman terhadap konkurensi; PMTX hanya kode sekunder dan tidak ditentukan dari jumlah pilihan tenant.
- Update katalog pusat menggunakan stable source identity + source version dan upsert idempoten. Update tidak boleh menimpa harga jual, harga modal, stok, pemasok/pembelian, atau status aktif.
- Jika kode PMTX lokal bertabrakan dengan alokasi pusat terbaru, hanya kode sekunder item lokal dialokasikan ulang. UUID dan foreign key tidak berubah.
- Item yang diarsipkan dari pusat tidak otomatis menghapus salinan lokal maupun histori transaksi.
- Harga Belum Diatur adalah query/filter parfum aktif tanpa harga jual per ml valid. Checkout memvalidasi harga di domain, bukan hanya UI.
- Standar asset katalog pusat tepat 11 kolom dengan urutan pada addendum. Implementasi bundled asset, manifest UUID, dan migrasi wajib mengikuti keputusan tersebut; tidak ada impor/download/cache per tenant.

## Addendum — Arsitektur Katalog Pusat, Identitas, dan Data Lokal

Ketentuan ini menggantikan keputusan lama yang menyebut 14 kolom katalog, aliases/display name sebagai data lokal wajib, atau PMTX sebagai kolom identitas tambahan.

- Workbook pusat memiliki tepat 11 kolom dan urutan: `ID Parfum` (nilai PMTX + 6 digit), `Brand`, `Nama Parfum`, `Gender`, `Karakter / Keluarga Aroma`, `Top Notes`, `Middle Notes`, `Base Notes`, `Keseluruhan Notes`, `Rekomendasi Musim`, `Waktu Pemakaian`.
- Kolom `ID Parfum` lama yang berisi nomor urut sumber diganti nilainya menjadi PMTX. Jangan menambahkan kolom PMTX kedua.
- UUID dibuat/ditetapkan pada database sebagai primary key permanen. PMTX hanya kode sekunder; jangan gunakan PMTX sebagai PK/FK.
- Simpan source identity/source key dan source version sebagai metadata internal sinkronisasi, bukan sebagai kolom workbook atau UI. Pencocokan update harus stabil dan idempotent.
- Hapus kebutuhan alias, nama tampilan lokal, dan tahun rilis dari standar MVP. Jangan membuat alias otomatis. Pencarian katalog memakai Brand, Nama Parfum, Gender, karakter/keluarga aroma, dan notes.
- Pisahkan cache identitas pusat dari data operasional tenant. Harga per ml, status aktif, stok, resep, pembelian, batch, dan supplier tidak boleh berada di workbook pusat.
- Supplier terkait penerimaan/pembelian/batch, bukan atribut tunggal permanen pada identitas parfum; hal ini mendukung pembelian dari pemasok berbeda.
- `Harga Belum Diatur` adalah query/filter item pusat terpilih yang belum memiliki harga jual bibit/ml valid, bukan salinan data atau tabel parfum kedua.
- Pembaruan sumber pusat tidak boleh menimpa data operasional lokal maupun histori. Item pusat yang diarsipkan tidak otomatis menghapus cache/relasi yang telah digunakan.

## Addendum — Arsitektur Final Katalog Tertanam T15

Ketentuan ini menggantikan desain lama yang menggunakan download selektif, cache baris katalog per tenant, atau sinkronisasi sumber pusat pada MVP.

1. Distribusi data: bundel seluruh 3.000 record sebagai asset read-only dalam APK. Pilih format runtime efisien (SQLite read-only atau JSON terkompresi yang diindeks); jangan parsing XLSX saat runtime dan jangan membutuhkan internet untuk membaca katalog.
2. Identitas: setiap record memiliki UUID permanen yang dibuat sekali dan disimpan dalam manifest mapping eksplisit PMTX → UUID yang dipelihara antar rilis. PMTX hanya kunci pencocokan manifest/kode sekunder, bukan PK/FK. Jika PMTX berubah, wajib ada mapping migrasi eksplisit ke UUID lama. Jangan membuat UUID dari nama/brand/gender, jangan fuzzy-match, dan jangan mengubah UUID saat deskripsi berubah.
3. Penyimpanan tenant: Room menyimpan relasi pilihan tenant_central_catalog_selection(tenant_id, central_catalog_item_uuid, is_selected, selected_at, updated_at) dengan PK gabungan (tenant_id, central_catalog_item_uuid) dan FK logis ke UUID asset. Tidak menyimpan salinan 11 kolom pusat pada tabel tenant. Jika aplikasi satu tenant per instalasi, tenant_id tetap dipertahankan demi isolasi dan ekspansi.
4. Pemisahan operasional: saat UUID pusat diaktifkan, buat/reuse satu product_catalog tenant + local_fragrance_profile yang menghubungkan product_id ke UUID asset. Ini hanya identitas operasional minimum, bukan salinan 11 field. Harga jual/ml, harga modal, stok/batch, supplier/pembelian, resep, dan status operasional tetap pada tabel tenant. Jangan menulis ke asset pusat. Deselect/expired tidak boleh menghapus baris operasional, harga, stok, atau histori.
5. Akses: entitlement Premium wajib diperiksa pada domain/use case/repository, bukan UI saja. OWNER Premium dapat menelusuri seluruh asset dan mengubah pilihan tenant. POS hanya mencari record yang dipilih tenant, entitlement Premium aktif, status operasional aktif, dan harga jual/ml valid.
6. Kedaluwarsa: ketika Premium tidak aktif, query POS mengecualikan semua record pusat tanpa menghapus pilihan. Katalog lokal toko tetap mengikuti entitlement paketnya. Setelah Premium aktif kembali, pilihan pusat yang tersimpan kembali terlihat otomatis.
7. Harga: item pusat terpilih tanpa harga valid masuk query Harga Belum Diatur; pengisian individual/massal OWNER memperbarui tabel harga tenant. Checkout menolak NULL/kosong/tidak valid.
8. Versi dan migrasi: setiap asset memiliki catalog_version dan checksum. Update APK memvalidasi asset, mempertahankan UUID mapping, dan menjalankan migrasi terkontrol. Record yang dihapus dari versi baru tidak boleh menghapus histori atau relasi operasional; tandai retired/hidden secara kompatibel.
9. Batas keamanan: asset tertanam dapat diekstrak dari APK. Premium adalah feature entitlement, bukan mekanisme kerahasiaan/DRM katalog.
10. V2: distribusi paket katalog bertanda tangan melalui CDN/static hosting dapat dipertimbangkan jika frekuensi update/ukuran data membutuhkannya; bukan kebutuhan T15.

## Addendum — Akses Katalog Tertanam Terenkripsi selama Premium

Keputusan final:
- Dataset katalog pusat tetap tertanam di APK dan dapat diakses offline.
- Saat Premium aktif, katalog dapat digunakan terus-menerus tanpa QR setiap kali aplikasi dibuka.
- QR dari Platform Administrator App diperlukan pada aktivasi awal dan saat pembaruan otorisasi setelah perpanjangan/pemulihan yang memang memerlukannya; bukan pada setiap peluncuran aplikasi.
- Dataset katalog disimpan terenkripsi menggunakan AES-256-GCM. Kunci data tidak boleh ditanam sebagai konstanta, string, atau resource di APK.
- Kunci akses katalog diterima melalui alur otorisasi QR yang ditandatangani Platform Administrator App, lalu dilindungi saat tersimpan menggunakan Android Keystore.
- Saat aplikasi berjalan, entitlement Premium lokal yang telah diverifikasi menentukan apakah katalog boleh dibuka. Pembacaan katalog tidak memerlukan koneksi internet.
- Ketika Premium tidak lagi aktif menurut bukti entitlement yang valid, akses katalog pusat dikunci; pilihan tenant dan seluruh data operasional tetap dipertahankan. Setelah otorisasi Premium diperbarui, akses pulih tanpa mengunduh katalog.
- Kunci dan otorisasi harus terikat pada product_id, tenant_id, device_id, entitlement/masa berlaku, serta versi katalog yang sesuai. Implementasi tidak boleh membuat sistem lisensi kedua yang terpisah dari Shared License Core.
- Jangan menyimpan hasil dekripsi permanen sebagai file plaintext. Pilih jalur pembacaan yang membatasi plaintext ke memori atau penyimpanan sementara terenkripsi.
- Android Keystore mengurangi risiko ekstraksi kunci saat tersimpan, tetapi tidak menjamin perlindungan absolut ketika aplikasi berjalan/perangkat telah dikompromikan. Jangan menjanjikan anti-ekstraksi mutlak.
- Detail payload QR, rotasi kunci, dan mekanisme anti-rollback harus mengikuti kontrak Shared License Core dan ditinjau saat implementasi keamanan; jangan mengarang protokol baru di sisi POS.


## Addendum — Simulasi DEBUG untuk Enkripsi dan Entitlement Katalog

- T15 selama pengembangan menggunakan simulator lisensi/QR DEBUG yang sudah ditetapkan pada T04-D; jangan membuat simulator langganan atau sistem lisensi kedua.
- Simulator DEBUG menerbitkan bukti Premium uji yang ditandatangani keypair DEBUG dan menyediakan material kunci uji yang diperlukan untuk membuka asset katalog DEBUG terenkripsi.
- Asset dan kunci uji DEBUG harus dipisahkan tegas dari asset/kunci produksi. Material uji boleh tersedia hanya pada source set/build variant DEBUG dan tidak boleh ikut ke APK RELEASE.
- Alur DEBUG tetap melewati serializer, signature verifier, challenge, expiry, sequence/replay protection, product/tenant/device binding, entitlement evaluator, serta AES-GCM authentication yang sama dengan jalur normal.
- Status uji harus memiliki penanda/environment DEBUG yang eksplisit dan tidak dapat ditafsirkan sebagai lisensi produksi.
- APK RELEASE wajib membawa ciphertext + metadata katalog produksi sebagai asset offline. Kunci konten produksi tidak ditanam pada APK; kunci diberikan per tenant melalui QR lisensi resmi bertanda tangan, diverifikasi dengan trust anchor Platform Administrator, lalu disimpan terbungkus Android Keystore.
- Jika trust anchor resmi, QR valid, atau kunci katalog yang cocok belum tersedia, akses katalog RELEASE tetap fail-closed. Keberadaan asset di APK tidak memberikan entitlement dan tidak boleh diganti dengan debug key atau fallback.
- Asset produksi harus dienkripsi dengan kunci produksi yang dikelola di luar APK. Kunci dekripsi produksi hanya diberikan melalui otorisasi QR resmi dan dilindungi Android Keystore. Jangan menanam kunci produksi di source, resource, BuildConfig, atau CI artifact.
- QR tidak diminta setiap app launch. Selama entitlement Premium lokal yang valid tersimpan, akses offline berlanjut sampai batas masa berlaku/kebijakan offline Shared License Core.
- Jangan menyimpan plaintext katalog secara permanen atau menulisnya ke log/crash report.

## Addendum — Penyelesaian Entitlement Demo untuk Katalog T15

- Feature gate katalog pusat harus memeriksa capability Premium aktif dari entitlement evaluator, bukan memeriksa jenis pembayaran/subscription source secara langsung.
- Entitlement Demo 14 hari memberikan capability Premium yang sama dengan Premium berbayar selama `demo_expires_at` masih valid.
- Cache otorisasi offline dan pembukaan asset terenkripsi berlaku sama untuk Demo dan Premium berbayar; tidak perlu kunci, asset, atau jalur dekripsi khusus Demo.
- Ketika Demo kedaluwarsa, evaluator menerapkan kebijakan expiry/grace/recovery yang sudah ada. Jangan mengubah durasi atau semantik grace period.

 
## Addendum Arsitektur AI Gateway — 2026-12-26

Addendum ini menetapkan jalur AI cloud untuk T21 dan T22 tanpa mengubah prinsip offline-first POS.

### Komponen
- Android app: UI AI, mengambil data aroma lokal minimum, mengirim request HTTPS, memvalidasi respons sekali lagi, dan meminta konfirmasi sebelum menyimpan formula.
- AI Gateway backend: satu-satunya komponen yang memegang provider API key. Gateway memverifikasi identitas perangkat/tenant dan entitlement, memvalidasi request, menerapkan rate limit/usage cap per tenant, memilih model, memanggil provider, menerapkan timeout, membatasi ukuran respons, dan mengembalikan response schema internal yang stabil.
- Provider awal: Google Gemini API. Default model ditentukan konfigurasi server (Flash-Lite untuk penggunaan rutin; Flash hanya jika diaktifkan dan sesuai batas biaya). Jangan mengunci nama model pada aplikasi.
- Provider adapter dibuat agar provider dapat diganti tanpa mengubah domain/UI Android. OpenRouter bukan fallback aktif pada MVP.

### Alur dan isolasi
1. Aplikasi mengirim hanya data aroma terpilih dan preferensi yang diperlukan; tidak ada data pelanggan atau transaksi.
2. Gateway memverifikasi token/device, tenant, role, entitlement, request size, daftar bahan dan validitas input.
3. Gateway memanggil model yang dikonfigurasi dan meminta JSON terstruktur sesuai schema use case.
4. Gateway memvalidasi/menormalisasi output; aplikasi memvalidasi ulang sebelum menampilkan.
5. Penyimpanan formula tetap melalui repository lokal setelah persetujuan pengguna; tidak ada auto-save atau perubahan katalog.
6. Request AI gagal tidak boleh memengaruhi POS, database lokal, atau formula tersimpan.

### Keamanan dan operasi
- Provider secret hanya di secret manager/environment server. Tidak ada secret di APK, Git, log, analytics, atau backup aplikasi.
- Gateway wajib autentikasi, TLS, tenant scoping, role/entitlement check, rate limit, batas token/request, timeout, retry terbatas dengan backoff, dan idempotency/correlation ID.
- Jangan mencatat prompt lengkap atau data aroma rinci ke log operasional secara default. Catat metadata minimum: tenant pseudonymous ID, use case, model, waktu, token/biaya agregat jika tersedia, status, latency, dan error class.
- Tidak mengirim PII pelanggan, nomor telepon, transaksi, pembayaran, stok, harga modal, HPP, atau backup database.
- Offline/timeout/quota exhausted/provider error menghasilkan error state yang eksplisit. POS dan fungsi lokal tetap bekerja.
- Free tier hanya untuk development/pilot sesuai syarat provider; tidak dijadikan asumsi kapasitas produksi. Produksi memerlukan keputusan budget, usage cap per tenant, dan pemeriksaan ketentuan provider.
- Deployment Gateway adalah prasyarat fitur AI cloud, bukan prasyarat transaksi POS offline. Jangan menambahkan ketergantungan Gateway pada startup/login/checkout POS.

## Addendum Arsitektur Local Fragrance Knowledge Engine — Multi-Source Independent Dataset — 2026-12-26

### Keputusan sumber dan batas penggunaan
- **IFF 14th Edition Fragrance Ingredients Perfumer’s Compendium bukan lagi sumber data utama dan bukan sumber yang boleh disalin ke dataset aplikasi.**
- IFF hanya boleh menjadi referensi cakupan internal untuk membantu tim memahami kategori/jenis bahan perfumery yang perlu dipertimbangkan. Jangan melakukan bulk extraction, scraping, penyalinan daftar terkurasi, deskripsi, tabel, atau struktur/seleksi khas IFF ke repository maupun asset aplikasi.
- Nama kandidat yang muncul saat kajian IFF harus diverifikasi dan dimasukkan secara independen melalui sumber lain yang sah. Catat bukti independen untuk setiap bahan; jangan menganggap pencantuman di IFF sebagai bukti atau provenance data aplikasi.
- Dataset aplikasi disusun sendiri dari sumber independen dengan fungsi yang dibedakan: PubChem untuk identitas kimia dan identifier; literatur ilmiah untuk fakta/sifat yang didukung; sumber olfaktori yang lisensinya mengizinkan penggunaan komersial untuk karakter aroma; dokumen supplier untuk spesifikasi bahan tertentu.
- PubChem tidak otomatis menjadi sumber deskripsi aroma. TGSC dan sumber komersial lain tidak boleh di-scrape atau disalin tanpa izin eksplisit. Periksa lisensi, ketentuan penggunaan, provenance kontributor, dan hak redistribusi per sumber/dataset.
- Fakta/nama bahan dan deskripsi tekstual diperlakukan berbeda. Teks deskriptif, gambar, tabel, database compilation, serta susunan koleksi tidak boleh disalin hanya karena fakta kimianya dapat ditemukan secara publik.
- Jika hak komersial/offline redistribution tidak jelas, record hanya boleh dipakai untuk riset internal atau ditahan; jangan dibundel ke APK produksi.

### Pipeline dataset independen
1. Tentukan kandidat bahan dari kebutuhan domain perfumery; IFF hanya referensi cakupan internal, bukan feed impor.
2. Temukan identitas dan bukti independen untuk setiap kandidat dari sumber yang dapat diakses secara sah.
3. Rekonsiliasi nama umum, nama kimia, sinonim, CAS, PubChem CID, dan kemungkinan bahan/isomer berbeda. Jangan gabungkan bahan hanya karena nama mirip.
4. Kumpulkan tiap jenis klaim dari sumber yang sesuai: identitas, sifat kimia, karakter olfaktori, fungsi perfumery, dan batasan penggunaan.
5. Tulis deskripsi olfaktori secara independen berdasarkan beberapa bukti yang sah; jangan parafrasa dekat dari IFF/TGSC atau sumber lain.
6. Simpan provenance per klaim: penerbit/kontributor, judul/dataset, versi/tanggal, URL/identifier, locator, tanggal akses/review, lisensi/hak, dan status verifikasi.
7. Lakukan human review, tandai konflik atau data kosong, lalu rilis sebagai dataset terstruktur berversi.

### Runtime Local Fragrance Knowledge Engine
- Dataset lokal read-only dan berversi, terpisah dari katalog parfum jadi tenant dan dari database keselamatan essential oil.
- Simpan sumber dan bukti per klaim agar satu bahan dapat memiliki beberapa sumber independen. Jangan mengandalkan satu kolom sumber untuk seluruh isi record.
- Simpan dataset ringkas di SQLite/Room atau asset database read-only; gunakan index/lazy query. Jangan memuat seluruh dataset ke RAM atau menambah embedding/vector database besar pada MVP.
- Engine deterministik menangani lookup, pencarian, normalisasi sinonim yang telah diverifikasi, dan retrieval konteks dengan provenance. Hasil diberi label referensi/heuristik, bukan prediksi sensorik terverifikasi.
- AI Gateway menerima hanya konteks terpilih yang diperlukan beserta provenance dan status hak penggunaan; Gateway tidak dapat meminta dump seluruh database lokal.
- Untuk T21, notes parfum jadi tetap berasal dari katalog produk yang dipilih; missing notes tidak boleh dilengkapi dari IFF, dataset bahan baku, pencocokan fuzzy, atau AI. Knowledge bahan hanya konteks tambahan bila relevan dan terverifikasi.
- Untuk T22, IFF maupun fragrance knowledge bukan sumber keselamatan. Gunakan sumber keselamatan terpisah yang relevan dan memiliki hak penggunaan.
- Target ukuran dataset adalah anggaran pengukuran; ukur ukuran asset, cold-start, query latency, dan peak memory pada perangkat Android target RAM 4 GB.


## Keputusan Final Compendium Fragrance Milik Proyek — 2026-12-27

Keputusan terbaru menggantikan pendekatan addendum sebelumnya yang menempatkan IFF sebagai referensi cakupan:

- Proyek membangun Compendium fragrance orisinal milik sendiri. IFF bukan dataset, bukan feed impor, bukan sumber provenance, dan tidak digunakan sebagai kerangka seleksi bahan.
- Kandidat bahan ditentukan dari kebutuhan domain dan diverifikasi secara independen. Deskripsi olfaktori ditulis sendiri berdasarkan bukti yang sah, bukan salinan atau parafrasa dekat.
- Setiap klaim memiliki evidence/provenance sendiri; satu bahan dapat memiliki beberapa klaim dan beberapa sumber. Konflik dan kekosongan data dinyatakan secara eksplisit.
- Konten hanya boleh masuk asset distribusi jika hak penggunaan komersial dan redistribusi offline-nya jelas.
- Engine berjalan lokal/offline, read-only, menggunakan query/index lazy, serta tidak memuat seluruh dataset ke RAM.
- Compendium fragrance tidak menjadi katalog parfum jadi dan tidak menjadi sumber keselamatan essential oil.


## Addendum Scope AI Gateway — 2026-12-27

**Keputusan terbaru:** AI Gateway dan seluruh pemanggilan AI cloud T21/T22 ditunda ke Backlog V2. Addendum ini menggantikan status implementasi Gateway pada addendum 2026-12-26.

- Tidak ada backend/repository/deployment Gateway sebagai bagian penyelesaian MVP.
- Android T21/T22 tetap menggunakan domain, data, formula, validasi, dan penyimpanan lokal/offline yang telah ditetapkan.
- Adapter remote boleh tetap berupa kontrak/desain yang belum aktif; jangan menambahkan ketergantungan jaringan, konfigurasi secret, atau endpoint wajib ke build MVP.
- T23 dan operasi POS offline tidak boleh bergantung pada Gateway.
- Desain dan implementasi Gateway baru dibuka setelah MVP selesai dan V2 disetujui.
