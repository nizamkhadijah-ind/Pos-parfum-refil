# 07 — TASK ROADMAP
# POS-PARFUM-REFILL

**Status:** Fase 4 — roadmap implementasi bottom-up.  
**Urutan:** MVP Utama → pengujian/ketahanan → MVP Lanjutan.  
**Larangan:** Coding belum boleh dimulai sebelum seluruh delapan dokumen selesai dan Consistency Gate menyatakan GATE PASSED.

## 1. Aturan Eksekusi

- Satu Task ID dikerjakan dalam satu prompt Google AI Studio.
- Jangan melompati prasyarat atau mengerjakan task berikutnya sebagai bonus.
- Sebelum task dimulai, periksa repository dan file aktual; target file di bawah adalah target logis. Jika struktur aktual berbeda, laporkan pemetaan sebelum mengubah.
- Setiap task wajib melaporkan file berubah, build/test aktual, acceptance criteria, dan risiko.
- Setelah task LULUS, buat Git commit sebagai checkpoint sebelum lanjut.
- MVP Lanjutan hanya dimulai setelah seluruh MVP Utama stabil dan lolos pengujian E2E.
- Komersialisasi baru setelah MVP Lanjutan lengkap, verifikasi produksi, dan persetujuan rilis.

## 2. Konvensi Target File

Gunakan identitas resmi yang ditetapkan di `02-ARCHITECTURE.md`; perubahan identitas hanya boleh dilakukan pada Task migrasi resmi yang tercantum di roadmap. Target logis:

- `app/src/main/java/<package>/presentation/**`
- `app/src/main/java/<package>/domain/**`
- `app/src/main/java/<package>/data/local/**`
- `app/src/main/java/<package>/data/repository/**`
- `app/src/main/java/<package>/platform/**`
- `app/src/test/**`
- `app/src/androidTest/**`
- `app/src/main/AndroidManifest.xml`
- `app/build.gradle.kts`, root Gradle files, dan version catalog hanya bila diperlukan.
- File migration, Room database, entity, DAO, converter, repository, use case, ViewModel, Compose screen, dan test ditempatkan mengikuti struktur aktual yang sudah ada.

## 2.1 Pemetaan Tabel Database per Task

Pemetaan berikut mengacu persis pada nama tabel di `03-DATABASE-SCHEMA.md`. Task tidak boleh membuat tabel pengganti atau nama kolom alternatif.

| Task | Tabel utama |
|---|---|
| T02–T04 | `tenant`, `store_profile`, `app_user`, `user_credential`, `user_permission`, `device_binding`, `license_state`, `used_license_challenge`, `app_metadata` |
| T05-USER-01 | `app_user`, `user_credential`, `user_permission`, `audit_log` |
| T05 | `product_catalog`, `local_fragrance_profile`, `inventory_item`, `item_pricing`, `methanol_wash_config`, `refill_recipe`, `recipe_component` |
| T06 | `supplier`, `purchase`, `purchase_line`, `purchase_correction`, `purchase_correction_line`, `inventory_batch`, `inventory_ledger`, `stock_batch_allocation`, `stock_adjustment` |
| T07 | `cart`, `cart_line`, `sale_line_service` |
| T08 | `discount_policy`, `discount_application` |
| T09 | `checkout_attempt`, `sale_transaction`, `sale_line`, `sale_line_component`, `sale_line_service`, `payment`, `inventory_ledger`, `stock_batch_allocation`, `audit_log` |
| T10 | `cash_session`, `cash_movement` |
| T11 | `refund`, `refund_line`, `refund_payment` |
| T12 | Snapshot `sale_transaction`, `sale_line`, `sale_line_component`, `sale_line_service`, `payment` |
| T13–T14 | `app_metadata`, `audit_log`, dan seluruh tabel operasional yang termasuk backup |
| T15 | Asset `central_catalog_item` (read-only) + Room `tenant_central_catalog_selection` |
| T16 | `customer_profile` |
| T17 | `promotion_rule`, `promotion_application`, `loyalty_point_ledger`, `loyalty_visit`, `loyalty_reward_ledger`; `customer_segment`/`customer_segment_member` hanya jika rule benar-benar membutuhkan segmentasi yang sudah ada |
| T18 | `stock_opname`, `stock_opname_line`, `non_sale_stock_out`, `stock_adjustment`, `inventory_ledger` |
| T19 | `customer_fragrance_preference`, `customer_segment`, `customer_segment_member`, `customer_profile` |
| T20 | Tidak menambah tabel sebelum desain backend/conflict policy disetujui; opsional paling akhir. |
| T21 | `perfume_blend_formula`, `perfume_blend_formula_version`, `perfume_blend_formula_component` (MVP Lanjutan). |
| T22 | `essential_oil_ingredient`, `essential_oil_safety_reference`, `essential_oil_formula`, `essential_oil_formula_version`, `essential_oil_formula_component`. |

### 2.2 Kolom Kunci yang Tidak Boleh Dinamai Ulang

Daftar berikut adalah field database penting; seluruh kolom lain tetap mengikuti definisi lengkap di `03-DATABASE-SCHEMA.md`.

| Task | Kolom kunci |
|---|---|
| T04 | `tenant.tenant_code`, `tenant.store_name`, `tenant.owner_name`, `store_profile.store_address`, `app_user.role`, `user_credential.pin_hash`, `device_binding.device_fingerprint`, `license_state.subscription_status`, `used_license_challenge.challenge_id`, `app_metadata.key` |
| T05-USER-01 | `app_user.display_name`, `app_user.role`, `app_user.is_active`, `user_credential.pin_hash`, `user_credential.salt`, `user_permission.permission_code`, `user_permission.is_allowed`, `audit_log.actor_user_id`, `audit_log.action` |
| T05 | `product_catalog.product_type`, `product_catalog.product_name`, `local_fragrance_profile.is_active`, `inventory_item.inventory_category`, `item_pricing.price_type`, `item_pricing.sell_price`, `methanol_wash_config.ml_per_bottle`, `methanol_wash_config.enabled`, `recipe_component.percentage` |
| T06 | `supplier.supplier_name`, `purchase.purchase_number`, `purchase_line.purchase_price_total`, `inventory_batch.purchase_line_id`, `inventory_batch.source_stock_adjustment_id`, `inventory_batch.remaining_quantity`, `inventory_batch.unit_cost_scaled`, `inventory_ledger.movement_type`, `inventory_ledger.quantity_delta`, `stock_batch_allocation.allocated_cost_total`, `stock_adjustment.adjustment_direction`, `stock_adjustment.acquisition_cost_total`, `stock_adjustment.reason_category` |
| T07 | `cart.status`, `cart_line.item_type`, `cart_line.quantity`, `cart_line.actual_fill_ml`, `cart_line.container_capacity_ml`, `cart_line.methanol_wash_enabled`, `sale_line_service.ml_per_bottle`, `sale_line_service.total_ml` |
| T08 | `discount_policy.discount_type`, `discount_policy.value`, `discount_policy.conditions_json`, `discount_application.policy_name_snapshot`, `discount_application.value_snapshot`, `discount_application.actual_discount` |
| T09 | `checkout_attempt.idempotency_key`, `checkout_attempt.payload_hash`, `sale_transaction.transaction_number`, `sale_transaction.grand_total`, `sale_transaction.store_name_snapshot`, `sale_transaction.customer_contact_snapshot`, `sale_line.discount_allocated`, `sale_line_component.quantity_ml`, `sale_line_component.billed_amount`, `payment.method`, `payment.amount` |
| T10 | `cash_session.opening_cash`, `cash_session.expected_cash`, `cash_session.physical_cash`, `cash_session.variance`, `cash_movement.direction`, `cash_movement.amount`, `cash_movement.reason` |
| T11 | `refund.total_amount`, `refund.reason`, `refund_line.sale_line_id`, `refund_line.quantity`, `refund_line.refund_amount`, `refund_payment.method`, `refund_payment.amount` |
| T12 | `sale_transaction.cashier_name_snapshot`, `sale_transaction.store_address_snapshot`, `sale_transaction.customer_member_number_snapshot`, `sale_line.item_name_snapshot`, `sale_line_component.component_name_snapshot` |
| T13–T14 | `app_metadata.key` (value `schema_version`/`migration_state`), `app_metadata.value`, `audit_log.actor_user_id`, `audit_log.action`, `audit_log.entry_hash` |
| T15 | Asset: `central_catalog_item.id`, `central_catalog_item.central_catalog_code`, `central_catalog_item.perfume_name`, `central_catalog_item.top_notes`, `central_catalog_item.overall_notes`; Room: `tenant_central_catalog_selection.tenant_id`, `central_catalog_item_uuid`, `is_selected`, `selected_at`, `updated_at` |
| T16 | `customer_profile.member_number`, `customer_profile.name`, `customer_profile.whatsapp_marketing_consent` |
| T17 | `promotion_rule.promotion_type`, `promotion_application.actual_discount`, `loyalty_point_ledger.points_delta`, `loyalty_visit.transaction_id`, `loyalty_visit.visit_status`, `loyalty_reward_ledger.reward_type`, `loyalty_reward_ledger.movement_type`, `loyalty_reward_ledger.quantity_delta`, `loyalty_reward_ledger.idempotency_key` |
| T18 | `stock_opname.started_at`, `stock_opname_line.system_quantity_snapshot`, `stock_opname_line.physical_quantity`, `stock_opname_line.variance`, `non_sale_stock_out.reason_category` |
| T19 | `customer_fragrance_preference.customer_id`, `customer_segment.segment_name`, `customer_segment_member.customer_id` |

## 3. MVP Utama — Fondasi POS

### T00 — Repository Reconnaissance dan Bootstrap
**Prasyarat:** Delapan dokumen selesai, GATE PASSED, repository dan branch target dikonfirmasi.  
**Target file:** Hanya file bootstrap Android yang benar-benar belum ada; `settings.gradle.kts`, root/app `build.gradle.kts`, version catalog, manifest, dan struktur source awal jika diperlukan.  
**Target:** Memastikan baseline build Android Kotlin/Compose sesuai Architecture tanpa mengubah identitas proyek yang sudah ada.  
**Acceptance Criteria:**
- Struktur repository, namespace, applicationId, SDK, dependency, dan build variant didata sebelum perubahan.
- Tidak ada package/applicationId yang diganti tanpa keputusan eksplisit.
- Project dapat build debug pada environment yang tersedia.
- Struktur awal tetap sederhana; tidak membuat banyak Gradle module.
- Laporan menyebutkan keterbatasan build/device bila ada.

### T01 — Domain Foundation dan Result/Error Contract
**Prasyarat:** T00 LULUS.  
**Target file:** `domain/model/**`, `domain/result/**`, `domain/validation/**`, `domain/session/**`, unit test terkait.  
**Target:** Model domain inti, enum, operasi result/error, uang Rupiah, volume ml, tenant/user/session context.  
**Acceptance Criteria:**
- Model dan enum sesuai PRD/Schema/API Contract.
- Nominal uang dan volume final memakai integer; tidak memakai Float/Double untuk nilai bisnis tersimpan.
- Result success/failure konsisten dengan API Contract.
- Validasi volume bulat, persentase 0–100, dan aturan total resep 100 tersedia sebagai fungsi domain yang dapat diuji.
- Tidak ada aturan bisnis penting yang hanya berada di UI.

### T02 — Security Foundation, PIN, dan Tenant Session
**Prasyarat:** T01 LULUS.  
**Target file:** `platform/security/**`, `domain/auth/**`, `data/repository/AuthRepository*`, test keamanan.  
**Target:** KDF/hash + salt PIN, lockout progresif, sesi OWNER/CASHIER, permission default deny, Android Keystore.  
**Acceptance Criteria:**
- PIN minimal 6 digit; plaintext tidak pernah disimpan/log.
- Login membedakan OWNER dan CASHIER.
- Akun nonaktif/terkunci ditolak.
- Permission diperiksa di domain/use case; OWNER-only tidak dapat diberikan kepada CASHIER lewat override.
- Sesi membawa tenant/user/role/device/entitlement yang tervalidasi.
- Uji brute-force sederhana membuktikan lockout progresif berjalan.

### T03 — Database Encryption, Room Core, dan Migrasi Awal
**Prasyarat:** T01–T02 LULUS.  
**Target file:** `data/local/database/**`, `data/local/entity/**`, `data/local/dao/**`, `data/local/migration/**`, `platform/security/database/**`, migration tests.  
**Target:** Database POS terenkripsi, Room schema sesuai 03-DATABASE-SCHEMA.md, FK tenant-scoped, index, metadata versi.  
**Acceptance Criteria:**
- Database operasional terenkripsi saat tersimpan dan kunci dilindungi Android Keystore.
- Semua tabel MVP Utama dan relasi dibuat sesuai schema; tabel MVP Lanjutan tidak dipaksakan aktif.
- Foreign key enforcement dan composite tenant relation bekerja.
- Schema version berada di app_metadata, bukan tenant.
- Migration eksplisit; destructive migration tidak digunakan.
- Uji insert/read/update, constraint, tenant mismatch, dan migration fixture berhasil.

### T04 — Tenant Onboarding, Store Profile, Device Binding, dan Lisensi QR Foundation
**Prasyarat:** T02–T03 LULUS.  
**Target file:** `domain/tenant/**`, `domain/license/**`, `data/repository/tenant/**`, `data/repository/license/**`, `platform/qr/**`, layar onboarding/aktivasi/login.  
**Target:** Setup tenant/OWNER, profil toko, satu device aktif, demo 14 hari, status lisensi, QR Request, dan fail-closed QR Response.  
**Acceptance Criteria:**
- Tenant ID immutable; store_profile 1:1.
- Perangkat aktif terikat tenant; restore tidak mengaktifkan perangkat baru.
- QR Request dapat dibuat dan memuat challenge acak dengan TTL maksimal 10 menit.
- Jika trusted public-key registry kosong, QR Response ditolak aman; tidak ada fallback atau private key di POS.
- Demo 14 hari tidak otomatis menjadi langganan berbayar.
- Expiry, grace 30 hari, Recovery Mode, dan entitlement mengikuti PRD.
- Clock rollback mencurigakan memblokir transaksi baru sementara tanpa menghilangkan akses view/export yang diizinkan.

### T04-D — DEBUG QR Response Simulator (khusus build DEBUG)
**Prasyarat:** T04 Foundation LULUS; T05 lokal boleh tetap berjalan tanpa integrasi Admin App.  
**Target file:** `app/src/debug/**`, `app/src/release/**`, `T04AppContainer.kt`, T04 presentation/ViewModel hanya bila diperlukan, tests.
**Target:** Jalur simulasi Admin sementara untuk menandatangani QR Response dengan keypair DEBUG dan menguji alur verifikasi/aplikasi lisensi secara fisik tanpa Platform Administrator App.
**Acceptance Criteria:**
- Keypair ECDSA P-256 sementara dibuat/diisolasi untuk DEBUG; private key tidak berada di source set main/release dan tidak pernah dicatat ke log.
- DEBUG registry hanya memuat public key pasangan simulator; QR Response tetap melewati serializer, verifier, challenge, expiry, sequence, replay, tenant/product/device binding, dan repository yang sama dengan alur normal.
- Simulasi hanya tersedia pada build DEBUG dan diberi label jelas SIMULASI DEBUG — BUKAN LISENSI PRODUKSI.
- Build RELEASE selalu memakai registry resmi yang tersedia atau registry kosong (fail-closed); simulator, private key, tombol, dan jalur bypass tidak ikut terpaket/aktif.
- Tidak ada bypass signature, tidak ada penerimaan QR unsigned, dan tidak ada perubahan aturan bisnis lisensi untuk memudahkan tes.
- Uji DEBUG mencakup response valid dan penolakan payload/signature rusak, challenge kedaluwarsa/replay, serta binding mismatch.
- T04 QR Cross-App Integration tetap BLOCKED-DEPENDENCY dan wajib LULUS sebelum aktivasi lisensi produksi/rilis komersial.

**T04 QR Cross-App Integration — BLOCKED-DEPENDENCY**
**Prasyarat:** Platform Administrator App tersedia; protokol QR lintas aplikasi, Administrator Signing Key, dan Product Verification Public Key resmi telah ditetapkan.
**Target:** Pertukaran QR POS ↔ Platform Administrator App dan pemasangan public key resmi pada POS.
**Acceptance Criteria:**
- QR Response bertanda tangan resmi diterima hanya jika signature, key_id, challenge, expiry, product/tenant/device binding, sequence, dan replay valid.
- QR kedaluwarsa, replay, signature invalid, key tidak dikenal/dicabut, sequence mundur, serta binding mismatch ditolak.
- Challenge yang sama tidak dapat diterapkan dua kali.
- Tidak ada private signing key di APK POS.
- Pengujian unit dengan keypair uji tidak dianggap sebagai bukti integrasi lintas-aplikasi.

**Gate:** T04 Foundation dapat membuka T05. T04 QR Cross-App Integration wajib LULUS sebelum aktivasi lisensi produksi dan rilis komersial.

### T04-E — Migrasi Identitas Resmi Android dan Kotlin Package

**Prasyarat:** T04-D LULUS; keputusan identitas resmi telah disetujui. Task ini wajib selesai sebelum T05 agar modul berikutnya dibangun di package final.  
**Target file:** `app/build.gradle.kts`; seluruh file Kotlin di `app/src/main/**`, `app/src/debug/**`, `app/src/release/**`, `app/src/test/**`, `app/src/androidTest/**` yang memiliki deklarasi/import package lama; manifest dan konfigurasi build/test yang relevan. Jangan mengubah file database/schema atau kontrak lisensi kecuali ada blocker terbukti dan disetujui.  
**Target:** Migrasikan identitas aplikasi dari applicationId `com.aistudio.posparfum.zrpfrm`, namespace `com.aistudio.posparfum`, dan package Kotlin lama ke identitas resmi pada Bagian 3.1.1 `02-ARCHITECTURE.md`.

**Acceptance Criteria:**
- Gradle menggunakan applicationId `com.sumberbarokah.parfummatrix` dan namespace `com.sumberbarokah.posparfumrefill`.
- Seluruh source package Kotlin aplikasi diselaraskan ke `com.sumberbarokah.posparfumrefill`; import internal, R, BuildConfig, manifest class name, test, dan konfigurasi terkait tetap resolve.
- Tidak ada referensi package lama yang aktif/terpakai pada source set atau konfigurasi build; temuan string historis dijelaskan.
- Build DEBUG dan RELEASE berhasil; unit test relevan berhasil.
- Merged manifest dan APK hasil build menunjukkan identitas package yang benar; pemeriksaan release isolation T04-D tetap lulus.
- Database name/schema/version, Room migrations, database encryption/backup behavior, product_id, tenant_id, device binding, license/QR payload, trusted key registry, dan alur verifikasi tidak berubah.
- Tidak ada refactor bisnis, perubahan dependency, atau fitur tambahan.
- Laporan menjelaskan bahwa applicationId baru merupakan identitas instalasi berbeda dan tidak menjanjikan upgrade/data migration otomatis dari paket lama.

### T05 — Katalog Lokal, Harga, dan Resep
**Prasyarat:** T03 dan T04 Foundation LULUS; T04 QR Cross-App Integration tidak menghalangi pengujian fitur lokal T05.  
**Target file:** `data/local/entity/Product*`, `InventoryItem*`, `ItemPricing*`, `Recipe*`, DAO/repository terkait, `domain/catalog/**`, `domain/pricing/**`, `domain/recipe/**`, DAO/repository, screen OWNER/KASIR terkait.  
**Target:** Katalog lokal toko, pencarian Brand/Nama Parfum/notes, harga jual per ml, harga bahan, resep integer persen, versi resep.  
**Acceptance Criteria:**
- OWNER dapat membuat/mengubah/nonaktifkan katalog lokal; tidak ada pengelolaan alias parfum pada MVP.
- KASIR hanya mencari/memilih item aktif dan melihat harga jual, bukan harga modal.
- Harga bibit per ml terpisah dari harga modal batch.
- Alkohol, DPG, fixative dapat memiliki harga jual per ml; nilai 0 berarti gratis.
- Resep integer 0–100 dengan total tepat 100; pure seed tidak memakai resep.
- Largest Remainder menghasilkan total komponen ml tepat sama dengan volume aktual.
- Perubahan harga/resep tidak mengubah transaksi historis.
- Pencarian kata kunci metadata aroma selalu mengembalikan identitas parfum yang sama dan tidak membuat produk duplikat.

### T05-UI-01 — App Shell, Beranda, dan Penyegaran Workspace Operasional

**Prasyarat:** T04 Foundation LULUS; implementasi T05 tersedia di branch aktif. Task ini hanya mengubah presentasi dan navigasi UI; tidak mengubah aturan bisnis T05. Tidak ada uji perangkat fisik sebagai prasyarat atau acceptance task ini; seluruh uji fisik aplikasi ditunda ke fase verifikasi akhir setelah semua modul aplikasi selesai.  
**Target file:** `app/src/main/java/com/sumberbarokah/posparfumrefill/MainActivity.kt`, `presentation/t04/T04RootScreen.kt`, `presentation/t04/LoginAndLicenseScreens.kt` hanya untuk integrasi akses status/akun bila diperlukan, `presentation/t05/T05RootScreen.kt`, `CatalogAndDetailScreens.kt`, `OwnerFormsAndDialogs.kt`, `RecipeScreens.kt`, `T05Components.kt`, dan `T05Models.kt` hanya jika state UI murni diperlukan. Jangan menyentuh data/domain/repository/DAO/database/schema/licensing contract.  
**Target:** Membentuk workspace operasional modern dengan lima navigasi bawah konsisten untuk OWNER/KASIR, Beranda berisi header toko/role, pencarian produk, dan ringkasan nyata; pengaturan dikelompokkan di Lainnya dengan item OWNER-only tetap terlihat tetapi terkunci bagi KASIR.  
**Acceptance Criteria:**
- Setelah login valid dan gate tenant/perangkat/lisensi terpenuhi, pengguna masuk ke Beranda; Recovery Mode tetap mengikuti gate dan pembatasan yang sudah ada.
- Bottom navigation HP menampilkan tepat lima tujuan berurutan: Beranda, Transaksi, Riwayat, Pelanggan, Lainnya. Susunan sama untuk OWNER dan KASIR.
- Menu Transaksi, Riwayat, atau Pelanggan yang modulnya belum tersedia boleh ditampilkan sebagai nonaktif/status belum tersedia, tetapi tidak membuka placeholder, data dummy, atau alur palsu.
- Terapkan token terbaru 04-UI-UX-DESIGN.md: Dark memakai header/menu Classic Jade #00A86B; Light memakai header/menu Imperial Jade #00A878. Teks dan ikon di atas kedua latar Jade wajib putih #FFFFFF.
- Header dan seluruh navigasi (bottom navigation serta rail/sidebar tablet) memakai latar Jade tegas: Light Imperial Jade #00A878 dan Dark Classic Jade #00A86B. Teks/ikon header-menu putih #FFFFFF; dilarang memakai teks hijau di atas latar Jade. Area konten tetap memakai surface terpisah dan hierarki sesuai token Light/Dark.
- Header dan bottom navigation konsisten pada seluruh tujuan; divider/shadow tipis, tidak ada hardcoded background yang memutus palet. State aktif/nonaktif tetap terbaca.
- Teks konten Light memakai netral gelap (#252525/#666666), teks konten Dark memakai netral terang (#F5F5F5/#C4D0CA); tombol utama memakai latar #047857 dengan teks putih. Warna hijau bukan warna default seluruh teks.
- Identitas Emerald Luxe diterapkan sejak frame pertama aplikasi, termasuk splash/launch, loading awal, aktivasi/lisensi, onboarding, pendaftaran toko, setup OWNER/PIN, login, hingga workspace; tidak ada flash tema default.
- Preferensi Light/Dark/System tersimpan dan diterapkan sebelum UI utama dirender; instalasi bersih memakai System sebagai default. Perubahan tema konsisten pada semua layar tanpa mengubah alur bisnis.
- Header Beranda menampilkan nama toko dan label role aktif OWNER/KASIR berdampingan; search bar Cari produk/aroma berada di bagian atas.
- Area tengah menampilkan ringkasan operasional hanya dari sumber data/use case nyata. Tidak ada angka, omzet, transaksi, stok, atau aktivitas dummy.
- Lainnya menampilkan menu pengelolaan/pengaturan termasuk Katalog, Resep, dan Batas Bahan. Semua item tetap terlihat untuk OWNER dan KASIR.
- OWNER dapat membuka item OWNER-only; KASIR melihat item yang sama dalam keadaan nonaktif dengan label Khusus Pemilik/ikon kunci dan tidak dapat menjalankan navigasi/mutasi.
- Otorisasi OWNER-only tetap ditegakkan di domain/use case; perubahan UI tidak dianggap sebagai pengganti kontrol akses.
- Tablet memakai rail/sidebar adaptif tanpa mengubah lima tujuan dan aturan role.
- Semua callback, testTag, state form, pencarian, validasi, serta perilaku bisnis yang ada tetap berfungsi.
- Tidak ada perubahan database/schema/migration/API/domain contract/harga/resep/role/permission/entitlement/tenant-device binding/QR-license verification.
- Build DEBUG dan RELEASE serta unit/UI test terkait berhasil. Pemeriksaan layout dapat memakai automated test, preview, atau emulator; tidak boleh mensyaratkan uji perangkat fisik pada task ini. Skenario fisik role, lima menu, item terkunci, header/search, ringkasan, navigasi kembali, rotasi, keyboard, dan ukuran layar digabung ke verifikasi fisik akhir aplikasi melalui `08-TEST-CHECKLIST.md`.


### T05-USER-01 — Pengelolaan Akun Kasir dan Hak Akses
**Prasyarat:** T02, T03, T04 Foundation, dan T05-UI-01 LULUS. T05-UI-01 menyediakan pintu menu Pengguna & Hak Akses; task ini membangun modul pengelolaan akun secara utuh.  
**Target file:** `data/local/entity/AppUser*`, `UserCredential*`, `UserPermission*`, DAO/repository pengguna, `domain/user/**` atau struktur domain pengguna yang sudah ada, audit integration, ViewModel dan Compose screen Pengguna & Hak Akses, unit/UI tests. Jangan membuat tabel baru atau mengubah skema kecuali ditemukan blocker schema yang dibuktikan dan dilaporkan terlebih dahulu.
**Target:** OWNER mengelola akun CASHIER individual secara lokal/offline: daftar, tambah, ubah nama, aktif/nonaktif, reset PIN, dan permission override yang diizinkan.
**Acceptance Criteria:**
- OWNER dapat melihat daftar akun CASHIER dengan nama, status, dan hak akses ringkas.
- OWNER dapat membuat akun CASHIER dengan nama tampilan dan PIN individual minimal 6 digit; tidak ada akun/PIN bersama.
- OWNER dapat mengubah nama tampilan, menonaktifkan, dan mengaktifkan kembali akun CASHIER.
- OWNER dapat mereset PIN CASHIER melalui autentikasi OWNER; PIN lama tidak dapat dilihat/dipulihkan.
- OWNER dapat mengatur permission override per akun hanya untuk permission yang boleh diberikan kepada CASHIER; default-deny tetap berlaku dan OWNER-only tidak dapat di-override.
- KASIR tidak dapat membuka layar atau menjalankan use case pengelolaan pengguna; pemeriksaan otorisasi berada di domain/use case, bukan hanya UI.
- Akun nonaktif ditolak saat login dan tidak dapat melakukan operasi baru; histori transaksi, sesi kas, dan audit tetap utuh.
- Akun CASHIER tidak dihapus permanen. Modul tidak membuat OWNER tambahan, tidak mengubah role CASHIER menjadi OWNER, dan tidak mengelola akun OWNER.
- Minimal satu OWNER aktif tetap terlindungi.
- Pembuatan, perubahan nama, aktivasi/nonaktif, reset PIN, dan perubahan permission menghasilkan audit log dengan aktor/waktu tanpa menyimpan PIN atau secret.
- Operasi berjalan offline pada database terenkripsi; tidak menambah HTTP API/backend.
- Unit/UI test mencakup validasi input, permission, proteksi akun OWNER, lockout/login akun nonaktif, dan audit. Build DEBUG/RELEASE serta test terkait lulus. Uji perangkat fisik tetap digabung ke verifikasi akhir aplikasi.

### T06 — Pembelian, Koreksi Nota, Batch, FIFO, dan Ledger
**Prasyarat:** T03 dan T05 LULUS.  
**Target file:** `data/local/entity/Purchase*`, `PurchaseCorrection*`, `InventoryBatch*`, `InventoryLedger*`, `StockBatchAllocation*`, `StockAdjustment*`, `Supplier*`, Room migration, DAO/repository, `domain/inventory/**`, screen pembelian/riwayat koreksi/stok OWNER, unit dan integration tests.  
**Target:** Nota multi-item OWNER, koreksi nota immutable, batch baru setiap penerimaan, FIFO, HPP, dan koreksi stok OWNER.  
**Acceptance Criteria:**
- OWNER menyimpan nota multi-baris; supplier dan catatan opsional.
- Simpan nota langsung menambah stok dan membuat batch/ledger atomik; tidak ada approval penerimaan terpisah.
- Biaya tambahan langsung dialokasikan proporsional dan total alokasi tepat sama dengan biaya tambahan nota.
- Harga modal batch lama tidak berubah setelah pembelian baru.
- Konsumsi FIFO mengambil batch tertua dan mencatat alokasi kuantitas/biaya; `allocated_cost_total` disimpan sebagai Rupiah integer.
- `COST_SCALE=1_000_000` hanya digunakan untuk `unit_cost_scaled` (mikro-Rupiah per ml/PCS); seluruh total biaya, delta koreksi, dan alokasi memakai Rupiah integer. Alokasi parsial menggunakan rumus integer Schema dan alokasi terakhir mengambil seluruh sisa biaya.
- Room Migration untuk `remaining_acquisition_cost_total` melakukan backfill deterministik dari biaya awal + delta nilai stok tersisa - `SUM(allocated_cost_total)` historis. Jika database lama hanya memiliki `allocated_cost_scaled` dengan semantik/skala yang tidak dapat dibuktikan, migrasi gagal aman tanpa menebak atau destructive fallback.
- Stok tidak pernah negatif; batch habis tetap tersimpan.
- Nota tersimpan tidak dapat diedit/dihapus; koreksi wajib membuat histori header/baris koreksi yang menunjuk nota, purchase line, dan batch asal, dengan alasan, aktor, waktu, serta nilai sebelum/sesudah.
- Koreksi kuantitas/harga beli total berada pada tingkat purchase line; snapshot pemasok/catatan berada pada tingkat header nota. Header menyimpan nilai sebelum/sesudah; correction line hanya QUANTITY/PURCHASE_PRICE_TOTAL. Identitas item tidak dapat diganti.
- Koreksi kuantitas tidak boleh lebih kecil daripada kuantitas yang sudah terpakai. Jika melanggar, koreksi ditolak tanpa mutasi dan OWNER diarahkan ke rekonsiliasi/penyesuaian stok terpisah.
- Dampak koreksi stok tersisa diposting melalui ledger append-only; dampak nilai stok tersisa dan HPP terpakai direkam terpisah. `acquisition_cost_total` dan `unit_cost_scaled` awal immutable; `remaining_acquisition_cost_total` berubah sebesar `remaining_inventory_value_delta` dan menjadi basis FIFO konsumsi berikutnya. Setiap konsumsi mengurangi nilai modal tersisa; batch habis harus bernilai 0. Histori transaksi, ledger lama, biaya awal batch, dan alokasi FIFO historis tidak ditulis ulang.
- Header koreksi, detail koreksi, ledger, dampak nilai stok/HPP, dan audit tersimpan atomik; kegagalan satu bagian me-rollback seluruh perubahan.
- Riwayat koreksi dapat dilihat dan ditelusuri; koreksi ditolak tetap tercatat dengan alasan tanpa mengubah stok/biaya.
- UI membedakan biaya awal batch dan nilai modal efektif tersisa; konfirmasi menampilkan nilai sebelum/sesudah, kuantitas terpakai/tersisa, delta persediaan, delta HPP, dan dampak ledger.
- Test membuktikan koreksi harga batch yang sudah terpakai sebagian memengaruhi HPP konsumsi berikutnya tanpa mengubah alokasi historis.
- Penyesuaian stok OWNER memerlukan kategori, alasan, aktor, waktu, PIN, before/after balance, dan audit; ledger append-only.
- Penyesuaian IN wajib meminta `acquisition_cost_total` Rupiah integer (>0), membuat batch terpisah yang terhubung melalui `source_stock_adjustment_id`, dan masuk FIFO tanpa membuat purchase/purchase_line palsu.
- Penyesuaian OUT wajib memakai `acquisition_cost_total=0`, mengambil batch FIFO, dan mencatat alokasi HPP/biaya persediaan secara atomik.
- `inventory_batch` harus memiliki tepat satu sumber: `purchase_line_id` atau `source_stock_adjustment_id`; constraint dan foreign key tenant-scoped wajib ditegakkan.
- Migrasi Room mempertahankan seluruh batch/purchase lama, menambahkan relasi sumber adjustment tanpa destructive migration, dan gagal aman bila integritas sumber batch tidak dapat dipastikan.
- Test mencakup IN costed batch, FIFO lintas batch pembelian/penyesuaian, OUT FIFO, kategori/arah tidak valid, biaya nol/negatif, stok tidak cukup, idempotensi, rollback, tenant isolation, serta rekonsiliasi HPP sampai batch habis.
- Metanol dan fixative dapat disimpan sebagai item inventori tersendiri.

### T07 — Cart, Kalkulasi Refill, dan Cuci Botol Gratis
**Prasyarat:** T05–T06 LULUS.  
**Target file:** `domain/cart/**`, `domain/calculation/**`, `domain/service/**`, `data/local/entity/Cart*`, repository/DAO, ViewModel dan Compose POS/keranjang.  
**Target:** Lima jenis item, per botol refill, resep/volume, harga komponen, dan pilihan cuci botol gratis (T07).  
**Acceptance Criteria:**
- Tipe item hanya REFILL, PURE_SEED, BOTTLE, PERFUME_BAG, ACCESSORY.
- Satu botol refill direpresentasikan satu cart line.
- Volume input integer ml, >0, dan tidak melebihi kapasitas.
- Komposisi dihitung otomatis dari resep OWNER × volume aktual menggunakan Largest Remainder; hasil tiap bahan menjadi batas maksimal pemakaian pada cart line tersebut, tanpa pengaturan limit manual atau approval.
- Resep full bibit (bibit 100%, bahan lain 0%) menghasilkan pemakaian bibit sebesar volume aktual dan tidak mengonsumsi bahan campuran.
- Harga refill menjumlahkan bibit dan bahan alkohol/DPG/fixative yang ditagihkan; bahan gratis tetap HPP/stok.
- OWNER dapat mengaktifkan/menonaktifkan cuci botol dan mengatur takaran tetap integer ml/botol melalui `methanol_wash_config`; tidak ada harga layanan.
- Jika fitur aktif, KASIR dapat memilih cuci botol secara terpisah pada setiap cart line refill/botol; default nonaktif. Takaran tidak mengikuti kapasitas botol.
- Ringkasan pembayaran menampilkan keterangan **Cuci botol gratis** untuk item terpilih; tidak menampilkan volume metanol/HPP dan tidak menambah grand total.
- Kebutuhan metanol dihitung dan disnapshot secara internal terpisah dari resep; perubahan konfigurasi tidak mengubah cart/snapshot yang sudah terbentuk.
- T07 tidak mengurangi atau mereservasi stok. T09 memvalidasi stok dan memposting konsumsi metanol melalui ledger/FIFO/HPP secara atomik; stok kurang menolak seluruh checkout.

### T08 — Diskon Dasar OWNER
**Prasyarat:** T05 dan T07 LULUS.  
**Target file:** `domain/discount/**`, `data/local/entity/DiscountPolicy*`, `DiscountApplication*`, DAO/repository, screen Diskon OWNER, UI pemilihan policy pada cart/checkout, unit test.  
**Target:** OWNER mengelola policy diskon nominal/persentase dan item sasaran; KASIR memilih maksimal satu policy eligible pada checkout.
**Acceptance Criteria:**
- Hanya OWNER membuat/mengubah/menonaktifkan policy dan menentukan parfum/item sasaran serta ketentuan policy.
- Sistem hanya menampilkan policy aktif yang periode, syarat, dan item sasarannya terpenuhi.
- KASIR boleh memilih tepat satu policy eligible atau tidak memilih diskon; KASIR tidak dapat membuat/mengubah policy atau mengetik nominal/persentase diskon.
- Domain memvalidasi ulang pilihan policy saat checkout; pilihan tidak eligible ditolak.
- Diskon hanya dihitung pada subtotal item sasaran, mengurangi total, dan tidak membuat grand total negatif.
- Maksimal satu policy diskon dasar diterapkan per transaksi; tidak ada stacking.
- Snapshot diskon, policy, syarat, dan cakupan item tersimpan pada `discount_application`/alokasi baris; perubahan policy tidak mengubah transaksi lama.

### T09 — Checkout Atomik, Pembayaran, dan Idempotensi
**Prasyarat:** T03, T05, T07 LULUS.  
**Target file:** `domain/checkout/**`, `domain/payment/**`, `data/local/entity/CheckoutAttempt*`, `SaleTransaction*`, `SaleLine*`, `SaleLineComponent*`, `SaleLineService*`, `DiscountApplication*`, `Payment*`, `InventoryLedger*`, `StockBatchAllocation*`, `AuditLog*`, DAO/repository, checkout UI, integration tests.  
**Target:** Checkout final lunas, pembayaran cash/transfer/QRIS/campuran, FIFO, metanol wash, audit, idempotensi.  
**Acceptance Criteria:**
- Checkout memvalidasi ulang harga, recipe, diskon, stok semua item/bahan, usage approval, pembayaran, lisensi, dan role.
- Transfer/QRIS dicatat manual oleh kasir; tidak ada verifikasi otomatis/gateway.
- Total metode pembayaran tepat sama dengan grand total dan lunas saat checkout.
- Sale transaction, line, component, service, payment, ledger, FIFO allocation, dan audit commit atomik.
- Stok belum dikurangi/reservasi selama item masih cart.
- Stok kurang termasuk metanol menolak seluruh checkout tanpa perubahan parsial.
- Retry ID/payload sama mengembalikan transaksi yang sama; payload berbeda ditolak.
- PROCESSING/NEEDS_VERIFICATION direkonsiliasi sebelum retry/pembatalan baru.
- Force close/reboot tidak menghasilkan transaksi/payment/ledger ganda.

### T10 — Sesi Kas Kasir
**Prasyarat:** T09 LULUS.  
**Target file:** `domain/cash/**`, `data/local/entity/CashSession*`, `CashMovement*`, DAO/repository, layar buka/tutup kas.  
**Target:** Sesi kas per kasir, modal awal, pergerakan kas, tutup dan selisih.  
**Acceptance Criteria:**
- Setiap kasir membuka dan menutup sesi sendiri.
- Kasir berikutnya tidak dapat mengambil alih sesi kasir sebelumnya yang belum ditutup.
- Expected cash hanya menghitung cash, modal awal, cash in/out, dan refund tunai.
- Transfer/QRIS tidak masuk laci kas.
- Selisih tutup kas wajib memiliki alasan.
- Perubahan/koreksi OWNER tercatat; histori sesi tidak dihapus.

### T11 — Refund OWNER
**Prasyarat:** T09–T10 LULUS.  
**Target file:** `domain/refund/**`, `data/local/entity/Refund*`, `RefundLine*`, `RefundPayment*`, DAO/repository, layar detail/refund OWNER.  
**Target:** Refund penuh/sebagian berbasis item/kuantitas.  
**Acceptance Criteria:**
- Hanya OWNER dapat melakukan refund; alasan wajib.
- Nilai dihitung dari snapshot harga dan alokasi diskon transaksi asal, bukan nominal bebas.
- Kuantitas refund kumulatif tidak melebihi kuantitas asal; nilai tidak melebihi pembayaran yang belum direfund.
- Metode refund dan nominal tercatat; total refund payment sama dengan refund total.
- Transaksi/payment asal tidak dihapus atau ditimpa.
- Stok kembali hanya untuk barang yang diterima dan layak jual; refill terpakai tidak otomatis kembali.
- Refund mengubah status transaksi dan laporan secara konsisten serta atomik.

### T12 — Struk Digital, WhatsApp Share, PDF, dan Bluetooth Print
**Prasyarat:** T09 LULUS. Integrasi master pelanggan/member nyata dilakukan setelah T16; T12 tetap dapat diuji memakai snapshot pelanggan opsional.  
**Target file:** `domain/receipt/**`, `platform/printing/**`, `platform/export/**`, receipt UI, printer integration tests.  
**Target:** Struk berbasis snapshot dan cetak/ekspor ulang.  
**Status Verifikasi:** Alur otomatis JVM/Robolectric/Compose UI (`T09→T12`, `T11→T12`, snapshot immutability, formatting 58/80 mm, Sharesheet, SAF PDF cancel/error, Bluetooth SPP state/failure) **LULUS**. Uji perangkat fisik (printer thermal Bluetooth Classic SPP, output file PDF native Android, dan share WhatsApp nyata) masih wajib dilakukan sebelum rilis; `TC-072` menunggu T16.  
**Acceptance Criteria:**
- Struk memuat identitas toko, kasir, transaksi, item, komposisi refill, layanan Cuci Botol Gratis (T07), diskon, pembayaran, dan total sesuai PRD (tanpa HPP atau volume metanol internal; sentinel `"Pelanggan Umum"` tidak dicetak bila tanpa data pelanggan/member/kontak).
- Struk dapat membaca dan menampilkan nomor member/nama jika snapshot pelanggan tersedia; T12 core diuji dengan snapshot fixture/opsional. Pengisian snapshot dari master pelanggan aktif diintegrasikan pada T16 dan diuji pada TC-072 setelah T16 LULUS.
- Dapat dibuka ulang, dibagikan melalui WhatsApp/share sheet, diekspor PDF, dan dicetak Bluetooth.
- Cetak/ekspor ulang diberi label SALINAN.
- Printer gagal tidak membatalkan transaksi settled.
- Perubahan profil toko/kasir/pelanggan/harga/resep tidak mengubah struk historis.

### T13 — Backup, Restore, dan Recovery
**Prasyarat:** T03–T12 LULUS.  
**Target file:** `platform/backup/**`, `domain/backup/**`, backup UI, restore/migration tests.  
**Target:** Backup lokal otomatis/manual terenkripsi, tiga generasi, recovery OWNER, restore staging.  
**Acceptance Criteria:**
- Backup otomatis maksimal sekali sehari jika ada perubahan; OWNER dapat backup manual.
- Maksimal tiga generasi; backup valid terakhir tidak tertimpa sebelum backup baru terverifikasi.
- Backup terenkripsi dan integrity-verified.
- Recovery key dibuat sekali, ditampilkan sekali, tidak disimpan di database/backup.
- Restore staging memvalidasi tenant, schema, FK, ledger, device/license binding sebelum swap atomik.
- Restore tidak mengaktifkan perangkat baru.
- Uji backup rusak, password/recovery salah, ruang penuh, dan migrasi gagal tidak merusak database aktif.

### T14 — Laporan Dasar, Riwayat, dan Hardening MVP Utama
**Prasyarat:** T04–T13 dan T05-USER-01 LULUS.  
**Target file:** `domain/report/**`, `domain/history/**`, owner/cashier screens, tests.  
**Target:** Riwayat transaksi, laporan dasar OWNER, status lisensi, offline, dan hardening alur utama.  
**Acceptance Criteria:**
- CASHIER dapat mencari riwayat dan cetak ulang sesuai izin; tidak dapat membuka laporan keuangan/modal.
- OWNER dapat melihat penjualan, diskon, penjualan bersih, HPP FIFO, laba kotor, biaya operasional, dan laba operasional sesuai rumus PRD.
- Laporan nilai persediaan dan HPP memasukkan delta koreksi pembelian (`remaining_inventory_value_delta` dan `consumed_cogs_delta`) tanpa menulis ulang transaksi atau alokasi FIFO historis.
- Status demo, langganan, grace, Recovery Mode, entitlement, dan clock anomaly sesuai PRD.
- Operasi lokal tetap berjalan offline sesuai hak lisensi.
- Force close, reboot, storage full, migrasi, backup/restore, dan printer failure diuji.
- Seluruh E2E MVP Utama pada 08-TEST-CHECKLIST.md lulus sebelum MVP Lanjutan dimulai.

## 4. MVP Lanjutan

### T15 — Katalog Pusat Tertanam Premium

**Prasyarat:** T14 LULUS; workbook sumber katalog 3.000 record tersedia; entitlement Premium terdefinisi. Pembuatan asset bundled dan manifest UUID permanen termasuk scope T15.  
**Target file:** asset katalog bundled/versioned, manifest UUID, domain/centralcatalog/**, tenant_central_catalog_selection entity/DAO/repository/use case, query POS, harga belum diatur, UI OWNER, tests, migrasi asset.  
**Acceptance Criteria:**
- Aplikasi membawa tepat 3.000 record katalog pusat offline dalam format runtime efisien; tidak parsing XLSX dan tidak melakukan download jaringan.
- Dataset 11 kolom read-only; UUID permanen berasal dari manifest stabil dan PMTX hanya kode sekunder.
- Tidak ada salinan 3.000 record per tenant. Hanya pilihan UUID disimpan pada tenant_central_catalog_selection dengan PK gabungan tenant + UUID; aktivasi membuat/reuse product_catalog + local_fragrance_profile minimum per item terpilih tanpa menyalin 11 field.
- OWNER dengan Premium aktif dapat mencari seluruh asset dan mengaktifkan/nonaktifkan pilihan tenant; tenant lain tidak terpengaruh.
- POS hanya menampilkan item terpilih saat Premium aktif, status operasional aktif, dan harga/ml valid.
- Item terpilih tanpa harga valid muncul pada Harga Belum Diatur; OWNER dapat mengatur individual/massal; checkout menolak harga NULL/kosong/tidak valid.
- Premium expired menyembunyikan item pusat dari POS dan mengunci manajemen tanpa menghapus pilihan; katalog lokal tetap tersedia. Renewal memulihkan pilihan otomatis.
- Update asset via versi aplikasi mempertahankan UUID dan seluruh relasi/histori; tidak ada fuzzy matching atau overwrite data tenant.
- Pengujian offline, isolasi tenant, entitlement, harga, migrasi asset, performa dan memori lulus.

### T16 — Profil Pelanggan dan Member
**Prasyarat:** T14 LULUS.  
**Target file:** `domain/customer/**`, `data/local/entity/Customer*`, DAO/repository, customer UI, tests.  
**Acceptance Criteria:**
- Nomor member otomatis menggunakan prefix tetap **`CST`** (mis. `CST000001`); format tidak dapat diubah OWNER (tanpa pengaturan prefix, nomor awal, atau jumlah digit).
- Generator nomor memakai urutan persisten per tenant yang aman terhadap transaksi bersamaan dan kegagalan penyimpanan (bukan `COUNT(*)`).
- Nomor terbit unik per tenant, immutable, dan tidak pernah digunakan ulang.
- Nama wajib saat profil dibuat; nomor WhatsApp dan alamat opsional sesuai PRD.
- Consent pemasaran WhatsApp default `false` dan terpisah dari nomor kontak profil maupun kontak transaksi.
- Nomor WhatsApp dinormalisasi sebelum pemeriksaan duplikasi; duplikasi pada tenant yang sama ditolak tanpa override OWNER.
- Pencarian, tambah/ubah, dan aktivasi/nonaktif profil sesuai hak akses (OWNER mengelola; KASIR hanya membaca/memilih profil aktif untuk POS).
- Transaksi Pelanggan Umum tetap diperbolehkan dan dapat dihubungkan ke profil oleh OWNER dengan audit log, hanya memperbarui `customer_id` tanpa mengubah detail transaksi maupun snapshot historis.
- Setelah T16, profil pelanggan terdaftar mengisi snapshot `customer_id`, `customer_member_number_snapshot`, dan `customer_name_snapshot` pada transaksi baru dan struk (T12); histori transaksi lama tidak diubah (`TC-072`).
- Preferensi aroma, segmen, penggabungan profil (merge), dan impor/ekspor CSV/XLSX berada pada T19 (bukan T16).

### T17 — Promotion Engine dan Loyalty
**Prasyarat:** T16 LULUS; T08 LULUS; kontrak refund T11 tersedia.  
**Target file:** `domain/promotion/**`, `domain/loyalty/**`, `data/local/entity/Promotion*`, `Loyalty*`, DAO/repository/migration terkait, use case checkout/refund yang diperlukan, UI OWNER/customer dan ringkasan KASIR, tests.  
**Acceptance Criteria:**
- Mendukung diskon nominal/persen, produk/aroma sasaran, gratis refill/parfum, bonus aroma, hadiah minimum pembelian, bundling, poin/reward.
- Default tidak ditumpuk; pilih benefit terbaik kecuali OWNER menetapkan prioritas/kombinasi. KASIR tidak memilih/mengubah promosi manual.
- Snapshot syarat, benefit, dan hasil aktual tersimpan pada transaksi; perubahan rule tidak mengubah histori.
- Poin dihitung dari nilai bersih setelah diskon dan seluruh perolehan/pengurangan/koreksi memakai `loyalty_point_ledger`.
- BISI: setiap 10 transaksi refill qualifying dari member menghasilkan 1 reward refill gratis; transaksi settled dengan beberapa item/botol tetap dihitung satu kunjungan. OWNER mengatur `bisi_max_free_refill_ml` (bilangan bulat positif) pada Pengaturan Loyalitas; NULL/tidak valid memblokir penukaran. Volume gratis per penukaran dibatasi nilai tersebut, disimpan sebagai snapshot, dan kelebihannya harus menjadi refill berbayar terpisah. Perubahan batas tidak mengubah histori.
- Pelanggan Umum dan transaksi tanpa item REFILL qualifying tidak menambah progres BISI.
- Satu siklus 10 kunjungan hanya menghasilkan satu reward; perolehan dan penukaran idempotent.
- Refund penuh membalik kunjungan; refund parsial tidak otomatis membalik kunjungan. Perubahan hak reward setelah refund dicatat melalui `loyalty_reward_ledger`, bukan menghapus histori.
- Role OWNER/KASIR dan tenant isolation ditegakkan di domain; mutasi saldo poin/reward tidak boleh dilakukan langsung.
- Migrasi Room eksplisit, tidak destructive; data T08/T11/T16 tetap utuh.
- Unit/integration tests mencakup benefit terbaik, non-stacking, snapshot, poin setelah diskon, BISI 10:1, batas volume BISI yang dikonfigurasi OWNER (belum diatur/invalid/tepat batas/melebihi batas/perubahan konfigurasi), refund/reversal, idempotensi, dan otorisasi.
- Checklist wajib: TC-094, TC-095, TC-096, dan TC-108 sampai TC-112 pada `docs/08-TEST-CHECKLIST.md`.

### T18 — Stock Opname dan Non-Sale Stock Out
**Prasyarat:** T14 LULUS.  
**Target file:** `domain/stockopname/**`, `domain/inventory/non-sale/**`, entities/DAO/repository, OWNER UI, tests.  
**Acceptance Criteria:**
- Stock opname menyimpan snapshot sistem, jumlah fisik, variance, pemeriksa, waktu, dan approver.
- Selisih tidak mengubah saldo sebelum persetujuan OWNER.
- Rekonsiliasi memperhitungkan transaksi ledger setelah snapshot; tidak menimpa transaksi baru.
- Pengeluaran non-sale memiliki kategori/alasan dan persetujuan OWNER.
- Semua koreksi diposting melalui ledger append-only dan audit.

### T19 — CRM Lanjutan, Preferensi, Segmentasi, dan Impor/Ekspor
**Prasyarat:** T16–T17 LULUS.  
**Target file:** `domain/customer/preference/**`, `segment/**`, `importexport/**`, UI, tests.  
**Acceptance Criteria:**
- Preferensi aroma dan segmentasi OWNER dapat dikelola.
- Impor XLSX/CSV memiliki preview, mapping, validasi per baris, laporan gagal, dan retry idempotent.
- Ekspor pelanggan hanya OWNER dan dicatat audit.
- Data historis tetap terhubung saat merge; nomor member tidak digunakan ulang.
- Persetujuan pemasaran dihormati dan tidak diaktifkan otomatis.

### T21 — Perfume Blend Assistant (Fondasi Terstruktur)
**Prasyarat:** T15–T16 LULUS; data notes katalog tersedia dengan field kosong ditangani; aturan komposisi di bawah disepakati sebagai turunan PRD.  
**Target file:** `domain/blendassistant/**`, tiga tabel formula T21, Room entity/DAO/migration, repository/use case, ViewModel/Compose UI, unit/integration/migration tests.  
**Aturan formula:** minimal dua aroma berbeda; persentase integer 1–100 dengan total tepat 100; volume target integer ml opsional; jika diisi, volume komponen memakai Largest Remainder. Formula tersimpan wajib terkait profil pelanggan aktif. Setiap perubahan menghasilkan versi immutable baru dengan snapshot nama/brand/notes dan komposisi.  
**Acceptance Criteria:**
- Pengguna dapat mencari dan memilih minimal dua aroma untuk formula manual; analisis AI wajib memakai tepat dua aroma berbeda dari katalog yang tersedia/berhak diakses tenant.
- UI menampilkan hanya data notes yang tersedia; notes kosong tidak ditebak atau diisi otomatis.
- Pengguna dapat menyusun persentase, melihat total, dan mendapat validasi jelas jika total bukan 100%.
- Jika volume target diisi, volume komponen integer berjumlah tepat sama dengan volume target.
- Satu pelanggan dapat menyimpan banyak formula; formula yang sama memiliki versi berurutan dan versi lama tetap dapat dibuka/direproduksi.
- Penyimpanan formula, versi, dan komponen atomik; tidak ada record parsial/duplikat saat double tap atau retry.
- Draft tanpa pelanggan tidak dipersistenkan; simpan memerlukan customer profile aktif.
- Modul terpisah dari `refill_recipe`; tidak mengubah transaksi, checkout, harga, stok, FIFO, atau HPP.
- Fondasi pencarian, draft, kalkulasi, formula, dan versioning berjalan lokal/offline. Analisis AI generatif untuk tepat dua parfum memakai AI Gateway sesuai addendum AI T21/T22; tidak ada panggilan langsung ke provider. Hasil AI adalah inferensi eksperimen, bukan jaminan hasil atau keselamatan.
- Analisis AI menampilkan interaksi notes, opsi rasio dua aroma total 100%, alasan, prediksi karakter sebagai inferensi, missing data, uncertainty, dan disclaimer; formula hanya disimpan setelah konfirmasi eksplisit.
- Offline/Gateway timeout/provider error/quota/rate limit/invalid response tidak menghilangkan draft atau formula tersimpan dan tidak memblokir POS.
- Migrasi Room eksplisit dari versi aktual (baseline T19 v12) tanpa destructive migration; data T01–T19 tetap utuh.
- Uji perangkat fisik T21 ditunda ke verifikasi akhir sesuai keputusan proyek.

### T22 — Essential Oil Assistant (Fondasi Terstruktur)
**Prasyarat:** T15 LULUS; gunakan hanya referensi keselamatan yang benar-benar tersedia dan ditinjau OWNER. T21 tidak menjadi prasyarat.  
**Target file:** entity/DAO/migration T22; `domain/essentialoil/**`; repository/use cases; OWNER UI; unit, repository, dan migration tests. Tidak membuat module Gradle baru.
**Acceptance Criteria:**
- OWNER dapat mengaktifkan/menonaktifkan modul; seluruh data dan mutasi T22 OWNER-only, termasuk validasi domain (bukan UI saja).
- Master bahan menyimpan nama umum dan metadata botani/INCI/asal/ekstraksi yang tersedia; tidak mengarang field kosong.
- Referensi keselamatan menyimpan jenis sumber, penerbit, judul, versi/tanggal, tanggal tinjau, locator, URL opsional, status INCOMPLETE/UNREVIEWED/REVIEWED/CONFLICT, dan catatan.
- REVIEWED hanya berarti dokumen ditinjau, bukan sertifikasi aman. Data tidak lengkap/konflik selalu memunculkan warning.
- Formula membedakan BLENDING (minimal 2 bahan, persentase integer total 100%, volume opsional Largest Remainder) dan LAYERING (minimal 1 bahan berurutan tanpa persentase/volume campuran).
- Formula menyimpan tujuan/konteks paparan sebagai metadata, catatan, snapshot bahan/referensi/warning, serta versi immutable; perubahan membuat versi baru.
- Formula tanpa data keselamatan lengkap hanya boleh disimpan sebagai catatan eksperimen dengan warning BELUM DITINJAU/PERLU VERIFIKASI.
- Tidak menghitung batas aman, dosis, kontraindikasi, atau efektivitas terapi; tidak membuat klaim aman/medis/terapeutik atau rekomendasi konsentrasi.
- Master bahan, referensi, formula, snapshot, dan riwayat berjalan lokal/offline. Analisis AI blending memakai AI Gateway sesuai addendum AI T21/T22; tidak ada panggilan langsung ke provider. Tidak mengakses inventory, harga, HPP, refill_recipe, cart, checkout, atau transaksi.
- Analisis AI hanya memakai bahan yang dipilih OWNER; hasil berisi opsi blending dengan persentase integer total 100%, rationale, missing data, uncertainty, safety warnings, dan disclaimer.
- Hasil AI tidak auto-save; konfirmasi OWNER membuat versi formula baru. Analisis memerlukan internet/Gateway; data bahan/formula/riwayat tetap offline.
- Offline/Gateway/provider/quota/invalid response tidak crash dan tidak mengubah data POS.
- Migrasi eksplisit v13→v14 (atau versi aktual→berikutnya), non-destructive, schema export, dan migration test.

### T21/T22-KB — Compendium Fragrance Milik Proyek dan Local Fragrance Knowledge Engine

**Prasyarat:** T15 selesai; keputusan membangun Compendium orisinal milik proyek telah disetujui. Sebelum suatu data masuk asset rilis, legalitas sumber, hak penggunaan komersial, dan hak redistribusi offline wajib diperiksa.

**Target file:** modul data/asset knowledge lokal; importer/normalizer development-only; repository/query/index; model asset `kb_dataset_metadata`, `kb_material`, `kb_material_name`, `kb_claim`, `kb_source`, `kb_claim_evidence`; operasi `SearchKnowledgeMaterials`, `GetKnowledgeMaterialDetail`, `GetKnowledgeDatasetMetadata`; unit, asset-integrity, dan performance tests; pembaruan terkait pada `docs/02-ARCHITECTURE.md`, `docs/03-DATABASE-SCHEMA.md`, dan `docs/05-API-CONTRACT.md`.

**Acceptance Criteria:**
- Produk pengetahuan yang dibangun adalah **Compendium fragrance orisinal milik proyek**, disusun dan ditulis sendiri berdasarkan riset independen. Bukan salinan, ekstraksi, atau turunan dekat dari Compendium/pangkalan data milik pihak lain.
- Tidak menggunakan IFF sebagai dataset, feed impor, sumber provenance, maupun dasar untuk menyalin susunan/seleksi bahan. Kandidat bahan harus ditentukan dan diverifikasi secara independen.
- Setiap bahan memiliki identitas stabil; nama umum, nama kimia, sinonim, CAS, dan identifier eksternal tidak boleh digabung hanya karena kemiripan nama.
- Setiap klaim (identitas, sifat kimia, karakter olfaktori, odor family, fungsi perfumery, atau informasi lain) memiliki satu atau lebih evidence yang sesuai. Sumber identitas kimia tidak otomatis menjadi bukti karakter aroma.
- PubChem boleh dipakai untuk identitas/identifier kimia, bukan sebagai bukti deskripsi aroma. Sumber komersial/berhak cipta tidak boleh di-scrape atau disalin tanpa izin eksplisit.
- Deskripsi aroma ditulis dengan redaksi orisinal berdasarkan bukti independen yang sah; bukan parafrasa dekat. Klaim yang bertentangan ditandai CONFLICT; bukti tidak cukup ditandai INCOMPLETE/NULL.
- Provenance mencatat penerbit/kontributor, judul/dataset, versi/tanggal, URL atau identifier, locator, tanggal akses/review, lisensi/hak penggunaan, dan status verifikasi.
- Sumber yang hak penggunaan komersial atau redistribusi offline-nya belum jelas tidak boleh menyumbang konten ke asset produksi.
- Tidak ada PDF mentah, tabel, teks deskriptif, atau konten terlindungi tanpa izin di repository maupun APK.
- Compendium berisi pengetahuan bahan baku fragrance; bukan katalog parfum jadi dan bukan database keselamatan essential oil.
- Lookup/pencarian lokal berjalan offline, read-only, terbatas, terindeks seperlunya, dan lazy; tidak memuat seluruh dataset ke RAM.
- T21 product notes tetap berasal dari katalog produk. Missing notes tidak boleh diisi dari Compendium, pencocokan fuzzy, atau AI.
- Ukuran asset, cold-start, query latency, dan peak memory diukur pada perangkat Android target RAM 4 GB.
- Dataset memiliki versi dan pemeriksaan integritas; pembaruan dataset tidak merusak katalog, formula, maupun data tenant.
- Tidak menambah Room migration/schema operasional tenant tanpa keputusan implementasi terpisah; gunakan asset read-only bila sudah mencukupi.

**Ketergantungan:** T21/T22-KB adalah fondasi pengetahuan lokal. Integrasi AI cloud tetap ditunda sampai Gateway disetujui dan diselesaikan; pekerjaan Compendium dan fungsi POS offline tidak boleh membuat repository/backend/aplikasi baru.
### T23 — Laporan Lanjutan dan Kesiapan Produksi
**Prasyarat:** T14–T19, T21, T22, dan T21/T22-KB yang disepakati sebagai fitur rilis telah LULUS. T21/T22-GW dipindahkan ke Backlog V2 dan bukan prasyarat T23. T20 tidak menjadi prasyarat.  
**Target file:** `domain/report/advanced/**`, dashboard/report UI, performance/security tests, release configuration.  
**Acceptance Criteria:**
- Laporan stok, produk/aroma terlaris/lambat, kedaluwarsa, pembelian ulang, dan nilai modal tertahan sesuai fitur yang disepakati.
- HPP dan laba direkonsiliasi dengan FIFO, diskon, refund, dan biaya operasional.
- Tidak ada data dummy atau angka yang tidak dapat ditelusuri.
- Seluruh checklist E2E, keamanan, operasi offline, migrasi, backup/restore, dan uji perangkat fisik lulus.
- Status siap produksi hanya setelah verifikasi rilis disetujui; komersialisasi tidak dilakukan sebelum seluruh fitur MVP Lanjutan yang disepakati selesai.
- Aplikasi tetap dapat menjalankan operasi lokal yang diizinkan tanpa internet; tidak ada backend/sinkronisasi sebagai syarat lulus.

## 5. Roadmap Tambahan V2 (Di Luar MVP)

**Aturan umum V2:**
- Semua task V2 bersifat opsional dan tidak menghambat penyelesaian, pengujian, atau rilis MVP offline satu perangkat.
- Tidak ada implementasi V2 sebelum T23 dan persetujuan scope V2. Urutan di bawah adalah urutan dependensi yang disarankan, bukan komitmen otomatis untuk mengerjakan semuanya.
- Setiap integrasi AI eksternal wajib memiliki persetujuan provider, biaya, privasi data, keamanan, batas penggunaan, dan fallback. Jangan mengirim data pelanggan/transaksi ke layanan AI tanpa persetujuan dan desain privasi.
- Fitur pencarian/pengelolaan data inti harus tetap memiliki jalur lokal/offline. Fitur yang benar-benar memerlukan layanan eksternal harus menyatakan keterbatasan saat offline, bukan memblokir POS.
- Tidak boleh mengubah data katalog pusat secara otomatis. Hasil AI hanya rekomendasi/kandidat yang harus ditinjau dan disetujui manusia.
- Skema database baru ditetapkan pada desain task terkait; jangan membuat tabel lebih awal hanya untuk mengantisipasi V2.

### V2-01 — Kamus Aroma dan Normalisasi Data
**Prasyarat:** T15 LULUS; struktur 11 kolom katalog pusat dan data notes final tersedia.  
**Target file:** dokumen pemetaan kamus data pada PRD/Schema/API Contract yang relevan, modul domain kamus aroma, asset data terkurasi, importer/validator, tests.  
**Acceptance Criteria:**
- Menetapkan bentuk kanonis untuk notes, sinonim, keluarga aroma, ejaan alternatif, dan istilah multibahasa.
- Satu istilah dapat dipetakan ke istilah kanonis tanpa mengubah teks sumber asli.
- Pemetaan memiliki sumber, status verifikasi, dan versi dataset.
- Konflik sinonim/ambiguitas ditandai untuk tinjauan manusia.
- Dataset dapat dibundel dan dicari offline; tidak membutuhkan layanan AI saat runtime.
- Perubahan data tidak mengubah UUID, identitas, transaksi, atau histori katalog yang sudah dipakai.

### V2-02 — AI-Assisted Matching Katalog Produsen/Refill
**Prasyarat:** V2-01 LULUS; sumber katalog eksternal yang sah tersedia; aturan pencocokan dan tinjauan manusia disetujui.  
**Target file:** pipeline/tooling pencocokan data, format staging hasil kandidat, laporan confidence/evidence, tests; perubahan aplikasi hanya jika kemudian disetujui.  
**Acceptance Criteria:**
- Mencocokkan record katalog pusat dengan record katalog produsen/refill berdasarkan nama, brand, notes, dan atribut yang benar-benar tersedia.
- Setiap kandidat menampilkan sumber, bukti atribut yang cocok/tidak cocok, tingkat keyakinan, dan alasan.
- Kandidat tidak otomatis mengubah, menghapus, atau menggabungkan record katalog pusat.
- Reviewer dapat menerima, menolak, atau menandai perlu pemeriksaan; keputusan dan versi sumber tercatat.
- Kegagalan sumber eksternal, format berubah, duplikasi, dan hasil ambigu ditangani tanpa merusak dataset aktif.
- Tidak mengirim data pelanggan atau transaksi untuk tugas pencocokan katalog.
- AI/provider berbayar atau layanan online tidak diasumsikan tersedia gratis; biaya dan kebijakan penggunaan harus disetujui sebelum eksekusi.

### V2-03 — Aroma Finder dan Rekomendasi Alternatif
**Prasyarat:** V2-01 LULUS; T16 dan T19 LULUS; preferensi pelanggan tersedia dan tervalidasi.  
**Target file:** `domain/aromafinder/**`, recommendation rules/index, customer preference integration, UI, tests.  
**Acceptance Criteria:**
- Pencarian dapat memakai preferensi, notes, keluarga aroma, karakter, dan konteks yang dipilih pengguna.
- Menampilkan alasan kecocokan serta alternatif yang relevan; bukan sekadar skor tanpa penjelasan.
- Hasil tidak mengarang atribut yang tidak ada pada katalog.
- Mesin pencarian dasar berjalan offline menggunakan data lokal.
- Rekomendasi tidak mengubah profil pelanggan atau katalog tanpa tindakan eksplisit OWNER.

### V2-04 — Perfume Blend Assistant Berbantuan AI
**Prasyarat:** T21 LULUS; V2-01 LULUS; aturan formula, batas konsentrasi, dan sumber referensi yang digunakan disetujui.  
**Target file:** perluasan `domain/blendassistant/**`, AI provider adapter bila disetujui, prompt/config versioning, formula provenance, UI, tests.  
**Acceptance Criteria:**
- Pengembangan di luar MVP untuk analisis multi-aroma lebih dari dua komponen, pembandingan formula tingkat lanjut, dan eksplorasi yang lebih luas; analisis AI tepat dua parfum tetap berada di T21 MVP Lanjutan.
- Pengguna dapat mengubah, membandingkan, menyimpan beberapa formula per pelanggan, dan mengakses versi sebelumnya.
- Setiap saran menunjukkan dasar notes/sumber dan membedakan data katalog dari inferensi AI.
- Formula hanya menjadi data tersimpan setelah dikonfirmasi pengguna.
- Kegagalan, timeout, kuota habis, atau layanan offline tidak menghilangkan formula tersimpan; fungsi dasar T21 tetap tersedia.
- Tidak membuat klaim keamanan, kualitas hasil, atau kesesuaian kulit tanpa dasar yang sah.

### V2-05 — Essential Oil Assistant Lanjutan
**Prasyarat:** T22 LULUS; sumber keselamatan yang dapat ditelusuri tersedia; peninjauan ahli dan batas klaim disetujui.  
**Target file:** perluasan `domain/essentialoil/**`, safety reference dataset, rule engine, AI adapter bila disetujui, UI, tests.  
**Acceptance Criteria:**
- Mengelola referensi bahan, konsentrasi, tujuan penggunaan, peringatan, kontraindikasi, dan sumber dengan versi serta tanggal tinjau.
- AI hanya membantu pencarian/ringkasan sumber dan penyusunan draft; aturan keselamatan deterministik tetap menjadi gerbang.
- Informasi yang tidak lengkap atau konflik sumber menghasilkan status perlu ditinjau, bukan rekomendasi aman.
- Tidak membuat diagnosis, klaim terapeutik, atau jaminan aman.
- Fungsi data/formula tersimpan tetap dapat dibaca offline; layanan AI eksternal bukan ketergantungan POS.

### V2-06 — Aroma Passport dan QR Pelanggan
**Prasyarat:** T16 dan T19 LULUS; kebijakan consent, privasi, kepemilikan, dan pemulihan identitas disetujui.  
**Target file:** `domain/aromapassport/**`, token/QR model, customer UI, export/share flow, tests.  
**Acceptance Criteria:**
- QR memakai token acak/opaque, bukan nomor telepon atau data pribadi terbuka.
- Pemindaian hanya membuka data yang diizinkan setelah validasi hak akses.
- Pelanggan dapat melihat atau membagikan riwayat/preferensi sesuai consent.
- Token dapat dicabut/diperbarui; QR lama yang dicabut ditolak.
- Tidak ada data pelanggan yang bocor melalui screenshot/URL/log atau QR statis yang dapat ditebak.
- Alur dasar yang tersedia di perangkat tetap bekerja offline; berbagi lintas perangkat dapat memiliki batasan yang dijelaskan.

### V2-07 — Segmentasi Otomatis dan Analisis Perilaku Pelanggan
**Prasyarat:** T19 LULUS; definisi metrik, periode, consent, dan batas penggunaan data disetujui.  
**Target file:** `domain/customer/analytics/**`, segment scoring/rules, UI OWNER, tests.  
**Acceptance Criteria:**
- Segmentasi dihitung dari transaksi dan preferensi lokal yang sah, dengan aturan yang transparan dan dapat dijelaskan.
- Segmen manual T19 tidak ditimpa; segmen otomatis dibedakan dan dapat diperbarui ulang.
- OWNER dapat melihat alasan masuk/keluar segmen dan rentang data yang dipakai.
- Data pelanggan tidak digunakan untuk keputusan otomatis yang merugikan pelanggan.
- Perhitungan berjalan lokal/offline dan dapat diulang secara deterministik.

### V2-08 — Piutang dan Pembayaran Bertahap
**Prasyarat:** T09, T10, T11, T16, dan T19 LULUS; kebijakan kredit, batas piutang, otorisasi, dan rekonsiliasi kas disetujui.  
**Target file:** `domain/receivable/**`, receivable/payment entities and DAO, ledger, OWNER/KASIR UI sesuai hak akses, reports, tests.  
**Acceptance Criteria:**
- Checkout kredit hanya tersedia jika diaktifkan OWNER dan pelanggan terdaftar dipilih.
- Sistem menyimpan nilai piutang, pembayaran bertahap, saldo tersisa, jatuh tempo bila digunakan, dan histori perubahan.
- Pembayaran piutang dicatat sebagai ledger append-only dan masuk rekonsiliasi kas tanpa menggandakan pendapatan penjualan.
- Refund, pembatalan, kelebihan bayar, dan pembayaran parsial ditangani konsisten.
- Batas kredit, otorisasi, dan tenant isolation ditegakkan di domain.
- Transaksi tunai/lunas MVP tidak berubah perilakunya.

### V2-09 — Integrasi AI Generatif yang Lebih Luas
**Prasyarat:** V2-02 sampai V2-05 dievaluasi; use case spesifik, provider, anggaran, privasi, keamanan, dan manfaat terukur disetujui.  
**Target file:** AI provider abstraction, consent/privacy controls, usage/cost limits, observability tanpa data sensitif, fallback, tests; hanya modul yang disetujui.  
**Acceptance Criteria:**
- Tidak ada integrasi AI generatif umum tanpa use case dan batas yang jelas.
- Provider, model, biaya per penggunaan, kuota, retensi data, dan pemrosesan data dinyatakan secara eksplisit.
- Pengiriman data pelanggan/transaksi default nonaktif dan memerlukan persetujuan serta minimisasi data.
- Timeout, offline, kuota habis, dan provider gagal tidak mengganggu transaksi POS atau merusak data tersimpan.
- Pengguna diberi label bahwa hasil AI adalah saran dan dapat keliru.
- Fitur dapat dinonaktifkan tanpa mengganggu fungsi inti aplikasi.

### T20 — Multi-Device dan Sinkronisasi (Opsional, Paling Akhir)
**Prasyarat:** T23 LULUS; kebutuhan multi-device benar-benar disetujui; backend, API, model identitas perangkat, keamanan, dan kebijakan konflik dirancang serta disetujui terpisah. Tidak menjadi prasyarat task MVP atau V2 lainnya.  
**Target file:** adapter remote/outbox, sync domain/data, backend contract, conflict tests; perubahan database hanya setelah desain disetujui.  
**Acceptance Criteria:**
- Penambahan multi-device tidak mengubah perilaku offline-first satu perangkat yang sudah lulus.
- POS tetap dapat bertransaksi lokal tanpa internet; sinkronisasi hanya berjalan saat koneksi tersedia dan tidak menjadi syarat checkout.
- Tenant isolation, device binding, autentikasi, otorisasi, dan pencabutan perangkat tetap ditegakkan.
- Idempotensi, retry, urutan event, konflik edit, konflik stok/transaksi, audit, dan pemulihan diuji dengan kebijakan eksplisit.
- Kegagalan sinkronisasi tidak menghapus, menggandakan, atau menimpa transaksi lokal.
- Task tidak dimulai hanya karena roadmap mencantumkannya; perlu keputusan implementasi dan desain backend yang disetujui.
## 5. Aturan Penutupan Task

- Status `[LULUS]` hanya jika seluruh acceptance criteria task terpenuhi.
- Audit maksimal 1 kali dan 1 kali cek perbaikan per modul; hanya blocker/critical yang menghambat.
- Setelah LULUS, buat Git commit checkpoint dan catat SHA sebelum task berikutnya.
- Temuan minor dicatat tanpa memperluas scope.
- Task yang bergantung pada keputusan belum final ditahan, bukan ditebak.

## Ketentuan Tambahan Roadmap — Dashboard dan Katalog
- T05/App Shell menghasilkan satu dashboard OWNER/KASIR dengan proyeksi data berdasarkan role. Ringkasan penjualan, performa aroma, transaksi terakhir, peringatan stok, dan shortcut memakai data nyata; data keuangan sensitif hanya OWNER. Modul belum tersedia tidak memiliki shortcut aktif palsu.
- T15 mencakup asset katalog tertanam, aktivasi pilihan per tenant, Harga Belum Diatur, pengaturan harga individual/massal OWNER, validasi transaksi, dan pemisahan sumber pusat/operasional toko.
- T15 memakai UUID permanen sebagai primary key dan PMTX enam digit sebagai kode internal sekunder tersembunyi. Penomoran item lokal memakai sequence pusat, bukan jumlah item unduhan tenant.
- T15 menguji upgrade asset yang menambah, mengubah, dan me-retire item. UUID stabil; harga, stok, transaksi, dan histori tenant tetap.
- Prasyarat T15 tetap mengikuti roadmap. Standar workbook katalog pusat telah final: tepat 11 kolom sesuai PRD, Schema, UI/UX, dan API Contract; implementasi T15 wajib mengikuti pemetaan final tersebut.

## Addendum — Penyesuaian Tugas Katalog Pusat

Addendum ini mengikat tugas katalog dan menggantikan referensi roadmap lama yang menyebut 14 kolom atau alias/nama tampilan.

- Tugas implementasi katalog (termasuk T15) wajib membundel dataset 11 kolom sesuai PRD; `ID Parfum` berisi PMTX + enam digit.
- Pemetaan database: PMTX → `central_catalog_code`; UUID → primary key; `source_identity`/`source_version` → metadata internal sinkronisasi. Tidak ada kolom PMTX tambahan.
- Hapus dari scope implementasi katalog: alias, nama tampilan lokal, tahun rilis, potensi refill, tingkat keyakinan, sumber data, dan status verifikasi.
- Tugas harga harus membangun `Harga Belum Diatur` sebagai filter, pengaturan harga individual/massal OWNER, dan larangan transaksi jika harga NULL/kosong/tidak valid.
- Data harga, stok, supplier/pembelian, status aktif, dan resep harus tetap terpisah dari data sumber pusat. Supplier dikelola pada konteks pembelian/batch.
- Acceptance criteria tugas katalog harus menguji UUID stabil, PMTX bukan PK/FK, isolasi pilihan tenant, tidak ada download/cache tenant, tidak ada overwrite data lokal, dan migrasi asset tanpa duplikasi.

#### Keputusan akses aman T15 — wajib dipenuhi

- Asset katalog pusat dibundel terenkripsi dengan AES-256-GCM; tidak ada kunci dekripsi hardcoded di APK.
- Otorisasi/kunci katalog berasal dari QR Platform Administrator App yang lolos verifikasi Shared License Core dan disimpan dengan perlindungan Android Keystore.
- QR hanya dibutuhkan pada aktivasi awal atau pembaruan otorisasi yang sah; tidak setiap aplikasi dibuka.
- Selama Premium aktif dan bukti entitlement lokal valid, katalog dapat dicari/dibaca offline tanpa internet dan tanpa QR berulang.
- Premium tidak aktif/kedaluwarsa mengunci akses katalog pusat, tetapi tidak menghapus pilihan tenant maupun data operasional.
- Tidak ada file plaintext katalog permanen atau sistem lisensi katalog terpisah.
- Jika Platform Administrator App/public key belum tersedia, implementasi harus memakai seam/test fixture khusus pengujian yang tidak dapat aktif pada build produksi; jangan memasukkan debug key sebagai trust anchor produksi.


#### Addendum T15 — Simulasi Langganan dan Enkripsi selama Pengembangan

- Gunakan simulator T04-D yang sudah ada untuk menguji entitlement Premium dan pembukaan asset katalog terenkripsi pada build DEBUG.
- DEBUG memakai keypair penandatanganan dan content key uji yang terpisah dari produksi; debug asset juga terpisah dari production asset.
- Simulator menampilkan label SIMULASI DEBUG — BUKAN LISENSI PRODUKSI.
- Pengujian DEBUG tetap melewati signature verification, challenge, expiry, anti-replay, binding product/tenant/device, entitlement Premium, dan AES-256-GCM authentication; tidak ada bypass aturan.
- APK RELEASE memuat ciphertext + metadata katalog produksi, tetapi tidak memuat content key. Kunci produksi diberikan melalui QR lisensi resmi bertanda tangan dan disimpan terbungkus Android Keystore.
- Simulator, private signing key, dan content key DEBUG tidak boleh masuk RELEASE. Tanpa trust anchor/QR valid/material kunci yang cocok, katalog tetap fail-closed.
- Selama entitlement Premium DEBUG masih valid, tutup-buka aplikasi dan restart perangkat secara offline tidak meminta QR berulang.
- QR resmi tetap hanya dibutuhkan untuk aktivasi awal atau pembaruan otorisasi; bukan setiap app launch.
- Integrasi Platform Administrator App tetap dependency produksi terpisah dan tidak boleh dinyatakan selesai hanya karena simulator DEBUG lulus.

#### Klarifikasi T15 — Demo Mendapat Akses Katalog Premium

- Entitlement Demo gratis 14 hari memberikan capability Premium penuh, termasuk katalog pusat tertanam, selama Demo aktif.
- T15 wajib menggunakan capability Premium dari entitlement evaluator; jangan mensyaratkan subscription berbayar secara langsung.
- Akses offline tanpa QR berulang berlaku untuk Demo maupun Premium berbayar selama entitlement lokal masing-masing masih valid.
- Setelah Demo berakhir, ikuti kebijakan expiry/grace/recovery yang sudah ditetapkan. Tidak ada jalur enkripsi atau simulator khusus Demo.
- Acceptance tambahan: uji Demo aktif dapat membuka/mencari katalog offline; Demo expired tidak memperoleh capability Premium baru; data pilihan dan operasional tetap dipertahankan.

#### Revisi UI — Navigasi Kategori Menu Lainnya
- Halaman utama **Lainnya** hanya menampilkan 7 kategori pengaturan (`Pengaturan Toko`, `Karyawan & Hak Akses`, `Produk & Racikan`, `Transaksi & Kas`, `Manajemen Stok`, `Laporan`, `Tampilan Aplikasi`) dan tombol `Keluar dari Sesi` terpisah di bagian bawah.
- Setiap kategori membuka halaman detail yang hanya berisi pengaturan milik kategori tersebut beserta tombol Kembali (`TopAppBar` & `BackHandler`) tanpa mengubah callback, dialog, use case, skema Room, maupun aturan otorisasi domain.
- Entri `Pengguna & Hak Akses` tampil tepat satu kali di kategori `Karyawan & Hak Akses`, dengan status aktif untuk `OWNER` dan terkunci (`Khusus Pemilik`) untuk `KASIR`.
- Tema Light, Dark, dan System terpusat di kategori `Tampilan Aplikasi`.
- **Penyederhanaan Navigasi Manajemen Stok:** Tidak ada menu terpisah `Catat Pembelian` maupun pintasan pembelian ganda di Beranda/Katalog. Halaman utama **Manajemen Stok** menampilkan tombol utama **Tambah Stok** yang membuka ulang `PurchaseFormDialog` multi-item yang sudah ada, tab sekunder **Riwayat Pembelian** (beserta detail nota & koreksi), tab **Saldo & Batch** FIFO, dan tab **Riwayat Stok**; setelah pembelian tersimpan, pengguna kembali ke **Manajemen Stok** dengan saldo terbarui. **Katalog** hanya berisi identitas, info aroma, harga jual, dan status produk.

#### Revisi UI — Beranda, Form Tambah Pesanan, Katalog Pusat, dan Penghapusan Layanan Cuci Botol Metanol
- **Beranda:** Menghilangkan daftar, pencarian/filter katalog parfum, dan seluruh bagian `Operasional Katalog & Harga` (ringkasan jumlah katalog, harga belum diatur, resep, dan stok) dari Beranda sambil mempertahankan `Ringkasan Penjualan`, peringatan lisensi, dan `Akses Cepat` (termasuk pintasan navigasi ke `Katalog Parfum` dan `Kelola Harga`).
- **Penghapusan Layanan Cuci Botol Metanol:** Menghapus fitur berbayar `Layanan Cuci Botol Metanol` (`ServicePricing` / `ServicePricingEditorDialog` / pintasan menu di `Transaksi & Layanan` & `Katalog`) tanpa menghapus fitur **Cuci Botol Gratis (T07)**, persediaan metanol (`InventoryCategory.METANOL`), maupun struktur tabel historis `service_pricing` agar data transaksi lama tetap kompatibel.
- **Form Tambah Pesanan (T07):** Mengubah `AddCartItemDialog` menjadi pola *search-first* tanpa menampilkan daftar parfum saat baru dibuka, menambah tombol **Filter** tersendiri dengan kriteria relevan (`Urutkan`, `Jenis Produk`, `Gender`, `Keluarga Aroma`), serta memastikan pencarian mencakup seluruh item toko aktif berharga termasuk parfum lokal tanpa mengubah perhitungan harga maupun checkout.
- **Katalog Pusat (T15):** Menghilangkan baris/chip filter permanen dari layar utama Katalog Pusat dan memindahkan seluruh kriteria filter (`Status Pilihan`, `Gender`, `Waktu Pemakaian`, `Rekomendasi Musim`, `Keluarga Aroma`) ke `ModalBottomSheet` yang dibuka melalui tombol **Filter** berpasangan dengan kolom pencarian.



### Revisi Detail T19 — CRM Lanjutan

**Target tabel:** `customer_fragrance_preference`, `customer_segment`, `customer_segment_member`, `customer_import_batch`, `customer_import_row`, dan `customer_profile` beserta relasi historis yang benar-benar ada. Migrasi Room eksplisit v11→v12.

**Prasyarat:** T16 dan T17 LULUS; skema v11 aktif; seluruh repository customer/loyalty dan audit yang ada telah dipetakan sebelum perubahan.

**Target file:** entity/DAO/migration customer, preference, segment, import; repository/use case/domain validator; OWNER customer/segment/import-export UI; audit integration; unit/integration migration tests. Jangan membuat module Gradle baru.

**Acceptance Criteria tambahan:**
- Preferensi CRUD memakai enam tipe yang ditentukan API Contract; tenant/customer/product FK tervalidasi; mutasi OWNER-only dan audit.
- Segmen manual OWNER-only; nama unik per tenant; satu pelanggan dapat menjadi anggota beberapa segmen; membership add/remove idempoten.
- Impor CSV dan XLSX offline: preview/mapping, validasi per baris, commit parsial, laporan gagal/duplikat, retry hanya row FAILED, file fingerprint dan row state mencegah penggandaan saat retry.
- Import tidak mengimpor/mengubah nomor CST, tidak menimpa profil existing, dan tidak pernah mengaktifkan consent pemasaran secara otomatis. Duplikat WhatsApp dinormalisasi ditolak per baris.
- Ekspor CSV/XLSX hanya OWNER, memerlukan konfirmasi, dan menulis audit ringkas.
- Merge OWNER-only dengan primary/source dan alasan wajib; semua relasi historis yang relevan dipindahkan atomik; snapshot transaksi, ledger append-only, audit lama, dan nomor CST tidak diubah/digunakan ulang; konflik menyebabkan rollback penuh.
- Migrasi v11→v12 mempertahankan semua data T16/T17; tidak ada destructive migration.
- Unit test mencakup tenant isolation, role, idempotensi, file rusak, format/kolom salah, baris valid+invalid campuran, duplicate phone, retry, export permission, merge, rollback, dan snapshot histori.
- Uji perangkat fisik tetap ditunda ke verifikasi akhir.

 
## Addendum Revisi Roadmap AI T21/T22 — 2026-12-26

Addendum ini menggantikan acceptance criteria T21/T22 yang menyatakan tidak ada AI generatif/remote API. Task AI cloud merupakan bagian MVP Lanjutan yang disepakati, tetapi tidak menjadi ketergantungan POS offline.

### Revisi T21 — Perfume Blend Assistant + AI dua bibit parfum
Tambahan target file: AI Gateway client/DTO, UI analisis AI, provider-neutral response mapping, unit/repository/UI tests. Gateway server dikelola sebagai komponen terpisah; jangan menanam provider SDK/secret di Android.
Acceptance Criteria tambahan:
- OWNER memilih tepat dua bibit parfum yang tersedia; request memuat hanya nama/brand/notes yang benar-benar ada.
- AI menganalisis interaksi Top/Middle/Base/Overall notes dan menghasilkan beberapa opsi rasio dua bibit yang totalnya 100%, alasan, prediksi karakter, missing data, dan ketidakpastian.
- AI tidak mengarang notes kosong, tidak mengubah katalog, dan tidak menyimpan formula otomatis.
- Pengguna harus memilih dan mengonfirmasi hasil sebelum disimpan sebagai versi formula T21.
- Offline, Gateway/provider gagal, timeout, quota/rate limit, entitlement denied, dan respons malformed ditangani tanpa crash; formula lama tetap dapat dibuka.
- Tidak ada PII pelanggan/transaksi yang dikirim.

### Revisi T22 — Essential Oil Assistant berbantuan AI
Tambahan target file: AI Gateway client/DTO, AI analysis use case, OWNER UI, schema validation, tests; Gateway server sebagai komponen terpisah.
Acceptance Criteria tambahan:
- OWNER memilih bahan essential oil dan konteks eksperimen; AI hanya memakai bahan/metadata/referensi yang diberikan.
- AI mengusulkan opsi blending dengan rasio integer total 100%, menjelaskan alasan berbasis metadata, dan menyebut missing data/uncertainty.
- AI tidak mengarang identitas bahan/sumber/notes dan tidak memberi dosis/batas aman, klaim aman, kontraindikasi, atau klaim terapi.
- Referensi INCOMPLETE/UNREVIEWED/CONFLICT menghasilkan warning tetap; tidak dapat ditafsirkan sebagai sertifikasi keamanan.
- Hasil AI tidak otomatis tersimpan; konfirmasi OWNER membuat versi formula baru dengan label asal AI.
- Fungsi database/formula tersimpan tetap offline. Analisis AI baru memerlukan internet dan AI Gateway.
- Kegagalan AI tidak memblokir POS atau merusak data lokal.

### Prasyarat bersama AI Gateway
- Sebelum mengaktifkan integrasi end-to-end, Gateway harus tersedia dengan HTTPS, autentikasi tenant/device, entitlement, rate limit, usage cap, server-side provider secret, schema validation, timeout, logging metadata minimum, dan kebijakan privasi.
- Free tier Gemini hanya untuk development/pilot jika sesuai terms; bukan asumsi produksi gratis/tanpa batas.
- Gateway deployment/AI cloud bukan prasyarat operasi POS offline, transaksi, startup, atau login.
- T23 acceptance mencakup verifikasi AI gateway failure isolation, privacy, usage cap, dan fallback offline.

 
### T21/T22-GW — Fondasi AI Gateway (Prasyarat integrasi AI cloud)
**Prasyarat:** Kontrak AI pada T21/T22 disetujui; deployment backend platform tersedia atau secara eksplisit dijadwalkan. Tidak menjadi prasyarat operasi POS offline.
**Target file:** repository/backend platform yang disetujui (bukan repo Android POS untuk secret server); konfigurasi deployment/secret manager; dokumentasi endpoint pada `05-API-CONTRACT.md`; contract/integration/security tests.
**Acceptance Criteria:**
- Gateway menyediakan endpoint analisis T21 dan T22 sesuai kontrak API.
- HTTPS, autentikasi perangkat/tenant, role dan entitlement check, tenant isolation, request schema validation, payload/token limits, rate limit, usage cap, timeout, dan error mapping berjalan.
- Provider Gemini dikonfigurasi server-side; API key hanya berada di secret manager/environment server dan tidak muncul di APK, Git, client config, atau log.
- Response JSON dinormalisasi dan divalidasi; provider/model tidak dapat dipilih bebas oleh client.
- Tidak menyimpan prompt/response lengkap atau PII secara default; usage metadata minimum cukup untuk kontrol kuota/biaya.
- Simulasi provider timeout, quota exhausted, malformed response, invalid tenant, entitlement denied, dan abuse rate limit lulus.
- Gateway tidak dipanggil pada startup, login, transaksi, atau checkout POS; kegagalannya tidak mengganggu fungsi lokal/offline.
- Free tier hanya digunakan sesuai ketentuan provider untuk development/pilot; konfigurasi produksi memiliki usage cap dan keputusan biaya yang disetujui.

## Addendum Keputusan AI Gateway — 2026-12-27

- T21/T22-GW dipindahkan dari dependency MVP ke Backlog V2.
- T23 hanya mensyaratkan fondasi/fungsi lokal T21/T22 dan T21/T22-KB yang tercantum pada acceptance criteria MVP; tidak menunggu backend, deployment, endpoint, atau pengujian provider AI cloud.
- Tambahkan pekerjaan T21/T22-GW sebagai kandidat **V2-10 — AI Gateway dan Integrasi AI Cloud**. Prasyaratnya: T23 LULUS serta persetujuan scope, provider, biaya, privasi, keamanan, dan operasional.
- Target V2-10: repository/backend platform yang disetujui, konfigurasi deployment/secret manager, endpoint AI T21/T22, contract/integration/security tests.
- Acceptance V2-10: HTTPS; autentikasi tenant/device; role dan entitlement; tenant isolation; schema/payload/token validation; rate limit/usage cap; timeout; provider secret server-side; response validation; minimisasi logging/PII; offline/failure isolation; dan tidak ada dampak terhadap POS lokal.
- Tidak boleh membuat repository/backend atau mulai V2-10 sebelum T23 selesai dan keputusan V2 disetujui.

## P2 — Secure Central Catalog Key Provisioning (Release Gate)

**Status:** [TERHALANG IMPLEMENTASI] — katalog tetap wajib berada dalam APK Release sebagai asset terenkripsi.
**Prasyarat:** T15 release hardening dan Admin T11/T15 LULUS; Addendum P2 pada `docs/05-API-CONTRACT.md` diselaraskan dengan Admin App.

**Target file utama:**
- QR request/response model, canonical serializer/parser, response verifier.
- Device signing identity dan per-request ECDH key provider Android Keystore.
- Catalog key envelope unwrap dan integrasi `KeystoreCentralCatalogKeyStore`.
- Release isolation, crypto interoperability, replay, dan device-binding tests.

**Acceptance Criteria:**
- Request v2 memiliki device signing SPKI/fingerprint, request ECDH SPKI, dan proof-of-possession.
- POS menampilkan pairing code yang sama dengan hasil Admin; operator harus mencocokkan sebelum enrollment.
- Private key tidak diekspor; request key sementara dihapus setelah berhasil/expired.
- POS memverifikasi Admin ECDSA signature, identitas, expiry, anti-replay, dan device binding sebelum dekripsi envelope.
- POS membuka AES-256-GCM envelope dengan ECDH P-256 + HKDF-SHA256 dan AAD yang mengikat seluruh identitas serta metadata asset.
- Kunci katalog disimpan hanya melalui Android Keystore; semua buffer secret dibersihkan setelah digunakan.
- Plaintext `catalog_key_b64` ditolak; tidak ada fallback pada Release.
- Test interop dengan Admin lulus untuk valid device, wrong device, tampering, replay, mismatch, dan retry.
- Secret produksi belum dipasang sebelum interop test kedua repo lulus.

## P2-A — Sinkronisasi Kunci Katalog untuk Build POS dan Administrator

**Prasyarat:** Admin P2 issuer envelope dan POS P2 unwrap/device binding telah LULUS.
**Target file:** workflow Administrator Release; provider kunci tertanam; workflow POS catalog generation; script pipeline; workflow assertions dan tests.
**Acceptance Criteria:**
- Workflow Administrator memakai secret `ADMIN_CATALOG_PRODUCTION_KEY_B64`; workflow POS memakai `CENTRAL_CATALOG_PRODUCTION_KEY_B64`.
- Kedua secrets berisi byte AES-256 yang sama (32 byte); fingerprint diverifikasi terhadap metadata katalog.
- Kunci ditanam hanya ke APK Administrator; APK POS hanya memuat asset katalog terenkripsi.
- Tidak ada provisioning artifact atau public key provisioning Admin.
- Missing/invalid secret, key length salah, fingerprint mismatch, atau metadata asset mismatch membuat kedua build gagal tertutup.
- Tidak ada plaintext key di Git, log, artifact perantara, database, backup, atau APK POS.
- Risiko ekstraksi kunci dari APK Administrator diterima dan didokumentasikan; tidak boleh diklaim mustahil diekstrak.


## P2-C — Integrasi Satu QR Aktivasi dan Kunci Katalog

**Prasyarat:** P2-A build key synchronization LULUS; P2-B device-bound crypto contract tersedia pada Admin dan POS; APK Administrator Release terbaru terpasang. Jangan membuat ulang secret atau provisioning artifact.

**Target file:** Source set QR request generator/serializer, device signing/ECDH keystore provider, pairing-code calculator, response codec/verifier/decryptor, activation/license use case/repository, catalog key provider, dependency injection, dan unit/instrumentation tests yang sudah ada. Identifikasi path aktual sebelum mengedit; gunakan implementasi existing dan hindari codec/provider duplikat.

**Target:** Menyatukan aktivasi tenant/perangkat dan penerimaan catalog key envelope dalam satu request-response QR.

**Acceptance Criteria:**
- Satu QR request v2 dibuat dengan proof-of-possession, ECDH public key per request, dan pairing code yang dapat dihitung Admin secara identik.
- POS menampilkan pairing code yang harus cocok dengan hasil Admin.
- Satu QR response diverifikasi. Jika entitlement CENTRAL_CATALOG aktif, response v2 membawa envelope; jika tidak, response v1 tanpa envelope tetap dapat mengaktifkan akun/perangkat.
- Key hanya tersimpan melalui protected key provider; tidak ada plaintext di persistent storage/log/backup.
- Tidak ada alur provisioning katalog, QR tambahan, import file, atau plaintext key.
- Response v1 hanya diterima untuk request v2 bila tidak ada entitlement CENTRAL_CATALOG; jika entitlement aktif, response v1 ditolak.
- Mismatch, tampering, replay, expiry, signature invalid, dan wrong-device ditolak fail-closed.
- Unwrap dan simpan key dilakukan sebelum commit aktivasi; jika commit gagal, key dikompensasi/dibersihkan dan ECDH private key dipertahankan untuk retry. Setelah commit sukses, ECDH private key dihapus. Retry response yang sama tidak menggandakan durasi/sequence.
- Debug simulator tidak dapat menggantikan verifikasi signature Admin pada Release.
- Unit/interoperability tests lulus; uji dua perangkat fisik dilakukan pada verifikasi akhir.
