# 03 — DATABASE SCHEMA
# POS-PARFUM-REFILL

**Status:** Fase 2 — baseline skema POS selesai disusun; menunggu Consistency Gate lintas delapan dokumen.  
**Database MVP:** SQLite melalui Room pada aplikasi POS Android.  
**Cakupan:** Database POS lokal. Database Platform Administrator terpisah.

## 1. Prinsip

1. Offline-first, satu tenant dan satu perangkat aktif pada MVP Utama.
2. Semua tabel domain toko memiliki tenant_id NOT NULL; seluruh relasi antartabel tenant memakai composite FK (tenant_id, id).
3. UUID TEXT sebagai primary key. Nomor transaksi/pembelian adalah nomor tampilan terpisah.
4. Uang memakai INTEGER Rupiah; volume memakai INTEGER ml bulat (INTEGER; tanpa pecahan); unit PCS memakai INTEGER. Dilarang memakai REAL/FLOAT/DOUBLE untuk uang atau volume.
5. Waktu memakai INTEGER epoch milliseconds UTC. UI menampilkan waktu lokal.
6. Ledger transaksi, pembayaran, stok, refund, dan audit tidak dihapus/ditimpa. Koreksi melalui reversal/adjustment.
7. Tidak ada foreign key lintas database atau lintas produk.
8. Master yang sudah dipakai transaksi diarsipkan/nonaktifkan, bukan dihapus.
9. Database server, sync multi-device, dan API remote bukan bagian MVP Utama.
10. File database POS wajib terenkripsi saat tersimpan. Kunci database acak dilindungi Android Keystore dan tidak pernah disimpan plaintext di database, log, atau backup.
11. Recovery key OWNER hanya ditampilkan satu kali saat inisialisasi dan disimpan OWNER secara offline; recovery key tidak disimpan di database.

## 2. Konvensi dan Aturan Umum

- Semua tabel tenant-scoped: id TEXT PK, tenant_id TEXT NOT NULL, created_at/updated_at INTEGER sesuai kebutuhan.
- Buat UNIQUE(tenant_id,id) untuk target composite FK.
- Aktifkan SQLite foreign_keys.
- Boolean INTEGER 0/1; enum TEXT dibatasi validasi domain dan CHECK bila praktis.
- Nominal uang non-negatif kecuali kolom delta ledger.
- Kuantitas stok wajib positif untuk penerimaan/konsumsi; delta ledger boleh positif atau negatif.
- Persentase komposisi memakai basis points: 10.000 = 100%.
- Volume disimpan langsung sebagai INTEGER ml; hasil resep dibulatkan ke ml bulat dengan largest remainder sebelum persistensi.
- Satuan bahan cair = ML; satuan barang fisik = PCS.
- Semua operasi checkout yang saling terkait dilakukan dalam satu transaksi Room atomik.

## 3. Identitas, Tenant, Pengguna, dan Lisensi

### tenant
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK UUID |
| tenant_code | TEXT | UNIQUE, NOT NULL |
| status | TEXT | ACTIVE, LOCKED, RECOVERY |
| created_at | INTEGER | NOT NULL |
| schema_data_version | INTEGER | NOT NULL |

### store_profile
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant, UNIQUE |
| store_name | TEXT | NOT NULL |
| address | TEXT | nullable |
| phone | TEXT | nullable |
| currency_code | TEXT | IDR |
| timezone_id | TEXT | Asia/Jakarta |
| created_at | INTEGER | NOT NULL |
| updated_at | INTEGER | NOT NULL |

### app_user
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| display_name | TEXT | NOT NULL |
| role | TEXT | OWNER atau CASHIER |
| is_active | INTEGER | 0/1 |
| created_at | INTEGER | NOT NULL |
| updated_at | INTEGER | NOT NULL |
| UNIQUE | (tenant_id,id) | composite target |

### user_credential
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| user_id | TEXT | FK app_user |
| pin_hash | BLOB | KDF output, NOT NULL |
| pin_salt | BLOB | NOT NULL |
| kdf_algorithm | TEXT | NOT NULL |
| kdf_parameters | TEXT | NOT NULL |
| pin_changed_at | INTEGER | NOT NULL |
| failed_attempt_count | INTEGER | default 0 |
| locked_until | INTEGER | nullable |
| UNIQUE | (tenant_id,user_id) | satu credential per user |

PIN plaintext tidak pernah disimpan/log/backup sebagai teks terbaca. Tidak ada akun atau PIN bersama.

### user_permission
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| user_id | TEXT | FK app_user |
| permission_code | TEXT | NOT NULL |
| is_allowed | INTEGER | 0/1 |
| updated_by_user_id | TEXT | FK OWNER |
| updated_at | INTEGER | NOT NULL |
| UNIQUE | (tenant_id,user_id,permission_code) | |

Izin kasir bersifat deny-by-default. Role menyediakan baseline, lalu OWNER dapat mengatur izin individual melalui tabel ini. Aksi sensitif yang ditetapkan OWNER-only tidak dapat diberikan kepada CASHIER melalui override.

### license_state
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant, UNIQUE |
| product_id | TEXT | NOT NULL |
| device_id | TEXT | NOT NULL; identitas instalasi yang terikat pada lisensi aktif |
| license_id | TEXT | NOT NULL |
| plan_code | TEXT | NOT NULL |
| issued_at | INTEGER | NOT NULL |
| valid_from | INTEGER | NOT NULL |
| valid_until | INTEGER | NOT NULL |
| license_sequence | INTEGER | NOT NULL |
| schema_version | INTEGER | NOT NULL |
| signed_payload | BLOB | NOT NULL |
| signature | BLOB | NOT NULL |
| public_key_id | TEXT | NOT NULL |
| last_validated_at | INTEGER | nullable |
| last_observed_wall_time | INTEGER | nullable |
| clock_anomaly_status | TEXT | NORMAL, SUSPECTED, LOCKED |
| updated_at | INTEGER | NOT NULL |

POS hanya menyimpan/memverifikasi lisensi QR bertanda tangan; tidak menyimpan private signing key. device_id wajib cocok dengan identitas instalasi aktif. Restore backup ke perangkat lain tidak mengubah device_id atau mengaktifkan perangkat baru; aktivasi ulang memerlukan QR otorisasi Platform Administrator.

## 4. Katalog, Produk, dan Harga

Jenis produk penjualan hanya lima: REFILL, PURE_SEED, BOTTLE, PERFUME_BAG, ACCESSORY. Tidak ada parfum jadi/finished perfume.

### product_catalog
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| product_type | TEXT | salah satu dari lima jenis di atas |
| local_name | TEXT | NOT NULL |
| sku | TEXT | nullable, UNIQUE per tenant bila diisi |
| unit_code | TEXT | ML atau PCS |
| linked_inventory_item_id | TEXT | FK inventory_item |
| is_active | INTEGER | 0/1 |
| created_at | INTEGER | NOT NULL |
| updated_at | INTEGER | NOT NULL |

### product_alias
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| product_catalog_id | TEXT | FK product_catalog |
| alias_text | TEXT | NOT NULL |
| normalized_alias | TEXT | NOT NULL |
| UNIQUE | (tenant_id,normalized_alias,product_catalog_id) | |

### central_catalog_item
Cache lokal entri katalog pusat yang dipilih ketika entitlement Premium aktif.
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK UUID lokal |
| tenant_id | TEXT | FK tenant |
| central_catalog_id | TEXT | ID sumber pusat |
| catalog_version | TEXT | NOT NULL |
| brand | TEXT | nullable |
| perfume_name | TEXT | NOT NULL |
| aliases_json | TEXT | nullable |
| display_name | TEXT | nullable |
| release_year | INTEGER | nullable |
| gender | TEXT | nullable |
| fragrance_family | TEXT | nullable |
| top_notes | TEXT | nullable |
| middle_notes | TEXT | nullable |
| base_notes | TEXT | nullable |
| overall_notes | TEXT | nullable |
| recommended_season | TEXT | nullable |
| usage_time | TEXT | nullable |
| downloaded_at | INTEGER | NOT NULL |
| UNIQUE | (tenant_id,central_catalog_id) | |

Tidak ada gambar pada MVP. Harga jual/modal tidak disimpan pada katalog pusat.

### local_fragrance_profile
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| central_catalog_item_id | TEXT | nullable FK central_catalog_item |
| local_name | TEXT | NOT NULL |
| local_aliases_json | TEXT | nullable |
| inventory_item_id | TEXT | FK inventory_item, NOT NULL |
| selling_price_per_ml_idr | INTEGER | NOT NULL, >= 0 |
| is_active | INTEGER | 0/1 |
| created_at | INTEGER | NOT NULL |
| updated_at | INTEGER | NOT NULL |

### inventory_item
Master bahan/barang yang memiliki stok fisik.
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| inventory_type | TEXT | SEED, ALCOHOL, DPG, BOTTLE, PERFUME_BAG, ACCESSORY |
| item_name | TEXT | NOT NULL |
| base_unit | TEXT | ML atau PCS |
| minimum_stock_base_units | INTEGER | nullable, >= 0 |
| is_active | INTEGER | 0/1 |
| created_at | INTEGER | NOT NULL |
| updated_at | INTEGER | NOT NULL |

### item_pricing
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| product_catalog_id | TEXT | FK product_catalog |
| selling_price_idr | INTEGER | NOT NULL, >= 0 |
| effective_from | INTEGER | NOT NULL |
| created_by_user_id | TEXT | FK app_user |
| created_at | INTEGER | NOT NULL |

### material_pricing_policy
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| inventory_item_id | TEXT | FK inventory_item |
| selling_price_per_ml_idr | INTEGER | NOT NULL, >= 0 |
| charge_to_customer | INTEGER | 0/1 |
| effective_from | INTEGER | NOT NULL |
| updated_by_user_id | TEXT | FK OWNER |
| updated_at | INTEGER | NOT NULL |

Alkohol dan DPG selalu memiliki form harga jual; charge_to_customer=0 hanya menggratiskan tagihan pelanggan, bukan biaya/HPP atau konsumsi stok.

## 5. Resep dan Batas Kasir

### refill_recipe
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| recipe_name | TEXT | NOT NULL; label/menu |
| description | TEXT | nullable |
| version_number | INTEGER | NOT NULL |
| is_active | INTEGER | 0/1 |
| created_by_user_id | TEXT | FK OWNER |
| created_at | INTEGER | NOT NULL |
| updated_at | INTEGER | NOT NULL |

### recipe_component
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| recipe_id | TEXT | FK refill_recipe |
| inventory_item_id | TEXT | FK inventory_item |
| component_role | TEXT | SEED, ALCOHOL, DPG |
| percentage_basis_points | INTEGER | 0..10000 |
| is_customer_chargeable | INTEGER | 0/1 |
| sort_order | INTEGER | NOT NULL |
| UNIQUE | (tenant_id,recipe_id,inventory_item_id) | |

Komposisi harus berjumlah 10.000 basis points untuk resep berbasis total campuran. Perubahan resep menghasilkan versi baru. Label 70%, 50%, 30%, 10%, atau 100% bukan rumus universal.

### cashier_usage_limit
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| inventory_item_id | TEXT | FK inventory_item |
| max_volume_per_refill_ml | INTEGER | nullable, > 0 |
| max_total_volume_per_refill_ml | INTEGER | nullable, > 0 |
| is_enabled | INTEGER | 0/1 |
| updated_by_user_id | TEXT | FK OWNER |
| updated_at | INTEGER | NOT NULL |

## 6. Pembelian, Batch, dan Ledger Persediaan

### purchase
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| purchase_number | TEXT | UNIQUE per tenant |
| supplier_name | TEXT | nullable, input manual |
| supplier_note | TEXT | nullable |
| purchased_at | INTEGER | NOT NULL |
| direct_extra_cost_idr | INTEGER | default 0 |
| subtotal_goods_idr | INTEGER | NOT NULL |
| total_cost_idr | INTEGER | NOT NULL |
| status | TEXT | DRAFT, POSTED, VOIDED |
| created_by_user_id | TEXT | FK OWNER |
| created_at | INTEGER | NOT NULL |
| posted_at | INTEGER | nullable |

Tidak ada supplier_discount field. Harga beli adalah harga aktual setelah negosiasi/potongan.

### purchase_line
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| purchase_id | TEXT | FK purchase |
| inventory_item_id | TEXT | FK inventory_item |
| quantity_base_units | INTEGER | NOT NULL, > 0 |
| package_volume_ml | INTEGER | nullable |
| actual_purchase_cost_idr | INTEGER | NOT NULL, >= 0 |
| allocated_extra_cost_idr | INTEGER | NOT NULL, >= 0 |
| final_line_cost_idr | INTEGER | NOT NULL, >= 0 |
| created_at | INTEGER | NOT NULL |

### inventory_batch
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| inventory_item_id | TEXT | FK inventory_item |
| purchase_line_id | TEXT | nullable FK purchase_line |
| batch_code | TEXT | NOT NULL |
| received_at | INTEGER | NOT NULL |
| received_quantity_base_units | INTEGER | NOT NULL, > 0 |
| received_cost_total_idr | INTEGER | NOT NULL, >= 0 |
| expiry_at | INTEGER | nullable |
| created_at | INTEGER | NOT NULL |
| UNIQUE | (tenant_id,inventory_item_id,batch_code) | |

### inventory_ledger
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| inventory_item_id | TEXT | FK inventory_item |
| batch_id | TEXT | nullable FK inventory_batch |
| movement_type | TEXT | OPENING, PURCHASE_RECEIPT, SALE_CONSUMPTION, REFUND_RETURN, ADJUSTMENT_IN, ADJUSTMENT_OUT, REVERSAL |
| quantity_delta_base_units | INTEGER | NOT 0; positif masuk, negatif keluar |
| reference_type | TEXT | PURCHASE, SALE, REFUND, ADJUSTMENT, REVERSAL |
| reference_id | TEXT | UUID sumber |
| idempotency_key | TEXT | NOT NULL |
| actor_user_id | TEXT | nullable FK app_user |
| reason | TEXT | wajib untuk adjustment/reversal |
| occurred_at | INTEGER | NOT NULL |

### stock_batch_allocation
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| inventory_item_id | TEXT | FK inventory_item |
| batch_id | TEXT | FK inventory_batch |
| source_type | TEXT | SALE_LINE_COMPONENT, REFUND_RETURN, ADJUSTMENT |
| source_id | TEXT | UUID sumber |
| allocated_quantity_base_units | INTEGER | NOT NULL, > 0 |
| allocated_cost_idr | INTEGER | NOT NULL, >= 0 |
| allocated_at | INTEGER | NOT NULL |
| idempotency_key | TEXT | NOT NULL |

### stock_adjustment
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| inventory_item_id | TEXT | FK inventory_item |
| adjustment_type | TEXT | INCREASE, DECREASE |
| quantity_base_units | INTEGER | NOT NULL, > 0 |
| reason | TEXT | NOT NULL |
| actor_user_id | TEXT | FK OWNER |
| approved_at | INTEGER | NOT NULL |
| created_at | INTEGER | NOT NULL |

Saldo item/batch dihitung dari ledger, bukan diedit langsung. Pembelian yang diposting membuat batch baru dan menambah stok. Penyesuaian stok hanya melalui OWNER dan alasan wajib.

## 7. Keranjang, Checkout, Transaksi, dan Pembayaran

### cart
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| cashier_user_id | TEXT | FK app_user |
| customer_id | TEXT | nullable FK customer_profile |
| status | TEXT | OPEN, CHECKOUT_PENDING, COMPLETED, CANCELLED |
| created_at | INTEGER | NOT NULL |
| updated_at | INTEGER | NOT NULL |

### cart_line
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| cart_id | TEXT | FK cart |
| product_catalog_id | TEXT | FK product_catalog |
| fragrance_profile_id | TEXT | nullable FK local_fragrance_profile; wajib untuk refill/pure seed berbasis aroma |
| quantity_base_units | INTEGER | NOT NULL, > 0 |
| seed_volume_ml | INTEGER | nullable |
| total_mixture_volume_ml | INTEGER | nullable, khusus refill |
| recipe_id | TEXT | nullable FK refill_recipe |
| recipe_version_number | INTEGER | nullable |
| unit_price_idr | INTEGER | NOT NULL, >= 0; kasir tidak dapat mengubah |
| discount_type | TEXT | NONE, NOMINAL, PERCENT |
| discount_value | INTEGER | default 0 |
| line_note | TEXT | nullable |
| created_at | INTEGER | NOT NULL |

### checkout_attempt
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK UUID dan idempotency key |
| tenant_id | TEXT | FK tenant |
| cart_id | TEXT | FK cart |
| payload_hash | TEXT | NOT NULL |
| status | TEXT | CREATED, PROCESSING, NEEDS_VERIFICATION, SUCCEEDED, FAILED |
| failure_code | TEXT | nullable |
| failure_message | TEXT | nullable, tanpa data rahasia |
| created_at | INTEGER | NOT NULL |
| updated_at | INTEGER | NOT NULL |
| UNIQUE | (tenant_id,id) | |

### sale_transaction
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| transaction_number | TEXT | UNIQUE per tenant |
| checkout_attempt_id | TEXT | UNIQUE FK checkout_attempt |
| cart_id | TEXT | FK cart |
| cashier_user_id | TEXT | FK app_user |
| customer_id | TEXT | nullable FK customer_profile |
| status | TEXT | SETTLED, CANCELLED, REFUNDED_PARTIAL, REFUNDED_FULL |
| subtotal_idr | INTEGER | NOT NULL, >= 0 |
| discount_total_idr | INTEGER | NOT NULL, >= 0 |
| grand_total_idr | INTEGER | NOT NULL, >= 0 |
| total_cost_idr | INTEGER | NOT NULL, >= 0 |
| settled_at | INTEGER | NOT NULL |
| created_at | INTEGER | NOT NULL |

### sale_line
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| transaction_id | TEXT | FK sale_transaction |
| product_catalog_id | TEXT | nullable FK product_catalog |
| fragrance_profile_id | TEXT | nullable FK local_fragrance_profile |
| product_type_snapshot | TEXT | lima jenis produk PRD saja |
| item_name_snapshot | TEXT | NOT NULL |
| quantity_base_units | INTEGER | NOT NULL, > 0 |
| unit_code_snapshot | TEXT | ML atau PCS |
| unit_price_idr | INTEGER | NOT NULL |
| subtotal_idr | INTEGER | NOT NULL |
| discount_idr | INTEGER | NOT NULL |
| line_total_idr | INTEGER | NOT NULL |
| cost_total_idr | INTEGER | NOT NULL |
| created_at | INTEGER | NOT NULL |

### sale_line_component
Snapshot komposisi refill/pure seed dan bahan yang dikonsumsi.
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| sale_line_id | TEXT | FK sale_line |
| inventory_item_id | TEXT | nullable FK inventory_item |
| component_type_snapshot | TEXT | SEED, ALCOHOL, DPG |
| component_name_snapshot | TEXT | NOT NULL |
| quantity_used_ml | INTEGER | NOT NULL, >= 0 |
| percentage_basis_points_snapshot | INTEGER | nullable |
| customer_chargeable_snapshot | INTEGER | 0/1 |
| selling_price_per_ml_snapshot_idr | INTEGER | nullable |
| charged_amount_idr | INTEGER | NOT NULL, >= 0 |
| cost_amount_idr | INTEGER | NOT NULL, >= 0 |

Komponen alkohol/DPG gratis tetap memiliki kuantitas dan biaya; charged_amount_idr boleh 0.

### payment
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| transaction_id | TEXT | FK sale_transaction |
| method | TEXT | CASH, TRANSFER, QRIS |
| amount_idr | INTEGER | NOT NULL, > 0 |
| reference_note | TEXT | nullable |
| recorded_by_user_id | TEXT | FK app_user |
| recorded_at | INTEGER | NOT NULL |
| idempotency_key | TEXT | UNIQUE per tenant |

Total seluruh payment wajib sama persis dengan grand_total_idr dan lunas saat checkout. Pembayaran non-tunai dicatat manual. Tidak ada gateway, cicilan, piutang, atau pembayaran bertahap.

## 8. Diskon, Kas, Refund

### discount_policy
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| discount_type | TEXT | NOMINAL, PERCENT |
| max_value | INTEGER | NOT NULL, >= 0 |
| cashier_allowed | INTEGER | 0/1 |
| requires_owner_approval | INTEGER | 0/1 |
| is_active | INTEGER | 0/1 |
| updated_by_user_id | TEXT | FK OWNER |
| updated_at | INTEGER | NOT NULL |

### cash_session
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| opened_by_user_id | TEXT | FK app_user |
| opened_at | INTEGER | NOT NULL |
| opening_float_idr | INTEGER | NOT NULL, >= 0 |
| closed_by_user_id | TEXT | nullable FK app_user |
| closed_at | INTEGER | nullable |
| physical_cash_count_idr | INTEGER | nullable |
| expected_cash_idr | INTEGER | nullable |
| difference_idr | INTEGER | nullable |
| closing_reason | TEXT | nullable |

### cash_movement
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| cash_session_id | TEXT | FK cash_session |
| movement_type | TEXT | CASH_IN, CASH_OUT, OWNER_WITHDRAWAL, REFUND |
| category | TEXT | NOT NULL |
| amount_idr | INTEGER | NOT NULL, > 0 |
| description | TEXT | nullable |
| reason | TEXT | nullable/wajib sesuai kategori |
| reference_type | TEXT | nullable |
| reference_id | TEXT | nullable |
| actor_user_id | TEXT | FK app_user |
| occurred_at | INTEGER | NOT NULL |

Expected cash = modal awal + penerimaan CASH + cash-in - cash-out/refund. Non-tunai tidak menambah kas fisik.

### refund
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| transaction_id | TEXT | FK sale_transaction |
| refund_number | TEXT | UNIQUE per tenant |
| amount_idr | INTEGER | NOT NULL, > 0 |
| method | TEXT | CASH, TRANSFER, QRIS |
| reason | TEXT | NOT NULL |
| performed_by_user_id | TEXT | FK OWNER |
| approved_by_user_id | TEXT | FK OWNER |
| refunded_at | INTEGER | NOT NULL |
| idempotency_key | TEXT | UNIQUE per tenant |

### refund_line
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| refund_id | TEXT | FK refund |
| sale_line_id | TEXT | FK sale_line |
| quantity_returned_base_units | INTEGER | default 0 |
| stock_return_accepted | INTEGER | 0/1 |
| stock_return_reason | TEXT | nullable |
| returned_cost_idr | INTEGER | default 0 |

Refund kumulatif tidak boleh melebihi pembayaran asal. Stok hanya kembali jika barang diterima secara fisik dan layak jual. Bahan refill terpakai tidak otomatis dikembalikan.

## 9. Pelanggan, Audit, dan Metadata

### customer_profile (MVP Lanjutan)
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| customer_number | TEXT | UNIQUE per tenant, tidak digunakan ulang |
| name | TEXT | NOT NULL |
| whatsapp_normalized | TEXT | nullable, UNIQUE per tenant bila diisi |
| notes | TEXT | nullable |
| is_active | INTEGER | 0/1 |
| marketing_consent | INTEGER | default 0 |
| marketing_consent_at | INTEGER | nullable |
| marketing_consent_source | TEXT | nullable |
| created_at | INTEGER | NOT NULL |
| updated_at | INTEGER | NOT NULL |

Nomor WhatsApp untuk komunikasi transaksi bukan persetujuan pemasaran. Persetujuan pemasaran default false.

### audit_log
| Kolom | Tipe | Aturan |
|---|---|---|
| id | TEXT | PK |
| tenant_id | TEXT | FK tenant |
| actor_user_id | TEXT | nullable FK app_user |
| action | TEXT | NOT NULL |
| entity_type | TEXT | NOT NULL |
| entity_id | TEXT | NOT NULL |
| reason | TEXT | nullable |
| before_summary | TEXT | nullable |
| after_summary | TEXT | nullable |
| occurred_at | INTEGER | NOT NULL |
| correlation_id | TEXT | nullable |

Audit tidak boleh memuat PIN, hash/salt credential, private key, token, atau secret.

### app_metadata
| Kolom | Tipe | Aturan |
|---|---|---|
| key | TEXT | PK |
| value | TEXT | NOT NULL |
| updated_at | INTEGER | NOT NULL |

Hanya metadata lokal non-rahasia, misalnya versi migrasi.

## 10. Relasi dan Constraint

- tenant 1—1 store_profile; tenant 1—N app_user, product_catalog, inventory_item, purchase, cart, sale_transaction, cash_session, customer_profile, audit_log.
- app_user 1—1 user_credential; app_user 1—N transaksi, pembelian, penyesuaian, dan audit.
- product_catalog 1—N product_alias dan item_pricing.
- inventory_item 1—N inventory_batch dan inventory_ledger.
- purchase 1—N purchase_line; setiap purchase_line yang diposting membuat satu inventory_batch.
- refill_recipe 1—N recipe_component.
- cart 1—N cart_line dan checkout_attempt.
- checkout_attempt 1—0..1 sale_transaction melalui sale_transaction.checkout_attempt_id (satu arah; tidak ada FK balik agar tidak membentuk siklus).
- sale_transaction 1—N sale_line dan payment; sale_line 1—N sale_line_component.
- sale_transaction 1—N refund; refund 1—N refund_line.
- stock_batch_allocation menghubungkan konsumsi ke batch FIFO.

Constraint minimum:
1. Composite FK tenant-scoped untuk semua relasi data toko.
2. CHECK quantity > 0 untuk penerimaan, pembayaran, refund, dan alokasi.
3. CHECK uang >= 0 kecuali delta ledger.
4. UNIQUE checkout ID, payment idempotency key, refund idempotency key, dan nomor transaksi.
5. Total komposisi resep aktif = 10.000 basis points.
6. Saldo stok item/batch tidak boleh negatif setelah posting.
7. Total payment = grand_total transaksi.
8. Refund kumulatif <= total payment asal.
9. CASHIER tidak dapat menulis data harga, modal, pembelian, batch, adjustment, dan refund.
10. Foreign key enforcement SQLite aktif.

Index minimum: tenant_id di semua tabel tenant; product_catalog(tenant_id,product_type,is_active); product_alias(tenant_id,normalized_alias); inventory_ledger(tenant_id,inventory_item_id,occurred_at); inventory_batch(tenant_id,inventory_item_id,received_at); sale_transaction(tenant_id,settled_at); checkout_attempt(tenant_id,status,updated_at); payment(tenant_id,transaction_id); customer_profile(tenant_id,whatsapp_normalized); audit_log(tenant_id,occurred_at).

## 11. Aturan Operasional Database

### 11.1 Checkout atomik
Dalam satu transaksi Room:
1. Validasi tenant, lisensi, entitlement, user, dan cart.
2. Validasi payload hash dan status checkout_attempt.
3. Validasi stok terkini seluruh item/bahan.
4. Alokasikan kebutuhan ke batch FIFO.
5. Simpan transaksi dan snapshot baris/komponen.
6. Simpan pembayaran lunas.
7. Simpan ledger stok dan alokasi batch.
8. Simpan audit dan tandai checkout SUCCEEDED.
9. Commit; jika satu langkah gagal, rollback seluruh perubahan.

### 11.2 Idempotensi
- checkout_attempt.id dibuat sebelum proses dan dipertahankan pada retry checkout yang sama.
- Payload hash berbeda dengan ID sama harus ditolak.
- NEEDS_VERIFICATION tidak boleh otomatis dianggap FAILED tanpa bukti rollback.
- Retry tidak boleh membuat transaksi, pembayaran, ledger, alokasi batch, atau audit finansial duplikat.

### 11.3 FIFO dan HPP
- Valuasi MVP menggunakan FIFO per item/bahan.
- Urut batch: received_at tertua, lalu batch id sebagai tie-breaker deterministik.
- Setiap alokasi menyimpan batch, kuantitas, dan biaya aktual.
- Biaya tambahan pembelian dialokasikan proporsional terhadap nilai pembelian setiap baris; sisa pembulatan Rupiah dibagikan secara deterministik agar total alokasi tepat sama dengan biaya tambahan.
- HPP berasal dari biaya batch yang dikonsumsi, bukan harga jual.
- Alkohol/DPG gratis tetap masuk HPP dan mengurangi stok.

### 11.4 Pembatalan dan refund
- Cart sebelum checkout boleh diedit/dihapus tanpa stock ledger.
- Pembatalan transaksi belum settled tidak membuat pengembalian stok karena stok belum pernah dikurangi.
- Checkout PROCESSING / NEEDS_VERIFICATION harus diselesaikan statusnya sebelum pembatalan.
- Transaksi settled hanya melalui refund OWNER.
- Refund tidak menghapus transaksi asal dan tidak otomatis menambah stok.

## 12. Keamanan Database, Migrasi, Backup, dan Restore

1. Database POS wajib terenkripsi saat tersimpan; kunci acak dilindungi Android Keystore dan tidak disimpan plaintext di database/log/backup. Recovery key OWNER yang ditampilkan satu kali saat setup digunakan untuk mengamankan material pemulihan backup lintas perangkat; recovery key tidak ikut disimpan di file backup.
2. Gunakan Room Migration eksplisit; destructive migration dilarang untuk database pengguna.
3. Setiap perubahan schema menaikkan database version dan menyediakan jalur migrasi dari versi yang didukung.
4. Migrasi mempertahankan transaksi, pembayaran, batch, ledger, refund, dan audit; jangan menghitung ulang snapshot historis memakai harga/resep terbaru.
5. Uji migrasi memakai fixture database versi lama, bukan hanya database kosong. Kegagalan migrasi tidak boleh membuat database kosong atau menimpa data lama.
6. Backup lokal otomatis dibuat maksimal sekali sehari ketika ada perubahan sejak backup terakhir; OWNER dapat membuat backup manual. Simpan maksimal tiga generasi backup lokal.
7. Backup terenkripsi dan integrity-verified, memuat metadata ID, waktu, versi aplikasi/skema, dan tenant. OWNER dapat mengekspor backup terenkripsi ke media eksternal.
8. Recovery key OWNER dibuat saat inisialisasi, ditampilkan satu kali, dan disimpan OWNER secara offline terpisah dari backup. Aplikasi tidak menyimpan recovery key yang dapat dibaca.
9. Restore memvalidasi integritas, versi schema, tenant/device/license binding, foreign key, dan konsistensi ledger pada staging database sebelum swap atomik.
10. Backup yang dipulihkan ke perangkat baru hanya memulihkan data; lisensi/perangkat baru tetap memerlukan QR otorisasi Platform Administrator. Restore tidak boleh menimpa device binding dengan identitas perangkat baru secara otomatis.
11. Jika restore/migrasi gagal, database aktif sebelumnya dan backup valid tetap utuh. Data tidak dihapus otomatis karena demo/langganan berakhir.
12. Jika penyimpanan penuh atau operasi tulis gagal, transaksi yang memerlukan perubahan database harus gagal secara utuh; tidak boleh ada transaksi, payment, ledger stok, atau audit finansial parsial.

## 13. Tahap Implementasi

**MVP Utama:** tenant, store_profile, app_user, user_credential, user_permission, license_state, product_catalog, product_alias, local_fragrance_profile, inventory_item, item_pricing, material_pricing_policy, refill_recipe, recipe_component, cashier_usage_limit, purchase, purchase_line, inventory_batch, inventory_ledger, stock_batch_allocation, stock_adjustment, cart, cart_line, checkout_attempt, sale_transaction, sale_line, sale_line_component, payment, discount_policy, cash_session, cash_movement, refund, refund_line, audit_log, app_metadata.

**MVP Lanjutan:** customer_profile dan perluasan CRM. Tabel promosi/loyalitas, Blend Assistant, Essential Oil Assistant, dan katalog pusat penuh hanya dirancang ketika aturan modul terkait sudah ditetapkan; jangan membuat tabel placeholder.

**Di luar MVP:** database server/sync multi-device, payment gateway, piutang/cicilan/pembayaran bertahap, cabang, parfum jadi, supplier debt.

## 14. Ketergantungan Dokumen Berikutnya

- 04-UI-UX-DESIGN.md harus memisahkan form OWNER untuk pembelian, harga, modal, inventori, penyesuaian, dan refund dari layar POS kasir.
- 05-API-CONTRACT.md harus memakai nama tabel/kolom, status checkout, dan error semantics yang konsisten; remote API tetap future-only pada MVP offline.
- 07-TASK-ROADMAP.md mengimplementasikan fondasi DB, master, pembelian/batch/FIFO, resep, checkout idempotent, pembayaran, refund, audit, backup secara bottom-up.
- 08-TEST-CHECKLIST.md mencakup tenant isolation, role denial, PIN lockout, FIFO, alkohol/DPG gratis, checkout retry/force-close, rollback, cancellation, partial refund, migrasi, backup, dan restore.
- Consistency Gate dilakukan satu kali setelah seluruh delapan dokumen selesai. Dokumen ini belum menjadi izin mulai coding.

## 15. Status
Database Schema Fase 2 menjadi baseline konseptual Room/SQLite untuk POS Parfum. Skema ini akan diselaraskan satu kali pada Consistency Gate terhadap PRD, Architecture, UI/UX, API Contract, Roadmap, dan Test Checklist sebelum implementasi.

## 16. Addendum Keputusan Desain yang Disetujui

Bagian ini merupakan keputusan final hasil pembahasan Fase 2. Jika terdapat perbedaan dengan uraian pada bagian sebelumnya, ketentuan pada Bagian 16 ini yang berlaku dan bagian terkait wajib diselaraskan sebelum Consistency Gate. Addendum ini tidak mengizinkan coding sebelum seluruh delapan dokumen selesai dan Gate dinyatakan PASSED.

### 16.1 Identitas, Tenant, Pengguna, dan Lisensi

1. Hapus kolom `tenant.schema_data_version`. Versi migrasi adalah metadata database lokal pada `app_metadata`.
2. Status tenant tetap terpisah dari status lisensi.
3. Pertahankan role OWNER dan CASHIER (label UI: KASIR), dengan deny-by-default dan pengaturan izin individual oleh OWNER. Aksi OWNER-only tidak dapat diberikan kepada kasir melalui override.
4. Kredensial PIN disimpan sebagai hash KDF beserta salt dan parameter KDF; PIN plaintext tidak pernah disimpan.
5. Pastikan minimal satu akun OWNER aktif selalu tersedia.
6. Tambahkan tabel `device_binding` untuk identitas perangkat POS yang terikat pada tenant. Pemindahan/perangkat baru memerlukan QR otorisasi Platform Administrator; restore backup tidak mengaktifkan perangkat baru.
7. `license_state` menyimpan status/periode lisensi terakhir yang berhasil diverifikasi, payload dan signature, sequence, serta penanda waktu/anomali clock. Simpan identitas challenge/sequence yang sudah digunakan untuk menolak QR replay.
8. Status lisensi, pembayaran langganan, dan identitas perangkat merupakan konsep/data terpisah. POS tidak menyimpan private signing key.

### 16.2 Katalog, Produk, dan Harga

1. `central_catalog_item` adalah cache lokal katalog pusat yang read-only bagi toko. Satu entri pusat hanya boleh diunduh satu kali per tenant berdasarkan `central_catalog_id`.
2. `local_fragrance_profile` menyimpan profil parfum lokal toko, termasuk parfum yang berasal dari entri pusat. `product_catalog` menjadi identitas produk operasional untuk transaksi dan inventaris; `product_alias` menangani nama alternatif/pencarian.
3. Hapus metadata kualitas katalog pusat: `refill_potential`, `confidence_level`, `data_source`, dan `verification_status` tidak disimpan dalam cache katalog POS.
4. Pertahankan metadata parfum: brand, nama, alias, nama tampilan, tahun rilis, gender, keluarga aroma, top/middle/base/overall notes, rekomendasi musim, dan waktu pemakaian.
5. Hilangkan duplikasi sumber harga parfum. Harga jual parfum refill disimpan sebagai harga per ml bibit yang berlaku bagi toko; transaksi menghitung jumlah ml bibit × harga jual per ml bibit.
6. Alkohol, DPG, dan fixative masing-masing memiliki harga jual per ml yang dapat diatur OWNER. Nilai 0 berarti gratis; nilai di atas 0 berarti dikenakan kepada pelanggan berdasarkan ml aktual yang digunakan. Harga beli bahan untuk HPP tetap terpisah dari harga jual pelanggan.
7. Harga jual bahan tambahan disimpan dalam riwayat harga efektif agar perubahan harga tidak mengubah transaksi terdahulu. Snapshot transaksi menyimpan harga per ml dan nominal yang benar-benar ditagihkan.
8. Harga botol, tas parfum, dan aksesori disimpan sebagai harga jual barang tersendiri.
9. Tambahkan tabel `supplier`. `purchase` menggunakan `supplier_id` nullable; supplier tidak menjadi atribut wajib pada master item karena satu item dapat dibeli dari beberapa supplier.
10. Tambahkan kategori inventaris `METANOL` dan `FIXATIVE` selain kategori yang sudah ada. Kategori bahan harus konsisten dengan item yang dapat dipilih dalam resep/layanan.
11. Produk/parfum yang sudah pernah dipakai transaksi tidak boleh dihapus permanen; OWNER hanya dapat menonaktifkan.

### 16.3 Resep dan Batas Penggunaan Kasir

1. Persentase resep menggunakan integer 0–100; total komposisi resep aktif tepat 100%. Tidak menggunakan desimal.
2. Hasil volume setiap komponen disimpan sebagai integer ml. Perhitungan antara boleh memiliki presisi lebih tinggi, lalu hasil akhir dibulatkan dengan Largest Remainder sehingga jumlah seluruh komponen tepat sama dengan volume target.
3. Resep dapat memuat bibit, alkohol, DPG, fixative, dan metanol jika OWNER mengizinkannya sebagai komponen resep. Resep bibit murni diperbolehkan.
4. Perubahan resep menghasilkan versi baru; versi yang sudah digunakan transaksi tidak ditimpa atau dihapus.
5. Snapshot transaksi menyimpan versi resep, persentase, jumlah ml aktual, identitas/nama bahan, harga jual per ml, biaya, dan nominal tagihan setiap komponen.
6. Batas kasir berlaku per bahan secara terpisah pada setiap transaksi/refill, bukan akumulasi seluruh bahan. Pemakaian sampai batas diizinkan; jika salah satu bahan melampaui batasnya, diperlukan persetujuan OWNER melalui PIN.
7. Tambahkan `stock_usage_approval` untuk antrean/hasil persetujuan: tenant, transaksi/cart atau permintaan, bahan, jumlah diminta, kasir, status, OWNER pemberi keputusan, waktu, dan alasan. Permintaan yang menunggu tidak boleh mengurangi stok.
8. Setiap keputusan persetujuan/penolakan dicatat di audit log.

### 16.4 Layanan Cuci Botol dengan Metanol

1. Checkout menyediakan opsi layanan cuci botol menggunakan metanol per baris botol/refill. Kasir dapat memilih hanya botol tertentu dalam satu transaksi.
2. OWNER mengatur satu takaran metanol tetap dalam ml per botol, tanpa membedakan kapasitas botol.
3. OWNER mengatur harga layanan cuci botol. Harga 0 berarti gratis; harga di atas 0 ditagihkan sebagai layanan terpisah.
4. Jumlah metanol yang dikonsumsi = takaran tetap per botol × jumlah botol yang dipilih untuk dicuci.
5. Tambahkan konfigurasi layanan cuci botol dan snapshot layanan pada transaksi (misalnya `sale_line_service`), mencakup nama layanan, jumlah botol, takaran ml/botol, total metanol, harga layanan per botol, total tagihan, dan biaya HPP.
6. Pemakaian metanol dicatat sebagai konsumsi stok layanan, bukan komponen resep parfum. Berlaku validasi stok, FIFO, batas pemakaian kasir per bahan, dan persetujuan OWNER yang sama.
7. Jika stok metanol tidak cukup atau persetujuan yang diwajibkan belum diberikan, checkout tidak boleh diselesaikan.

### 16.5 Pembelian, Batch, Stok, dan Ledger

1. Tambahkan `supplier`; pembelian dapat tetap dicatat tanpa supplier terdaftar.
2. Penerimaan pembelian membuat batch; valuasi pemakaian menggunakan FIFO. Harga beli dan biaya tambahan dialokasikan ke batch untuk HPP.
3. `inventory_ledger` bersifat append-only. Koreksi dilakukan melalui reversal/adjustment, bukan mengubah histori.
4. Semua operasi transaksi dan stok terkait harus atomik. Stok tidak boleh negatif; kegagalan tulis/penyimpanan menggagalkan checkout secara utuh.
5. Tambahkan `stock_opname` dan `stock_opname_line`. Simpan snapshot stok sistem saat opname dimulai, stok fisik, dan selisih. Hasil opname tidak langsung mengubah stok; setelah disetujui OWNER, buat adjustment dan ledger.
6. Opname dapat dilakukan offline. Selisih harus direkonsiliasi terhadap ledger sejak snapshot awal agar transaksi yang terjadi selama opname tidak tertimpa.
7. Pengeluaran stok nonpenjualan dicatat sebagai transaksi pengeluaran tersendiri dengan kategori dan alasan: rusak/tumpah, operasional, sampel/tester, kehilangan, atau lainnya. Persetujuan OWNER wajib dan hasilnya masuk ledger.
8. Stock-in dan penyesuaian stok hanya oleh OWNER. Semua perubahan memiliki aktor, waktu, alasan, referensi, dan idempotency key.

### 16.6 Keranjang, Checkout, Transaksi, dan Pembayaran

1. Satu botol refill adalah satu `sale_line` tersendiri. Volume, resep, komposisi, dan opsi cuci botol melekat pada baris botol tersebut.
2. Jenis item penjualan tetap REFILL, PURE_SEED, BOTTLE, PERFUME_BAG, ACCESSORY. Layanan cuci botol dicatat sebagai layanan tambahan, bukan jenis parfum.
3. Checkout memvalidasi ulang harga, stok, resep, batas kasir, persetujuan, dan total tagihan.
4. Checkout menggunakan idempotency key dan transaksi database atomik.
5. Transfer/QRIS harus dikonfirmasi OWNER sebelum transaksi dinyatakan lunas/settled. Selama menunggu verifikasi, transaksi berstatus tertunda/verifikasi; stok penjualan tidak boleh diposting sebagai konsumsi final dan transaksi tidak boleh dihitung sebagai kunjungan loyalitas.
6. Pembayaran CASH dapat diselesaikan kasir sesuai hak akses. Pembayaran campuran didukung; jumlah pembayaran terkonfirmasi harus tepat sama dengan grand total.
7. Snapshot transaksi menyimpan harga jual per ml bibit, harga jual per ml bahan tambahan, harga layanan, kuantitas, komposisi, diskon, biaya/HPP, dan nominal aktual.
8. Nomor transaksi menggunakan prefix TRX dan unik per tenant.
9. Keranjang/draft dapat dibatalkan sebelum transaksi settled. Transaksi settled tidak dihapus atau dibatalkan langsung; koreksi dilakukan melalui refund OWNER dengan alasan wajib.

### 16.7 Diskon, Kas, dan Refund

1. Pisahkan konfigurasi promosi/diskon dari catatan penerapan promosi pada transaksi. Snapshot menyimpan nama/jenis promosi, nilai, sasaran, dan nominal manfaat aktual.
2. Cakupan promosi yang disetujui: diskon nominal/persentase, diskon aroma/kategori terpilih, bonus parfum/aroma, hadiah minimum pembelian, dan program kunjungan (contoh 10 kunjungan + 1 refill gratis).
3. Satu kunjungan dihitung berdasarkan kunjungan/transaksi lunas yang memenuhi syarat, bukan jumlah botol dalam transaksi.
4. Setiap kasir wajib membuka dan menutup sesi kas sendiri. Satu sesi tidak boleh digunakan bersama beberapa kasir.
5. Kas fisik hanya menghitung transaksi CASH, modal awal, kas masuk/keluar, dan refund CASH. Transfer/QRIS tidak menambah saldo laci kas.
6. Pengeluaran kas memerlukan persetujuan OWNER dan wajib memiliki kategori/alasan.
7. Refund hanya oleh OWNER, alasan wajib, mendukung refund sebagian/penuh, dan tidak menghapus transaksi/pembayaran asli.
8. `refund_line` wajib menyimpan nominal refund yang dialokasikan ke setiap baris transaksi agar total baris dapat direkonsiliasi dengan header refund.
9. Untuk pembayaran campuran, OWNER boleh memilih metode pengembalian secara manual; metode dan nominal tiap pengembalian dicatat. Refund kumulatif tidak boleh melebihi pembayaran asal.
10. Stok hanya kembali jika barang diterima secara fisik dan dinyatakan layak. Bahan refill yang telah terpakai tidak otomatis kembali menjadi stok.

### 16.8 Pelanggan, Loyalitas, Audit, dan Metadata

1. `customer_profile` menjadi fondasi pelanggan MVP Lanjutan; nomor anggota dibuat otomatis dengan konfigurasi OWNER (prefix, nomor awal, jumlah digit). Nomor yang telah diterbitkan tidak berubah dan tidak digunakan ulang.
2. Nomor/alamat/WhatsApp opsional sesuai kebutuhan. Kontak transaksi terpisah dari consent pemasaran; consent WhatsApp marketing default false.
3. Tambahkan tabel preferensi aroma pelanggan; satu pelanggan dapat memiliki banyak preferensi.
4. Tambahkan tabel segmen pelanggan dan relasi anggota segmen; satu pelanggan dapat masuk ke banyak segmen. OWNER dapat mengelola segmen.
5. Penggabungan pelanggan duplikat hanya oleh OWNER. Pelanggan yang telah memiliki transaksi tidak dapat dihapus permanen; hanya dinonaktifkan atau digabung.
6. Catatan kunjungan/loyalitas harus menyimpan transaksi sumber dan status kontribusi. Satu transaksi lunas yang memenuhi syarat = satu kunjungan, berapa pun jumlah botolnya. Refund penuh membatalkan kontribusi kunjungan/progres hadiah tetapi riwayat tidak dihapus. Refund sebagian tidak otomatis membatalkan kunjungan.
7. `audit_log` append-only dan menggunakan hash-chain untuk mendeteksi perubahan. Catat aktor, aksi, objek, waktu, alasan, ringkasan perubahan, serta keputusan persetujuan/penolakan. Jangan menyimpan PIN, credential secret, private key, token, atau secret.
8. `app_metadata` hanya menyimpan metadata lokal nonrahasia, termasuk versi skema, status migrasi, konfigurasi nomor anggota, identitas instalasi, waktu validasi lisensi, status anomali clock, dan metadata backup/restore.
9. Private key dan rahasia kriptografi tidak boleh disimpan dalam `app_metadata`.

### 16.9 Relasi, Integritas, dan Retensi

1. Semua tabel tenant-scoped harus memiliki UNIQUE(tenant_id,id) dan composite foreign key untuk relasi tenant-scoped.
2. Validasi role OWNER, status aktif, dan kewenangan dilakukan pada domain/application layer selain constraint relasional.
3. Relasi polimorfik wajib memiliki validasi referensi dan strategi integritas yang terdokumentasi; gunakan FK spesifik bila memungkinkan.
4. Operasi checkout, payment settlement, konsumsi stok, alokasi FIFO, layanan cuci botol, audit, dan pembaruan loyalitas harus konsisten secara atomik atau melalui status pending yang dapat dipulihkan secara deterministik.
5. Master produk/parfum dan pelanggan yang telah direferensikan transaksi tidak boleh dihapus permanen; gunakan status nonaktif/merge.
6. Indeks ditentukan berdasarkan query nyata untuk pencarian katalog, transaksi, pelanggan, stok/batch, ledger, sesi kas, refund, dan audit.

