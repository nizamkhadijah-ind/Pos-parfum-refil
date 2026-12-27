# 03 — DATABASE SCHEMA
# POS-PARFUM-REFILL

**Status:** Konsolidasi Fase 2 — mengikuti PRD sebagai sumber kebenaran utama.  
**Database:** SQLite melalui Room pada aplikasi POS Android.  
**Cakupan:** Database lokal POS per tenant. Database Platform Administrator terpisah.

## 1. Hierarki dan Prinsip

1. `docs/01-PRD.md` adalah sumber kebenaran utama kebutuhan, aturan bisnis, batas MVP, dan user flow. Jika dokumen teknis ini berbeda dengan PRD, PRD yang berlaku dan dokumen teknis harus diperbaiki.
2. Keputusan teknis Fase 2 yang telah disetujui berlaku sepanjang tidak mengubah aturan bisnis atau scope PRD.
3. Offline-first, satu tenant dan satu perangkat POS aktif pada MVP. Multi-device/sinkronisasi bukan bagian MVP atau MVP Lanjutan; hanya kandidat V2 opsional paling akhir (T20) setelah kebutuhan dan desain disetujui.
4. Semua tabel domain tenant memiliki `tenant_id NOT NULL`; relasi tenant-scoped memakai composite foreign key agar data lintas tenant tidak dapat tertaut.
5. UUID TEXT sebagai primary key. Nomor transaksi/pembelian adalah nomor tampilan terpisah.
6. Uang transaksi dan total biaya batch/alokasi menggunakan INTEGER Rupiah. Volume cairan menggunakan INTEGER ml bulat; jumlah barang menggunakan INTEGER unit. Biaya modal per ml/per unit boleh disimpan sebagai integer skala tetap dengan faktor eksplisit `COST_SCALE = 1_000_000` mikro-Rupiah per Rupiah; jangan memakai floating point biner untuk nilai finansial.
7. Waktu disimpan sebagai INTEGER epoch milliseconds UTC. Boolean INTEGER 0/1. Enum dibatasi CHECK/validasi domain.
8. Histori transaksi, pembayaran, stok, refund, dan audit tidak dihapus/ditimpa. Koreksi memakai reversal/adjustment.
9. Database server, HTTP API remote, payment gateway, dan sinkronisasi multi-device bukan bagian MVP Utama.
10. Database POS wajib terenkripsi saat tersimpan. Kunci database dilindungi Android Keystore. Private signing key Platform Administrator tidak pernah berada di POS.
11. Recovery key OWNER dibuat saat setup, ditampilkan satu kali dan disimpan OWNER secara offline; recovery key tidak disimpan dalam database atau file backup.
12. Tabel yang ditandai MVP Lanjutan tidak boleh menjadi prasyarat transaksi MVP Utama. Tabel V2 tidak dibuat sebagai placeholder.

## 2. Konvensi Kolom dan Integritas Umum

- Setiap tabel tenant-scoped memakai `id TEXT PRIMARY KEY`, `tenant_id TEXT NOT NULL`, dan timestamp sesuai kebutuhan.
- Setiap tabel tenant-scoped yang menjadi target relasi menyediakan `UNIQUE(tenant_id,id)`.
- Foreign key SQLite wajib aktif. Relasi tenant-scoped menggunakan `FOREIGN KEY(tenant_id, related_id) REFERENCES related_table(tenant_id,id)`.
- Kolom total uang/biaya: INTEGER Rupiah. Kolom biaya satuan `*_scaled`: INTEGER mikro-Rupiah per satuan dasar dengan `COST_SCALE = 1_000_000`; kolom ini tidak boleh diperlakukan sebagai total Rupiah.
- Kolom volume: INTEGER ml; tidak menerima pecahan.
- Kolom kuantitas unit: INTEGER.
- Semua status memiliki nilai enum eksplisit; transisi status divalidasi di domain layer.
- Data sensitif kredensial hanya berupa hash KDF, salt, dan parameter KDF. Jangan menyimpan PIN/password plaintext, recovery key, private key, token, atau secret di tabel/log/audit.

## 3. Identitas, Tenant, Pengguna, Perangkat, dan Lisensi

### 3.1 tenant
- `id` TEXT PK; `tenant_code` TEXT UNIQUE NOT NULL; `store_name` TEXT NOT NULL; `owner_name` TEXT NOT NULL; `whatsapp` TEXT NOT NULL; `status` TEXT NOT NULL; `registered_at` INTEGER NOT NULL; `created_at`, `updated_at`.
- Status tenant terpisah dari status lisensi. Tenant ID permanen dan immutable. Tidak menyimpan versi skema database.

### 3.2 store_profile
- `id`, `tenant_id` UNIQUE NOT NULL; `store_address` TEXT NULL; `store_phone` TEXT NULL; `store_whatsapp` TEXT NULL; `receipt_store_name` TEXT NULL; `created_at`, `updated_at`.
- Relasi 1:1 dengan tenant. Alamat/nomor struk dapat kosong sesuai PRD.

### 3.3 app_user
- `id`, `tenant_id`; `display_name` TEXT NOT NULL; `role` TEXT CHECK OWNER/CASHIER; `is_active` INTEGER; `created_at`, `updated_at`.
- Minimal satu OWNER aktif harus selalu ada.

### 3.4 user_credential
- `id`, `tenant_id`; `user_id`; `pin_hash` BLOB NOT NULL; `salt` BLOB NOT NULL; `kdf_name` TEXT; `kdf_parameters` TEXT; `failed_attempts` INTEGER; `locked_until` INTEGER NULL; `updated_at`.
- Satu credential aktif per user. PIN minimal 6 digit sesuai PRD. Hash/KDF dengan salt; tidak ada PIN universal/bawaan.

### 3.5 user_permission
- `id`, `tenant_id`; `user_id`; `permission_code` TEXT; `is_allowed` INTEGER; `updated_by`; `updated_at`.
- Default deny. OWNER-only permission tidak boleh diberikan kepada CASHIER melalui override.

### 3.6 device_binding
- `id`, `tenant_id`; `device_fingerprint` TEXT; `binding_status` TEXT; `bound_at`; `revoked_at` NULL; `authorization_reference` TEXT; `created_at`.
- MVP Utama maksimal satu perangkat aktif per tenant. Perangkat baru/perpindahan memerlukan otorisasi Platform Administrator melalui QR. Restore backup tidak mengaktifkan perangkat baru.

### 3.7 license_state
- `id`, `tenant_id`; `plan_code`; `subscription_status`; `demo_started_at`; `demo_expires_at`; `paid_period_started_at`; `paid_period_expires_at`; `grace_expires_at`; `recovery_mode` INTEGER; `last_verified_at`; `last_trusted_time`; `last_sequence`; `last_payload` BLOB; `last_signature` BLOB; `clock_anomaly` INTEGER; `updated_at`.
- Menyimpan status/masa lisensi terakhir yang berhasil diverifikasi dan data validasi QR. Challenge/sequence yang sudah dipakai disimpan pada tabel terpisah atau metadata replay yang memiliki UNIQUE constraint. Tidak menyimpan private signing key.
- Aturan demo 14 hari, paket, grace period 30 hari, Recovery Mode, entitlement, dan transaksi terkunci mengikuti PRD; database tidak mengubah aturan tersebut.

### 3.8 used_license_challenge
- `id`, `tenant_id`; `challenge_id` TEXT; `sequence_number` INTEGER; `used_at` INTEGER; `payload_hash` TEXT.
- UNIQUE tenant + challenge dan tenant + sequence untuk mencegah QR replay.

## 4. Katalog, Produk, Inventori, dan Harga

### 4.1 central_catalog_item (asset tertanam read-only; bukan tabel tenant Room)
- Dataset asset memiliki `id` UUID permanen, `central_catalog_code` PMTX sekunder, 11 field katalog, dan `catalog_version`; tidak memiliki `tenant_id`/`downloaded_at`.
- UUID ditetapkan melalui manifest stabil antarversi; PMTX bukan PK/FK. Asset read-only dan tidak disalin per tenant. Field opsional boleh kosong.

### 4.2 product_catalog
- `id`, `tenant_id`; `product_type` TEXT CHECK FRAGRANCE/SEED/BOTTLE/PERFUME_BAG/ACCESSORY/MATERIAL; `product_name` TEXT NOT NULL; `brand` TEXT NULL; `is_active` INTEGER; `created_at`, `updated_at`.
- Identitas produk operasional toko. Master yang pernah dipakai transaksi hanya dapat dinonaktifkan, bukan dihapus.

### 4.3 local_fragrance_profile
- `id`, `tenant_id`; `product_id` TEXT NOT NULL; `central_catalog_item_id` TEXT NULL (UUID referensi ke asset tertanam); `is_active` INTEGER. Profile hanya untuk status/atribut operasional lokal yang benar-benar diperlukan; informasi fragrance pusat dibaca dari asset `central_catalog_item`.
- Data operasional/kustomisasi toko terpisah dari sumber pusat. Pembaruan katalog pusat tidak boleh menimpa data lokal. Satu profile terkait satu product operasional.

### 4.4 inventory_item
- `id`, `tenant_id`; `product_id` TEXT NULL; `item_name` TEXT NOT NULL; `inventory_category` TEXT CHECK SEED/ALCOHOL/DPG/FIXATIVE/METANOL/BOTTLE/PERFUME_BAG/ACCESSORY/OTHER; `unit_type` TEXT CHECK ML/UNIT; `is_recipe_component` INTEGER; `is_active` INTEGER; `created_at`, `updated_at`.
- Setiap aroma bibit dan setiap bahan inventori memiliki saldo terpisah. Metanol dan fixative dapat menjadi bahan inventori. Supplier bukan atribut tetap item.

### 4.5 item_pricing
- `id`, `tenant_id`; `product_id` TEXT NULL; `inventory_item_id` TEXT NULL; `price_type` TEXT CHECK SEED_SELL_PER_ML/MATERIAL_SELL_PER_ML/UNIT_SELL; `sell_price` INTEGER NOT NULL; `effective_from` INTEGER; `effective_until` INTEGER NULL; `is_active` INTEGER; `created_at`.
- Tepat satu target product/inventory item sesuai price_type. Harga bibit per ml, harga jual per ml bahan (termasuk alkohol/DPG/fixative jika ditagihkan), dan harga jual per unit barang pendukung disimpan sebagai harga toko. Nilai 0 berarti gratis untuk bahan yang dapat ditagihkan. Harga modal pembelian tidak disimpan di sini. Riwayat efektif mencegah perubahan harga mengubah transaksi lama.
- Harga refill dihitung dari volume bibit × harga jual bibit/ml ditambah bahan yang memang ditagihkan sesuai konfigurasi toko. Tidak ada harga parfum berbasis ukuran botol.

### 4.6 methanol_wash_config (MVP Utama)
- `id`, `tenant_id` UNIQUE NOT NULL; `enabled` INTEGER CHECK 0/1; `ml_per_bottle` INTEGER NOT NULL CHECK >= 0; `updated_by` TEXT; `created_at`; `updated_at`.
- Satu konfigurasi per tenant, dikelola OWNER. `enabled=0` menonaktifkan pilihan cuci botol untuk KASIR. Jika aktif, `ml_per_bottle` wajib > 0. Tidak ada kolom harga jual/biaya layanan karena cuci botol selalu gratis bagi pelanggan.

## 5. Resep dan Batas Pemakaian

### 5.1 refill_recipe
- `id`, `tenant_id`; `recipe_name` TEXT; `version_number` INTEGER; `is_active` INTEGER; `created_by`; `created_at`.
- Perubahan resep membuat versi baru. Versi yang telah dipakai transaksi tidak ditimpa/dihapus.

### 5.2 recipe_component
- `id`, `tenant_id`; `recipe_id`; `inventory_item_id`; `percentage` INTEGER CHECK 0..100; `component_order` INTEGER.
- Total persentase seluruh komponen aktif pada resep harus tepat 100. Integer persen tanpa desimal. Bahan yang tidak digunakan dapat tidak dimasukkan atau bernilai 0 sesuai validasi domain. Resep bibit murni diperbolehkan.
- Volume hasil disimpan integer ml. Hitung presisi internal lalu Largest Remainder; total hasil harus tepat sama dengan volume aktual. Tie-breaker memakai urutan komponen resep.

### 5.3 cashier_usage_limit
- `id`, `tenant_id`; `inventory_item_id`; `max_ml_per_sale_line` INTEGER; `is_active` INTEGER; `updated_by`; `updated_at`.
- Batas dihitung per bahan untuk setiap refill/baris pemakaian, bukan total gabungan bahan. Pemakaian di atas batas memerlukan otorisasi OWNER sesuai alur yang benar-benar ditetapkan PRD.

### 5.4 stock_usage_approval
- `id`, `tenant_id`; `request_reference`; `inventory_item_id`; `requested_ml` INTEGER; `cashier_user_id`; `status` TEXT CHECK PENDING/APPROVED/REJECTED; `decided_by` NULL; `decided_at` NULL; `reason` TEXT NULL; `created_at`.
- MVP Utama. Batas diperiksa per bahan per sale line refill. Pending tidak mengurangi stok; persetujuan OWNER hanya mengatasi batas kasir dan tidak mengesahkan stok kurang. Keputusan dicatat audit.

## 6. Supplier, Pembelian, Batch, dan Stok

### 6.1 supplier
- `id`, `tenant_id`; `supplier_name` TEXT NOT NULL; `contact` TEXT NULL; `notes` TEXT NULL; `is_active` INTEGER.
- Opsional. PRD mengizinkan nama pemasok manual/kosong; penggunaan master supplier tidak boleh membuat supplier wajib.

### 6.2 purchase
- `id`, `tenant_id`; `purchase_number` TEXT; `supplier_id` TEXT NULL; `supplier_name_snapshot` TEXT NULL; `purchase_at` INTEGER; `additional_cost` INTEGER DEFAULT 0; `notes` TEXT NULL; `created_by`; `created_at`; `status` TEXT.
- Satu nota dapat memiliki banyak baris. Supplier opsional. Harga beli yang dicatat sudah net setelah negosiasi/potongan; tidak ada tabel diskon pemasok.

### 6.3 purchase_line
- `id`, `tenant_id`; `purchase_id`; `inventory_item_id`; `quantity` INTEGER; `unit_type` TEXT; `purchase_price_total` INTEGER; `allocated_additional_cost` INTEGER; `acquisition_cost_total` INTEGER; `created_at`.
- Quantity > 0. Biaya tambahan langsung dialokasikan proporsional terhadap nilai pembelian baris; pembulatan Rupiah harus direkonsiliasi agar jumlah alokasi tepat sama dengan biaya tambahan nota.

### 6.3.1 purchase_correction
- `id`, `tenant_id`; `purchase_id`; `correction_number` TEXT; `reason` TEXT NOT NULL; `status` TEXT CHECK APPLIED/REJECTED; `old_supplier_snapshot` TEXT NULL; `new_supplier_snapshot` TEXT NULL; `old_notes` TEXT NULL; `new_notes` TEXT NULL; `created_by`; `created_at`; `applied_at` INTEGER NULL.
- Satu record mewakili satu pengajuan koreksi terhadap nota yang sudah tersimpan. Record sumber `purchase` dan `purchase_line` tidak pernah diubah atau dihapus. Koreksi yang ditolak tetap tersimpan sebagai histori dengan alasan/status; koreksi yang diterapkan harus atomik.

### 6.3.2 purchase_correction_line
- `id`, `tenant_id`; `purchase_correction_id`; `purchase_line_id`; `inventory_batch_id`; `field_code` TEXT CHECK QUANTITY/PURCHASE_PRICE_TOTAL; `old_value` TEXT; `new_value` TEXT; `quantity_delta` INTEGER DEFAULT 0; `consumed_quantity_snapshot` INTEGER; `remaining_quantity_before` INTEGER; `remaining_quantity_after` INTEGER; `remaining_inventory_value_delta` INTEGER DEFAULT 0; `consumed_cogs_delta` INTEGER DEFAULT 0; `ledger_id` TEXT NULL; `created_at`.
- `remaining_inventory_value_delta` dan `consumed_cogs_delta` adalah delta Rupiah bertanda (+/-). Keduanya dihitung dari perubahan biaya perolehan yang dikoreksi, dialokasikan antara kuantitas yang masih tersisa dan kuantitas yang telah terpakai; jumlahnya harus merekonsiliasi total dampak nilai koreksi. Batch cost awal dan alokasi historis tetap immutable.
- Metadata supplier/catatan adalah milik header nota dan hanya disimpan pada `purchase_correction`; jangan membuat baris koreksi batch untuk metadata nota. Baris koreksi hanya untuk kuantitas dan harga beli total yang berdampak pada satu purchase line/batch.
- Setiap baris menyimpan nilai sebelum/sesudah dan dampak koreksi. Kuantitas terkoreksi tidak boleh lebih kecil dari kuantitas yang sudah terpakai. Pengurangan/pengembalian stok yang sah diposting melalui ledger append-only; perubahan nilai HPP bagian yang telah terpakai dicatat sebagai `consumed_cogs_delta`, bukan dengan menulis ulang alokasi/penjualan historis. Perubahan nilai stok tersisa dicatat sebagai `remaining_inventory_value_delta`; nilai modal asli pada batch dan histori alokasi tetap utuh.
- Koreksi item inventori pada purchase line tidak didukung; jika item salah, koreksi nota ditolak dan OWNER melakukan proses pembalik/penyesuaian stok yang terpisah lalu mencatat penerimaan yang benar. Semua baris koreksi dan ledger terkait harus satu transaksi atomik.

### 6.4 inventory_batch
- `id`, `tenant_id`; `inventory_item_id`; `purchase_line_id` TEXT NULL; `source_stock_adjustment_id` TEXT NULL; `received_at`; `expiry_date` INTEGER NULL; `initial_quantity` INTEGER; `remaining_quantity` INTEGER; `unit_type`; `acquisition_cost_total` INTEGER Rupiah; `unit_cost_scaled` INTEGER mikro-Rupiah per satuan dasar; `remaining_acquisition_cost_total` INTEGER Rupiah; `created_at`.
- Tepat satu sumber batch wajib terisi: `purchase_line_id` untuk penerimaan pembelian atau `source_stock_adjustment_id` untuk penyesuaian IN. Gunakan CHECK XOR dan composite foreign key tenant-scoped; keduanya tidak boleh terisi bersamaan atau sama-sama NULL. Batch penyesuaian IN berdiri sendiri, bukan nota/purchase palsu. `acquisition_cost_total` dan `unit_cost_scaled` tetap immutable; `remaining_acquisition_cost_total` mengikuti alokasi FIFO dan koreksi biaya yang sah.
- `acquisition_cost_total` dan `unit_cost_scaled` adalah snapshot biaya awal immutable. `unit_cost_scaled = floor(acquisition_cost_total × COST_SCALE / initial_quantity)` memakai integer arithmetic; sisa pembagian tetap berada pada total biaya batch dan tidak boleh hilang.
- `remaining_acquisition_cost_total` adalah nilai modal efektif tersisa dalam Rupiah; awalnya sama dengan `acquisition_cost_total`, dikurangi `allocated_cost_total` FIFO aktual dan disesuaikan dengan `remaining_inventory_value_delta` saat koreksi harga. Alokasi parsial: `allocated_cost_total = floor(remaining_acquisition_cost_total × quantity_to_allocate / remaining_quantity_before)`; alokasi terakhir saat seluruh sisa kuantitas habis mengambil seluruh `remaining_acquisition_cost_total` agar nilai akhirnya tepat 0. Pembulatan integer ini deterministik; jangan gunakan Float/Double. `unit_cost_scaled` adalah rate presisi, bukan sumber total biaya yang dijumlahkan. FIFO berdasarkan received_at tertua lalu id deterministik.

### 6.5 inventory_ledger
- `id`, `tenant_id`; `inventory_item_id`; `batch_id` NULL; `movement_type` TEXT CHECK PURCHASE_IN/PURCHASE_CORRECTION/SALE_OUT/REFILL_USE/WASH_USE/ADJUSTMENT_IN/ADJUSTMENT_OUT/NON_SALE_OUT/REFUND_RETURN/REVERSAL; `quantity_delta` INTEGER; `reference_type` TEXT; `reference_id` TEXT; `reason_category` TEXT NULL; `reason` TEXT NULL; `actor_user_id`; `occurred_at`; `idempotency_key` TEXT.
- Append-only. Saldo dihitung/diturunkan dari ledger dan rekonsiliasi batch. Stok tidak boleh negatif. Setiap perubahan memiliki aktor, waktu, alasan, referensi, dan idempotency key.

### 6.6 stock_batch_allocation
- `id`, `tenant_id`; `inventory_ledger_id`; `batch_id`; `quantity` INTEGER; `allocated_cost_total` INTEGER Rupiah; `created_at`.
- Menghubungkan setiap konsumsi/pengeluaran ke batch FIFO. `allocated_cost_total` adalah biaya total alokasi dalam Rupiah integer, dihitung dari `remaining_acquisition_cost_total` dan `remaining_quantity` sebelum konsumsi dengan rumus integer yang ditetapkan pada `inventory_batch`; keduanya dikurangi atomik. Konsumsi terakhir mengalokasikan seluruh nilai modal tersisa agar saldo biaya batch menjadi 0. Total seluruh `allocated_cost_total` per batch harus sama dengan biaya awal ditambah delta koreksi stok tersisa, tanpa menghitung `consumed_cogs_delta` dua kali.

### 6.7 stock_adjustment
- `id`, `tenant_id`; `inventory_item_id`; `batch_id` NULL; `adjustment_direction` TEXT CHECK IN/OUT; `quantity` INTEGER; `acquisition_cost_total` INTEGER Rupiah NOT NULL; `reason_category` TEXT CHECK DAMAGED/LOST/EXPIRED/RECORDING_ERROR/OTHER; `reason_detail` TEXT NOT NULL; `approved_by`; `created_by`; `created_at`; `ledger_id`.
- IN wajib memiliki `acquisition_cost_total > 0` dan membuat satu `inventory_batch` baru dengan `source_stock_adjustment_id` menunjuk adjustment; `initial_quantity=remaining_quantity=quantity`, `acquisition_cost_total=remaining_acquisition_cost_total`, serta `unit_cost_scaled=floor(acquisition_cost_total × COST_SCALE / quantity)`. OUT wajib memiliki `acquisition_cost_total=0`, menggunakan alokasi FIFO pada batch yang tersedia, dan tidak membuat batch baru. Nilai biaya batch adalah Rupiah integer; jangan menyimpan nilai total dalam skala mikro-Rupiah.
- OWNER-only dan autentikasi PIN. DAMAGED/LOST/EXPIRED hanya OUT; RECORDING_ERROR/OTHER dapat IN/OUT sesuai validasi PRD. IN/OUT wajib membuat ledger append-only dan perubahan batch/alokasi biaya dalam transaksi atomik. Histori asal tidak diubah.

### 6.8 stock_opname / stock_opname_line (MVP Lanjutan)
- `stock_opname`: `id`, `tenant_id`, `started_at`, `completed_at`, `status`, `created_by`, `approved_by`, `approved_at`, `reason`.
- `stock_opname_line`: `id`, `tenant_id`, `stock_opname_id`, `inventory_item_id`, `system_quantity_snapshot`, `physical_quantity`, `variance`, `reconciled_quantity`.
- Snapshot stok saat mulai; selisih tidak otomatis diterapkan. OWNER menyetujui adjustment. Opname offline harus merekonsiliasi ledger setelah snapshot agar transaksi berikutnya tidak tertimpa.

### 6.9 non_sale_stock_out (MVP Lanjutan)
- `id`, `tenant_id`; `inventory_item_id`; `quantity`; `reason_category` TEXT; `reason_detail` TEXT; `requested_by`; `approved_by`; `approved_at`; `ledger_id`.
- Pengeluaran nonpenjualan wajib alasan dan persetujuan OWNER. Jangan membuat pengeluaran stok informal tanpa ledger.

## 7. Keranjang, Checkout, Transaksi, dan Pembayaran

### 7.1 cart
- `id`, `tenant_id`; `cashier_user_id`; `status` TEXT CHECK OPEN/CHECKOUT_PROCESSING/COMPLETED/CANCELLED; `created_at`; `updated_at`.
- Cart/draft dapat diubah/dibatalkan sebelum checkout final.

### 7.2 cart_line
- `id`, `tenant_id`; `cart_id`; `line_order`; `item_type` TEXT CHECK REFILL/PURE_SEED/BOTTLE/PERFUME_BAG/ACCESSORY; `product_id`; `inventory_item_id` NULL; `quantity` INTEGER; `unit_type`; `unit_price_snapshot` INTEGER; `subtotal` INTEGER; `recipe_id` NULL; `container_capacity_ml` NULL; `actual_fill_ml` NULL; `methanol_wash_enabled` INTEGER DEFAULT 0; `methanol_wash_service_code` TEXT NULL; `methanol_wash_service_name_snapshot` TEXT NULL; `methanol_wash_ml_per_bottle_snapshot` INTEGER NOT NULL DEFAULT 0; `methanol_wash_bottle_count_snapshot` INTEGER NOT NULL DEFAULT 0; `methanol_wash_total_ml_snapshot` INTEGER NOT NULL DEFAULT 0; `customer_label` NULL; `created_at`.
- Snapshot layanan cuci metanol hanya terisi ketika `methanol_wash_enabled=1`. `service_code` dan nama layanan mengidentifikasi layanan; takaran per botol, jumlah botol, dan total ml adalah snapshot pada saat dipilih/ditambahkan. `total_ml` harus sama dengan `ml_per_bottle_snapshot × bottle_count_snapshot`; saat tidak dipilih, seluruh field snapshot harus NULL/kosong atau 0 sesuai tipe dan constraint implementasi. Perubahan `methanol_wash_config` oleh OWNER tidak boleh mengubah cart line yang sudah tersimpan; perubahan kuantitas cart line menghitung ulang jumlah botol/total ml menggunakan takaran snapshot lama. Data ini belum mengurangi/mereservasi stok dan belum membuat ledger; posting konsumsi hanya pada T09 checkout atomik.
- Satu botol refill adalah satu sale line. Volume aktual > 0 dan tidak melebihi kapasitas. Harga yang dikunci saat masuk keranjang tidak berubah oleh update harga berikutnya. Pelanggan boleh tidak dipilih (Pelanggan Umum).

### 7.3 checkout_attempt
- `id`, `tenant_id`; `cart_id`; `idempotency_key` TEXT UNIQUE; `payload_hash` TEXT; `status` TEXT CHECK PROCESSING/NEEDS_VERIFICATION/SUCCEEDED/FAILED/CANCELLED; `result_transaction_id` NULL; `error_code` NULL; `created_at`; `updated_at`.
- Retry memakai ID yang sama. Payload berbeda pada key sama ditolak. Status tidak pasti tetap PROCESSING/NEEDS_VERIFICATION sampai dapat dipastikan; tidak membuat transaksi/payment/stock movement duplikat. Selama belum pasti, checkout cart yang sama tidak boleh dikirim ulang sebagai transaksi baru.

### 7.4 sale_transaction
- `id`, `tenant_id`; `transaction_number` TEXT; `cart_id`; `checkout_attempt_id`; `customer_id` NULL; `customer_member_number_snapshot` TEXT NULL; `customer_name_snapshot` TEXT NULL; `customer_contact_snapshot` TEXT NULL; `cashier_user_id`; `cashier_name_snapshot` TEXT NOT NULL; `store_name_snapshot` TEXT NOT NULL; `store_address_snapshot` TEXT NULL; `store_phone_snapshot` TEXT NULL; `status` TEXT CHECK SETTLED/CANCELLED/REFUNDED/PARTIALLY_REFUNDED; `gross_total` INTEGER; `discount_total` INTEGER; `grand_total` INTEGER; `settled_at`; `created_at`.
- Nomor prefix TRX unik per tenant. Detail pelanggan opsional. Snapshot historis tidak berubah. Pembatalan kasir hanya sebelum checkout/settlement berhasil. Transaksi settled hanya dikoreksi melalui refund OWNER.

### 7.5 sale_line
- `id`, `tenant_id`; `transaction_id`; `source_cart_line_id`; `line_order`; `item_type`; `product_id` NULL; `item_name_snapshot`; `quantity`; `unit_type`; `unit_price_snapshot`; `subtotal`; `discount_allocated`; `net_total`; `created_at`.
- Diskon transaksi dialokasikan proporsional dengan Largest Remainder dan disimpan per item. Refund parsial memakai snapshot alokasi ini, bukan hitung ulang.

### 7.6 sale_line_component
- `id`, `tenant_id`; `sale_line_id`; `recipe_id` NULL; `recipe_version` NULL; `inventory_item_id`; `component_name_snapshot`; `percentage_snapshot` INTEGER; `quantity_ml` INTEGER; `sell_price_per_ml_snapshot` INTEGER Rupiah/ml; `billed_amount` INTEGER Rupiah; `unit_cost_scaled_snapshot` INTEGER mikro-Rupiah/ml (`COST_SCALE=1_000_000`); `cost_amount` INTEGER Rupiah; `component_order`.
- Menyimpan snapshot resep, bahan, persentase, volume bulat aktual, harga jual/ml yang berlaku, jumlah ditagihkan (0 bila gratis), dan HPP Rupiah yang berasal dari alokasi FIFO; snapshot rate scaled tidak dijumlahkan sebagai total biaya. Total volume komponen tepat sama dengan volume aktual refill. Komponen gratis tetap mengurangi stok dan masuk HPP.

### 7.7 sale_line_service (MVP Utama)
- `id`, `tenant_id`; `sale_line_id`; `service_code` TEXT; `service_name_snapshot` TEXT; `inventory_item_id` (METANOL); `bottle_count` INTEGER; `ml_per_bottle` INTEGER; `total_ml` INTEGER; `unit_cost_scaled_snapshot` INTEGER mikro-Rupiah/ml (`COST_SCALE=1_000_000`); `cost_amount` INTEGER Rupiah.
- Mencatat pilihan cuci botol per sale line yang dipilih KASIR. Takaran tetap ml/botol disnapshot dari `methanol_wash_config`; total metanol = ml/botol × jumlah botol terpilih. Tidak ada `service_price_per_bottle` atau `total_charge`: cuci botol selalu gratis dan tidak menambah grand total. Volume metanol dan HPP hanya data internal, bukan informasi yang ditampilkan pada halaman pembayaran pelanggan. T09 memposting konsumsi metanol terpisah dari resep melalui inventory_ledger dan stock_batch_allocation FIFO secara atomik; T07 tidak mengurangi atau mereservasi stok.

### 7.8 payment
- `id`, `tenant_id`; `transaction_id`; `method` TEXT CHECK CASH/TRANSFER/QRIS; `amount` INTEGER; `reference_note` TEXT NULL; `status` TEXT CHECK RECORDED/CONFIRMED/REFUNDED/PARTIALLY_REFUNDED; `recorded_by`; `recorded_at`.
- Pembayaran campuran memakai beberapa baris. Total pembayaran harus sama dengan grand_total sebelum transaksi final. **Transfer/QRIS pada MVP dicatat manual oleh kasir; tidak ada verifikasi otomatis bank/QRIS atau payment gateway.** Status dan otorisasi harus mengikuti PRD; skema tidak boleh menambahkan persetujuan OWNER sebagai syarat baru tanpa perubahan PRD.

## 8. Diskon, Promosi, Kas, dan Refund

### 8.1 discount_policy (MVP Utama — diskon dasar)
- `id`, `tenant_id`; `name`; `discount_type` TEXT CHECK FIXED/PERCENTAGE; `value` INTEGER; `conditions_json` TEXT; `starts_at`; `ends_at`; `is_active`; `created_by`; `created_at`.
- OWNER-only untuk membuat/mengubah/menonaktifkan policy. `conditions_json` wajib menyimpan cakupan item sasaran (daftar UUID parfum/item atau penanda seluruh item yang didukung), beserta syarat policy lain yang memang ditetapkan OWNER; jangan menambahkan syarat bisnis yang belum disepakati.
- KASIR boleh memilih tepat satu policy yang ditampilkan sistem sebagai eligible pada checkout. Domain wajib memvalidasi ulang status aktif, periode, syarat, dan kecocokan item sasaran sebelum menghitung diskon. Diskon hanya dihitung atas subtotal item yang memenuhi sasaran; tidak boleh membuat total negatif. Nilai dan cakupan yang diterapkan disnapshot.

### 8.2 discount_application (MVP Utama)
- `id`, `tenant_id`; `transaction_id`; `discount_policy_id` NULL; `policy_name_snapshot` TEXT; `discount_type_snapshot` TEXT CHECK FIXED/PERCENTAGE; `value_snapshot` INTEGER; `conditions_snapshot` TEXT NULL; `actual_discount` INTEGER; `created_at`.
- Menyimpan policy dasar yang benar-benar diterapkan pada transaksi. Snapshot nama, tipe, nilai, kondisi, dan manfaat aktual tidak berubah saat OWNER mengedit/menonaktifkan policy. Diskon transaksi dialokasikan ke sale_line melalui `discount_allocated` dengan Largest Remainder.

### 8.3 promotion_rule / promotion_application (MVP Lanjutan)
- `promotion_rule`: `id`, `tenant_id`, `name`, `promotion_type`, `conditions_json`, `benefit_json`, `priority`, `stacking_policy`, `quota`, `starts_at`, `ends_at`, `is_active`.
- `promotion_application`: `id`, `tenant_id`, `transaction_id`, `promotion_rule_id`, `promotion_name_snapshot`, `type_snapshot`, `conditions_snapshot`, `benefit_snapshot`, `actual_discount`, `reward_reference`.
- Mengakomodasi diskon nominal/persen, produk/aroma terpilih, gratis refill/parfum, bonus aroma, hadiah minimum pembelian, bundling, poin dan reward. Default tidak ditumpuk; sistem memilih manfaat terbaik kecuali OWNER menentukan prioritas/kombinasi. Snapshot tidak berubah.

### 8.3 cash_session
- `id`, `tenant_id`; `cashier_user_id`; `opened_at`; `opening_cash` INTEGER; `closed_at` NULL; `physical_cash` NULL; `expected_cash` NULL; `variance` NULL; `variance_reason` NULL; `status` TEXT CHECK OPEN/CLOSED.
- Satu sesi per kasir dan sesi harus ditutup sebelum kasir berganti. Kas fisik hanya mencakup CASH, modal awal, kas masuk/keluar dan refund tunai; transfer/QRIS tidak dihitung.

### 8.4 cash_movement
- `id`, `tenant_id`; `cash_session_id`; `direction` TEXT CHECK IN/OUT; `category` TEXT; `amount` INTEGER; `reason` TEXT; `actor_user_id`; `approved_by` NULL; `occurred_at`; `reference_type` NULL; `reference_id` NULL.
- Mencatat kas non-penjualan dan pengeluaran operasional. Pengeluaran yang menurut PRD memerlukan persetujuan OWNER wajib menyimpan approver. Koreksi melalui catatan baru dan audit.

### 8.5 refund / refund_line
- `refund`: `id`, `tenant_id`, `transaction_id`, `refund_number`, `total_amount`, `reason`, `requested_by`, `approved_by`, `refunded_at`, `status`, `idempotency_key`.
- `refund_line`: `id`, `tenant_id`, `refund_id`, `sale_line_id`, `quantity`, `allocated_discount_refund`, `refund_amount`, `restock_quantity`, `restock_approved`.
- Refund penuh/sebagian oleh OWNER, alasan wajib, terkait transaksi asal. Refund parsial berbasis item/kuantitas; nominal berdasarkan snapshot harga dan diskon. Kuantitas refund kumulatif tidak melebihi item asal dan nilai kumulatif tidak melebihi pembayaran asal. Stok hanya kembali untuk barang fisik yang diterima dan layak jual.

### 8.6 refund_payment
- `id`, `tenant_id`; `refund_id`; `method` TEXT CHECK CASH/TRANSFER/QRIS; `amount` INTEGER; `reference_note` NULL; `recorded_at`.
- Metode pengembalian dan nominal dicatat; jumlah baris harus sama dengan nilai refund. Untuk pembayaran campuran, metode refund dipilih OWNER sesuai PRD.

## 9. Pelanggan, Loyalitas, Audit, dan Metadata

### 9.1 customer_profile (MVP Lanjutan — aktif mulai schema v8 / T16)
- `id` TEXT PRIMARY KEY, `tenant_id` TEXT NOT NULL, `member_number` TEXT NOT NULL, `name` TEXT NOT NULL, `phone` TEXT NULL (tersimpan ternormalisasi), `address` TEXT NULL, `whatsapp_marketing_consent` INTEGER NOT NULL DEFAULT 0, `is_active` INTEGER NOT NULL DEFAULT 1, `merged_into_customer_id` TEXT NULL, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL.
- FK: `(tenant_id) REFERENCES tenant(id) ON DELETE RESTRICT`.
- Constraint keunikan per tenant: `UNIQUE(tenant_id, id)`, `UNIQUE(tenant_id, member_number)`, dan partial unique index `UNIQUE(tenant_id, phone) WHERE phone IS NOT NULL`.
- Nomor member dibuat otomatis dengan prefix tetap `CST` menggunakan counter urutan persisten per tenant di `app_metadata` (`customer_member_seq:<tenant_id>`) di dalam transaksi database (bukan `COUNT(*)`). Tidak ada konfigurasi prefix/nomor awal/jumlah digit.
- Nomor terbit immutable (dijaga trigger `BEFORE UPDATE`), tidak boleh dihapus permanen (dijaga trigger `BEFORE DELETE`), dan tidak pernah dipakai ulang meskipun profil dinonaktifkan.
- `whatsapp_marketing_consent` default `0` (`false`) dan terpisah dari kolom `phone` maupun `sale_transaction.customer_contact_snapshot`.
- Transaksi dapat tetap tanpa profil pelanggan (`sale_transaction.customer_id IS NULL`). Pengaitan transaksi Pelanggan Umum oleh OWNER hanya memperbarui `sale_transaction.customer_id` tanpa mengubah snapshot historis yang sudah tersimpan.

### 9.2 customer_fragrance_preference (MVP Lanjutan)
- `id`, `tenant_id`; `customer_id`; `product_id` NULL; `preference_text` NULL; `preference_type`; `created_at`.

### 9.3 customer_segment / customer_segment_member (MVP Lanjutan)
- `customer_segment`: `id`, `tenant_id`, `segment_name`, `description`, `created_at`.
- `customer_segment_member`: `id`, `tenant_id`, `segment_id`, `customer_id`, `created_at`. UNIQUE tenant + segment + customer.

### 9.3a loyalty_config (MVP Lanjutan — T17)
- Kolom aktual: `tenant_id` TEXT PRIMARY KEY; `points_enabled` INTEGER NOT NULL DEFAULT 0; `earn_spend_unit_rupiah` INTEGER NOT NULL DEFAULT 10000; `points_per_spend_unit` INTEGER NOT NULL DEFAULT 1; `redeem_point_value_rupiah` INTEGER NOT NULL DEFAULT 0; `reward_catalog_label` TEXT NULL; `reward_points_cost` INTEGER NOT NULL DEFAULT 0; `point_expiry_days` INTEGER NULL; `bisi_enabled` INTEGER NOT NULL DEFAULT 1; `bisi_required_visits` INTEGER NOT NULL DEFAULT 10; `bisi_reward_label` TEXT NOT NULL DEFAULT 'Gratis 1x Refill (BISI)'; `bisi_max_free_refill_ml` INTEGER NULL; `updated_by` TEXT NULL; `updated_at` INTEGER NOT NULL.
- PK hanya `tenant_id`; FK `tenant_id` → `tenant.id` dengan RESTRICT. `bisi_max_free_refill_ml` harus NULL (belum dikonfigurasi) atau bilangan bulat positif; OWNER yang mengatur. NULL memblokir penukaran BISI. Batas dan volume aktual penukaran disimpan sebagai snapshot pada ledger.

### 9.4 loyalty_point_ledger (MVP Lanjutan)
- Kolom aktual: `id` TEXT PRIMARY KEY; `tenant_id` TEXT NOT NULL; `customer_id` TEXT NOT NULL; `transaction_id` TEXT NULL; `movement_type` TEXT NOT NULL; `points_delta` INTEGER NOT NULL; `reason` TEXT NOT NULL; `actor_user_id` TEXT NOT NULL; `occurred_at` INTEGER NOT NULL; `expires_at` INTEGER NULL; `idempotency_key` TEXT NOT NULL.
- FK tenant/customer → `customer_profile(tenant_id,id)`; tenant/transaction → `sale_transaction(tenant_id,id)`; tenant/actor → `app_user(tenant_id,id)`; seluruhnya RESTRICT.
- UNIQUE `(tenant_id,id)` dan `(tenant_id,idempotency_key)`; index `(tenant_id,customer_id,occurred_at)`, `(tenant_id,transaction_id)`, `(tenant_id,actor_user_id)`.
- `movement_type`: EARN/REDEEM/REFUND_REVERSAL/MANUAL_ADJUSTMENT/EXPIRY. Saldo dihitung dari SUM(points_delta); poin dihitung setelah diskon dan refund mengoreksi poin secara proporsional. Histori tidak dihapus.

### 9.5 loyalty_visit (MVP Lanjutan — T17)
- Kolom aktual: `id` TEXT PRIMARY KEY; `tenant_id` TEXT NOT NULL; `customer_id` TEXT NOT NULL; `transaction_id` TEXT NOT NULL; `visit_status` TEXT NOT NULL; `created_at` INTEGER NOT NULL; `reversed_at` INTEGER NULL; `reversal_refund_id` TEXT NULL.
- FK tenant/customer → `customer_profile(tenant_id,id)` dan tenant/transaction → `sale_transaction(tenant_id,id)`; RESTRICT. UNIQUE `(tenant_id,id)` dan `(tenant_id,transaction_id)`; index `(tenant_id,customer_id,visit_status)`.
- `visit_status`: ACTIVE/REVERSED. Satu transaksi settled dengan minimal satu sale_line REFILL qualifying = tepat satu kunjungan ACTIVE; beberapa item/botol tetap satu kunjungan. Pelanggan Umum dan transaksi tanpa refill tidak dihitung.
- Refund penuh mengubah kunjungan menjadi REVERSED dan mencatat `reversal_refund_id`; refund parsial tidak otomatis membalik kunjungan. Histori tidak dihapus. Progres BISI dihitung dari kunjungan ACTIVE.

### 9.6 loyalty_reward_ledger (MVP Lanjutan — T17)
- Kolom aktual: `id` TEXT PRIMARY KEY; `tenant_id` TEXT NOT NULL; `customer_id` TEXT NOT NULL; `program_code` TEXT NOT NULL DEFAULT 'BISI'; `reward_type` TEXT NOT NULL; `reward_delta` INTEGER NOT NULL; `reward_label_snapshot` TEXT NOT NULL; `source_transaction_id` TEXT NULL; `source_refund_id` TEXT NULL; `cycle_number` INTEGER NULL; `bisi_max_free_refill_ml_snapshot` INTEGER NULL; `free_refill_ml_snapshot` INTEGER NULL; `total_refill_ml_snapshot` INTEGER NULL; `paid_excess_ml_snapshot` INTEGER NULL; `reason` TEXT NOT NULL; `actor_user_id` TEXT NOT NULL; `occurred_at` INTEGER NOT NULL; `idempotency_key` TEXT NOT NULL.
- FK tenant/customer → `customer_profile(tenant_id,id)`; tenant/source_transaction → `sale_transaction(tenant_id,id)`; tenant/actor → `app_user(tenant_id,id)`; RESTRICT. UNIQUE `(tenant_id,id)` dan `(tenant_id,idempotency_key)`; index `(tenant_id,customer_id,program_code,occurred_at)`, `(tenant_id,source_transaction_id)`, `(tenant_id,actor_user_id)`.
- `program_code` mengidentifikasi program (BISI); `reward_type`: EARN/REDEEM/REFUND_REVERSAL; `reward_delta` bertanda: EARN positif, REDEEM dan REFUND_REVERSAL negatif. Saldo dihitung dari SUM(reward_delta), bukan kolom saldo mutable.
- Satu reward diperoleh tiap 10 kunjungan ACTIVE qualifying (atau ambang `bisi_required_visits` yang dikonfigurasi OWNER); siklus/idempotency mencegah reward ganda. Penukaran BISI dilakukan atomik di checkout, dengan snapshot batas volume, volume gratis, total volume, dan kelebihan berbayar. Reward tidak dapat diuangkan.
- Jika refund membuat hak reward gugur, catat REFUND_REVERSAL; bila sudah ditukar saldo dapat negatif. Histori earn/redeem tidak dihapus.
### 9.7 audit_log
- `id`, `tenant_id`; `actor_user_id` NULL; `action`; `object_type`; `object_id`; `reason` NULL; `change_summary` NULL; `occurred_at`; `previous_hash`; `entry_hash`.
- Append-only hash chain. Catat aksi sensitif, pembatalan, perubahan harga, persetujuan, refund, stok, pembelian, kas, login/lockout. Jangan mencatat rahasia.

### 9.8 app_metadata
- `key` TEXT PRIMARY KEY; `value` TEXT/BLOB sesuai kebutuhan; `updated_at`.
- Metadata lokal nonrahasia: schema_version, migration_state, `customer_member_seq:<tenant_id>` (urutan monotonik nomor member tetap `CST`), installation_identity, license_last_verified, clock_anomaly, backup/restore metadata. Tidak menyimpan konfigurasi format member, private key, PIN, credential secret, atau recovery key.

## 10. Relasi Utama

- tenant 1:N app_user, device_binding, license_state, product_catalog, inventory_item, purchase, cart, sale_transaction, customer_profile, audit_log.
- tenant 1:1 store_profile.
- app_user 1:1 user_credential; app_user 1:N user_permission, cash_session, audit_log.
- product_catalog 0..1:1 local_fragrance_profile sesuai aturan identitas; product_catalog/inventory_item 1:N item_pricing.
- refill_recipe 1:N recipe_component; inventory_item 1:N recipe_component/cashier_usage_limit/inventory_batch/inventory_ledger.
- purchase 1:N purchase_line; purchase_line 1:1 inventory_batch.
- inventory_batch 1:N stock_batch_allocation; inventory_ledger 1:N stock_batch_allocation.
- cart 1:N cart_line dan checkout_attempt; checkout_attempt 0..1:1 sale_transaction.
- sale_transaction 1:N sale_line, payment, discount_application, refund; sale_line 1:N sale_line_component, sale_line_service, refund_line.
- customer_profile 1:N sale_transaction (opsional), customer_fragrance_preference, loyalty_point_ledger, loyalty_visit, loyalty_reward_ledger.
- Semua relasi tenant-scoped wajib memakai composite FK. Relasi polimorfik wajib divalidasi domain layer dan memiliki reference type/id yang konsisten.

## 11. Constraint dan Aturan Operasional

1. UNIQUE(tenant_id,id) pada tabel tenant-scoped yang direferensikan; composite FK untuk seluruh relasi tenant.
2. CHECK quantity/volume > 0 pada transaksi, pembelian, alokasi, dan refund; harga/nominal tidak negatif.
3. Komposisi resep aktif tepat 100 integer persen. Hasil ml integer dan jumlah seluruh komponen tepat sama dengan volume aktual.
4. Volume aktual refill > 0 dan tidak melebihi kapasitas wadah.
5. Checkout memvalidasi ulang harga snapshot, resep, stok, hak akses, diskon, dan total.
6. Checkout, pembayaran lunas, alokasi FIFO, ledger stok, transaksi, dan audit harus atomik. Jika gagal, rollback seluruhnya.
7. Stok tidak boleh negatif. FIFO menggunakan batch tertua; tie-breaker id deterministik.
8. Retry checkout dengan idempotency key yang sama tidak boleh menggandakan transaksi/payment/ledger/audit. Payload hash berbeda ditolak.
9. Total pembayaran sama persis dengan grand_total. Pembayaran campuran dipecah menjadi beberapa payment row.
10. Transfer/QRIS dicatat manual oleh kasir sesuai PRD; tidak ada gateway atau verifikasi bank otomatis.
11. Pembatalan kasir hanya untuk transaksi yang belum berhasil checkout/settled; jika checkout status tidak pasti, selesaikan pemeriksaan idempotensi lebih dahulu.
12. Refund hanya OWNER; jumlah kumulatif tidak melebihi pembayaran asal; refund parsial berbasis item/kuantitas dan snapshot diskon.
13. Cash session milik satu kasir; non-tunai tidak masuk saldo kas fisik.
14. Penyesuaian stok dan pembelian hanya oleh OWNER sesuai PRD; seluruh perubahan punya aktor, waktu, alasan dan audit.
15. Harga jual, harga modal, dan HPP merupakan konsep terpisah. HPP memakai biaya aktual FIFO; biaya bahan gratis tetap masuk HPP.
16. Diskon transaksi dialokasikan ke sale_line dengan Largest Remainder; jumlah alokasi tepat sama dengan total diskon.
17. Semua transaksi historis menggunakan snapshot; update katalog, harga, resep, atau promosi tidak mengubah histori.
18. BISI: UNIQUE tenant + transaction pada loyalty_visit dan UNIQUE tenant + idempotency_key pada loyalty_reward_ledger wajib ditegakkan database; perolehan, penukaran, dan reversal reward harus atomik dengan transaksi/refund terkait.

## 12. Index Minimum

- UNIQUE tenant + transaction_number; tenant + checkout idempotency key; tenant + purchase_number; tenant + member_number.
- local_fragrance_profile(tenant_id, product_id); UNIQUE partial local_fragrance_profile(tenant_id, central_catalog_item_id) WHERE central_catalog_item_id IS NOT NULL; tenant_central_catalog_selection(tenant_id, central_catalog_item_uuid); tenant_central_catalog_selection(tenant_id, is_selected).
- inventory_item(tenant_id, inventory_category); inventory_batch(tenant_id, inventory_item_id, received_at); inventory_ledger(tenant_id, inventory_item_id, occurred_at).
- sale_transaction(tenant_id, settled_at); discount_application(tenant_id, transaction_id); loyalty_visit(tenant_id, transaction_id); loyalty_point_ledger(tenant_id, customer_id, occurred_at); loyalty_reward_ledger(tenant_id, customer_id, occurred_at); sale_line(tenant_id, transaction_id); payment(tenant_id, transaction_id); refund(tenant_id, transaction_id).
- cash_session(tenant_id, cashier_user_id, status); audit_log(tenant_id, occurred_at); UNIQUE partial customer_profile(tenant_id, phone) WHERE phone IS NOT NULL.

## 13. Keamanan, Migrasi, Backup, dan Restore

1. Database terenkripsi saat tersimpan; kunci acak dilindungi Android Keystore dan tidak disimpan plaintext di DB/log/backup.
2. Recovery key OWNER ditampilkan satu kali saat setup, disimpan offline terpisah; tidak dimasukkan ke backup.
3. Room Migration eksplisit; destructive migration dilarang untuk database pengguna.
4. Setiap perubahan schema menaikkan schema_version di app_metadata. Jangan menambahkan schema version pada tenant.
5. Penambahan `inventory_batch.remaining_acquisition_cost_total` wajib melalui Room Migration eksplisit. Backfill biaya tersisa dihitung dalam Rupiah integer: `acquisition_cost_total + SUM(remaining_inventory_value_delta) - SUM(allocated_cost_total)` sesuai urutan historis yang dapat diverifikasi; untuk batch tanpa koreksi, gunakan `acquisition_cost_total - SUM(allocated_cost_total)`. Jangan mencampur `unit_cost_scaled` (mikro-Rupiah per unit) dengan total biaya Rupiah. Jika database lama hanya memiliki `allocated_cost_scaled` dan skala/semantiknya tidak dapat dibuktikan dari versi schema serta implementasi yang terpasang, migrasi wajib gagal aman dan melaporkan incompatibility; dilarang menebak skala, mengisi nilai perkiraan, atau menjalankan destructive migration. Validasi nilai tidak negatif dan konsisten dengan `remaining_quantity`; database aktif harus tetap utuh bila migrasi gagal.
6. Migrasi mempertahankan transaksi, pembayaran, batch, ledger, refund, dan audit; jangan menghitung ulang snapshot historis.
7. Migrasi cart T07 dari schema v5 ke v6 menambahkan lima kolom snapshot layanan cuci metanol pada `cart_line` tanpa destructive migration. Nilai default `0` menjaga cart lama tetap valid dan tidak mengaktifkan layanan; migrasi tidak membuat konsumsi stok/ledger serta tidak mengubah transaksi historis.
8. Uji migrasi memakai fixture DB versi lama. Kegagalan migrasi tidak boleh mengganti database aktif dengan database kosong.
9. Backup otomatis lokal maksimal sekali sehari bila ada perubahan sejak backup terakhir; OWNER dapat backup manual. Maksimal tiga generasi.
10. Backup terenkripsi dan integrity-verified, memuat tenant, versi aplikasi/skema, waktu dan metadata.
11. Restore memvalidasi integritas, versi skema, tenant/device/license binding, FK, dan konsistensi ledger pada staging DB sebelum swap atomik.
12. Restore ke perangkat baru hanya memulihkan data; perangkat baru tetap membutuhkan QR otorisasi Platform Administrator.
13. Kegagalan tulis/penyimpanan penuh menggagalkan checkout seluruhnya tanpa transaksi/payment/ledger parsial.
14. Printer gagal tidak membatalkan transaksi yang sudah berhasil.

## 14. Tahap Implementasi Database

**MVP Utama (selaras PRD):** tenant, store_profile, app_user, user_credential, user_permission, device_binding, license_state, used_license_challenge, product_catalog lokal, local_fragrance_profile, inventory_item, item_pricing, methanol_wash_config, refill_recipe, recipe_component, cashier_usage_limit, stock_usage_approval, supplier opsional, purchase, purchase_line, `purchase_correction`, `purchase_correction_line`, inventory_batch, inventory_ledger, stock_batch_allocation, stock_adjustment, cart, cart_line, checkout_attempt, sale_transaction, sale_line, sale_line_component, sale_line_service, payment, discount_policy, discount_application, cash_session, cash_movement, refund, refund_line, refund_payment, audit_log, app_metadata.

**Batas inventori MVP Utama:** pembelian, batch, ledger, FIFO/HPP, koreksi nota, dan penyesuaian stok OWNER adalah fondasi transaksi sesuai PRD 5.1.F. `stock_opname`, `stock_opname_line`, dan `non_sale_stock_out` tetap MVP Lanjutan.

**MVP Lanjutan:** asset katalog pusat tertanam + tenant_central_catalog_selection; customer_profile, customer_fragrance_preference, customer_segment, customer_segment_member; promotion_rule/application; loyalty_point_ledger, loyalty_visit; stock_opname, stock_opname_line, non_sale_stock_out; laporan lanjutan; T21 memakai `perfume_blend_formula`, `perfume_blend_formula_version`, `perfume_blend_formula_component`; T22 memakai `essential_oil_ingredient`, `essential_oil_safety_reference`, `essential_oil_formula`, `essential_oil_formula_version`, `essential_oil_formula_component`.

**Cuci botol metanol gratis (MVP Utama):** `methanol_wash_config` menyimpan status aktif dan takaran tetap ml/botol tanpa harga layanan. `sale_line_service` menyimpan pilihan per botol/refill dan snapshot takaran. Tidak ada biaya pelanggan. Konsumsi stok dan HPP diposting T09 melalui `inventory_ledger` dan `stock_batch_allocation` FIFO dalam checkout atomik.

**Di luar MVP:** database server, HTTP API remote, payment gateway, piutang/cicilan, multi-device sync, cabang antar-tenant, parfum jadi/produksi BOM, supplier debt.

## 15. Ketergantungan Dokumen Berikutnya

- 04-UI-UX-DESIGN.md mengikuti layar dan aktor PRD; layar fitur MVP Lanjutan diberi penanda tahap.
- 05-API-CONTRACT.md mendefinisikan kontrak internal antarlayer, bukan endpoint HTTP remote untuk MVP offline.
- 06-AI-CODING-RULES.md melarang perubahan schema/aturan di luar tugas dan wajib menjaga migrasi.
- 07-TASK-ROADMAP.md mengurutkan implementasi bottom-up berdasarkan tabel dan dependensi.
- 08-TEST-CHECKLIST.md menguji setiap acceptance criteria, termasuk offline, checkout idempotent, FIFO, diskon, pembayaran, pembatalan, refund, kas, migrasi, backup, dan restore.
- Consistency Gate dilakukan tepat satu kali setelah delapan dokumen selesai. Dokumen ini bukan izin mulai coding.

## 16. Status

Dokumen ini adalah rancangan skema database POS yang diturunkan dari PRD dan keputusan teknis Fase 2. Setiap konflik dengan PRD wajib diselesaikan dengan mengubah dokumen teknis agar kembali selaras; perubahan aturan bisnis harus terlebih dahulu disetujui dan dicatat di PRD. **Consistency Gate Fase 4.5: GATE PASSED.** Implementasi boleh dimulai bertahap mengikuti Task T00 pada Roadmap.

## Keputusan Skema Tambahan — Identitas, Harga, dan Dashboard
Ketentuan berikut wajib dipenuhi saat pemetaan final ke tabel/kolom dilakukan. Standar workbook katalog pusat telah final dan dirinci pada addendum skema di bawah.
- UUID item parfum merupakan primary key permanen. Foreign key harga, profil lokal, stok, resep, transaksi, dan histori mengacu ke UUID.
- PMTX + enam digit adalah kode internal sekunder yang unik pada ruang lingkup tenant/katalog yang ditentukan arsitektur. Bukan primary key/foreign key dan tidak ditampilkan kepada pengguna.
- PMTX adalah kode sekunder. UUID permanen menjadi PK; alokasi kode lokal aman terhadap konflik dan tidak bergantung pada pilihan tenant.
- Jika sequence pusat terbaru bertabrakan dengan kode item lokal, kode lokal boleh berubah; UUID, relasi, harga, stok, transaksi, snapshot, dan histori tidak berubah.
- Item pusat menyimpan stable source identity dan versi sumber untuk upsert idempoten.
- Data sumber pusat dan data operasional toko terpisah. Pembaruan sumber tidak menulis harga jual, harga modal, stok, pemasok/pembelian, status aktif, atau data operasional lokal.
- Parfum tanpa harga jual per ml dikenali melalui query/status Harga Belum Diatur. NULL/kosong berbeda dari nol; checkout menolak harga yang belum valid.
- Pengaturan harga individual/massal hanya memperbarui data harga operasional tenant.
- Dashboard tidak memerlukan tabel agregat terpisah pada MVP bila query terindeks atas transaksi/ledger memadai. Agregasi mengikuti batas role dan tidak menyimpan angka dashboard stale.
- Standar kolom katalog pusat telah ditetapkan pada addendum final di bawah: tepat 11 kolom dengan PMTX pada kolom `ID Parfum`.

## Catatan Riwayat — Skema Katalog Sebelum Model Tertanam

Definisi lama pada bagian ini yang menyatakan central_catalog_item sebagai tabel Room tenant, memiliki tenant_id/source_identity/source_version, atau memakai cache/download telah **DISESUAIKAN DAN TIDAK BOLEH DIIMPLEMENTASIKAN**. Gunakan hanya keputusan final pada Addendum — Skema Final Katalog Tertanam T15 di bawah.

## Addendum — Skema Final Katalog Tertanam T15

Bagian ini menggantikan model lama central_catalog_item sebagai cache/download tenant. Jangan membuat tabel cache 3.000 record per tenant.

### Sumber katalog pusat (asset aplikasi)
- central_catalog_item adalah dataset read-only tertanam, bukan tabel Room tenant. Setiap row berisi id UUID permanen, central_catalog_code (PMTX sekunder), 11 field katalog, serta metadata asset catalog_version.
- UUID ditetapkan sekali dan dipertahankan dalam manifest mapping eksplisit PMTX → UUID yang versioned. PMTX bukan PK/FK; bila PMTX berubah wajib ada mapping migrasi eksplisit. Tidak ada tenant_id, downloaded_at, atau source_version pada asset.
- Asset tidak boleh dimutasi oleh OWNER atau CASHIER.

### tenant_central_catalog_selection (Room, per tenant)
- tenant_id TEXT NOT NULL; central_catalog_item_uuid TEXT NOT NULL; is_selected INTEGER NOT NULL DEFAULT 1; selected_at INTEGER NOT NULL; updated_at INTEGER NOT NULL.
- PRIMARY KEY (tenant_id, central_catalog_item_uuid).
- is_selected hanya 0/1. Record menyimpan pilihan OWNER, bukan salinan data katalog.
- Referensi UUID harus cocok dengan manifest asset versi aplikasi. Migrasi katalog tidak boleh mengganti UUID existing.
- Pilihan disimpan saat Premium aktif. Saat entitlement tidak aktif, jangan menghapus atau menulis ulang pilihan; query POS cukup mengecualikannya.

### Relasi dan query operasional
- Saat OWNER pertama kali mengaktifkan UUID pusat, buat/reuse satu product_catalog tenant dan local_fragrance_profile yang menghubungkan product_id ke central_catalog_item_id (UUID asset). Simpan hanya identitas operasional minimum; seluruh 11 field deskriptif tetap dibaca dari asset pusat.
- Tambahkan UNIQUE partial index pada local_fragrance_profile(tenant_id, central_catalog_item_id) WHERE central_catalog_item_id IS NOT NULL agar satu UUID pusat tidak membuat mapping operasional ganda pada tenant yang sama.
- Saat pilihan dinonaktifkan atau Premium expired, jangan hapus product_catalog, local_fragrance_profile, harga, stok, atau histori. Ubah pilihan saja; ini menjaga relasi transaksi dan memungkinkan reaktivasi.
- Tabel harga, inventori, resep, transaksi, dan snapshot tetap menjadi sumber data operasional tenant; relasi parfum pusat memakai UUID permanen, bukan PMTX atau nama.
- Harga Belum Diatur adalah query item pusat terpilih yang tidak memiliki harga jual/ml valid.
- Query POS wajib menggabungkan: tenant selection aktif + Premium entitlement aktif + status operasional aktif + harga jual/ml valid.
- Katalog lokal toko tetap berada di jalur/tabel lokal dan tidak terkena penguncian katalog pusat.


## Addendum — Skema CRM Lanjutan T19 (Room schema v12)

### customer_fragrance_preference
- Kolom: `id` TEXT PK; `tenant_id` TEXT NOT NULL; `customer_id` TEXT NOT NULL; `product_id` TEXT NULL; `preference_type` TEXT NOT NULL; `preference_value` TEXT NOT NULL; `created_at` INTEGER NOT NULL; `updated_at` INTEGER NOT NULL; `created_by` TEXT NOT NULL.
- `preference_type` dibatasi pada `LIKES`, `AVOIDS`, `FAMILY`, `CHARACTER`, `INTENSITY`, `CONTEXT`. `product_id` opsional untuk preferensi aroma/produk tertentu; `preference_value` menyimpan nilai teks terstruktur yang ditampilkan pada UI.
- Composite FK tenant-scoped ke `customer_profile`, dan FK produk tenant-scoped bila `product_id` terisi. Preferensi ikut dipindahkan saat merge; tidak dihapus.

### customer_segment
- Kolom: `id` TEXT PK; `tenant_id` TEXT NOT NULL; `segment_name` TEXT NOT NULL; `description` TEXT NULL; `is_active` INTEGER NOT NULL DEFAULT 1; `created_at` INTEGER NOT NULL; `updated_at` INTEGER NOT NULL; `created_by` TEXT NOT NULL.
- UNIQUE nama segmen per tenant (normalisasi trim + case-insensitive). Segmen yang sudah memiliki anggota/histori dinonaktifkan, bukan dihapus.

### customer_segment_member
- Kolom: `id` TEXT PK; `tenant_id` TEXT NOT NULL; `segment_id` TEXT NOT NULL; `customer_id` TEXT NOT NULL; `created_at` INTEGER NOT NULL; `created_by` TEXT NOT NULL.
- UNIQUE(`tenant_id`, `segment_id`, `customer_id`); composite FK tenant-scoped ke segmen dan pelanggan. Keanggotaan pelanggan nonaktif tidak membuatnya aktif kembali.

### customer_import_batch
- Kolom: `id` TEXT PK; `tenant_id` TEXT NOT NULL; `file_fingerprint` TEXT NOT NULL; `file_name_snapshot` TEXT NOT NULL; `status` TEXT NOT NULL; `total_rows` INTEGER NOT NULL; `success_rows` INTEGER NOT NULL DEFAULT 0; `failed_rows` INTEGER NOT NULL DEFAULT 0; `created_by` TEXT NOT NULL; `created_at` INTEGER NOT NULL; `completed_at` INTEGER NULL.
- UNIQUE(`tenant_id`, `file_fingerprint`) mencegah file identik diproses ulang sebagai batch baru. Status: `PREVIEWED`, `PROCESSING`, `COMPLETED`, `PARTIAL`.

### customer_import_row
- Kolom: `id` TEXT PK; `tenant_id` TEXT NOT NULL; `batch_id` TEXT NOT NULL; `source_row_number` INTEGER NOT NULL; `row_fingerprint` TEXT NOT NULL; `customer_id` TEXT NULL; `status` TEXT NOT NULL; `error_code` TEXT NULL; `error_summary` TEXT NULL; `processed_at` INTEGER NULL.
- UNIQUE(`tenant_id`, `batch_id`, `source_row_number`). Status: `PENDING`, `IMPORTED`, `FAILED`, `SKIPPED_DUPLICATE`. Retry hanya memproses row `FAILED`; row `IMPORTED` tidak dibuat ulang.
- Tabel batch/row menyimpan metadata proses, bukan salinan seluruh data pribadi dari file. File sumber tidak disimpan permanen oleh database.

### Migrasi dan merge
- T19 menambah migrasi Room eksplisit schema v11→v12; dilarang destructive migration.
- Merge mengubah foreign key relasional pada transaksi/loyalty/preference/segment membership sesuai daftar dependensi aktual. Snapshot transaksi, ledger append-only, audit, dan nomor member tidak diubah atau digunakan ulang.
- Merge dan penulisan audit wajib satu transaksi database; jika konflik unique/foreign key tidak dapat diselesaikan aman, seluruh merge rollback.

## Addendum T21 — Perfume Blend Assistant (MVP Lanjutan)

T21 menambah penyimpanan formula terstruktur per pelanggan. Modul ini terpisah dari `refill_recipe` dan tidak memengaruhi checkout, stok, FIFO, harga, atau transaksi POS.

### 9.7 perfume_blend_formula
- `id` TEXT PRIMARY KEY; `tenant_id` TEXT NOT NULL; `customer_id` TEXT NOT NULL; `formula_name` TEXT NOT NULL; `created_by` TEXT NOT NULL; `created_at` INTEGER NOT NULL; `updated_at` INTEGER NOT NULL.
- UNIQUE `(tenant_id,id)`.
- FK `(tenant_id,customer_id)` → `customer_profile(tenant_id,id)`; FK `(tenant_id,created_by)` → `app_user(tenant_id,id)`; ON DELETE RESTRICT.
- Satu pelanggan dapat memiliki banyak formula. Formula hanya dapat disimpan untuk profil pelanggan aktif yang terdaftar. Draft tanpa pelanggan hanya berada di state UI dan tidak dipersistenkan.
- Formula tidak dihapus permanen. Pengubahan nama/catatan/komposisi dilakukan melalui versi baru, bukan menimpa versi lama.

### 9.8 perfume_blend_formula_version
- `id` TEXT PRIMARY KEY; `tenant_id` TEXT NOT NULL; `formula_id` TEXT NOT NULL; `version_number` INTEGER NOT NULL CHECK `version_number > 0`; `formula_name_snapshot` TEXT NOT NULL; `reference_total_volume_ml` INTEGER NULL CHECK `reference_total_volume_ml IS NULL OR reference_total_volume_ml > 0`; `formula_notes` TEXT NULL; `test_notes` TEXT NULL; `created_by` TEXT NOT NULL; `created_at` INTEGER NOT NULL.
- UNIQUE `(tenant_id,id)`; UNIQUE `(tenant_id,formula_id,version_number)`.
- FK tenant/formula → `perfume_blend_formula(tenant_id,id)`; FK tenant/actor → `app_user(tenant_id,id)`; ON DELETE RESTRICT.
- Version immutable setelah tersimpan. Perubahan apa pun menghasilkan `version_number` berikutnya. Versi lama tetap dapat dibaca walau formula induk tidak lagi aktif atau katalog berubah.

### 9.9 perfume_blend_formula_component
- `id` TEXT PRIMARY KEY; `tenant_id` TEXT NOT NULL; `formula_version_id` TEXT NOT NULL; `source_type` TEXT NOT NULL CHECK `source_type IN ('LOCAL_PRODUCT','CENTRAL_CATALOG')`; `source_id` TEXT NOT NULL; `aroma_name_snapshot` TEXT NOT NULL; `brand_snapshot` TEXT NULL; `top_notes_snapshot` TEXT NULL; `middle_notes_snapshot` TEXT NULL; `base_notes_snapshot` TEXT NULL; `overall_notes_snapshot` TEXT NULL; `percentage` INTEGER NOT NULL CHECK `percentage BETWEEN 1 AND 100`; `calculated_volume_ml` INTEGER NULL CHECK `calculated_volume_ml IS NULL OR calculated_volume_ml >= 0`; `sort_order` INTEGER NOT NULL.
- UNIQUE `(tenant_id,id)`; UNIQUE `(tenant_id,formula_version_id,sort_order)`; UNIQUE `(tenant_id,formula_version_id,source_type,source_id)`.
- FK tenant/version → `perfume_blend_formula_version(tenant_id,id)`; ON DELETE RESTRICT.
- `source_type=LOCAL_PRODUCT`: `source_id` adalah UUID `product_catalog.id` yang aktif dan bertipe FRAGRANCE saat formula dibuat. `source_type=CENTRAL_CATALOG`: `source_id` adalah UUID asset `central_catalog_item.id` yang dipilih tenant dan dapat diakses berdasarkan entitlement saat formula dibuat. Karena katalog pusat merupakan asset read-only, validasi referensinya dilakukan pada domain/repository; jangan menyalin asset ke tabel tenant.
- Snapshot nama, brand, notes, urutan, persentase, dan volume menjaga formula historis tetap dapat direproduksi. Snapshot tidak diperbarui oleh perubahan katalog.
- Setiap versi wajib memiliki minimal dua komponen dan total `percentage` tepat 100. Validasi lintas baris dilakukan di domain dalam satu transaksi database.
- Jika `reference_total_volume_ml` NULL, seluruh `calculated_volume_ml` juga NULL. Jika volume diisi, hitung volume presisi tiap komponen lalu gunakan Largest Remainder; jumlah volume komponen harus sama persis dengan volume target. Tie-break mengikuti `sort_order`.

### Migrasi T21
- T19 menggunakan Room schema v12. T21 menambah migrasi eksplisit v12→v13 (verifikasi versi aktual repository sebelum implementasi; jika sudah lebih tinggi, naikkan satu versi dari versi aktual).
- Migrasi hanya membuat tiga tabel T21, index/constraint terkait, dan tidak mengubah atau menghapus data T01–T19.
- Dilarang destructive migration. Tambahkan schema export dan migration test dari database v12 yang berisi data representatif.


## Addendum T22 — Essential Oil Assistant (MVP Lanjutan)

T22 menggunakan lima tabel domain khusus. Status aktif/nonaktif modul per tenant disimpan pada key `essential_oil_module_enabled:<tenant_id>` di `app_metadata` (tidak menambah tabel konfigurasi). Tidak ada FK atau mutasi terhadap tabel POS/inventori.

### 9.10 essential_oil_ingredient
- Kolom: `id` TEXT PK; `tenant_id` TEXT NOT NULL; `common_name` TEXT NOT NULL; `botanical_name` TEXT NULL; `inci_name` TEXT NULL; `plant_part` TEXT NULL; `extraction_method` TEXT NULL; `supplier_name` TEXT NULL; `brand_name` TEXT NULL; `ingredient_notes` TEXT NULL; `status` TEXT NOT NULL DEFAULT 'ACTIVE'; `created_by` TEXT NOT NULL; `updated_by` TEXT NOT NULL; `created_at` INTEGER NOT NULL; `updated_at` INTEGER NOT NULL.
- UNIQUE `(tenant_id,id)`; index `(tenant_id,common_name)`; FK tenant dan actor memakai pola tenant-scoped yang berlaku; ON DELETE RESTRICT.
- Nama umum wajib; field botani/INCI/asal/ekstraksi yang tidak diketahui boleh NULL. Tidak ada auto-enrichment atau inferensi nama botani.

### 9.11 essential_oil_safety_reference
- Kolom: `id` TEXT PK; `tenant_id` TEXT NOT NULL; `ingredient_id` TEXT NOT NULL; `source_type` TEXT NOT NULL CHECK (`source_type` IN ('SUPPLIER_SDS','SUPPLIER_TECHNICAL','OFFICIAL_STANDARD','OTHER')); `publisher_name` TEXT NOT NULL; `document_title` TEXT NOT NULL; `document_version` TEXT NULL; `published_at` INTEGER NULL; `reviewed_at` INTEGER NULL; `reference_locator` TEXT NULL; `source_url` TEXT NULL; `review_status` TEXT NOT NULL CHECK (`review_status` IN ('INCOMPLETE','UNREVIEWED','REVIEWED','CONFLICT')); `review_notes` TEXT NULL; `created_by` TEXT NOT NULL; `created_at` INTEGER NOT NULL; `updated_at` INTEGER NOT NULL.
- FK `(tenant_id,ingredient_id)` → `essential_oil_ingredient(tenant_id,id)`; FK actor ke `app_user`; ON DELETE RESTRICT. Index tenant/ingredient/status.
- `REVIEWED` hanya berarti dokumen ditinjau/dicatat, bukan penilaian atau sertifikasi keselamatan bahan/formula. Simpan metadata sumber dan locator, bukan salinan standar berhak cipta atau tabel batas konsentrasi.
- Setiap versi formula merujuk ID referensi yang dipakai dan menyimpan snapshot metadata relevan; perubahan referensi tidak mengubah versi lama.

### 9.12 essential_oil_formula
- Kolom: `id` TEXT PK; `tenant_id` TEXT NOT NULL; `formula_name` TEXT NOT NULL; `formula_type` TEXT NOT NULL CHECK (`formula_type` IN ('BLENDING','LAYERING')); `intended_purpose` TEXT NULL; `exposure_context` TEXT NOT NULL CHECK (`exposure_context` IN ('TOPICAL','INHALATION','DIFFUSION','OTHER','UNSPECIFIED')); `status` TEXT NOT NULL DEFAULT 'ACTIVE'; `latest_version_number` INTEGER NOT NULL CHECK (`latest_version_number` > 0); `created_by` TEXT NOT NULL; `updated_by` TEXT NOT NULL; `created_at` INTEGER NOT NULL; `updated_at` INTEGER NOT NULL.
- UNIQUE `(tenant_id,id)`; index `(tenant_id,status,updated_at)`; FK tenant/actor mengikuti pola schema aktif.
- Formula tidak terikat pada profil pelanggan dan bukan resep refill POS. Modul tidak mengubah inventory atau transaksi.

### 9.13 essential_oil_formula_version
- Kolom: `id` TEXT PK; `tenant_id` TEXT NOT NULL; `formula_id` TEXT NOT NULL; `version_number` INTEGER NOT NULL CHECK (`version_number` > 0); `formula_name_snapshot` TEXT NOT NULL; `formula_type_snapshot` TEXT NOT NULL; `intended_purpose_snapshot` TEXT NULL; `exposure_context_snapshot` TEXT NOT NULL; `target_total_ml` INTEGER NULL CHECK (`target_total_ml` IS NULL OR `target_total_ml` > 0); `formula_notes` TEXT NULL; `test_notes` TEXT NULL; `safety_notice_snapshot` TEXT NOT NULL; `created_by` TEXT NOT NULL; `created_at` INTEGER NOT NULL.
- UNIQUE `(tenant_id,id)`; UNIQUE `(tenant_id,formula_id,version_number)`; FK tenant/formula dan actor; ON DELETE RESTRICT.
- Versi immutable/append-only. Blending boleh memiliki target volume; layering wajib NULL. Snapshot notice memuat peringatan data yang belum lengkap/konflik saat versi disimpan.

### 9.14 essential_oil_formula_component
- Kolom: `id` TEXT PK; `tenant_id` TEXT NOT NULL; `formula_version_id` TEXT NOT NULL; `ingredient_id` TEXT NOT NULL; `component_order` INTEGER NOT NULL; `common_name_snapshot` TEXT NOT NULL; `botanical_name_snapshot` TEXT NULL; `inci_name_snapshot` TEXT NULL; `percentage` INTEGER NULL CHECK (`percentage` IS NULL OR `percentage` BETWEEN 1 AND 100); `calculated_volume_ml` INTEGER NULL CHECK (`calculated_volume_ml` IS NULL OR `calculated_volume_ml` >= 0); `safety_status_snapshot` TEXT NOT NULL; `safety_reference_snapshot` TEXT NULL; `created_at` INTEGER NOT NULL.
- UNIQUE `(tenant_id,id)`; UNIQUE `(tenant_id,formula_version_id,component_order)`; UNIQUE `(tenant_id,formula_version_id,ingredient_id)`; FK tenant/version dan tenant/ingredient; ON DELETE RESTRICT.
- Untuk `BLENDING`: minimal dua bahan berbeda, persentase seluruh komponen integer 1–100 total tepat 100; target volume opsional, bila ada kalkulasi Largest Remainder dan jumlah ml tepat sama target. Untuk `LAYERING`: minimal satu bahan, `percentage` dan `calculated_volume_ml` harus NULL; urutan komponen adalah urutan pemakaian.
- Snapshot keselamatan dan sumber disimpan sebagai teks ringkas/metadata terstruktur yang tidak mengandung klaim baru; versi lama tidak berubah setelah master bahan/referensi diperbarui.

### Migrasi T22
- Baseline setelah T21 adalah Room schema v13. Tambahkan migrasi eksplisit v13→v14 (atau versi aktual repository→versi berikutnya setelah memeriksa versi aktual).
- Buat lima tabel, index, FK, CHECK, serta trigger append-only untuk version/component; tidak mengubah atau menghapus data T01–T21.
- Dilarang destructive migration. Tambahkan schema export dan migration test dari database versi sebelumnya yang berisi data representatif. Migrasi harus memeriksa `PRAGMA foreign_key_check`.

 
## Addendum Skema AI Cloud — 2026-12-26

- MVP tidak menambahkan tabel Room hanya untuk menyimpan prompt atau respons AI. Request/response AI tidak disimpan otomatis.
- Formula yang secara eksplisit dikonfirmasi pengguna disimpan menggunakan tabel dan mekanisme versioning T21/T22 yang sudah ditetapkan; snapshot mencatat sumber notes/metadata input, rasio, hasil usulan, label bahwa komposisi berasal dari saran AI, model/provider identifier yang tidak sensitif, dan waktu pembuatan bila struktur versi yang ada mendukungnya. Jika kolom snapshot belum tersedia, perluasan schema hanya boleh dilakukan sebagai bagian task terkait dan harus dimigrasikan non-destructively.
- Jangan menyimpan API key, provider secret, access token Gateway, prompt lengkap, PII, atau data transaksi dalam tabel lokal.
- Konfigurasi provider, model aktif, quota/rate limit, dan usage aggregation merupakan konfigurasi/data server AI Gateway, bukan tabel Room POS.
- Gateway boleh menyimpan usage metadata minimum untuk pengendalian biaya dan audit keamanan; jangan menyimpan prompt/response lengkap secara default. Retensi dan penghapusan metadata ditentukan sebelum produksi.
- T21 menggunakan data katalog yang sudah ada; T22 menggunakan tabel essential oil yang sudah ditetapkan. Tidak ada duplikasi dataset aroma khusus untuk AI.

## Addendum Skema Local Fragrance Knowledge Engine — Multi-Source Independent Dataset — 2026-12-26

Dataset pengetahuan fragrance adalah database global lokal, read-only, dan berversi. Dataset ini terpisah dari katalog parfum jadi tenant, transaksi, inventory, serta database keselamatan essential oil.

### fragrance_knowledge_source
- Kolom minimum: `id` TEXT PK; `publisher` TEXT NOT NULL; `source_title` TEXT NOT NULL; `source_type` TEXT NOT NULL CHECK (`source_type` IN ('CHEMICAL_DATABASE','SCIENTIFIC_PUBLICATION','OLFACTORY_REFERENCE','SUPPLIER_DOCUMENT','SCOPE_REFERENCE','OTHER')); `source_version` TEXT NULL; `published_at` INTEGER NULL; `accessed_at` INTEGER NOT NULL; `source_url` TEXT NULL; `source_identifier` TEXT NULL; `license_name` TEXT NULL; `license_url` TEXT NULL; `rights_status` TEXT NOT NULL CHECK (`rights_status` IN ('PENDING_REVIEW','METADATA_ONLY','FACTS_ONLY','LICENSED_FOR_DISTRIBUTION','NOT_ALLOWED')); `rights_notes` TEXT NULL; `dataset_version` TEXT NOT NULL.
- `SCOPE_REFERENCE` hanya mencatat sumber yang dipakai sebagai panduan cakupan internal. Sumber jenis ini tidak boleh menjadi provenance konten atau alasan untuk menyalin koleksi/struktur/teks sumber.
- IFF 14th Edition boleh dicatat sebagai `SCOPE_REFERENCE` internal saja. Jangan menyimpan hasil ekstraksi massal, salinan daftar terkurasi, deskripsi, tabel, atau struktur koleksi IFF di asset/repository aplikasi.
- Asset rilis hanya boleh memuat fakta/field yang hak penggunaan dan redistribusinya telah diperiksa. Status `PENDING_REVIEW`, `METADATA_ONLY`, atau `NOT_ALLOWED` tidak boleh menjadi dasar memasukkan konten deskriptif ke asset. `FACTS_ONLY` hanya untuk fakta yang dapat didistribusikan secara sah, bukan teks ekspresif atau kompilasi terlindungi.

### fragrance_knowledge_item
- Kolom minimum: `id` TEXT PK; `canonical_name` TEXT NOT NULL; `common_name` TEXT NULL; `chemical_name` TEXT NULL; `synonyms` TEXT NULL; `cas_number` TEXT NULL; `pubchem_cid` TEXT NULL; `molecular_formula` TEXT NULL; `olfactive_description` TEXT NULL; `odor_family` TEXT NULL; `perfumery_usage` TEXT NULL; `note_impact` TEXT NULL; `verification_status` TEXT NOT NULL CHECK (`verification_status` IN ('UNREVIEWED','VERIFIED','CONFLICT','INCOMPLETE')); `record_version` INTEGER NOT NULL.
- Identitas kimia, deskripsi olfaktori, keluarga aroma, dan penggunaan perfumery adalah klaim yang berbeda; setiap klaim harus didukung bukti yang sesuai. Jangan menganggap PubChem memvalidasi karakter aroma.
- Nama mirip tidak cukup untuk menyatukan record. Isomer, stereoisomer, natural isolate, campuran, dan nama dagang harus dibedakan bila identitasnya berbeda atau belum pasti.
- Field yang tidak diketahui tetap NULL. Dilarang mengarang atau mengisi otomatis dari fuzzy matching/AI.

### fragrance_knowledge_evidence
- Kolom minimum: `id` TEXT PK; `item_id` TEXT NOT NULL; `source_id` TEXT NOT NULL; `claim_field` TEXT NOT NULL; `source_locator` TEXT NULL; `evidence_note` TEXT NULL; `rights_status` TEXT NOT NULL CHECK (`rights_status` IN ('PENDING_REVIEW','FACTS_ONLY','LICENSED_FOR_DISTRIBUTION','NOT_ALLOWED')); `review_status` TEXT NOT NULL CHECK (`review_status` IN ('UNREVIEWED','ACCEPTED','CONFLICT','REJECTED')); `reviewed_at` INTEGER NULL.
- FK `item_id` → `fragrance_knowledge_item(id)`; FK `source_id` → `fragrance_knowledge_source(id)`; index pada `(item_id,claim_field)` dan `(source_id,review_status)`.
- Satu item dapat memiliki banyak bukti dari sumber berbeda. Satu sumber tidak otomatis mendukung semua field dalam item.
- `evidence_note` adalah catatan verifikasi internal yang ditulis sendiri, bukan tempat menyalin paragraf sumber.
- Bukti dari IFF yang hanya berstatus scope reference tidak boleh dipakai sebagai evidence untuk field item.

### Aturan runtime dan relasi
- Database pengetahuan tidak memiliki `tenant_id` dan tidak menyimpan harga, stok, supplier tenant, transaksi, pelanggan, atau formula pelanggan.
- T21 tetap mengambil nama/brand/notes produk dari `central_catalog_item`/`product_catalog`; knowledge bahan baku tidak boleh mengisi missing notes parfum jadi.
- T22 memakai `essential_oil_ingredient` dan `essential_oil_safety_reference` untuk metadata/safety. Tidak ada relasi yang mengubah fragrance knowledge menjadi safety reference.
- Database read-only bagi runtime. Pembaruan dataset melalui versi asset yang eksplisit; tidak melalui edit OWNER/KASIR.
- Tidak wajib membuat embedding/vector table pada MVP. Gunakan SQLite FTS/index hanya bila pengukuran menunjukkan perlu; query terbatas dan lazy.
- Tabel di atas adalah skema konseptual asset knowledge. Jangan menambah Room migration produksi sampai implementasi T21/T22-KB secara eksplisit menetapkan lokasi database dan strategi asset; jangan mengubah schema operasional tenant sebagai efek samping.


## Addendum T21/T22-KB — Model Data Compendium Fragrance Orisinal — 2026-12-27

Compendium adalah asset pengetahuan orisinal milik proyek, terpisah dari tabel operasional tenant dan katalog parfum jadi. Implementasi awal mengutamakan asset database read-only berversi; jangan menambah tabel Room tenant atau migrasi Room hanya untuk menampung knowledge base.

Model logis minimum asset:
- `kb_dataset_metadata`: dataset_id, dataset_version, schema_version, created_at, content_hash, release_status.
- `kb_material`: material_id stabil, preferred_name, material_type, chemical_identity_status, record_status.
- `kb_material_name`: material_id, name, normalized_name, language, name_type, verification_status.
- `kb_claim`: claim_id, material_id, claim_type, claim_value, claim_status, reviewed_at.
- `kb_source`: source_id, publisher_or_contributor, title, dataset_or_edition, version_or_date, source_identifier, source_url, license_name, usage_rights_status, reviewed_at.
- `kb_claim_evidence`: evidence_id, claim_id, source_id, locator, evidence_note, access_date, verification_status.

Ketentuan:
- Satu material dapat memiliki banyak nama, klaim, sumber, dan evidence.
- Satu klaim dapat didukung beberapa evidence; satu sumber dapat mendukung banyak klaim.
- `claim_type` minimal membedakan CHEMICAL_IDENTITY, OLFACTORY_CHARACTER, ODOR_FAMILY, PERFUMERY_FUNCTION, dan OTHER.
- Status klaim minimal VERIFIED, INCOMPLETE, CONFLICT, dan UNREVIEWED.
- Hak sumber minimal ALLOWED, METADATA_ONLY, PENDING_REVIEW, dan NOT_ALLOWED. Hanya ALLOWED yang boleh menyumbang konten ke asset rilis.
- Nilai yang tidak diketahui disimpan NULL; jangan mengisi melalui tebakan atau inferensi tanpa label.
- Identifier eksternal (mis. CAS/PubChem CID) adalah atribut identitas dengan provenance, bukan pengganti nama internal stabil.
- Ini model logis asset knowledge, bukan instruksi membuat tabel Room tenant. Format fisik boleh berupa SQLite read-only terpisah atau format asset terindeks yang memenuhi batas memori.
