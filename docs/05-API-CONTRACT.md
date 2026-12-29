# 05 — API & APPLICATION CONTRACT
# POS-PARFUM-REFILL

**Status:** Fase 3 selesai — kontrak aplikasi internal untuk MVP offline-first. **Consistency Gate: GATE PASSED.**  
**Acuan utama:** `docs/01-PRD.md`, `docs/02-ARCHITECTURE.md`, `docs/03-DATABASE-SCHEMA.md`.  
**Catatan:** MVP tidak menggunakan HTTP backend. Istilah API pada dokumen ini berarti kontrak antar Presentation, Domain, dan Data layer serta kontrak pertukaran QR dengan Platform Administrator App.

## 1. Prinsip Kontrak

1. UI/Compose hanya mengirim intent ke ViewModel; tidak mengakses DAO/database langsung.
2. ViewModel memanggil use case; use case menegakkan validasi bisnis, entitlement, role, dan otorisasi.
3. Repository menjadi batas akses data; DAO/Room hanya berada di Data layer.
4. Operasi lokal menggunakan database Room terenkripsi dan transaksi atomik sesuai kebutuhan.
5. Semua nominal uang berupa integer Rupiah; seluruh volume tersimpan dan dipertukarkan sebagai integer ml; unit barang berupa integer PCS.
6. Waktu kontrak memakai epoch milliseconds UTC, kecuali tampilan yang menggunakan waktu lokal.
7. Semua operasi mutasi yang dapat diulang harus memiliki idempotency key atau identitas operasi yang stabil.
8. Hasil operasi tidak boleh mengandung secret, PIN plaintext, private key, credential, atau token sensitif.
9. Kontrak remote HTTP tidak diimplementasikan pada MVP. Jika backend ditambahkan kelak, kontrak domain ini menjadi dasar adapter remote dan harus ditinjau ulang.
10. Penamaan entity/kolom wajib mengikuti `03-DATABASE-SCHEMA.md`; jangan membuat nama tabel/kolom alternatif di layer lain.

## 1.1 Pemetaan Entity ke Tabel Database

Nama berikut harus identik dengan `03-DATABASE-SCHEMA.md`; nama use case/DTO boleh berbeda tetapi wajib dipetakan secara eksplisit ke tabel yang tepat.

| Domain/operasi | Tabel |
|---|---|
| Tenant, toko, pengguna, perangkat, lisensi | `tenant`, `store_profile`, `app_user`, `user_credential`, `user_permission`, `device_binding`, `license_state`, `used_license_challenge`, `app_metadata` |
| Katalog dan harga | `product_catalog`, `local_fragrance_profile`, `central_catalog_item`, `inventory_item`, `item_pricing`, `methanol_wash_config` |
| Resep racikan | `refill_recipe`, `recipe_component` |
| Pembelian dan inventori | `supplier`, `purchase`, `purchase_line`, `purchase_correction`, `purchase_correction_line`, `inventory_batch`, `inventory_ledger`, `stock_batch_allocation`, `stock_adjustment`, `stock_opname`, `stock_opname_line`, `non_sale_stock_out` |
| Keranjang dan transaksi | `cart`, `cart_line`, `checkout_attempt`, `sale_transaction`, `sale_line`, `sale_line_component`, `sale_line_service`, `payment` |
| Diskon dan promosi | `discount_policy`, `discount_application`, `promotion_rule`, `promotion_application` |
| Kas dan refund | `cash_session`, `cash_movement`, `refund`, `refund_line`, `refund_payment` |
| Pelanggan dan loyalitas | `customer_profile`, `customer_fragrance_preference`, `customer_segment`, `customer_segment_member`, `loyalty_point_ledger`, `loyalty_visit`, `loyalty_reward_ledger` |
| Perfume Blend Assistant | `perfume_blend_formula`, `perfume_blend_formula_version`, `perfume_blend_formula_component` |
| Audit | `audit_log` |

## 1.2 Identitas Aplikasi Android dan Product ID

Identitas resmi POS Android:
- `applicationId`: `com.sumberbarokah.parfummatrix`
- `namespace` dan root Kotlin package: `com.sumberbarokah.posparfumrefill`

Identitas paket Android bukan pengganti `product_id`. Kontrak QR/license tetap menggunakan product_id permanen yang terdaftar pada Product Registry. Jangan mengubah product_id, tenant_id, device binding, payload QR, trusted key registry, atau aturan signature hanya karena applicationId/namespace berubah. Jika implementasi aktual ternyata mengikat salah satu nilai tersebut ke package ID, hentikan dan laporkan bukti serta dampaknya sebelum mengubah kontrak.

## 2. Pola Hasil Operasi

Gunakan satu pola hasil domain yang konsisten:

- `Success<T>(data, operationId?)`
- `Failure(code, safeMessage, fieldErrors?, retryable, correlationId?)`

Aturan:
- `code` adalah enum stabil untuk logika UI dan pengujian.
- `safeMessage` adalah pesan yang aman ditampilkan kepada pengguna.
- `fieldErrors` memetakan nama field ke kode validasi, bukan pesan teknis mentah.
- `retryable` hanya true jika retry aman dan tidak menggandakan efek.
- `correlationId` digunakan untuk menelusuri operasi tanpa menyimpan data rahasia.
- Jangan mengubah error database mentah menjadi pesan pengguna atau mengabaikan penyebab kegagalan.

## 3. Konteks Otorisasi

Setiap use case menerima konteks sesi aktif dari lapisan domain:
- `tenantId`
- `userId`
- `role` (OWNER/CASHIER)
- `deviceId`
- status lisensi/entitlement yang telah diverifikasi lokal
- daftar permission efektif

Aturan:
- Tenant aktif harus cocok dengan tenant record yang diakses.
- Role dan permission diperiksa di domain untuk setiap operasi sensitif.
- OWNER-only tetap OWNER-only; permission override tidak boleh memberikan hak tersebut ke CASHIER.
- Operasi ditolak jika sesi tidak valid, tenant tidak cocok, atau lisensi tidak mengizinkan tindakan.
- Jangan menerima tenantId/role dari nilai UI yang dapat dimanipulasi; ambil dari sesi terautentikasi.

## 4. Kontrak Master dan Katalog

### 4.1 Katalog lokal

**Use cases:** `SearchCatalog`, `GetCatalogItemDetail`, `CreateLocalCatalogItem`, `UpdateLocalCatalogItem`, `SetCatalogItemActive`, `ManageProductAliases`.

Input pencarian:
- `query` (string; boleh kosong untuk daftar awal terbatas)
- filter opsional yang benar-benar tersedia pada data lokal
- `pageSize` dan `continuationKey` bila paging digunakan

Output:
- daftar item dengan `product_catalog.id`, `product_type`, `product_name`, `is_active`, informasi harga dari `item_pricing.sell_price` sesuai role.
- Detail aroma dapat menyertakan `product_catalog.brand`, `fragrance_family` dari `central_catalog_item`, `top_notes`, `middle_notes`, `base_notes`, `overall_notes`, `season_recommendation`, dan `time_of_day_recommendation` bila tersedia.
- Jangan mengirim seluruh katalog ke UI sekaligus.

Aturan:
- Pencarian berdasarkan Brand/Nama Parfum/metadata aroma harus mengembalikan UUID parfum yang sama untuk seluruh kata kunci yang cocok.
- KASIR hanya melihat item aktif dan harga jual; tidak menerima harga modal.
- OWNER dapat mengelola katalog lokal dan data operasional toko.
- Katalog pusat tertanam read-only. Data sumber tidak dapat diedit; OWNER Premium hanya mengubah relasi pilihan tenant.
- Entri lokal dibuat melalui use case terpisah, bukan dengan mengubah hasil pencarian katalog pusat.

### 4.2 Harga dan resep

**Use cases:** `GetSellingPrice`, `CreateOrUpdateItemPricing`, `CreateRecipe`, `UpdateRecipe`, `GetActiveRecipes`.

Kontrak resep:
- Persentase input integer 0–100; total seluruh komponen resep tepat 100%. Tidak memakai basis points.
- Bahan dan persentase hanya dapat dikelola OWNER.
- KASIR hanya memilih resep aktif.
- Setiap perubahan resep menghasilkan versi/snapshot yang tidak mengubah transaksi historis.
- Semua volume hasil resep yang dipersistenkan adalah integer ml.
- Largest remainder digunakan agar jumlah seluruh komponen sama persis dengan volume aktual campuran; tie-break memakai urutan komponen resep OWNER.

Kontrak harga:
- Harga jual bibit per ml merupakan harga toko.
- Komponen alkohol, DPG, dan fixative masing-masing mengikuti harga jual per ml OWNER; nilai 0 berarti gratis dan nilai di atas 0 ditagihkan berdasarkan volume aktual. Harga modal tetap terpisah dan seluruh pemakaian mengurangi stok serta masuk HPP.
- Harga modal tidak pernah dipakai sebagai harga jual otomatis.
- BOTTLE, PERFUME_BAG, dan ACCESSORY menggunakan harga per unit PCS.
- Cuci botol metanol selalu gratis bagi pelanggan; tidak ada harga layanan atau komponen tagihan. OWNER mengatur status aktif dan takaran tetap ml/botol melalui `methanol_wash_config`.
- Uang integer Rupiah; nilai negatif ditolak.

### 4.3 Diskon dasar dan snapshot
**Use cases:** `CreateDiscountPolicy`, `UpdateDiscountPolicy`, `DeactivateDiscountPolicy`, `CalculateApplicableDiscount`.

- OWNER-only untuk membuat/mengubah/menonaktifkan `discount_policy`; OWNER menentukan item/parfum sasaran pada `conditions_json`.
- Sediakan operasi untuk mengambil policy eligible pada keranjang. KASIR boleh mengirim `discount_policy_id` pilihan, tetapi tidak boleh mengirim nominal/persentase potongan. Domain wajib memvalidasi ulang policy aktif, periode, syarat, dan kecocokan item sasaran saat checkout.
- Maksimal satu policy diskon dasar per transaksi. Diskon hanya dihitung atas subtotal item yang termasuk sasaran policy terpilih; transaksi boleh dilanjutkan tanpa diskon.
- Saat checkout berhasil, simpan `discount_application` dengan `policy_name_snapshot`, `discount_type_snapshot`, `value_snapshot`, `conditions_snapshot`, dan `actual_discount`; snapshot juga harus cukup untuk mempertahankan cakupan item yang dikenai diskon.
- Alokasikan diskon ke `sale_line.discount_allocated` hanya pada baris yang memenuhi sasaran, memakai Largest Remainder; jumlah alokasi harus sama dengan diskon aktual.

### 4.5 Pengguna Toko dan Pengelolaan Kasir (MVP Utama)
**Use cases:** `ListCashierAccounts`, `CreateCashierAccount`, `UpdateCashierDisplayName`, `SetCashierAccountActive`, `ResetCashierPin`, `GetCashierPermissions`, `UpdateCashierPermissions`.

Pemetaan tabel dan kolom:
- Identitas/status akun → `app_user.id`, `app_user.tenant_id`, `app_user.display_name`, `app_user.role`, `app_user.is_active`.
- Kredensial PIN → `user_credential.user_id`, `user_credential.pin_hash`, `user_credential.salt`, `user_credential.kdf_name`, `user_credential.kdf_parameters`, `user_credential.failed_attempts`, `user_credential.locked_until`.
- Permission override individual → `user_permission.user_id`, `user_permission.permission_code`, `user_permission.is_allowed`, `user_permission.updated_by`.
- Aktor dan jejak perubahan → `audit_log.actor_user_id`, `audit_log.action`, `audit_log.occurred_at`, dan referensi target sesuai definisi schema.

Kontrak:
- Semua use case pengelolaan akun hanya dapat dijalankan oleh sesi OWNER aktif pada tenant yang sama dan harus memeriksa permission `MANAGE_USERS`.
- Pembuatan hanya menghasilkan role CASHIER; role tidak boleh diterima bebas dari UI.
- Pembuatan akun memerlukan nama tampilan dan PIN baru minimal 6 digit. Hash/KDF + salt dibuat melalui komponen keamanan yang ditetapkan; PIN plaintext tidak disimpan, dikembalikan, atau dicatat.
- Perubahan nama hanya mengubah `app_user.display_name`; ID akun dan histori tetap.
- Aktivasi/nonaktif hanya mengubah `app_user.is_active`. Akun nonaktif ditolak saat login dan operasi berikutnya; histori tidak dihapus.
- Reset PIN mengganti credential akun melalui autentikasi OWNER; PIN lama tidak dapat dibaca kembali.
- Permission override hanya berlaku untuk permission yang diizinkan bagi CASHIER. OWNER-only permission tidak dapat diberikan melalui override. Permission yang tidak diberikan tetap ditolak (default-deny).
- Akun OWNER tidak dapat dikelola melalui use case ini. Minimal satu OWNER aktif harus selalu ada.
- Akun dengan histori tidak boleh dihapus permanen; tidak ada use case delete account pada MVP.
- Setiap mutasi menulis audit log atomik dengan aktor, waktu, target user, tindakan, dan perubahan nonrahasia. Jangan masukkan PIN/hash/salt ke audit.
- Operasi berjalan lokal/offline; tidak memerlukan HTTP API atau server.

Error tambahan:
- `USER_NOT_FOUND`: akun target tidak ditemukan pada tenant aktif.
- `USER_INACTIVE`: akun nonaktif tidak dapat login/beroperasi.
- `OWNER_ACCOUNT_PROTECTED`: target merupakan akun OWNER.
- `LAST_OWNER_PROTECTED`: operasi akan menghilangkan OWNER aktif terakhir.
- `INVALID_PIN`: PIN tidak memenuhi kebijakan.
- `OWNER_AUTH_REQUIRED`: autentikasi OWNER untuk aksi sensitif tidak valid.

### 4.6 Pelanggan dan Member (MVP Lanjutan — T16)
**Use cases (T16):** `CreateCustomer`, `UpdateCustomer`, `SearchCustomer`, `SetCustomerActive` (aktivasi/nonaktif), `LinkAnonymousTransaction`, `ListUnlinkedTransactions`. (`MergeCustomers`, preferensi aroma, segmen, dan impor/ekspor berada pada **T19**.)

- Nomor member dibuat generator lokal atomik berbasis urutan persisten per tenant (`app_metadata`) dengan prefix tetap **`CST`** (bukan `COUNT(*)`); tidak ada konfigurasi prefix/nomor awal/jumlah digit. Nomor terbit immutable dan tidak pernah digunakan ulang.
- Nama pelanggan wajib; WhatsApp dan alamat opsional. Nomor WhatsApp dinormalisasi sebelum pemeriksaan keunikan; duplikasi nomor WhatsApp dalam tenant yang sama ditolak dengan `DUPLICATE_CUSTOMER_PHONE` tanpa override OWNER.
- Kontak transaksi (`sale_transaction.customer_contact_snapshot`) berbeda dari kontak profil dan consent pemasaran.
- `whatsapp_marketing_consent` default `false`; mengisi nomor telepon tidak mengaktifkan consent.
- Tambah, ubah, aktivasi/nonaktif profil, dan pengaitan transaksi Pelanggan Umum hanya OWNER (`MANAGE_CUSTOMERS` / `LINK_ANONYMOUS_TRANSACTION`), wajib tercatat di `audit_log`. Pengaitan hanya memperbarui `sale_transaction.customer_id` tanpa mengubah detail transaksi maupun snapshot historis.
- Transaksi baru pelanggan terdaftar wajib mengisi `customer_id`, `customer_member_number_snapshot`, dan `customer_name_snapshot` dari data authoritative database.
- Preferensi/segmen pelanggan disimpan pada tabel relasi terpisah di T19.

Error tambahan T16:
- `DUPLICATE_CUSTOMER_PHONE`: nomor WhatsApp (setelah normalisasi) sudah digunakan profil pelanggan lain pada tenant aktif.
- `CUSTOMER_NOT_FOUND`: profil pelanggan tidak ditemukan pada tenant aktif.
- `CUSTOMER_INACTIVE`: profil pelanggan nonaktif tidak dapat dipakai untuk transaksi baru.
- `TRANSACTION_ALREADY_LINKED`: transaksi sudah terhubung ke profil pelanggan lain.

### 4.7 Promosi dan Loyalitas (MVP Lanjutan — T17)
**Use cases:** `CreatePromotionRule`, `UpdatePromotionRule`, `EvaluatePromotion`, `ApplyPromotion`, `EarnLoyaltyPoints`, `EarnBisiVisitReward`, `RedeemReward`, `ReconcileLoyaltyAfterRefund`, `ReverseLoyaltyForRefund`.

- Promosi per tenant; OWNER mengatur periode, target, syarat, kuota, benefit, prioritas, dan kombinasi.
- Default tidak menumpuk; sistem memilih satu manfaat terbesar kecuali OWNER secara eksplisit mengatur kombinasi/prioritas.
- KASIR tidak memilih/mengubah promosi secara manual; evaluasi dan penerapan promosi dilakukan domain saat checkout.
- Snapshot rule, kondisi, benefit, dan manfaat aktual tersimpan pada `promotion_application`; perubahan rule tidak mengubah snapshot transaksi lama.
- Poin dihitung dari nilai bersih setelah diskon. Ledger poin append-only dan idempotent.
- BISI menggunakan `loyalty_visit` (UNIQUE tenant + transaction) dan `loyalty_reward_ledger` (UNIQUE tenant + idempotency_key). Setiap 10 kunjungan refill qualifying aktif menghasilkan satu reward BISI_FREE_REFILL; saldo reward dihitung dari SUM(quantity_delta).
- Refund penuh mereversal kunjungan; refund parsial tidak otomatis mereversal kunjungan. Reconcile reward dilakukan atomik dan append-only, termasuk saldo negatif jika reward yang sudah ditukar harus dikoreksi.
- Error stabil: `LOYALTY_REWARD_NOT_AVAILABLE`, `LOYALTY_REWARD_ALREADY_REDEEMED`, `LOYALTY_BISI_VOLUME_LIMIT_NOT_CONFIGURED`, `LOYALTY_BISI_VOLUME_LIMIT_EXCEEDED`, `LOYALTY_OPERATION_DUPLICATE`, `PROMOTION_NOT_ELIGIBLE`, `PROMOTION_QUOTA_EXHAUSTED`, `OWNER_PERMISSION_REQUIRED`.
- BISI berlaku per member/tenant: satu transaksi settled dengan minimal satu item REFILL qualifying memberi satu `loyalty_visit`; satu transaksi dengan banyak item/botol tetap satu kunjungan. Pelanggan Umum dan transaksi tanpa refill tidak dihitung.
- Setiap 10 kunjungan ACTIVE (atau ambang `bisi_required_visits` yang dikonfigurasi OWNER) menghasilkan satu hak reward BISI. Reward dicatat di `loyalty_reward_ledger` dengan `program_code=BISI` dan `reward_type=EARN`; penukaran memakai `reward_type=REDEEM`, reversal refund memakai `REFUND_REVERSAL`; saldo berasal dari SUM(reward_delta), bukan saldo mutable.
- Penukaran reward mengurangi satu unit secara atomik dan memakai idempotency key stabil. OWNER wajib mengatur `loyalty_config.bisi_max_free_refill_ml` sebagai bilangan bulat positif; NULL/tidak valid menolak penukaran. Volume gratis per penukaran tidak boleh melebihi batas tenant. Simpan snapshot batas dan volume pada transaksi. Volume di atas batas dipisah sebagai refill berbayar sesuai harga toko. Perubahan konfigurasi hanya berlaku untuk penukaran berikutnya. Reward tidak dapat diuangkan.
- Refund penuh mengubah `loyalty_visit.visit_status` menjadi REVERSED; refund parsial tidak otomatis membalik kunjungan. Reconcile menghitung ulang hak reward; bila hak tidak lagi memenuhi syarat, append `REFUND_REVERSAL`. Histori reward yang sudah diperoleh/ditukar tidak dihapus.
- Checkout, pencatatan kunjungan, perolehan poin/reward, penukaran reward, refund, dan reversal yang terkait harus atomik pada batas transaksi lokal yang sesuai. Kegagalan harus rollback seluruh mutasi terkait.
- Tenant/customer/transaction ownership diverifikasi di domain dan database; semua idempotency key unik per tenant.

## 5. Kontrak Keranjang dan Checkout

### 5.1 Cart

**Use cases:** `CreateCart`, `AddCartLine`, `UpdateCartLine`, `RemoveCartLine`, `GetCart`.

Input cart line minimal:
- `productId` → `cart_line.product_id`
- `inventoryItemId` bila item mengurangi stok langsung → `cart_line.inventory_item_id`
- `quantity` integer → `cart_line.quantity`; `unitType` → `cart_line.unit_type`
- `actualFillMl` dan `containerCapacityMl` untuk REFILL → `cart_line.actual_fill_ml` dan `cart_line.container_capacity_ml`
- `recipeId` untuk REFILL → `cart_line.recipe_id`
- `methanolWashEnabled` per baris botol/refill (opsional; default false) → `cart_line.methanol_wash_enabled`; hanya dapat true jika `methanol_wash_config.enabled=1`; dipindahkan ke `sale_line_service` saat checkout.
- Takaran metanol diambil dari `methanol_wash_config.ml_per_bottle`, bukan dipercaya dari nilai UI. Tidak ada harga layanan cuci botol.
- Harga jual item dihitung dari `item_pricing`, bukan dipercaya dari nilai UI.

Aturan:
- Cart hanya berisi item yang valid dan aktif.
- Harga satuan disnapshot ketika item dimasukkan; perubahan harga master tidak mengubah item yang sudah berada di cart.
- Item refill menyimpan snapshot resep/komposisi saat checkout sesuai schema.
- Cart dapat diedit/dihapus sebelum checkout; tidak ada stock deduction/reservation selama masih cart.
- Kapasitas wadah dan volume aktual wajib integer ml, volume > 0, dan volume aktual <= kapasitas.
- PURE_SEED tidak memakai resep refill.
- Lima product type yang diizinkan hanya REFILL, PURE_SEED, BOTTLE, PERFUME_BAG, ACCESSORY.

### 5.2 Checkout

**Use case:** `CheckoutCart`.

Input:
- `cartId`
- `checkoutAttemptId` UUID stabil sebagai identitas attempt/idempotency key
- `payloadHash`
- daftar pembayaran: `method` (CASH/TRANSFER/QRIS), `amountIdr`, `referenceNote?`

Precondition:
- Sesi pengguna, tenant, perangkat, lisensi, entitlement, dan role valid.
- Cart berstatus dapat checkout dan berisi minimal satu item.
- Semua item memiliki snapshot harga dan data wajib.
- Volume dan komposisi valid.
- Stok mencukupi untuk seluruh item/bahan, termasuk metanol jika layanan cuci botol dipilih.
- Domain menghitung kebutuhan maksimal setiap bahan dari snapshot resep × volume aktual campuran. Checkout hanya dapat dilanjutkan jika stok aktual seluruh bahan mencukupi; kapasitas wadah tetap menjadi batas maksimum volume aktual.
- Domain menentukan policy eligible dan menghitung nominal diskon. KASIR hanya boleh mengirim ID satu policy eligible yang dipilih; nominal diskon tidak pernah dipercaya dari input KASIR.
- Jumlah semua metode pembayaran tepat sama dengan grand total dan seluruh tagihan lunas.

Atomic transaction:
1. Validasi ulang status sesi, entitlement, cart, dan payload.
2. Buat/ambil `checkout_attempt` berdasarkan ID stabil.
3. Jika ID sama dengan payload hash berbeda, tolak.
4. Validasi stok terbaru dan alokasi batch FIFO.
5. Hitung ulang subtotal, diskon, grand total, dan biaya dari sumber domain yang sah.
6. Simpan `sale_transaction`, `sale_line`, dan `sale_line_component` sebagai snapshot.
7. Jika cuci botol dipilih, simpan `sale_line_service` dengan snapshot takaran ml/botol, jumlah botol, total metanol, dan HPP metanol; tidak ada harga layanan atau tagihan tambahan.
8. Simpan seluruh `payment`.
9. Simpan `inventory_ledger` dan `stock_batch_allocation` FIFO untuk seluruh bahan resep, bahan jual, barang, dan metanol layanan cuci botol.
10. Simpan `audit_log` yang diwajibkan dan tandai attempt SUCCEEDED.
11. Commit satu transaksi Room; kegagalan di langkah mana pun menyebabkan rollback keseluruhan.

Output sukses:
- `transactionId`
- `transactionNumber`
- `grandTotalIdr`
- `settledAt`
- `paymentSummary`
- status checkout SUCCEEDED

Retry:
- Retry untuk checkoutAttemptId dan payloadHash yang sama harus mengembalikan hasil transaksi yang sudah sukses, bukan membuat transaksi baru.
- checkoutAttemptId sama dengan payloadHash berbeda ditolak.
- Status PROCESSING/NEEDS_VERIFICATION tidak boleh dianggap gagal tanpa memastikan hasil transaksi database.
- Jika hasil commit tidak diketahui setelah force close, baca checkout_attempt sebelum menawarkan retry baru.

## 6. Kontrak Pembayaran, Pembatalan, dan Refund

### Pembayaran
- Metode: CASH, TRANSFER, QRIS.
- Pembayaran campuran diperbolehkan.
- Total seluruh payment harus sama dengan `sale_transaction.grand_total` (Rupiah integer).
- Transfer/QRIS dicatat manual; tidak ada verifikasi bank/gateway.
- Payment hanya dipersistenkan sebagai bagian checkout atomik yang settled.

### Pembatalan
- CASHIER dapat membatalkan cart/draft dan transaksi yang belum berhasil checkout/settled tanpa PIN atau persetujuan OWNER; alasan, aktor, waktu, dan referensi wajib dicatat, serta OWNER menerima pemberitahuan lokal/tertunda.
- Jika checkout PROCESSING/NEEDS_VERIFICATION, pembatalan ditahan sampai status direkonsiliasi memakai idempotency key yang sama.
- Transaksi settled tidak dapat dihapus atau dibatalkan langsung; koreksi dana hanya melalui refund OWNER.
- Checkout PROCESSING/NEEDS_VERIFICATION harus direkonsiliasi sebelum tindakan lanjutan.
- Tidak boleh menghapus transaksi, payment, ledger, atau audit finansial.

### Struk dan keluaran transaksi
**Use cases:** `GetReceipt`, `ShareReceipt`, `PrintReceipt`, `ExportReceiptPdf`.

- Struk dibangun dari snapshot `sale_transaction`, `sale_line`, `sale_line_component`, `sale_line_service`, dan `payment`; jangan membaca ulang nama/harga terbaru dari master untuk mengubah struk historis.
- Identitas toko memakai `store_name_snapshot`, `store_address_snapshot`, `store_phone_snapshot`; identitas kasir memakai `cashier_name_snapshot`. Jika pelanggan terdaftar, tampilkan `customer_member_number_snapshot` dan `customer_name_snapshot`. Nomor kontak transaksi opsional memakai `customer_contact_snapshot` untuk tujuan berbagi struk; nomor ini tidak otomatis berarti consent pemasaran.
- Detail refill menampilkan aroma, resep, volume campuran, komposisi ml aktual, komponen yang ditagihkan, dan keterangan “Cuci botol gratis” bila dipilih. Volume metanol dan HPP tidak ditampilkan kepada pelanggan.
- Struk dapat dibagikan melalui WhatsApp/share sheet, dicetak via Bluetooth, dan diekspor sebagai PDF sesuai kemampuan perangkat.
- Cetak/ekspor ulang memakai transaksi yang sama dan diberi penanda SALINAN. Kegagalan printer tidak membatalkan transaksi settled.

### Refund
**Use case:** `CreateRefund`.

Input:
- `transactionId`
- `amountIdr`
- metode refund CASH/TRANSFER/QRIS
- `reason` wajib
- daftar baris dan kuantitas yang direfund bila berlaku
- `idempotencyKey`

Aturan:
- OWNER-only.
- Refund kumulatif tidak boleh melebihi pembayaran transaksi asal.
- Refund tidak menghapus atau menimpa transaksi/payment asal.
- Stok hanya kembali jika barang diterima secara fisik dan dinyatakan layak; bahan refill terpakai tidak otomatis kembali.
- Setiap refund menyimpan audit dan referensi transaksi asal.

## 7. Kontrak Pembelian dan Persediaan

**Use cases:** `RecordPurchase`, `GetPurchaseDetail`, `CorrectPurchase`, `GetPurchaseCorrectionHistory`, `GetInventoryBalance`, `GetInventoryLedger`, `CreateStockAdjustment`, `CreateStockOpname`, `ApproveStockOpname`, `RecordNonSaleStockOut`.

- Pembelian dan perubahan stok masuk hanya OWNER.
- OWNER menyimpan satu nota pembelian multi-baris secara langsung; penyimpanan membuat `purchase`, `purchase_line`, `inventory_batch`, dan `inventory_ledger` dalam satu transaksi atomik. Tidak ada antrean persetujuan penerimaan stok.
- Nota yang sudah tersimpan tidak diedit/ditimpa; koreksi dilakukan melalui `CorrectPurchase` dan record koreksi append-only dengan alasan/audit. Ledger reversal/adjustment terpisah hanya digunakan untuk rekonsiliasi stok atau kesalahan identitas item, bukan untuk menggantikan koreksi harga/kuantitas yang didukung.
- `CorrectPurchase` hanya OWNER, wajib alasan, autentikasi OWNER, referensi nota/baris/batch asal, serta nilai sebelum/sesudah. Koreksi membuat `purchase_correction` dan `purchase_correction_line`; tidak mengubah atau menghapus `purchase`, `purchase_line`, histori ledger, alokasi FIFO, transaksi, atau payment asal.
- Field koreksi yang didukung: kuantitas penerimaan dan harga beli total pada tingkat purchase line; snapshot pemasok dan catatan pada tingkat header nota (`old_supplier_snapshot/new_supplier_snapshot`, `old_notes/new_notes` di `purchase_correction`). Identitas item inventori pada baris pembelian tidak dapat diganti. `purchase_correction_line.field_code` hanya QUANTITY/PURCHASE_PRICE_TOTAL.
- Kuantitas terkoreksi tidak boleh lebih kecil daripada kuantitas yang telah terpakai. Jika syarat ini gagal, koreksi ditolak tanpa mutasi stok/biaya; OWNER harus memakai proses rekonsiliasi/penyesuaian stok terpisah.
- Dampak kuantitas terhadap stok tersisa diposting sebagai ledger append-only dengan `movement_type=PURCHASE_CORRECTION` dan `reference_type/reference_id` menuju koreksi; ledger tersebut direferensikan oleh `purchase_correction_line.ledger_id`. Dampak nilai terhadap stok tersisa dicatat pada `remaining_inventory_value_delta`; dampak HPP dari kuantitas yang telah terpakai dicatat pada `consumed_cogs_delta`. `acquisition_cost_total` dan `unit_cost_scaled` awal tetap immutable; `remaining_acquisition_cost_total` wajib disesuaikan atomik sebesar `remaining_inventory_value_delta`. Semua delta biaya koreksi, nilai modal tersisa, dan biaya alokasi adalah Rupiah integer. `unit_cost_scaled` hanya mikro-Rupiah per satuan dasar dengan `COST_SCALE=1_000_000`, tidak boleh dijumlahkan/dikurangkan langsung dengan total Rupiah. Alokasi parsial memakai `floor(remaining_acquisition_cost_total × quantity_to_allocate / remaining_quantity_before)`; alokasi terakhir mengambil seluruh sisa nilai modal. Laporan nilai persediaan dan HPP memasukkan delta tersebut. Setiap alokasi mengurangi nilai modal tersisa; saat batch habis nilainya harus 0. Alokasi FIFO historis dan transaksi historis tidak ditulis ulang.
- Seluruh header, baris koreksi, ledger, `remaining_acquisition_cost_total`, nilai dampak stok/HPP, dan audit harus commit atomik. Jika salah satu gagal, seluruh koreksi rollback. Koreksi yang ditolak tetap menyimpan alasan/status REJECTED tanpa perubahan finansial/stok.
- `GetPurchaseCorrectionHistory` menampilkan nota asal, semua koreksi, pelaku, waktu, alasan, nilai sebelum/sesudah, status, dan dampak stok/HPP.
- Harga pembelian adalah harga aktual; biaya tambahan dialokasikan sesuai aturan schema.
- Stok dihitung dari ledger, bukan kolom saldo yang diedit manual.
- Semua `stock_batch_allocation.allocated_cost_total` adalah Rupiah integer. Total alokasi per batch harus merekonsiliasi biaya awal + delta nilai stok tersisa; `consumed_cogs_delta` dicatat terpisah dan tidak boleh dihitung dua kali.
- FIFO memakai batch tertua, lalu batch id sebagai tie-break deterministik.
- `CreateStockAdjustment` hanya OWNER dan memerlukan PIN, item, arah IN/OUT, kuantitas integer positif, kategori, serta alasan rinci. Kategori DAMAGED/LOST/EXPIRED hanya OUT; RECORDING_ERROR/OTHER dapat IN/OUT sesuai PRD.
- Request IN wajib membawa `acquisition_cost_total` sebagai total nilai modal Rupiah integer (>0) untuk kuantitas yang ditambahkan. Request OUT wajib memakai `acquisition_cost_total=0`; nilai biaya tidak boleh dimasukkan bebas oleh pengguna.
- IN membuat satu `stock_adjustment`, satu `inventory_batch` baru dengan `source_stock_adjustment_id`, dan satu ledger ADJUSTMENT_IN secara atomik. Batch baru masuk FIFO dan memakai nilai modal total yang diberikan OWNER; `unit_cost_scaled` dihitung dengan integer arithmetic memakai `COST_SCALE=1_000_000`.
- OUT mengambil kuantitas dari batch FIFO tertua yang tersedia, membuat alokasi biaya Rupiah integer dan ledger ADJUSTMENT_OUT secara atomik. Jika stok tidak cukup, seluruh operasi ditolak tanpa mutasi parsial.
- Kedua arah wajib menyimpan actor, waktu, kategori, alasan, autentikasi OWNER, before/after balance, referensi ledger/batch, dan audit. Idempotency key mencegah adjustment ganda; kegagalan pada satu bagian me-rollback seluruh perubahan.
- Stock opname menyimpan snapshot sistem dan jumlah fisik; selisih baru diposting setelah OWNER menyetujui, dengan rekonsiliasi ledger setelah snapshot.
- Pengeluaran non-sale memerlukan kategori/alasan dan persetujuan OWNER sebelum membuat ledger OUT.
- Pemakaian bahan refill berasal dari hasil perhitungan resep × volume aktual dan disimpan sebagai snapshot komponen; tidak ada batas manual per aroma/bahan atau alur persetujuan pemakaian. Stok tidak boleh menjadi negatif.
- Stok tidak boleh menjadi negatif.
- Insufficient stock harus menolak seluruh checkout tanpa transaksi atau pengurangan parsial.
- Bahan inventori dapat mencakup METANOL dan FIXATIVE. Pemakaian metanol untuk cuci botol dicatat terpisah dari komposisi resep.

## 8. Kontrak Sesi Kas

**Use cases:** `OpenCashSession`, `GetActiveCashSession`, `RecordCashMovement`, `CloseCashSession`, `GetCashSessionSummary`.

- Setiap KASIR membuka sesi kas miliknya sendiri dengan modal awal; satu sesi aktif tidak boleh dipindahkan diam-diam ke kasir lain.
- Sesi kasir sebelumnya wajib ditutup sebelum kasir berikutnya membuka sesi.
- Penutupan memasukkan hitung fisik tunai dan menghitung expected cash serta selisih. Jika ada selisih, alasan wajib.
- Hanya CASH yang memengaruhi saldo kas fisik. TRANSFER/QRIS dicatat pada pembayaran, tetapi tidak masuk laci kas.
- Pergerakan kas non-penjualan wajib menyimpan kategori, nominal, arah, aktor, waktu, dan alasan. Koreksi tidak menghapus catatan asal.
- OWNER dapat melakukan koreksi khusus dengan alasan dan audit; sesi tertutup tidak diubah langsung.

## 9. Kontrak Lisensi dan QR

### 9.1 POS ke Platform Administrator

POS membuat QR Request bertanda tangan/terautentikasi sesuai protokol yang disepakati arsitektur. Payload minimal secara konseptual memuat:
- schema/protocol version
- request ID unik
- challenge acak
- issuedAt dan expiresAt
- productId, tenantId, deviceId
- request type dan data yang diperlukan untuk aktivasi/perpanjangan/pemindahan perangkat

Challenge berlaku maksimal 10 menit sesuai baseline proyek. Request kedaluwarsa atau challenge yang telah digunakan ditolak.

### 9.2 Platform Administrator ke POS

QR Response minimal secara konseptual memuat:
- protocol/schema version
- response ID dan request ID yang dijawab
- challenge yang sama
- productId, tenantId, deviceId tujuan
- licenseId, licenseSequence, planCode, entitlement
- validFrom, validUntil, issuedAt
- key ID dan signature

POS wajib:
1. Memvalidasi signature menggunakan public key tepercaya.
2. Memastikan response menjawab request aktif dan challenge cocok.
3. Memastikan product/tenant/device cocok.
4. Memastikan response belum pernah diterapkan dan sequence tidak mundur.
5. Memvalidasi waktu dan masa berlaku.
6. Menerapkan perubahan lisensi secara atomik dan mencatat audit.
7. Menolak QR salah produk, tenant, perangkat, kedaluwarsa, replay, signature invalid, atau sequence rollback.

Format byte/canonical serialization, algoritme signature, dan final key rotation harus ditinjau keamanan pada implementasi; dokumen ini tidak mengarang algoritme yang belum ditetapkan.

## 10. Backup, Restore, Migrasi, dan Perangkat Eksternal

- Backup/restore mengikuti `02-ARCHITECTURE.md` dan Bagian 12 `03-DATABASE-SCHEMA.md`.
- Backup dienkripsi, diverifikasi integritasnya, dan dibatasi maksimal tiga generasi lokal.
- Restore dijalankan ke staging database; swap hanya setelah seluruh validasi lolos.
- Restore tidak mengaktifkan perangkat baru atau mengganti device binding.
- Migrasi Room harus eksplisit dan mempertahankan data historis.
- Printer adalah perangkat eksternal opsional: kegagalan cetak tidak membatalkan transaksi settled.
- Operasi tulis gagal/penyimpanan penuh harus menggagalkan transaksi secara utuh; tidak boleh menyisakan payment atau ledger parsial.

## 11. Error Code

| Kode | Kondisi | Retry |
|---|---|---|
| VALIDATION_ERROR | Input tidak valid | Setelah input diperbaiki |
| FIELD_REQUIRED | Field wajib kosong | Setelah input diperbaiki |
| INVALID_VOLUME | Volume <= 0, pecahan, atau format tidak valid | Setelah input diperbaiki |
| CAPACITY_EXCEEDED | Volume aktual melebihi kapasitas wadah | Setelah input diperbaiki |
| RECIPE_TOTAL_INVALID | Total resep bukan 100% | Setelah resep diperbaiki |
| PRICE_NOT_CONFIGURED | Harga jual yang dibutuhkan belum tersedia | Setelah OWNER mengatur harga |
| ITEM_INACTIVE | Item katalog tidak aktif | Tidak, pilih item aktif |
| PERMISSION_DENIED | Role/permission tidak berhak | Tidak |
| SESSION_INVALID | Sesi pengguna tidak valid | Setelah login ulang |
| TENANT_MISMATCH | Data bukan milik tenant aktif | Tidak |
| LICENSE_EXPIRED | Lisensi tidak mengizinkan transaksi | Setelah perpanjangan/otorisasi |
| ENTITLEMENT_REQUIRED | Fitur membutuhkan entitlement | Setelah entitlement valid |
| CLOCK_ANOMALY | Jam perangkat mencurigakan | Setelah revalidasi QR |
| INSUFFICIENT_STOCK | Stok satu/lebih item atau metanol cuci botol tidak cukup | Setelah stok diperbaiki |
| PAYMENT_TOTAL_MISMATCH | Total pembayaran tidak sama dengan tagihan | Setelah nominal diperbaiki |
| CHECKOUT_IN_PROGRESS | Attempt sedang diproses/belum direkonsiliasi | Baca status attempt; jangan buat attempt baru |
| IDEMPOTENCY_CONFLICT | ID operasi sama dengan payload berbeda | Tidak; buat operasi baru setelah meninjau cart |
| DATABASE_WRITE_FAILED | Gagal menyimpan perubahan | Retry hanya setelah memastikan rollback/status |
| STORAGE_FULL | Penyimpanan perangkat penuh | Setelah ruang tersedia |
| MIGRATION_FAILED | Migrasi database gagal | Jangan reset database; pulihkan jalur migrasi |
| BACKUP_INVALID | Backup gagal verifikasi | Gunakan backup valid lain |
| RESTORE_VALIDATION_FAILED | Validasi staging restore gagal | Jangan swap database aktif |
| QR_EXPIRED | QR/challenge kedaluwarsa | Buat request baru |
| QR_REPLAY | QR/response sudah pernah digunakan | Tidak |
| QR_SIGNATURE_INVALID | Signature tidak valid | Tidak |
| QR_BINDING_MISMATCH | Product/tenant/device tidak cocok | Tidak |
| PRINTER_UNAVAILABLE | Printer gagal/tidak tersedia | Cetak ulang terpisah; transaksi tetap sukses |
| DUPLICATE_CUSTOMER_PHONE | Nomor WhatsApp (ternormalisasi) sudah dipakai pelanggan lain di tenant aktif | Setelah nomor diperbaiki / pilih profil existing |
| CUSTOMER_NOT_FOUND | Profil pelanggan tidak ditemukan di tenant aktif | Tidak |
| CUSTOMER_INACTIVE | Profil pelanggan nonaktif untuk transaksi baru | Aktifkan kembali atau pilih profil aktif |
| TRANSACTION_ALREADY_LINKED | Transaksi sudah terhubung ke profil pelanggan | Tidak |
| UNKNOWN_ERROR | Kegagalan tak terklasifikasi | Berdasarkan hasil rekonsiliasi |

Jangan tampilkan detail teknis internal kepada pengguna. Log teknis harus menghapus credential, PIN, private key, token, dan payload rahasia.

## 12. Batas Integrasi Masa Depan

Bukan bagian implementasi MVP:
- HTTP REST/GraphQL server.
- Payment gateway dan verifikasi bank otomatis.
- Sinkronisasi multi-device/cloud dan conflict resolution.
- Server catalog API dan distribusi update katalog.
- Remote telemetry atau analytics server.

Ketika integrasi tersebut disetujui, tambahkan adapter remote/outbox dengan kontrak autentikasi, retry, idempotensi, konflik, dan privasi tersendiri. Jangan mengubah operasi offline menjadi bergantung internet.

## 13. Status

Kontrak ini menjadi acuan internal antar-layer dan QR untuk implementasi POS offline-first. Nama tabel/status/error harus diselaraskan dengan schema dan roadmap pada satu Consistency Gate setelah seluruh delapan dokumen tersedia. Dokumen ini belum menjadi izin mulai coding.

## Kontrak Tambahan — Dashboard dan Katalog
- Dashboard memakai satu kontrak baca untuk OWNER/KASIR dengan hasil dibatasi role. Respons KASIR tidak boleh memuat HPP, laba, biaya, atau nilai persediaan.
- Ringkasan menyediakan agregasi penjualan hari ini/bulan ini, jumlah transaksi, performa aroma berdasarkan ml bibit, transaksi terakhir, dan peringatan stok. Data kosong dikembalikan sebagai null/daftar kosong, bukan angka dummy.
- Aktivasi katalog pusat hanya menyimpan pilihan UUID tenant; tidak menyalin record asset atau mengubah harga jual toko.
- Parfum tanpa harga jual per ml valid masuk query/hasil Harga Belum Diatur. Pengaturan harga individual/massal hanya OWNER.
- Validasi harga dilakukan saat item masuk cart dan checkout. NULL/kosong bukan nol; item tanpa harga valid ditolak dengan error domain stabil.
- Sinkronisasi memakai stable source identity dan source version, idempoten, mempertahankan item yang pernah dipakai, dan tidak menimpa data operasional lokal.
- API internal memakai UUID; PMTX hanya kode sekunder dan tidak dikembalikan ke UI publik.
- Benturan PMTX akibat update pusat hanya mengubah kode sekunder item lokal; UUID dan data operasional/histori tidak berubah.
- Standar payload workbook katalog pusat telah final: tepat 11 kolom dengan urutan pada Addendum — Kontrak Impor dan Sinkronisasi Katalog. Implementasi parser/import wajib mengikuti urutan dan pemetaan tersebut; pernyataan terdahulu bahwa kolom atau payload katalog belum final telah digantikan.

## Addendum — Kontrak Impor dan Sinkronisasi Katalog

Ketentuan ini menggantikan kontrak lama yang mengasumsikan 14 kolom atau menggunakan alias/nama tampilan/tahun rilis.

### Bentuk record workbook pusat (tepat 11 kolom)
`ID Parfum` (nilai PMTX + enam digit), `Brand`, `Nama Parfum`, `Gender`, `Karakter / Keluarga Aroma`, `Top Notes`, `Middle Notes`, `Base Notes`, `Keseluruhan Notes`, `Rekomendasi Musim`, `Waktu Pemakaian`.

### Pemetaan dan aturan
- `ID Parfum` dipetakan ke `central_catalog_code`; nilainya PMTX, bukan nomor urut lama. Tidak ada kolom PMTX kedua.
- Saat impor ke database, buat/pertahankan UUID sebagai PK lokal dan simpan `source_identity` serta `source_version` sebagai metadata internal. UUID/metadata tersebut tidak perlu ada di workbook.
- Unique match memakai source identity; PMTX dipakai sebagai kode sekunder dan pemeriksaan keunikan. Semua relasi operasional memakai UUID.
- Impor/update harus idempotent. Record sumber yang sama tidak membuat duplikasi.
- Kolom yang dihapus: `Nama Alternatif / Alias`, `Nama Tampilan`, `Tahun Rilis`, `Potensi Refill`, `Tingkat Keyakinan`, `Sumber Data`, `Status Verifikasi Data`. Jangan membuat alias otomatis.
- Data harga jual/ml, stok, supplier, status aktif lokal, resep, dan pembelian tidak termasuk payload katalog pusat.
- Supplier dicatat dalam kontrak pembelian/penerimaan stok, bukan sebagai properti katalog pusat.
- Upgrade asset pusat hanya memperbarui data sumber yang diizinkan; tidak mengubah data lokal atau snapshot historis. Item retired tidak menghapus relasi tenant atau histori.
- Item yang belum memiliki harga/ml valid dikembalikan sebagai status operasional `PRICE_NOT_CONFIGURED`/daftar `Harga Belum Diatur`; status tersebut berasal dari data harga lokal, bukan dari katalog pusat.

## Addendum — Kontrak Domain Katalog Tertanam T15

Model ini menggantikan endpoint/use case download dan import katalog pusat pada MVP. Operasi katalog merupakan use case lokal/offline; tidak memerlukan API jaringan.

### Read/search catalog
- SearchEmbeddedCentralCatalog(query, filters, page) membaca asset tertanam read-only. Hanya OWNER dengan Premium aktif yang dapat mengakses halaman manajemen.
- GetEmbeddedCentralCatalogItem(centralCatalogItemUuid) mengambil detail dari asset menggunakan UUID permanen.

### Tenant selection
- SetTenantCentralCatalogSelection(tenantId, centralCatalogItemUuid, selected) menulis ke tenant_central_catalog_selection. Saat selected=true, buat/reuse product_catalog + local_fragrance_profile tenant yang menghubungkan product_id ke UUID asset; jangan salin 11 field pusat. Saat selected=false, hanya nonaktifkan pilihan dan pertahankan relasi/harga/stok/histori. Wajib OWNER, tenant aktif, Premium aktif untuk perubahan, UUID tersedia pada asset, dan operasi idempoten.
- ListTenantCentralCatalogSelection(tenantId) mengembalikan pilihan tenant; saat entitlement tidak aktif, data pilihan tetap dipertahankan tetapi tidak diekspos ke POS.
- SearchPosCatalog untuk item pusat wajib menerapkan filter Premium entitlement ACTIVE AND tenant selection is_selected=1 AND operational active AND valid selling price. Katalog lokal diproses terpisah sesuai entitlement paket.
- ListUnpricedCentralCatalogItems mengembalikan item pusat terpilih yang belum memiliki harga jual/ml valid. Hanya OWNER yang dapat mengubah harga.
- Ketika Premium expired/inactive, pencarian POS tidak mengembalikan item pusat dan perubahan selection ditolak dengan PREMIUM_REQUIRED; pilihan yang sudah ada tidak dihapus. Setelah renewal, query mengaktifkannya kembali otomatis.
- Tidak ada download, import, sync, atau penyalinan record pusat ke tabel tenant dalam alur MVP.
- Update versi asset dilakukan melalui rilis aplikasi. UUID harus stabil; data harga/stok/resep/transaksi tenant tidak boleh ditimpa. Asset tidak boleh memuat harga atau data operasional toko.

## Addendum — Kontrak Otorisasi Katalog Premium Offline

- Katalog pusat dibundel di aplikasi dalam bentuk terenkripsi; tidak ada endpoint download katalog dan tidak ada permintaan jaringan untuk pencarian/pembacaan katalog.
- QR aktivasi/perpanjangan yang diterbitkan Platform Administrator App menjadi jalur distribusi bukti entitlement dan material otorisasi katalog yang diperlukan. QR tidak diminta pada setiap app launch.
- POS wajib memverifikasi tanda tangan, product_id, tenant_id, device_id, masa berlaku, entitlement Premium, identitas/versi katalog, dan request/replay identity sebelum menerima pembaruan otorisasi.
- Otorisasi yang valid disimpan secara lokal; material kunci dilindungi Android Keystore. Data entitlement harus tetap konsisten dengan Shared License Core, bukan lisensi katalog terpisah.
- Selama entitlement Premium lokal masih valid, katalog dapat dibuka offline tanpa QR berulang dan tanpa internet.
- Saat entitlement tidak aktif/kedaluwarsa, katalog pusat dikunci tanpa menghapus pilihan tenant atau data operasional. Pembaruan entitlement yang valid memulihkan akses ke asset tertanam.
- QR duplikat/replay harus idempotent dan tidak memperpanjang masa aktif atau mengganti binding secara tidak sah.
- Kegagalan verifikasi, binding tidak cocok, katalog/version mismatch, atau material kunci tidak tersedia harus menghasilkan error eksplisit dan fail-closed untuk katalog pusat; katalog lokal serta data transaksi tetap aman.
- Tidak ada klaim bahwa status pencabutan dapat diterima seketika pada perangkat offline. Terapkan batas offline/expiry sesuai kebijakan Shared License Core yang berlaku.


## Addendum — Kontrak Simulasi Langganan DEBUG T15

- T15 memakai T04-D sebagai satu-satunya simulator lisensi/QR selama pengembangan; jangan menambah endpoint, database lisensi, atau simulator independen.
- Simulator hanya aktif pada build DEBUG dan menghasilkan payload uji bertanda environment/debug yang ditandatangani keypair DEBUG terpisah.
- Payload uji harus mengikuti struktur dan validasi kontrak lisensi yang sama: challenge, expiry, sequence, replay identity, product_id, tenant_id, device_id, entitlement Premium, dan identitas/versi asset katalog.
- Material kunci DEBUG hanya boleh dipakai pada build DEBUG dan tidak boleh diterima RELEASE.
- APK RELEASE membawa ciphertext + metadata produksi sebagai asset offline. Kunci AES-256 katalog diterima melalui envelope QR v2 yang ditandatangani Administrator dan dibungkus khusus untuk perangkat POS; `catalog_version` dan `catalog_asset_sha256` wajib cocok dengan metadata asset tertanam.
- Setelah envelope valid dibuka, kunci produksi disimpan terbungkus Android Keystore per tenant/perangkat. Kunci tidak boleh ditanam dalam APK POS, source POS, resource POS, atau BuildConfig POS.
- Jika trust anchor resmi belum terpasang, QR belum tervalidasi, entitlement tidak aktif, atau versi/hash/key tidak cocok, katalog RELEASE tetap fail-closed dengan error eksplisit. Keberadaan asset tidak memberi hak akses.
- QR aktivasi/perpanjangan resmi tidak diperlukan pada setiap peluncuran aplikasi. Entitlement lokal yang valid mengizinkan penggunaan offline sampai batas masa berlaku/kebijakan offline.
- Gagal verifikasi atau GCM authentication harus fail-closed untuk katalog pusat dan tidak boleh mengubah data operasional toko.

## Addendum — Kontrak Entitlement Demo pada Katalog T15

- Katalog pusat meminta capability `PREMIUM_CATALOG` (atau nama capability kanonis yang telah ditetapkan Shared License Core), bukan status pembayaran Premium secara langsung.
- Entitlement Demo aktif 14 hari harus menghasilkan capability Premium yang sama dengan langganan Premium berbayar.
- Payload/otorisasi lokal tetap mengikat tenant, device, product, expiry, dan versi asset sesuai kontrak lisensi; sumber entitlement Demo tidak boleh menjadi alasan melewati signature, challenge, anti-replay, atau AES-GCM.
- Setelah Demo berakhir, keputusan akses mengikuti evaluator dan kebijakan expiry/grace/recovery yang sudah ada.


## Addendum — Kontrak Domain CRM Lanjutan T19

Semua use case lokal/offline; tidak ada endpoint jaringan.

### Preferensi
- `ListCustomerPreferences(customerId)`, `SaveCustomerPreference(customerId, type, value, productId?)`, `DeleteCustomerPreference(preferenceId)`.
- Tipe valid: `LIKES`, `AVOIDS`, `FAMILY`, `CHARACTER`, `INTENSITY`, `CONTEXT`. OWNER-only untuk mutasi; tenant/customer/product harus tervalidasi. Catat audit.

### Segmen
- `CreateCustomerSegment`, `UpdateCustomerSegment`, `ListCustomerSegments`, `SetCustomerSegmentActive`, `AddCustomerToSegment`, `RemoveCustomerFromSegment`, `ListSegmentMembers`.
- OWNER-only. Nama segmen wajib dan unik per tenant tanpa membedakan kapitalisasi/spasi tepi. Membership idempoten; pelanggan nonaktif tidak otomatis diaktifkan.

### Impor/ekspor
- `PreviewCustomerImport(file)` menghasilkan fingerprint file, header, mapping, preview, dan validasi per baris tanpa menulis profil.
- `CommitCustomerImport(batchId, mapping)` membuat profil untuk baris valid dan menyimpan hasil per baris. Baris invalid/duplikat tidak menggagalkan baris valid lain.
- `RetryFailedCustomerImportRows(batchId)` hanya mengulang baris FAILED; row IMPORTED/SKIPPED_DUPLICATE tidak diproses ulang. File fingerprint yang sama mengacu pada batch yang sama.
- Mapping minimum: nama wajib; WhatsApp, alamat, catatan opsional. Nomor CST diabaikan/ditolak sebagai field sumber. Consent pemasaran selalu false kecuali ada proses consent terpisah yang sah; impor T19 tidak boleh mengaktifkannya.
- Duplikasi WhatsApp ternormalisasi menghasilkan `DUPLICATE_CUSTOMER_PHONE`; tidak ada overwrite/merge otomatis.
- `ExportCustomers(format, filters)` OWNER-only, memerlukan konfirmasi, menghasilkan CSV/XLSX melalui penyimpanan lokal/share sheet dan menulis audit ringkas tanpa menyalin data pribadi ke log.

### Merge
- `MergeCustomers(primaryCustomerId, sourceCustomerId, reason)` OWNER-only; ID harus berbeda, satu tenant, profil valid, reason wajib.
- Validasi semua FK/unique conflict sebelum mutasi. Pindahkan relasi aktual ke profil utama secara atomik; deduplikasi membership segmen/preferensi yang sama secara aman. Profil sumber ditandai nonaktif dan `merged_into_customer_id` menunjuk profil utama.
- Jangan mengubah snapshot transaksi/struk, ledger append-only, nomor CST, atau membuat ulang transaksi. Audit merekam aktor, waktu, kedua ID, dan alasan.
- Error: `CUSTOMER_NOT_FOUND`, `CROSS_TENANT_ACCESS_DENIED`, `MERGE_SAME_CUSTOMER`, `MERGE_CONFLICT`, `MERGE_NOT_ALLOWED`, `DUPLICATE_CUSTOMER_PHONE`, `IMPORT_FILE_INVALID`, `IMPORT_MAPPING_INVALID`, `IMPORT_ROW_VALIDATION_FAILED`, `EXPORT_PERMISSION_DENIED`.

## Addendum T21 — Perfume Blend Assistant Contract

**Use cases:** `SearchBlendFragrances`, `CreateBlendDraft`, `ValidateBlendComposition`, `SaveBlendFormula`, `GetCustomerBlendFormulas`, `GetBlendFormulaDetail`, `CreateBlendFormulaVersion`.

### Input dan validasi
- Komponen aroma memakai referensi katalog bertipe `LOCAL_PRODUCT` atau `CENTRAL_CATALOG` dengan ID stabil. Domain memvalidasi tenant, status aktif/pilihan, dan entitlement sebelum membuat versi baru.
- Minimal dua aroma berbeda dalam satu versi; satu aroma tidak boleh dimasukkan dua kali.
- Persentase setiap komponen integer 1–100 dan total wajib tepat 100.
- `referenceTotalVolumeMl` opsional; jika diisi harus integer > 0. Volume komponen dihitung integer dengan Largest Remainder dan total wajib sama dengan volume target.
- Formula tersimpan wajib memiliki `customerId` profil aktif. Draft tanpa pelanggan tidak dipersistenkan.
- Snapshot nama formula, nama aroma, brand, dan notes diambil saat formula disimpan pada setiap versi. Field notes kosong tetap NULL/kosong; jangan diinferensikan.
- Versi baru memakai nomor berurutan per formula; operasi penyimpanan harus atomik dan mencegah dua versi bernomor sama.

### Hak akses dan perilaku
- Gunakan konteks tenant, sesi, role, dan entitlement sesuai kontrak umum. Jangan membuat jalur bypass lisensi atau permission.
- Modul tidak memanggil remote API, generative AI, atau internet. Pencarian menggunakan katalog lokal yang sudah tersedia.
- Formula tidak membuat transaksi, tidak mengubah refill_recipe, tidak mengurangi stok, dan tidak menghitung harga/HPP.
- Versi lama read-only dan tetap dapat dibuka setelah data katalog sumber berubah/dinonaktifkan.
- Error code minimum: `BLEND_CUSTOMER_REQUIRED`, `BLEND_CUSTOMER_NOT_FOUND`, `BLEND_COMPONENT_COUNT_INVALID`, `BLEND_DUPLICATE_COMPONENT`, `BLEND_PERCENTAGE_INVALID`, `BLEND_PERCENTAGE_TOTAL_INVALID`, `BLEND_VOLUME_INVALID`, `BLEND_CATALOG_ITEM_UNAVAILABLE`, `BLEND_ENTITLEMENT_REQUIRED`, `BLEND_VERSION_CONFLICT`, `BLEND_FORMULA_NOT_FOUND`.
- Pesan error harus aman dan dapat ditindaklanjuti; kegagalan penyimpanan tidak boleh meninggalkan header formula tanpa versi/komponen atau menghasilkan versi parsial.


## Addendum T22 — Essential Oil Assistant Contract

Semua use case berjalan lokal/offline; tidak ada endpoint HTTP atau remote API.

### Use cases
- `SetEssentialOilModuleEnabled(enabled)` — OWNER-only; simpan status tenant pada `app_metadata` key `essential_oil_module_enabled:<tenant_id>` secara atomik. Key tenant lain tidak boleh dibaca/ditimpa.
- `CreateEssentialOilIngredient(input)`, `UpdateEssentialOilIngredient(input)`, `ListEssentialOilIngredients(query,status)`, `GetEssentialOilIngredientDetail(ingredientId)`.
- `AddEssentialOilSafetyReference(input)`, `UpdateEssentialOilSafetyReference(input)`, `ListEssentialOilSafetyReferences(ingredientId)`.
- `CreateEssentialOilFormulaDraft(input)`, `ValidateEssentialOilFormula(input)`, `SaveEssentialOilFormula(input)`, `CreateEssentialOilFormulaVersion(input)`, `ListEssentialOilFormulas(query,status)`, `GetEssentialOilFormulaDetail(formulaId)`, `SetEssentialOilFormulaStatus(formulaId,status)`.

### Validasi domain
- Seluruh use case dan data T22 OWNER-only; periksa tenant, sesi, role, module-enabled flag, dan permission di domain/repository, bukan hanya menyembunyikan UI.
- Nama umum bahan wajib; nama botani/INCI dan metadata lain boleh kosong dan tidak boleh ditebak.
- Referensi wajib memiliki source type, publisher, document title, serta review status valid. Tanggal/versi/locator boleh kosong tetapi memicu warning kelengkapan.
- `REVIEWED` tidak berarti aman/tersertifikasi. `CONFLICT` dan `INCOMPLETE` selalu menghasilkan warning.
- Formula `BLENDING`: minimal dua bahan unik; persentase integer 1–100 dan total tepat 100%; target volume opsional integer > 0; bila ada, hitung ml komponen dengan Largest Remainder.
- Formula `LAYERING`: minimal satu bahan unik; urutan wajib unik dan stabil; percentage/target volume/calculated volume wajib NULL. Jangan perlakukan layering sebagai campuran.
- Simpan formula/version/components atomik. Versi tersimpan immutable; edit membuat versi baru. Snapshot nama bahan, identitas, referensi dan status keselamatan diambil saat penyimpanan.
- Formula tanpa sumber lengkap tetap boleh disimpan sebagai catatan eksperimen, tetapi selalu diberi status/peringatan BELUM DITINJAU / PERLU VERIFIKASI. Jangan menghasilkan kesimpulan keselamatan.
- Modul tidak mengakses inventory, harga, HPP, cart, checkout, refill_recipe, atau transaksi.

### Error code minimum
`ESSENTIAL_OIL_MODULE_DISABLED`, `ESSENTIAL_OIL_PERMISSION_DENIED`, `ESSENTIAL_OIL_INGREDIENT_REQUIRED`, `ESSENTIAL_OIL_INGREDIENT_NOT_FOUND`, `ESSENTIAL_OIL_REFERENCE_INVALID`, `ESSENTIAL_OIL_REFERENCE_CONFLICT`, `ESSENTIAL_OIL_FORMULA_NOT_FOUND`, `ESSENTIAL_OIL_COMPONENT_COUNT_INVALID`, `ESSENTIAL_OIL_DUPLICATE_COMPONENT`, `ESSENTIAL_OIL_PERCENTAGE_INVALID`, `ESSENTIAL_OIL_PERCENTAGE_TOTAL_INVALID`, `ESSENTIAL_OIL_VOLUME_INVALID`, `ESSENTIAL_OIL_LAYERING_COMPOSITION_INVALID`, `ESSENTIAL_OIL_VERSION_CONFLICT`.

Setiap error harus aman, tidak memuat data tenant lain, dan tidak meninggalkan formula/version/component parsial. Retry penyimpanan harus idempoten.

 
## Addendum API AI Gateway — 2026-12-26

Endpoint HTTPS berikut adalah kontrak aplikasi-ke-AI-Gateway, bukan panggilan langsung Android-ke-Gemini. Base URL dan versi final ditetapkan saat deployment Gateway; tidak boleh mengarang URL produksi sebelum tersedia.

### POST /v1/ai/perfume-blend/analyze
Request minimum:
- request_id (UUID/idempotency correlation)
- tenant_id dan device/session identity melalui mekanisme autentikasi (tenant tidak dipercaya hanya dari body)
- perfume_a dan perfume_b: source_type, source_id, brand/name, notes yang tersedia (top/middle/base/overall)
- optional desired_character / user_preference
- optional fragrance_knowledge_context[]: hanya record IFF terpilih yang legal untuk digunakan, masing-masing menyertakan source_id, edition, locator, verification_status, dan field fakta yang relevan

Rules:
- Tepat dua bibit parfum berbeda dan keduanya harus tersedia/berhak digunakan tenant. Analisis tidak menerima satu atau lebih dari dua item.
- Notes kosong dikirim sebagai kosong/null; Gateway melarang model mengisi sebagai fakta.
- Tidak mengirim customer ID, nomor telepon, transaksi, harga, stok, atau HPP.

Response JSON internal:
- request_id, provider/model label, compatibility_summary, note_interactions[], proposed_ratios[] (rasio dua bahan; total tepat 100), predicted_character, rationale[], missing_data[], uncertainty[], disclaimer.
- Rasio adalah usulan eksperimen, bukan jaminan hasil penciuman atau keamanan.

### POST /v1/ai/essential-oil/blend
Request minimum:
- request_id
- ingredients[] hanya dari bahan yang dipilih pengguna, beserta metadata dan safety-reference status yang tersedia
- optional fragrance_knowledge_context[] hanya jika relevan, legal untuk digunakan, dan provenance lengkap; konteks ini bukan sumber keselamatan
- desired_aroma / experiment_context; tidak ada PII.
Rules:
- Gateway tidak boleh menambahkan bahan yang tidak dikirim pengguna kecuali ditandai jelas sebagai saran alternatif dan pengguna menyetujuinya; untuk MVP, batasi usulan pada daftar bahan terpilih.
- Jangan membuat safe-dose, dermal/inhalation limit, kontraindikasi, klaim medis/terapeutik, atau klaim aman.
- Referensi tidak lengkap/konflik harus diteruskan sebagai uncertainty/warning; AI tidak boleh mengubah status REVIEWED atau menyatakan aman.

Response JSON internal:
- request_id, provider/model label, formula_options[] (ingredient_id, proposed_percentage), total_percentage, aroma_profile, rationale[], missing_data[], safety_warnings[], uncertainty[], disclaimer.
- Setiap formula blending wajib berisi bahan terpilih yang valid, persentase integer 1–100, total tepat 100. Rasio tidak boleh ditafsirkan sebagai konsentrasi aman untuk pemakaian manusia.

### Error contract
- AI_GATEWAY_UNAVAILABLE, AI_PROVIDER_TIMEOUT, AI_PROVIDER_ERROR, AI_QUOTA_EXCEEDED, AI_RATE_LIMITED, AI_INVALID_REQUEST, AI_INVALID_RESPONSE, AI_ENTITLEMENT_DENIED, AI_ROLE_DENIED, AI_OFFLINE, AI_COST_LIMIT_REACHED.
- Gateway memetakan error provider ke kode internal; jangan mengirim pesan/stack trace provider atau secret ke client.
- Timeout/retry terbatas; retry tidak boleh membuat formula tersimpan ganda. Respons AI tidak disimpan otomatis.
- Provider/model dipilih dari konfigurasi server. Client tidak dapat mengirim nama provider, API key, atau model arbitrer.

## Addendum Kontrak Retrieval Local Fragrance Knowledge — Multi-Source — 2026-12-26

- Android melakukan retrieval lokal dari dataset fragrance independen yang telah diverifikasi dan lolos pemeriksaan hak penggunaan. IFF bukan sumber data runtime dan tidak boleh dikirim sebagai provenance konten.
- IFF hanya boleh menjadi referensi cakupan internal (`SCOPE_REFERENCE`). Tidak ada bulk extraction, salinan daftar terkurasi, deskripsi, tabel, atau struktur koleksi IFF pada payload maupun asset aplikasi.
- Setiap knowledge context yang dikirim ke Gateway harus membawa item identifier, claim field, publisher, source title/version, source URL/identifier, locator, verification status, rights status, dan dataset version sesuai field yang tersedia.
- Gateway hanya menerima konteks terpilih yang diperlukan. Gateway menolak konteks yang tidak memiliki provenance minimum, berstatus UNREVIEWED/CONFLICT/NOT_ALLOWED, atau tidak memiliki hak penggunaan yang sesuai untuk pemrosesan yang diminta.
- Identitas kimia dapat menggunakan PubChem sebagai salah satu rujukan; PubChem bukan bukti karakter olfaktori. Deskripsi aroma harus memiliki evidence olfaktori terpisah yang sah.
- Teks deskriptif yang dikirim ke Gateway harus merupakan konten yang boleh diproses dan didistribusikan sesuai lisensi sumber. Jangan mengirim salinan teks berhak cipta atau konten sumber yang hanya boleh digunakan untuk riset internal.
- Konteks fragrance bahan baku bukan katalog parfum jadi dan bukan referensi keselamatan essential oil.
- Notes produk T21 tetap berasal dari record produk yang dipilih. Missing notes tidak boleh diisi oleh pencocokan IFF, dataset bahan baku, atau AI.
- T22 safety warning hanya berasal dari metadata referensi keselamatan yang disediakan. Fragrance knowledge tidak boleh digunakan untuk menghasilkan safe-dose, batas paparan, atau klaim keselamatan.


## Addendum T21/T22-KB — Kontrak Local Fragrance Compendium — 2026-12-27

Operasi lokal read-only:
- `SearchKnowledgeMaterials(query, filters, pageSize, continuationKey)` mengembalikan hasil terbatas berisi material_id, preferred_name, material_type, record_status, dan ringkasan klaim yang boleh ditampilkan.
- `GetKnowledgeMaterialDetail(materialId)` mengembalikan identitas, nama/sinonim terverifikasi, klaim, status klaim, serta evidence/provenance untuk setiap klaim.
- `GetKnowledgeDatasetMetadata()` mengembalikan dataset_version, schema_version, content_hash, dan release_status.

Kontrak hasil:
- Klaim harus membawa claim_type, claim_status, dan daftar evidence.
- Evidence menampilkan source title/publisher, version/date, locator, usage_rights_status, access/review date, dan verification_status.
- CONFLICT dan INCOMPLETE wajib terlihat pada hasil; UI tidak boleh mengubahnya menjadi fakta pasti.
- Search kosong mengembalikan daftar kosong, bukan seluruh dataset.
- Query dibatasi dan dipaginasi; tidak ada operasi dump/export seluruh dataset untuk AI.
- Semua operasi dapat berjalan tanpa internet. Dataset tidak tersedia atau gagal integrity check menghasilkan error `KNOWLEDGE_DATA_UNAVAILABLE` atau `KNOWLEDGE_DATA_INTEGRITY_FAILED`; POS tetap dapat digunakan.
- Dataset knowledge tidak boleh mengisi missing notes pada katalog parfum jadi dan tidak menjadi sumber keselamatan essential oil.


### Pemetaan model asset ke operasi

| Model asset (Schema) | Operasi kontrak |
|---|---|
| `kb_dataset_metadata` | `GetKnowledgeDatasetMetadata` |
| `kb_material` | `SearchKnowledgeMaterials`, `GetKnowledgeMaterialDetail` |
| `kb_material_name` | `SearchKnowledgeMaterials`, `GetKnowledgeMaterialDetail` |
| `kb_claim` | `GetKnowledgeMaterialDetail` |
| `kb_source` | `GetKnowledgeMaterialDetail` |
| `kb_claim_evidence` | `GetKnowledgeMaterialDetail` |

Semua operasi membaca asset read-only; tidak ada operasi create/update/delete pada runtime POS.


## Addendum Status Endpoint AI Cloud — 2026-12-27

Endpoint AI Gateway pada addendum 2026-12-26 merupakan **kontrak kandidat Backlog V2**, bukan endpoint MVP yang harus tersedia atau dipanggil aplikasi saat ini.

- Tidak ada base URL produksi, deployment, credential, atau pemanggilan HTTP Gateway yang menjadi syarat build/rilis MVP.
- Use case T21/T22 yang termasuk MVP tetap lokal/offline sebagaimana kontrak domainnya.
- Endpoint analisis generatif T21/T22 hanya boleh diimplementasikan setelah V2 disetujui dan kontrak, provider, biaya, privasi, serta keamanan ditinjau kembali.

## Addendum P2 — Provisioning Kunci Katalog Terikat Perangkat (2026-12-29)

### Status dan prinsip keamanan
- Addendum ini menetapkan kontrak produksi lintas aplikasi untuk menggantikan pengiriman `catalog_key_b64` plaintext pada `POSQR-RES|v1|`. Payload v1 yang membawa `catalog_key_b64` dinyatakan LEGACY-INSECURE dan wajib ditolak oleh jalur produksi setelah implementasi v2 aktif.
- Katalog pusat tetap wajib disertakan sebagai asset terenkripsi dalam APK POS Release. Kunci AES-256 ditanam hanya pada APK Administrator Release sesuai keputusan risiko MVP; kunci tidak boleh ditanam pada APK POS atau repository, dan tidak boleh muncul pada log, QR plaintext, atau database biasa.
- Admin ECDSA P-256 tetap menandatangani seluruh payload respons. Tanda tangan mengautentikasi isi, bukan mengenkripsi kunci.
- Identitas perangkat memakai pasangan kunci ECDSA P-256 non-exportable di Android Keystore untuk autentikasi perangkat; bukan UUID/hash instalasi saja.
- Untuk setiap permintaan aktivasi, POS membuat pasangan ECDH P-256 sementara khusus request di Android Keystore. Private key sementara dipertahankan sampai response berhasil diterapkan atau request kedaluwarsa.

### POSQR-REQ v2
Request memuat seluruh identitas dan challenge v1, ditambah:
- `device_signing_public_key_spki_b64`: public key ECDSA P-256 stabil (X.509 SPKI).
- `device_signing_key_fingerprint_sha256`: SHA-256 dari SPKI, lowercase hex.
- `request_ecdh_public_key_spki_b64`: public key ECDH P-256 sementara untuk request ini.
- `request_signature_b64url`: signature ECDSA/SHA256 atas seluruh field request kanonis selain signature itu sendiri.
- `pairing_code`: kode pencocokan pendek yang diturunkan secara deterministik dari hash canonical request dan kedua public-key fingerprint; hanya untuk verifikasi manusia, bukan pengganti signature.

Urutan field, batas ukuran, canonicalization, Base64URL tanpa padding, validasi P-256/SPKI, dan format wire harus didefinisikan identik pada kedua repositori. Jangan menerima field duplikat, field tak dikenal, ukuran berlebihan, signature kosong, atau versi selain yang didukung.

### Trust-on-first-use dan binding perangkat
- Pada pendaftaran pertama, Admin memverifikasi struktur dan signature request, lalu menampilkan pairing_code. POS menampilkan pairing_code yang sama pada layar aktivasi.
- Operator wajib membandingkan kode pada kedua perangkat secara langsung sebelum menyetujui binding. Jika berbeda, batalkan tanpa menyimpan key atau menerbitkan lisensi.
- Setelah disetujui, Admin menyimpan signing public key SPKI dan fingerprint pada record `devices`. Binding tidak boleh berubah otomatis.
- Request berikutnya wajib memiliki fingerprint yang sama dan signature valid dari key terikat. Key berbeda ditolak sebagai DEVICE_KEY_MISMATCH; pergantian perangkat memerlukan alur transfer/revoke eksplisit.
- Public key ECDH sementara harus tercakup dalam signature perangkat; Admin tidak menerima recipient key yang tidak terautentikasi.

### POSQR-RES v2 dan pembungkusan kunci
- Hilangkan field `catalog_key_b64`. Ganti dengan `catalog_key_envelope_version`, `catalog_key_ephemeral_public_key_spki_b64`, `catalog_key_salt_b64`, `catalog_key_iv_b64`, dan `catalog_key_ciphertext_b64`.
- Admin membuat pasangan ECDH P-256 ephemeral, menghitung shared secret dengan request ECDH public key yang sudah terautentikasi, lalu HKDF-SHA256 menurunkan wrapping key.
- AES-256-GCM membungkus tepat 32-byte catalog AES key. AAD canonical wajib mengikat product_id, tenant_id, device_id, request_id, challenge_id, catalog_version, asset_sha256, envelope_version, dan fingerprint kunci perangkat.
- Seluruh envelope dan metadata katalog termasuk dalam canonical payload yang ditandatangani ECDSA Administrator.
- POS memverifikasi signature Admin, identitas tenant/perangkat/request/challenge, expiry dan anti-replay sebelum membuka envelope. GCM tag, AAD, versi, fingerprint, dan ukuran kunci wajib diverifikasi; kegagalan apa pun fail-closed.
- Setelah key berhasil dipasang ke Android Keystore, POS menghapus private key ECDH sementara request dan membersihkan buffer shared secret/wrapping key.
- Retry idempotent harus mengembalikan envelope yang sama untuk request yang sama atau membuat request baru; jangan membuat response baru yang tidak dapat dibuka oleh private key request sebelumnya.


### Profil kriptografi normatif v2
- Kurva kedua key agreement dan device signing: NIST P-256 / `secp256r1`; encoding public key: X.509 SubjectPublicKeyInfo DER, Base64URL tanpa padding pada wire. Signature perangkat dan Admin: ECDSA with SHA-256, DER signature, Base64URL tanpa padding.
- Canonical request/response: format length-prefixed UTF-8 yang sama dengan codec QR yang sudah ada; urutan field wajib ditetapkan eksplisit pada codec v2. Signature tidak menjadi bagian dari byte yang ditandatangani.
- Pairing code: hitung SHA-256 atas UTF-8 domain separator `POS-PARFUM-PAIRING-V2\n` diikuti canonical request bytes tanpa field `pairing_code` dan `request_signature_b64url`; ambil 4 byte pertama sebagai unsigned big-endian integer, modulo 100000000, lalu format tepat 8 digit dengan leading zero. Masukkan pairing_code ke request final lalu tandatangani seluruh canonical request final tanpa signature. Kedua aplikasi wajib memakai algoritma identik.
- ECDH: POS membuat key pair request-specific P-256 di Android Keystore; Admin membuat key pair ephemeral P-256 per penerbitan. Shared secret diperoleh dari ECDH. Private key request POS dipertahankan sampai response diterapkan atau request expired, lalu dihapus.
- HKDF: HKDF-SHA256 (RFC 5869), IKM = ECDH shared secret, salt = 32 byte acak yang dikirim di envelope, info = UTF-8 `POS-CATALOG-KEY-WRAP-V2\n` diikuti canonical context bytes; output tepat 32 byte.
- Context/AAD canonical: field berurutan `envelope_version`, `product_id`, `tenant_id`, `device_id`, `request_id`, `challenge_id`, `device_signing_key_fingerprint_sha256`, `catalog_version`, `catalog_asset_sha256`. Byte canonical yang sama dipakai sebagai HKDF info suffix dan AES-GCM AAD.
- AES-GCM: AES-256-GCM, nonce/IV 12 byte acak, authentication tag 128 bit disertakan pada ciphertext. Plaintext tepat 32 byte AES catalog key. Reject panjang/encoding/curve/field/order yang tidak tepat.
- Secret sementara (shared secret, HKDF output, decrypted catalog key buffers) dibersihkan best-effort setelah dipakai; jangan log nilai, Base64, atau dump object yang memuatnya.

### P2-A — Sinkronisasi Kunci Build POS dan APK Administrator

- Administrator menanam kunci AES-256 katalog produksi ke APK Release melalui secret Actions `ADMIN_CATALOG_PRODUCTION_KEY_B64`; risiko ekstraksi APK diterima untuk MVP.
- POS memakai secret Actions `CENTRAL_CATALOG_PRODUCTION_KEY_B64` dengan byte yang sama hanya untuk mengenkripsi asset katalog saat build. Kunci tidak boleh ditanam pada APK POS.
- Kedua secret harus berisi Base64 dari tepat 32 byte yang sama. Pipeline memvalidasi fingerprint SHA-256 kunci terhadap metadata katalog; mismatch membuat build gagal tertutup.
- Tidak ada provisioning artifact, public key provisioning Admin, import file, atau provisioning ECDH key pair Admin.
- Administrator menggunakan kunci tertanam hanya sementara di memori untuk membungkusnya bagi perangkat POS melalui ECDH P-256 + HKDF-SHA256 + AES-256-GCM.
- QR tidak boleh memuat `catalog_key_b64` plaintext. Signature ECDSA mengautentikasi response; envelope mengenkripsi kunci untuk perangkat POS.
- Kunci tidak boleh dicetak ke log, ditulis ke database/backup, atau dimasukkan ke APK POS. Rotasi memerlukan pembaruan kedua secrets dan rebuild asset serta APK Administrator yang kompatibel.


## P2-C — Aktivasi dan Pengiriman Kunci Katalog dalam Satu Pertukaran QR

Tidak ada QR provisioning katalog terpisah, file import, atau provisioning public key. Satu QR Request POS dan satu QR Response Admin menyelesaikan aktivasi; envelope katalog hanya disertakan jika entitlement CENTRAL_CATALOG aktif.

### POS QR Request v2

Wire: `POSQR-REQ|v2|<canonical-payload-base64url>`.

Urutan field canonical wajib:
1. `schema_version`
2. `request_id`
3. `challenge_id`
4. `issued_at`
5. `expires_at`
6. `product_id`
7. `tenant_id`
8. `device_id`
9. `device_fingerprint`
10. `request_type`
11. `current_sequence`
12. `device_signing_public_key_spki_b64`
13. `device_signing_key_fingerprint_sha256`
14. `request_ecdh_public_key_spki_b64`
15. `catalog_version`
16. `catalog_asset_sha256`
17. `pairing_code`
18. `request_signature_b64url`

- Public key SPKI memakai DER/Base64URL tanpa padding. Stable device signing key P-256 non-exportable disimpan di Android Keystore; request ECDH P-256 dibuat khusus per request. Aktivasi Release v2 membutuhkan Android 12 (API 31)+ dan Android Keystore yang mendukung ECDH; perangkat yang tidak mendukung harus mendapat error dan tidak boleh fallback ke v1.
- `catalog_version` dan `catalog_asset_sha256` dibaca dari metadata aset katalog lokal dan ikut ditandatangani agar Admin membungkus kunci untuk aset yang benar.
- Pairing code 8 digit dihitung dari SHA-256 UTF-8 domain `POS-PARFUM-PAIRING-V2\n` + canonical 16 field pertama. Ambil 4 byte pertama sebagai unsigned big-endian, modulo 100.000.000, format 8 digit.
- Device menandatangani canonical 17 field pertama (termasuk pairing_code), tanpa field signature. Admin wajib memverifikasi proof-of-possession dan pairing code.
- Idempotency digest memasukkan semua field bertanda tangan termasuk pairing_code, tetapi mengecualikan byte ECDSA signature yang bersifat nondeterministik.
- Admin menampilkan pairing code; POS juga menampilkannya. Operator wajib membandingkan sebelum menekan aksi pengikatan. Mismatch membatalkan proses.
- Admin menyimpan SPKI perangkat pada `devices.signing_public_key_spki_b64`. Perubahan key ditolak; pemindahan/pergantian perangkat harus melalui proses revoke/transfer eksplisit.

### QR Response Admin

**Jika entitlement CENTRAL_CATALOG aktif**, wire memakai `POSQR-RES|v2|<canonical-payload-base64url>|<signature-base64url>`. Urutan 16 field lisensi wajib diikuti 8 field envelope berikut:
1. `envelope_version`
2. `admin_ephemeral_public_key_spki_b64url`
3. `salt_b64url`
4. `iv_b64url`
5. `ciphertext_with_tag_b64url`
6. `catalog_version`
7. `catalog_asset_sha256`
8. `key_fingerprint_sha256`

- Signature ECDSA P-256/SHA-256 Admin melindungi seluruh canonical response termasuk envelope.
- Admin memakai kunci AES-256 katalog yang tertanam hanya pada APK Admin dan hanya sementara di memori. Kunci plaintext tidak pernah dimasukkan ke QR, database, backup, atau log.
- Envelope mengikat product, tenant, device, request, challenge, fingerprint signing key perangkat, versi katalog, dan SHA-256 aset katalog.
- POS memverifikasi signature Admin, request/challenge, tenant/device, expiry, sequence, entitlement, metadata katalog, fingerprint kunci, dan GCM tag sebelum menerapkan aktivasi.
- POS membuka envelope memakai private ECDH request yang masih tersimpan di Android Keystore. Private key baru dihapus setelah transaksi aktivasi berhasil commit. Jika unwrap, penyimpanan key, atau transaksi gagal, aktivasi tidak boleh dianggap berhasil; key yang sudah sempat disimpan dibersihkan sebagai kompensasi dan private ECDH dipertahankan agar response yang sama dapat dicoba ulang.
- Kunci katalog disimpan melalui penyimpanan terenkripsi yang terikat Android Keystore; buffer shared secret, HKDF key, dan plaintext key dibersihkan best-effort.

**Jika entitlement CENTRAL_CATALOG tidak aktif**, Admin mengirim response v1 biasa tanpa envelope dan tanpa `catalog_key_b64`. POS hanya menerima response v1 untuk request v2 bila response tidak memberikan entitlement katalog pusat. Jika entitlement katalog aktif, response v1 tanpa envelope ditolak. Build Release selalu menolak `catalog_key_b64` plaintext; dukungan plaintext hanya untuk simulasi DEBUG.

### Profil kriptografi normatif

- Curve: NIST P-256 / `secp256r1`; public key: X.509 SubjectPublicKeyInfo DER, Base64URL tanpa padding.
- Signature request dan response: ECDSA/SHA-256, DER, Base64URL tanpa padding.
- Canonical bytes: length-prefixed UTF-8 dengan urutan field eksplisit di atas.
- ECDH: POS request-specific key × Admin ephemeral response key.
- HKDF: RFC 5869 HKDF-SHA256; salt 32 byte; info UTF-8 `POS-CATALOG-KEY-WRAP-V2\n` + canonical context bytes; output 32 byte.
- AAD/context order: `envelope_version`, `product_id`, `tenant_id`, `device_id`, `request_id`, `challenge_id`, `device_signing_key_fingerprint_sha256`, `catalog_version`, `catalog_asset_sha256`.
- AES-256-GCM: IV 12 byte, tag 128 bit, plaintext tepat 32 byte catalog key. Semua ukuran, encoding, fingerprint, versi, curve, dan tag diverifikasi fail-closed.

### Retry, penyimpanan, dan batas produk

- Retry request yang sama idempotent: Admin mengembalikan canonical response dan signature tersimpan yang sama; tidak membuat subscription duration atau sequence baru. Snapshot lisensi boleh menyimpan canonical payload Base64URL karena isinya hanya claim dan ciphertext envelope, bukan plaintext key.
- Jika POS belum berhasil commit, private ECDH request tetap tersedia untuk membuka response yang sama. Setelah commit sukses, private ECDH dihapus.
- Tidak ada QR kedua, provisioning artifact, import file, atau fallback plaintext.
- Laundry adapter tetap `DISABLED_PENDING_CONTRACT`.
- Urutan UI: POS tampilkan QR Request + pairing code → Admin scan dan validasi → operator cocokkan pairing code → Admin tampilkan satu QR Response → POS tempel/pindai response satu kali → aktivasi dan katalog diterapkan sesuai entitlement.

Status: implementasi lintas repository sedang diverifikasi melalui CI dan uji perangkat fisik.
