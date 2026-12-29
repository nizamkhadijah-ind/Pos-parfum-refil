# 08 — TEST CHECKLIST
# POS-PARFUM-REFILL

**Status:** Fase 4 — checklist pengujian fungsional, integritas, keamanan, dan perangkat.  
**Acuan:** PRD, Architecture, Database Schema, UI/UX, API Contract, dan Task Roadmap.  
**Ketentuan:** Checklist ini menjadi dasar uji; hasil harus dicatat aktual. Jangan memberi status lulus tanpa bukti eksekusi.

## 1. Cara Mencatat Pengujian

Untuk setiap skenario, catat:
- ID skenario dan Task ID terkait.
- Build/version aplikasi, perangkat, Android version, dan kondisi koneksi.
- Data awal/precondition.
- Langkah uji.
- Hasil aktual dan expected result.
- Bukti (screenshot/video/log yang disanitasi) bila relevan.
- Status PASS/FAIL/BLOCKED dan catatan defect.

Jangan memakai data produksi nyata untuk pengujian destruktif. Gunakan tenant dan data uji terisolasi.

## 2. Fondasi, Login, Tenant, dan Keamanan

- [ ] **TC-001 / T00** — Build debug dari repository bersih berhasil; package/applicationId tidak berubah.
- [ ] **TC-002 / T01** — Model uang, ml, PCS, persen resep menolak nilai pecahan/negatif yang tidak sah.
- [ ] **TC-003 / T02** — Login OWNER dan CASHIER berhasil dengan PIN individual yang benar.
- [ ] **TC-004 / T02** — PIN salah berulang memicu lockout progresif; akun nonaktif ditolak.
- [ ] **TC-005 / T02** — Database/log tidak menyimpan PIN plaintext, recovery key, atau private key.
- [ ] **TC-006 / T02** — CASHIER ditolak saat memanggil use case OWNER-only walau UI dipaksa/diakses langsung.
- [ ] **TC-007 / T03** — Database tersimpan dalam bentuk terenkripsi; tidak ada salinan plaintext tertinggal.
- [ ] **TC-122 / T05-USER-01** — OWNER dapat melihat daftar akun CASHIER; daftar kosong menampilkan empty state tanpa data dummy.
- [ ] **TC-123 / T05-USER-01** — OWNER membuat akun CASHIER dengan nama dan PIN valid; akun memiliki identitas unik dan PIN tidak tersimpan/terekam sebagai plaintext.
- [ ] **TC-124 / T05-USER-01** — Nama tampilan CASHIER dapat diubah tanpa mengubah user ID atau histori transaksi/sesi.
- [ ] **TC-125 / T05-USER-01** — OWNER dapat menonaktifkan dan mengaktifkan kembali akun CASHIER; akun nonaktif ditolak saat login, histori tetap ada.
- [ ] **TC-126 / T05-USER-01** — Reset PIN memerlukan autentikasi OWNER, mengganti credential, dan tidak menampilkan PIN lama.
- [ ] **TC-127 / T05-USER-01** — Permission override per CASHIER hanya menerima permission yang diizinkan; default-deny dan OWNER-only tetap tidak dapat diberikan.
- [ ] **TC-128 / T05-USER-01** — CASHIER ditolak membuka layar maupun memanggil langsung seluruh use case pengelolaan pengguna.
- [ ] **TC-129 / T05-USER-01** — Akun OWNER dilindungi; modul tidak dapat mengubah role, menonaktifkan OWNER, menghapus akun, atau menghilangkan OWNER aktif terakhir.
- [ ] **TC-130 / T05-USER-01** — Pembuatan, perubahan nama, aktivasi/nonaktif, reset PIN, dan perubahan permission tercatat pada audit log tanpa PIN/hash/salt.
- [ ] **TC-131 / T05-USER-01** — Pengelolaan akun tetap berjalan offline; kegagalan penyimpanan tidak menghasilkan perubahan parsial pada akun, credential, permission, atau audit.
- [ ] **TC-008 / T03** — Foreign key dan composite tenant key menolak relasi lintas tenant.
- [ ] **TC-009 / T03** — Constraint unique, not-null, check, dan index inti bekerja.
- [ ] **TC-010 / T03** — Migration dari fixture versi lama mempertahankan seluruh data dan histori.
- [ ] **TC-011 / T03** — Migrasi gagal tidak membuat database kosong atau mengganti database aktif.

## 3. Tenant, Lisensi, QR, dan Offline

- [ ] **TC-012 / T04** — Setup tenant membuat tenant ID unik/immutable dan store_profile 1:1.
- [ ] **TC-013 / T04** — Demo berlaku 14 hari, tidak otomatis menjadi langganan berbayar.
- [ ] **TC-014 / T04** — Paket Biasa/Premium menghasilkan entitlement sesuai PRD.
- [ ] **TC-015 / T04 QR Cross-App — BLOCKED-DEPENDENCY** — QR Response resmi dari Platform Administrator App dengan signature valid, challenge aktif, product/tenant/device cocok diterima.
- [ ] **TC-016 / T04 QR Cross-App — BLOCKED-DEPENDENCY** — QR kedaluwarsa, replay, signature invalid, key tidak dikenal/dicabut, sequence mundur, dan binding mismatch ditolak.
- [ ] **TC-017 / T04 QR Cross-App — BLOCKED-DEPENDENCY** — Challenge QR yang sama tidak dapat dipakai dua kali pada pertukaran nyata POS ↔ Platform Administrator App.
- [ ] **TC-018 / T04** — Perpanjangan sebelum expiry menambah sisa masa aktif, bukan mengganti sisa durasi.
- [ ] **TC-019 / T04** — Expiry mengunci transaksi baru; grace 30 hari hanya view/export; Recovery Mode mengikuti PRD.
- [ ] **TC-020 / T04** — Clock rollback mencurigakan memblokir transaksi baru sementara tanpa menghilangkan akses yang diizinkan.
- [ ] **TC-021 / T04** — Restore backup ke perangkat baru tidak mengaktifkan device binding baru.
- [ ] **TC-022 / T04** — Operasional lokal yang diizinkan tetap berjalan tanpa internet.
- [ ] **TC-111 / T04 Foundation** — Trusted key registry kosong menolak QR Response (fail-closed); tidak ada fallback menerima signature.
- [ ] **TC-112 / T04 Foundation** — Unit test keypair uji mencakup signature, challenge, expiry, replay, sequence, dan binding; tidak dianggap sebagai bukti integrasi lintas-aplikasi.
- [ ] **TC-113 / T04-D DEBUG Simulator** — Pada build DEBUG, simulator menandatangani QR Response dari request aktif dan response diterima melalui verifikasi normal; label simulasi tampil jelas.
- [ ] **TC-114 / T04-D DEBUG Simulator** — Signature/payload diubah, challenge expired/replay, dan tenant/product/device mismatch ditolak; tidak ada mutasi lisensi untuk kasus gagal.
- [ ] **TC-115 / T04-D Release Isolation** — Build RELEASE tidak memuat/menampilkan simulator atau private key DEBUG dan tetap fail-closed tanpa public key resmi.

## 3.1 Migrasi Identitas Android (T04-E)

- [ ] **TC-116 / T04-E** — Build DEBUG dan RELEASE memakai applicationId `com.sumberbarokah.parfummatrix`; namespace serta root package Kotlin `com.sumberbarokah.posparfumrefill`; manifest, R, BuildConfig, test, dan import tidak mengalami unresolved reference.
- [ ] **TC-117 / T04-E** — APK/merged manifest mengonfirmasi identitas baru; tidak ada package lama aktif; seluruh test dan release-isolation T04-D tetap lulus; database/schema/encryption, product_id, tenant/license binding, dan QR verification tidak berubah.

### 3.2 Verifikasi Visual Onboarding T04

- [ ] **TC-118 / T04 UI Correction** — Pada HP, layar Pendaftaran Toko memakai satu kolom form fokus, progres ringkas, informasi struk opsional dapat dilipat, dan tidak menampilkan Tenant ID/UUID/ID perangkat pada alur normal.
- [ ] **TC-119 / T04 UI Correction** — Setup OWNER mengikuti pola visual yang sama; helper keamanan PIN singkat dan tidak memaparkan istilah teknis yang tidak dibutuhkan pengguna.
- [ ] **TC-120 / T04 UI Correction** — Seluruh field wajib/opsional, validasi, banner, submit/loading, keyboard, rotasi, dan state form tetap berfungsi; tidak ada clipping/overflow pada HP target.
- [ ] **TC-121 / T04 UI Correction** — Pendaftaran tenant dan setup OWNER tetap menghasilkan data yang sama sesuai TC-012; tidak ada perubahan domain, database, lisensi, device binding, atau urutan alur.

## 4. Katalog, Harga, Resep, dan Kalkulasi

### 4.0 T05 — Katalog Lokal, Pencarian, Harga, dan Resep

- [ ] **TC-139 / T05** — OWNER dapat membuat, mengubah, dan menonaktifkan katalog lokal; entri nonaktif tidak muncul pada pilihan transaksi.
- [ ] **TC-140 / T05** — KASIR hanya dapat mencari/memilih item aktif dan membaca harga jual; akses mutasi katalog dan harga modal ditolak pada domain/use case.
- [ ] **TC-141 / T05** — Harga bibit/refill dihitung per ml dan terpisah dari harga modal batch; harga bahan alkohol/DPG/fixative 0 berarti gratis tetapi pemakaian stok/HPP tetap tercatat.
- [ ] **TC-142 / T05** — Resep hanya menerima persentase integer 0–100 dengan total tepat 100; nilai negatif, pecahan, di atas 100, dan total tidak 100 ditolak.
- [ ] **TC-143 / T05** — PURE_SEED tidak meminta/menggunakan resep; kalkulasi refill memakai volume aktual, bukan kapasitas wadah.
- [ ] **TC-144 / T05** — Largest Remainder menghasilkan komponen ml integer dengan jumlah tepat sama dengan volume aktual pada kombinasi persentase dan volume uji; hasil per bahan menjadi batas maksimal pemakaian pada cart line.
- [ ] **TC-170 / T05** — Resep full bibit (bibit 100%, alkohol/DPG/fixative 0%) memakai seluruh volume aktual sebagai bibit dan tidak mengurangi stok bahan campuran.
- [ ] **TC-171 / T07-T09** — Kasir tidak memiliki layar/pengaturan limit manual per aroma/bahan maupun approval pemakaian; kebutuhan bahan dihitung otomatis dari resep dan volume aktual.
- [ ] **TC-172 / T07-T09** — Volume aktual tidak boleh melebihi kapasitas botol; jika stok salah satu bahan hasil kalkulasi tidak cukup, seluruh checkout ditolak tanpa pengurangan stok parsial.
- [ ] **TC-145 / T05** — Perubahan harga atau resep tidak mengubah snapshot transaksi historis.
- [ ] **TC-146 / T05** — Pencarian Brand/Nama Parfum/metadata aroma mengembalikan UUID parfum yang benar tanpa membuat identitas duplikat.
- [ ] **TC-147 / T06** — Koreksi harga batch yang telah terpakai sebagian memperbarui `remaining_acquisition_cost_total` sesuai delta stok tersisa; biaya awal dan alokasi historis immutable.
- [ ] **TC-148 / T06** — Konsumsi FIFO berikutnya memakai nilai modal efektif tersisa, bukan `unit_cost_scaled` awal; alokasi, kuantitas, dan nilai sisa tepat hingga batch habis.
- [ ] **TC-149 / T06** — Koreksi harga batch belum terpakai mengubah seluruh nilai modal efektif; konsumsi pertama/terakhir merekonsiliasi biaya batch terkoreksi.
- [ ] **TC-150 / T06** — Koreksi supplier/catatan tersimpan pada header nota; tidak membuat correction line/ledger palsu dan tidak mengubah stok/HPP.
- [ ] **TC-151 / T06** — Koreksi multi-baris dan metadata header atomik; kegagalan satu perubahan tidak meninggalkan nilai modal efektif, ledger, atau audit parsial.
- [ ] **TC-152 / T06** — Migrasi database lama mengisi `remaining_acquisition_cost_total` dari biaya awal + delta nilai stok tersisa - alokasi historis Rupiah secara tepat; database dengan histori/skala lama yang tidak dapat dibuktikan gagal aman tanpa kehilangan/perubahan data aktif.
- [ ] **TC-153 / T06** — `unit_cost_scaled` memakai `COST_SCALE=1_000_000` mikro-Rupiah per ml/PCS; `allocated_cost_total` dan seluruh total/delta biaya tetap Rupiah integer. Tidak ada operasi aritmetika lintas satuan tanpa konversi eksplisit.
- [ ] **TC-154 / T06** — Alokasi FIFO parsial memakai integer ratio dan pembulatan deterministik; alokasi terakhir menyerap seluruh sisa biaya. Jumlah alokasi tepat sama dengan biaya batch terkoreksi, termasuk kasus pembagian tidak habis.
- [ ] **TC-155 / T06** — Migrasi menolak database lama dengan `allocated_cost_scaled` yang skala/semantiknya tidak dapat dibuktikan; database aktif tetap utuh dan tidak dibuat ulang.

### 4.1 T05-UI-01 — App Shell, Beranda, dan Workspace

**Waktu pelaksanaan:** TC-UI-01 sampai TC-UI-14 dan TC-UI-27 sampai TC-UI-30 dapat diverifikasi dengan unit/UI test, preview, atau emulator selama implementasi. Pemeriksaan pada perangkat Android fisik untuk seluruh aspek UI ditunda dan digabung ke Bagian 10 setelah seluruh modul aplikasi selesai; tidak menjadi syarat untuk melanjutkan roadmap.

- [ ] **TC-UI-01** OWNER dan KASIR login valid masuk ke Beranda setelah gate tenant/perangkat/lisensi terpenuhi.
- [ ] **TC-UI-02** Bottom navigation HP menampilkan lima menu dalam urutan Beranda, Transaksi, Riwayat, Pelanggan, Lainnya; sama pada OWNER dan KASIR.
- [ ] **TC-UI-03** Menu yang modulnya belum tersedia berstatus nonaktif dan tidak membuka placeholder, data dummy, atau alur palsu.
- [ ] **TC-UI-15** Seluruh aplikasi memakai identitas Emerald Luxe: Emerald Deep #123F36, Emerald #176B58, dan Sage #A8C9B7; Royal Plum serta hitam–gold tidak digunakan sebagai identitas brand.
- [ ] **TC-UI-16** Kontras emerald/sage/teks pada tema Light, Dark, dan System terbaca untuk tombol, ikon, label, chip, disabled state, dan selected state; status sukses/peringatan/error tetap memakai warna semantik.
- [ ] **TC-UI-17** Instalasi bersih: splash/launch, loading awal, aktivasi/lisensi, pendaftaran toko, setup OWNER/PIN, dan login sejak frame pertama memakai tema Emerald Luxe; tidak ada kilatan warna default.
- [ ] **TC-UI-18** Preferensi Light/Dark/System diterapkan sebelum UI utama tampil, tersimpan setelah force close/restart, dan seluruh layar onboarding hingga workspace mengikuti pasangan Emerald Luxe yang sama. Instalasi baru memakai System.
- [ ] **TC-UI-19** Tema Light: background #F3F3EA, surface #FFFFFF, header/bottom navigation #E5EDE7, selected #D4E5DA, teks utama #1B2822; semua elemen menyatu tanpa panel putih polos.
- [ ] **TC-UI-20** Tema Dark: background #141B18, surface #1D2822, header/bottom navigation #202D26, selected #30483A, teks utama #F1F5F1; semua elemen menyatu tanpa panel hitam terpisah.

- [ ] **TC-UI-27** Header/menu tema Dark memakai Classic Jade #00A86B dan seluruh teks/ikon di atasnya putih #FFFFFF; tidak ada teks hijau di atas latar hijau.
- [ ] **TC-UI-28** Header/menu tema Light memakai Imperial Jade #00A878 dan seluruh teks/ikon di atasnya putih #FFFFFF; tidak ada teks hijau di atas latar hijau.
- [ ] **TC-UI-29** Teks konten Light memakai warna netral gelap (#252525/#666666), sedangkan teks konten Dark memakai warna netral terang (#F5F5F5/#C4D0CA); teks konten tidak seluruhnya hijau.
- [ ] **TC-UI-30** Tombol utama, teks tombol, selected tint, disabled state, ikon, badge, dan status memiliki kontras memadai pada kedua tema; fungsi navigasi tetap berjalan.
- [ ] **TC-UI-04** Header menampilkan nama toko dan label role OWNER/KASIR berdampingan; label sesuai sesi aktif dan bukan kontrol pergantian role.
- [ ] **TC-UI-05** Search bar produk/aroma terlihat di bagian atas dan pencarian memakai katalog lokal yang tersedia tanpa mengubah perilaku pencarian.
- [ ] **TC-UI-06** Area tengah hanya menampilkan ringkasan/aktivitas dari sumber data nyata; data kosong memakai empty state dan tidak menampilkan angka dummy.
- [ ] **TC-UI-07** Menu Lainnya menampilkan seluruh menu pengelolaan/pengaturan termasuk item OWNER-only pada akun OWNER maupun KASIR.
- [ ] **TC-UI-08** OWNER dapat membuka pengaturan OWNER-only; KASIR melihat item yang sama nonaktif dengan label Khusus Pemilik/ikon kunci dan tidak dapat membuka/menjalankan mutasi.
- [ ] **TC-UI-09** Pemanggilan langsung use case OWNER-only oleh KASIR tetap ditolak; UI disabled bukan satu-satunya kontrol keamanan.
- [ ] **TC-UI-10** Katalog, Resep, dan Batas Bahan berada di Lainnya, bukan bottom navigation utama; akses sesuai role tetap berfungsi.
- [ ] **TC-UI-11** Status lisensi, aktivasi QR, profil toko, perangkat, dan logout dapat dijangkau dari kelompok akun/pengaturan sesuai izin; Recovery Mode tidak dapat dilewati.
- [ ] **TC-UI-12** Tombol kembali Android mengikuti hierarki dialog → detail → Beranda dan tidak keluar workspace secara tak terduga.
- [ ] **TC-UI-13** Tampilan adaptif pada HP/tablet, rotasi, keyboard, font scaling, dan tidak overflow/clipping.
- [ ] **TC-UI-14** Tidak ada perubahan data, role, harga, resep, entitlement, tenant/device binding, lisensi, database, atau aturan bisnis akibat redesign.


## 5. Pembelian, FIFO, dan Inventori

- [ ] **TC-033 / T06** — OWNER menyimpan nota multi-item dengan supplier kosong; nota tetap berhasil.
- [ ] **TC-034 / T06** — Simpan nota langsung membuat purchase, purchase_line, batch, ledger, dan menambah stok atomik.
- [ ] **TC-035 / T06** — Biaya tambahan dialokasikan proporsional; total alokasi tepat sama dengan biaya tambahan nota.
- [ ] **TC-036 / T06** — Pembelian baru membuat batch baru dan tidak menimpa biaya batch lama.
- [ ] **TC-037 / T06** — Konsumsi FIFO mengambil batch tertua dan mencatat allocation/HPP.
- [ ] **TC-038 / T06** — Batch habis tetap tersimpan; stok tidak negatif.
- [ ] **TC-039 / T06** — Penyesuaian stok tanpa alasan/otorisasi OWNER ditolak.
- [ ] **TC-040 / T06** — Koreksi stok membuat ledger baru; ledger asal tidak berubah.
- [ ] **TC-041 / T06** — Metanol dan fixative dapat menjadi item inventori terpisah dengan satuan ml.
- [ ] **TC-156 / T06** — Penyesuaian IN hanya OWNER dengan PIN; kategori/arah tervalidasi, alasan wajib, kuantitas integer positif, dan `acquisition_cost_total` Rupiah integer wajib >0.
- [ ] **TC-157 / T06** — Penyesuaian IN membuat adjustment, batch sumber `source_stock_adjustment_id`, dan ledger ADJUSTMENT_IN atomik; tidak membuat purchase/purchase_line palsu dan histori lama tidak berubah.
- [ ] **TC-158 / T06** — Batch penyesuaian IN masuk FIFO bersama batch pembelian; konsumsi parsial dan terakhir merekonsiliasi seluruh biaya batch tepat ke Rupiah terakhir.
- [ ] **TC-159 / T06** — Penyesuaian OUT memakai FIFO dan membuat alokasi biaya/ledger ADJUSTMENT_OUT atomik; `acquisition_cost_total=0`, stok tidak negatif, dan biaya yang keluar dapat direkonsiliasi.
- [ ] **TC-160 / T06** — Kategori DAMAGED/LOST/EXPIRED menolak IN; RECORDING_ERROR/OTHER menerima IN/OUT sesuai aturan dan validasi alasan/approval.
- [ ] **TC-161 / T06** — IN dengan biaya nol/negatif, OUT dengan biaya bukan nol, kuantitas invalid, PIN/role salah, tenant asing, dan idempotency replay ditolak tanpa mutasi.
- [ ] **TC-162 / T06** — Kegagalan batch, ledger, allocation, atau audit me-rollback seluruh adjustment; database tetap konsisten setelah force close/restart.
- [ ] **TC-163 / T06** — Migrasi mempertahankan purchase batch lama dan sumber batch; constraint memastikan tepat satu dari `purchase_line_id` atau `source_stock_adjustment_id` terisi.
- [ ] **TC-132 / T06** — Koreksi nota tersimpan sebagai histori terpisah dengan referensi nota/baris/batch, alasan, OWNER, waktu, dan nilai sebelum/sesudah; nota/baris asal tidak berubah.
- [ ] **TC-133 / T06** — Koreksi kuantitas stok yang belum terpakai mem-posting ledger append-only dan memperbarui saldo secara atomik; stok tidak negatif.
- [ ] **TC-134 / T06** — Koreksi pada batch yang sebagian terpakai memisahkan dampak nilai stok tersisa dan HPP terpakai; histori transaksi, alokasi FIFO, dan batch cost asli tidak ditulis ulang serta rekonsiliasi tetap seimbang.
- [ ] **TC-135 / T06** — Koreksi kuantitas yang lebih kecil daripada kuantitas terpakai ditolak; tidak ada perubahan stok, nilai persediaan, HPP, atau ledger.
- [ ] **TC-136 / T06** — Koreksi harga beli memperbarui dampak nilai stok tersisa dan HPP bagian terpakai melalui catatan koreksi; laporan HPP/nilai persediaan dapat direkonsiliasi tanpa mengubah alokasi historis.
- [ ] **TC-137 / T06** — Koreksi multi-baris gagal di tengah proses melakukan rollback seluruh header, detail, ledger, nilai stok/HPP, dan audit finansial; tidak ada mutasi parsial.
- [ ] **TC-138 / T06** — Koreksi yang ditolak tetap menyimpan status dan alasan, tetapi tidak menghasilkan pergerakan stok atau perubahan biaya.

## 6. Cart, Cuci Botol Gratis (T07), Diskon, dan Checkout

- [ ] **TC-042 / T07** — Satu botol refill menghasilkan satu cart line/sale line terpisah.
- [ ] **TC-043 / T07** — PURE_SEED tidak meminta resep; BOTTLE/PERFUME_BAG/ACCESSORY memakai harga/unit.
- [ ] **TC-044 / T07** — Komponen resep yang gratis tetap mengurangi stok dan masuk HPP, tetapi tidak ditagihkan.
- [ ] **TC-045 / T07** — Jika konfigurasi OWNER aktif, KASIR dapat memilih Cuci Botol per cart line; default nonaktif dan pilihan satu botol tidak mengaktifkan botol lain.
- [ ] **TC-046 / T07** — OWNER dapat mengaktifkan/menonaktifkan fitur dan mengatur takaran integer ml/botol; takaran tidak berubah karena kapasitas botol.
- [ ] **TC-047 / T07** — Cuci botol selalu gratis; halaman pembayaran menampilkan keterangan “Cuci botol gratis” tanpa menambah subtotal/grand total dan tanpa menampilkan ml metanol atau HPP.
- [ ] **TC-164 / T07** — Cart line yang memilih cuci botol menyimpan service code/nama, takaran ml per botol, jumlah botol, dan total ml sebagai snapshot; relasi tenant tetap terisolasi.
- [ ] **TC-165 / T07** — Force close/restart lalu buka cart kembali mempertahankan pilihan cuci botol dan seluruh nilai snapshot secara identik; cart tanpa pilihan tetap default off dan snapshot nol/kosong.
- [ ] **TC-166 / T07** — OWNER mengubah atau menonaktifkan konfigurasi setelah cart line dibuat; cart lama tetap memakai nama/takaran snapshot lama, sedangkan cart line baru mengikuti konfigurasi terbaru.
- [ ] **TC-167 / T07** — Perubahan quantity pada cart line menghitung ulang bottle_count dan total_ml memakai ml_per_bottle_snapshot lama, bukan konfigurasi terbaru; total_ml selalu sama dengan hasil perkalian.
- [ ] **TC-168 / T07** — Migrasi schema v5→v6 mempertahankan cart lama, memberi default aman (layanan tidak terpilih, snapshot nol), tidak membuat ledger/pengurangan stok, dan tidak mengubah transaksi historis.
- [ ] **TC-169 / T07** — Constraint/trigger menolak snapshot tidak konsisten (total_ml berbeda dari takaran × jumlah botol, nilai negatif, atau field wajib snapshot hilang saat layanan dipilih); transaksi gagal tanpa data parsial.
- [ ] **TC-048 / T09** — Stok metanol tidak cukup menolak seluruh checkout tanpa pengurangan parsial.
- [ ] **TC-049 / T09** — Konsumsi metanol terpisah dari resep, masuk ledger/FIFO/HPP, dan tersimpan di sale_line_service; tidak pernah ditampilkan sebagai biaya pelanggan.
- [ ] **TC-050 / T08** — Hanya OWNER dapat membuat/mengubah/menonaktifkan policy diskon dan menentukan item/parfum sasaran.
- [ ] **TC-051 / T08** — KASIR hanya dapat memilih satu policy eligible yang disediakan sistem; tidak dapat membuat/mengubah policy atau mengetik nominal/persentase diskon.
- [ ] **TC-052 / T08** — Hanya policy aktif yang memenuhi periode, syarat, dan sasaran item ditampilkan; diskon hanya mengenai item sasaran dan grand total tidak pernah negatif.
- [ ] **TC-109 / T08** — Snapshot policy, cakupan item, tipe, nilai, kondisi, dan manfaat aktual tersimpan; perubahan policy tidak mengubah histori.
- [ ] **TC-111 / T08** — Dua policy sama-sama eligible tidak dapat ditumpuk; KASIR hanya dapat memilih satu, atau melanjutkan tanpa diskon.
- [ ] **TC-112 / T08** — Policy yang tidak eligible atau diubah/nonaktif setelah ditampilkan ditolak saat validasi checkout; tidak ada diskon diterapkan.
- [ ] **TC-053 / T09** — Pembayaran CASH, TRANSFER, QRIS, dan campuran; total tepat sama dengan grand total.
- [ ] **TC-054 / T09** — Transfer/QRIS hanya dicatat manual; tidak ada klaim verifikasi bank otomatis.
- [ ] **TC-055 / T09** — Checkout valid mengcommit transaksi, payment, stok, FIFO allocation, service, dan audit atomik.
- [ ] **TC-056 / T09** — Satu item/bahan kurang stok menolak seluruh checkout; tidak ada payment/transaksi/ledger parsial.
- [ ] **TC-057 / T09** — Dua checkout bersamaan yang membutuhkan stok sama tidak menyebabkan stok negatif/double consumption.
- [ ] **TC-058 / T09** — Retry idempotency key + payload sama mengembalikan transaksi yang sama.
- [ ] **TC-059 / T09** — Idempotency key sama dengan payload berbeda ditolak.
- [ ] **TC-060 / T09** — Force close/reboot saat checkout meninggalkan status yang dapat direkonsiliasi; tidak ada transaksi ganda.
- [ ] **TC-061 / T09** — Selama cart belum checkout, stok tidak dikurangi dan tidak direservasi.

## 7. Sesi Kas, Refund, dan Struk

- [ ] **TC-062 / T10** — Kasir wajib membuka sesi dengan modal awal sebelum transaksi tunai.
- [ ] **TC-063 / T10** — Kasir berikutnya tidak dapat mengambil alih sesi kasir sebelumnya yang belum ditutup.
- [ ] **TC-064 / T10** — Expected cash hanya menghitung uang tunai dan cash movement; transfer/QRIS tidak masuk.
- [ ] **TC-065 / T10** — Selisih tutup kas wajib memiliki alasan dan histori tidak dapat diedit diam-diam.
- [ ] **TC-066 / T11** — Refund hanya OWNER dan alasan wajib.
- [ ] **TC-067 / T11** — Refund sebagian menghitung nilai dari snapshot harga/alokasi diskon dan kuantitas.
- [ ] **TC-068 / T11** — Refund kumulatif tidak melebihi kuantitas item maupun pembayaran asal.
- [ ] **TC-069 / T11** — Refund metode campuran/terpilih tercatat; total refund payment sama dengan refund total.
- [ ] **TC-070 / T11** — Stok hanya kembali untuk barang yang diterima dan layak jual; bahan refill terpakai tidak otomatis kembali.
- [x] **TC-071 / T12** — Struk menampilkan snapshot toko, kasir, nomor transaksi, item, komposisi (ml, %, versi), diskon, pembayaran, total, dan `Cuci botol gratis` tanpa HPP/volume metanol atau sentinel `"Pelanggan Umum"` _(lulus uji otomatis JVM/Robolectric/Compose UI)_.
- [ ] **TC-072 / T16→T12** — Setelah T16 LULUS, transaksi pelanggan terdaftar menyimpan snapshot member number/nama dan struk menampilkannya; perubahan profil berikutnya tidak mengubah snapshot historis.
- [ ] **TC-073 / T12** — Struk dapat dibagikan, diekspor PDF, dan dicetak Bluetooth _(alur Sharesheet, kontrak SAF PDF, dan ESC/POS lulus uji otomatis; uji aplikasi WhatsApp nyata, output PDF native Android, dan cetak Bluetooth fisik wajib di HP nyata)_.
- [x] **TC-074 / T12** — Cetak/ekspor ulang menampilkan SALINAN dan tidak membuat transaksi baru _(lulus uji otomatis JVM/Robolectric/Compose UI)_.
- [x] **TC-075 / T12** — Printer tidak tersedia/gagal; transaksi settled tetap utuh dan dapat dicetak ulang _(lulus uji otomatis JVM/Robolectric/Compose UI; uji putus koneksi printer fisik tetap wajib di HP nyata)_.

## 8. Backup, Restore, Laporan, dan Hardening

- [ ] **TC-076 / T13** — Backup otomatis hanya saat ada perubahan dan maksimal sekali per hari.
- [ ] **TC-077 / T13** — Backup manual OWNER berhasil; maksimal tiga generasi.
- [ ] **TC-078 / T13** — Backup terenkripsi dan lolos integrity verification.
- [ ] **TC-079 / T13** — Backup rusak/recovery key salah ditolak tanpa merusak DB aktif.
- [ ] **TC-080 / T13** — Restore staging memvalidasi tenant, schema, FK, ledger, dan binding sebelum swap.
- [ ] **TC-081 / T13** — Restore tidak mengotorisasi perangkat baru.
- [ ] **TC-082 / T14** — Laporan OWNER merekonsiliasi penjualan kotor, diskon, refund, penjualan bersih, HPP FIFO, delta koreksi pembelian pada stok tersisa/HPP terpakai, nilai persediaan, laba kotor, biaya operasional, dan laba operasional tanpa mengubah transaksi/alokasi historis.
- [ ] **TC-083 / T14** — CASHIER tidak dapat membuka laporan keuangan, harga modal, atau nilai persediaan.
- [ ] **TC-084 / T14** — Force close, reboot, storage full, DB write failure, dan migration failure tidak menghasilkan data parsial/hilang.
- [ ] **TC-085 / T14** — Penggunaan offline tidak mengklaim validasi/sinkronisasi server yang belum terjadi.


## 9. MVP Lanjutan

- [ ] **TC-087 / T15** — Asset katalog pusat memuat tepat 3.000 record dengan 11 kolom PRD; `ID Parfum` berformat PMTX + enam digit; field opsional kosong tidak menggagalkan pembacaan.
- [ ] **TC-088 / T15** — Seluruh katalog tertanam offline; hanya UUID pilihan tenant yang disimpan, tanpa download/cache record per tenant.
- [ ] **TC-089 / T15** — Update katalog pusat tidak menimpa kustomisasi lokal toko.
- [ ] **TC-090 / T16** — Nomor member otomatis menggunakan prefix tetap `CST`, aman terhadap transaksi bersamaan dan kegagalan penyimpanan (bukan `COUNT(*)`), immutable, dan tidak pernah digunakan ulang.
- [ ] **TC-091 / T16** — Consent WhatsApp marketing default false; kontak transaksi tidak mengaktifkan consent.
- [ ] **TC-092 / T16** — Pencarian pelanggan berjalan normal dan duplikasi WhatsApp (setelah normalisasi) ditolak pada tenant yang sama tanpa override OWNER.
- [ ] **TC-093 / T16** — Pengaitan transaksi Pelanggan Umum oleh OWNER tercatat audit log dan hanya memperbarui `customer_id` tanpa mengubah detail atau snapshot transaksi/struk.
- [ ] **TC-094 / T17** — Promosi otomatis memilih benefit terbaik; default non-stacking; prioritas/kombinasi hanya sesuai konfigurasi OWNER; diskon tidak melebihi subtotal eligible; snapshot rule/kondisi/benefit/hasil tersimpan dan tidak berubah setelah rule diedit.
- [ ] **TC-095 / T17** — Poin dihitung dari nilai bersih setelah diskon; transaksi qualifying hanya memberi satu kunjungan; idempotency mencegah poin, kunjungan, dan reward ganda; KASIR tidak dapat mengubah konfigurasi atau melakukan koreksi OWNER-only.
- [ ] **TC-096 / T17** — Refund penuh membalik kunjungan; refund parsial tidak otomatis membalik kunjungan; poin dikoreksi proporsional; reward yang haknya gugur direversal tanpa menghapus histori perolehan/penukaran.
- [ ] **TC-097 / T18** — Stock opname menyimpan snapshot, fisik, selisih, pemeriksa, approver.
- [ ] **TC-098 / T18** — Transaksi setelah snapshot tidak tertimpa saat opname disetujui.
- [ ] **TC-099 / T18** — Non-sale stock out memerlukan alasan/persetujuan OWNER dan membuat ledger.
- [ ] **TC-100 / T19** — Preferensi aroma dan segmen pelanggan tersimpan sesuai tenant.
- [ ] **TC-101 / T19** — Impor CSV/XLSX menampilkan preview, mapping, hasil per baris, dan retry tanpa duplikasi.
- [ ] **TC-102 / T19** — Ekspor pelanggan OWNER-only dan tercatat audit.
- [ ] **TC-103 / T19** — Merge pelanggan mempertahankan seluruh histori dan nomor member lama tidak digunakan ulang.
- [ ] **TC-104 / T20** — Sinkronisasi multi-device hanya diuji setelah backend/conflict policy disetujui; tenant isolation dan idempotensi tetap terjaga.
- [ ] **TC-105 / T21** — Formula Blend Assistant berversi, terkait pelanggan, dan dapat direproduksi tanpa klaim keselamatan.
- [ ] **TC-106 / T22** — Essential Oil Assistant menampilkan peringatan saat data keselamatan tidak lengkap dan tidak membuat klaim aman/medis.
- [ ] **TC-107 / T23** — Laporan lanjutan merekonsiliasi ledger, FIFO, diskon, refund, dan biaya operasional.
- [ ] **TC-108 / T17 — BISI** — Member dengan 9 kunjungan qualifying belum memperoleh reward; transaksi refill qualifying ke-10 menghasilkan tepat 1 reward refill gratis.
- [ ] **TC-109 / T17 — BISI** — Satu transaksi dengan beberapa item/botol refill tetap dihitung satu kunjungan; transaksi tanpa refill dan Pelanggan Umum tidak menambah progres.
- [ ] **TC-110 / T17 — BISI** — Dua checkout/retry bersamaan atau pengulangan event untuk transaksi yang sama tidak menggandakan kunjungan maupun reward; UNIQUE tenant+transaction dan idempotency key bekerja.
- [ ] **TC-111 / T17 — BISI** — Refund penuh atas transaksi qualifying membalik kunjungan dan merekonsiliasi reward; refund parsial tidak membalik kunjungan secara otomatis.
- [ ] **TC-112 / T17 — BISI** — Jika reward sudah ditukar lalu refund membuat hak reward gugur, ledger mencatat reversal/penyesuaian negatif; riwayat earn/redeem tetap utuh dan saldo dihitung dari ledger.
- [ ] **TC-113 / T17 — BISI** — OWNER mengatur batas maksimal ml refill gratis per penukaran; nilai NULL/0/negatif menolak penukaran, volume tepat pada batas diterima, volume di atas batas ditolak sebagai gratis dan harus dipisah menjadi refill berbayar.
- [ ] **TC-114 / T17 — BISI** — Perubahan batas ml oleh OWNER hanya berlaku pada penukaran berikutnya; transaksi/penukaran lama mempertahankan snapshot batas dan volume saat digunakan.

## 10. Uji Fisik Wajib Sebelum Rilis

Dilakukan pada perangkat Android nyata, bukan emulator saja:
- [ ] Instalasi bersih dan upgrade dari versi sebelumnya.
- [ ] **TC-086 / FINAL** — Uji HP fisik end-to-end: login, pengelolaan akun kasir, transaksi refill, pembayaran campuran, kas, riwayat, struk, offline, dan restart aplikasi; hanya dilakukan setelah seluruh modul rilis selesai.
- [ ] Login OWNER/CASHIER, lockout PIN, pengelolaan akun kasir (buat/edit/nonaktif/aktif/reset PIN/hak akses), dan pergantian kasir.
- [ ] Transaksi refill dengan berbagai persentase resep, termasuk hasil pembulatan Largest Remainder.
- [ ] Transaksi dengan bahan yang ditagihkan dan gratis.
- [ ] Pilih **Cuci Botol Gratis (T07)** untuk sebagian botol; pastikan hanya ada keterangan gratis pada pembayaran, tidak ada biaya tambahan, dan stok/HPP dikurangi saat checkout.
- [ ] Uji fisik T07: OWNER mengaktifkan dan mengatur takaran; KASIR tidak dapat mengakses/mengubah pengaturan OWNER; pilihan cuci botol per baris default off dan tidak memengaruhi botol lain; label pembayaran hanya “Cuci botol gratis”.
- [ ] Pembayaran tunai, transfer, QRIS, dan campuran.
- [ ] Tutup paksa aplikasi/reboot ketika checkout berjalan; periksa rekonsiliasi.
- [ ] Stok tidak cukup dan dua transaksi berbarengan pada stok yang sama.
- [ ] Buka/tutup kas, refund, cetak Bluetooth, PDF, dan WhatsApp share.
- [ ] Mode pesawat/offline, jam perangkat berubah mundur, lisensi kedaluwarsa.
- [ ] Backup, restore, ruang penyimpanan hampir penuh, dan migrasi.
- [ ] Uji layar HP kecil, tablet, keyboard terbuka, font scaling, dan RAM target 4 GB.

## 11. Kriteria Rilis

Rilis internal MVP Utama hanya setelah seluruh checklist T00–T14 yang berlaku lulus dan hasilnya terdokumentasi. MVP Lanjutan diuji setelah modulnya selesai. Komersialisasi hanya boleh dilakukan setelah seluruh fitur MVP Lanjutan yang disepakati, checklist produksi, keamanan, integritas data, offline, dan uji perangkat fisik lulus serta persetujuan rilis diberikan.

## Skenario Tambahan — Dashboard dan Katalog
- [ ] OWNER dan KASIR melihat struktur dashboard sama; data/shortcut berbeda hanya sesuai permission.
- [ ] Ringkasan penjualan hari ini/bulan ini dan jumlah transaksi cocok dengan data lokal aktual.
- [ ] Peringkat aroma memakai periode yang ditampilkan dan volume ml bibit; refund/pembatalan mengikuti aturan laporan.
- [ ] OWNER melihat metrik keuangan sensitif; KASIR tidak menerima atau melihat HPP, laba, pengeluaran, maupun nilai persediaan melalui UI/kontrak data.
- [ ] Dashboard tanpa transaksi menampilkan empty state tanpa angka/grafik dummy.
- [ ] Shortcut hanya membuka modul tersedia dan terotorisasi.
- [ ] Aktivasi pilihan katalog pusat tidak membuat atau mengisi harga jual toko.
- [ ] Semua item pusat terpilih tanpa harga/ml valid masuk Harga Belum Diatur; NULL/kosong tidak dianggap nol.
- [ ] OWNER menetapkan harga individual dan massal; harga massal hanya memengaruhi item terpilih dan tetap konsisten setelah restart.
- [ ] Item tanpa harga valid ditolak saat masuk cart dan checkout; manipulasi UI tidak melewati validasi domain.
- [ ] Harga jual, harga modal, stok, pemasok, status aktif, dan data operasional lokal tidak berubah setelah update pusat.
- [ ] Sinkronisasi ulang sumber yang sama idempoten dan tidak menggandakan item.
- [ ] Item pusat yang diarsipkan tidak menghapus item lokal yang telah digunakan atau histori transaksi.
- [ ] UUID tetap sama sepanjang update; PMTX tidak tampil di UI.
- [ ] PMTX mengikuti format PMTX + enam digit; generator aman terhadap dua penambahan bersamaan.
- [ ] Benturan PMTX hanya mengubah kode sekunder item lokal; UUID, relasi harga/stok, transaksi, snapshot, dan histori tetap utuh.
- [ ] Pilihan tenant tidak memengaruhi tenant lain; PMTX tidak menjadi dasar primary key atau sequence tenant.

## Addendum — Skenario Uji Standar Katalog Final

Skenario ini menggantikan pengujian lama yang mengharuskan 14 kolom katalog atau alias/nama tampilan.

- [ ] Workbook impor berisi tepat 11 kolom dan urutannya sesuai PRD.
- [ ] Kolom `ID Parfum` berisi PMTX + enam digit; tidak ada kolom PMTX tambahan dan nomor urut file lama tidak dipakai sebagai ID final.
- [ ] Import membuat/menjaga UUID sebagai PK permanen; seluruh relasi harga, stok, resep, transaksi, dan histori memakai UUID, bukan PMTX.
- [ ] `source_identity` dan `source_version` disimpan sebagai metadata internal dan tidak muncul di workbook/UI.
- [ ] Kolom alias, nama tampilan, tahun rilis, potensi refill, tingkat keyakinan, sumber data, dan status verifikasi tidak ada dalam workbook final maupun alur impor.
- [ ] Pencarian bekerja menggunakan Brand, Nama Parfum, Gender, keluarga/karakter aroma, dan notes; tidak mengandalkan alias.
- [ ] Impor ulang sumber sama idempotent; tidak membuat item duplikat.
- [ ] Update katalog pusat tidak mengubah harga, stok, supplier/pembelian, status aktif, resep, atau histori lokal.
- [ ] Supplier dari pembelian berbeda dapat ditelusuri pada penerimaan/batch tanpa mengubah identitas parfum.
- [ ] Item yang belum memiliki harga bibit/ml valid muncul pada `Harga Belum Diatur`; NULL tidak dianggap Rp0 dan checkout menolak item tersebut.
- [ ] Item pusat yang diarsipkan tidak menghapus item lokal yang memiliki relasi atau histori transaksi.
- [ ] Jika kode PMTX lokal direalokasi karena benturan, UUID, relasi, transaksi, snapshot, dan histori tetap identik.

## Addendum — Pengujian Final Katalog Tertanam T15

Skenario ini menggantikan TC katalog yang menyebut download selektif.

- [ ] Asset aplikasi memuat tepat 3.000 record dan 11 kolom sesuai PRD; field notes opsional kosong tidak menggagalkan pembacaan.
- [ ] Aplikasi dapat mencari/membuka detail katalog tertanam sepenuhnya offline; tidak ada request jaringan untuk membaca katalog.
- [ ] Dataset asset read-only; OWNER/CASHIER tidak dapat mengubah data sumber.
- [ ] OWNER Premium dapat mengaktifkan/nonaktifkan record pada tenant A; pilihan tenant B tidak berubah.
- [ ] Record tidak dipilih tidak muncul di Katalog Aktif Toko maupun pencarian POS.
- [ ] Premium expired menyembunyikan semua item pusat dari POS dan mengunci halaman manajemen tanpa menghapus pilihan; katalog lokal tetap tersedia.
- [ ] Premium renewal memulihkan visibilitas pilihan tenant secara otomatis tanpa download/import.
- [ ] Item pusat terpilih tanpa harga/ml valid masuk Harga Belum Diatur; NULL bukan Rp0 dan checkout menolak item.
- [ ] Harga individual/massal hanya mengubah tenant aktif dan tidak mengubah asset pusat atau tenant lain.
- [ ] Kasir tidak dapat mengakses use case OWNER untuk mengubah selection/harga; validasi domain tetap menolak pemanggilan langsung.
- [ ] Upgrade versi asset mempertahankan UUID untuk seluruh record yang sama dan mempertahankan selection, harga, stok, resep, transaksi, dan histori.
- [ ] Record yang dihapus/retired dari versi baru tidak menghapus histori atau data operasional yang sudah terhubung.
- [ ] Tidak ada tabel Room yang menggandakan seluruh 3.000 row per tenant; hanya relasi selection per tenant dan mapping operasional minimum per item yang diaktifkan.
- [ ] Aktivasi item membuat/reuse satu product_catalog + local_fragrance_profile; reaktivasi tidak menggandakan row.
- [ ] Deselect/Premium expired tidak menghapus product, harga, stok, batch, resep, atau histori; reselect memakai UUID dan relasi operasional yang sama.
- [ ] Manifest mapping PMTX → UUID dibuat satu kali, dipertahankan antarversi, dan perubahan PMTX memerlukan mapping migrasi eksplisit; tidak memakai fuzzy matching/nama/brand/gender; PMTX bukan PK/FK.
- [ ] Ukuran asset, waktu cold-start, pencarian, dan penggunaan memori diuji pada HP target RAM 4 GB.

## Addendum — Pengujian Enkripsi dan Akses Offline Katalog T15

- [ ] Asset katalog yang dibundel tidak menyimpan dataset dalam bentuk plaintext yang dapat dibaca langsung dari APK.
- [ ] Tidak ada kunci dekripsi katalog atau private signing key hardcoded di source, resource, BuildConfig, atau APK.
- [ ] QR aktivasi valid mengikat product_id, tenant_id, device_id, entitlement Premium, masa berlaku, dan versi katalog; otorisasi tersimpan dengan Android Keystore.
- [ ] Setelah aktivasi berhasil, tutup paksa dan buka ulang aplikasi berkali-kali dalam kondisi offline; katalog tetap dapat dicari tanpa QR ulang selama Premium aktif.
- [ ] Restart perangkat dan mode pesawat tidak memaksa pemindaian QR selama entitlement lokal masih valid.
- [ ] QR replay/duplikat tidak memperpanjang masa Premium, mengganti binding, atau membuat otorisasi ganda.
- [ ] QR dengan tanda tangan salah, tenant/device/product tidak cocok, entitlement tidak Premium, masa berlaku tidak valid, atau versi katalog tidak cocok ditolak.
- [ ] Data terenkripsi yang dimodifikasi/korup gagal autentikasi AES-GCM dan katalog pusat tidak dibuka; aplikasi tidak crash dan data toko tidak berubah.
- [ ] Premium kedaluwarsa mengunci katalog pusat sesuai kebijakan entitlement; pilihan tenant, harga, stok, resep, transaksi, dan histori tetap ada.
- [ ] Perpanjangan melalui QR resmi memulihkan akses katalog tertanam tanpa download/import ulang.
- [ ] Tidak ditemukan file plaintext katalog permanen, log yang memuat notes katalog, atau secret pada log/debug output.
- [ ] Build produksi tidak menerima debug key/test trust anchor; test fixture hanya tersedia pada jalur pengujian.
- [ ] Uji pemakaian memori, waktu dekripsi/pencarian, cold-start, dan stabilitas pada HP target RAM 4 GB.


## Addendum — Pengujian Isolasi DEBUG/RELEASE Katalog T15

- [ ] Build DEBUG menampilkan label SIMULASI DEBUG — BUKAN LISENSI PRODUKSI saat entitlement simulasi aktif.
- [ ] Simulator T04-D dapat menerbitkan Premium test entitlement dan material kunci asset DEBUG; katalog terbuka tanpa internet.
- [ ] DEBUG tetap menolak signature salah, challenge expired/replay, sequence mundur, product/tenant/device mismatch, entitlement non-Premium, asset version mismatch, dan GCM tag salah.
- [ ] Force close, app relaunch, dan restart perangkat dalam mode pesawat tidak meminta QR ulang selama entitlement DEBUG masih valid.
- [ ] Build RELEASE tidak memuat kelas simulator, private signing key DEBUG, test content key, tombol simulasi, maupun flag bypass.
- [ ] APK RELEASE memuat `central_catalog_production.enc` dan metadata produksi; kedua asset tidak kosong dan SHA-256 ciphertext cocok dengan metadata.
- [ ] APK RELEASE tidak memuat asset/kunci DEBUG maupun content key produksi.
- [ ] QR Response produksi bertanda tangan valid dengan envelope v2, `catalog_version`, dan `catalog_asset_sha256` yang cocok membuka katalog; key salah/hash salah/versi salah ditolak.
- [ ] RELEASE menolak payload/entitlement DEBUG dan tidak pernah fallback ke debug key.
- [ ] RELEASE tanpa trust anchor/QR valid/material kunci produksi tetap fail-closed tanpa crash dan tanpa mengubah data toko.
- [ ] Debug asset dan production asset dibedakan; debug content key tidak dapat membuka production asset.
- [ ] Tidak ada debug key atau production key hardcoded pada source/resource/BuildConfig/log; tidak ada plaintext katalog permanen.
- [ ] Hasil uji simulator DEBUG tidak dihitung sebagai bukti integrasi Platform Administrator App atau kesiapan lisensi produksi.

## Addendum — Pengujian Demo Mengakses Katalog Pusat T15

- [ ] Demo 14 hari yang masih aktif memiliki capability Premium dan dapat membuka/mencari katalog pusat tertanam.
- [ ] OWNER pada Demo aktif dapat memilih/nonaktifkan item katalog sesuai aturan tenant; KASIR hanya melihat item terpilih yang valid dan berharga.
- [ ] Setelah aktivasi Demo yang valid, force close/relaunch dan mode pesawat tidak meminta QR ulang selama entitlement Demo lokal masih valid.
- [ ] Demo expired tidak lagi memperoleh capability Premium; akses katalog mengikuti kebijakan expiry/grace/recovery yang berlaku.
- [ ] Expiry Demo tidak menghapus selection, mapping, harga, stok, batch, resep, transaksi, atau histori tenant.
- [ ] Demo dan Premium berbayar menggunakan asset, enkripsi AES-256-GCM, serta jalur verifikasi yang sama; tidak ada debug/demo key khusus di RELEASE.

## Addendum — Pengujian Navigasi Kategori Menu Lainnya

- [ ] Halaman utama Lainnya menampilkan tepat 7 kategori (`Pengaturan Toko`, `Karyawan & Hak Akses`, `Produk & Racikan`, `Transaksi & Kas`, `Manajemen Stok`, `Laporan`, `Tampilan Aplikasi`) dan tombol `Keluar dari Sesi` terpisah di bagian bawah.
- [ ] Membuka tiap kategori menampilkan judul kategori, tombol Kembali, dan hanya pengaturan milik kategori tersebut (tidak ada kebocoran item kategori lain).
- [ ] Navigasi kembali dari sub-layar modul kembali ke halaman detail kategori asal, lalu kembali ke halaman utama Lainnya.
- [ ] Entri `Pengguna & Hak Akses` hanya tampil satu kali pada kategori `Karyawan & Hak Akses`, berfungsi penuh untuk OWNER, dan berstatus terkunci `Khusus Pemilik` untuk KASIR.
- [ ] Seluruh fitur khusus OWNER pada kategori lain tetap berstatus terkunci `Khusus Pemilik` untuk KASIR dan tidak membuka akses baru bagi KASIR.
- [ ] Kategori `Tampilan Aplikasi` dapat mengubah tema `Light`, `Dark`, dan `System` dan mempertahankan state pilihan tema.
- [ ] Tata letak kategori dan halaman detail tetap rapi dan responsif pada ukuran layar HP maupun tablet tanpa clipping teks atau target sentuh di bawah 48 dp.
- [ ] **Penyederhanaan Manajemen Stok:** Menu duplikat terpisah `Catat Pembelian` tidak muncul pada kategori `Manajemen Stok` maupun pintasan ganda pada Beranda.
- [ ] **Penyederhanaan Manajemen Stok:** Halaman utama **Manajemen Stok** menampilkan tombol utama **Tambah Stok** langsung tanpa submenu, membuka `PurchaseFormDialog` multi-item yang sudah ada, menyediakan akses **Riwayat Pembelian** (beserta detail nota & koreksi), dan menampilkan saldo stok terbarui setelah pembelian berhasil disimpan.
- [ ] **Pemisahan Katalog:** Halaman detail dan form **Katalog** tidak menampilkan tombol aksi pembelian maupun penambahan stok.

## Addendum — Pengujian Revisi UI Beranda, Form Tambah Pesanan, dan Katalog Pusat

- [ ] **Beranda:** Daftar katalog parfum, kolom cari katalog, chip filter, dan bagian `Operasional Katalog & Harga` (ringkasan katalog, harga belum diatur, resep, dan stok) tidak tampil di Beranda baik pada layar HP maupun tablet; `Ringkasan Penjualan`, peringatan lisensi, serta pintasan `Akses Cepat` (`Katalog Parfum` dan `Kelola Harga`) tetap tampil dan berfungsi normal.
- [ ] **Transaksi & Layanan / Checkout:** Menu dan pengaturan berbayar `Layanan Cuci Botol Metanol` tidak lagi tampil pada kategori `Transaksi & Layanan`, halaman `Katalog`, maupun halaman transaksi/checkout baru; fitur `Cuci Botol Gratis` (T07), persediaan metanol operasional lain, dan data transaksi historis tetap berfungsi aman tanpa crash.
- [ ] **Form Tambah Pesanan:** Saat dialog dibuka, daftar parfum tidak tampil dan petunjuk pencarian singkat tampil bersama kolom pencarian dan tombol **Filter**.
- [ ] **Form Tambah Pesanan:** Hasil parfum toko (termasuk parfum lokal, nama lokal, brand, dan notes) tampil hanya setelah kata kunci pencarian diisi, dan dapat disaring menggunakan tombol **Filter** (`Urutkan`, `Jenis Produk`, `Gender`, `Keluarga Aroma`).
- [ ] **Form Tambah Pesanan:** Pemilihan item, jenis penjualan (`REFILL`/`PURE_SEED`/satuan), input `ml`/`jumlah`, opsi cuci botol gratis, penambahan ke keranjang, dan checkout berjalan tanpa perubahan aturan bisnis.
- [ ] **Katalog Pusat:** Tidak ada daftar, baris, atau chip filter permanen (`Semua`, `Dipilih Toko`, `Belum Dipilih`, gender, musim, waktu, keluarga aroma) pada layar utama; menekan tombol **Filter** membuka bottom sheet dengan seluruh kriteria filter tetap lengkap baik pada layar HP maupun tablet.



## 7. T19 — CRM Lanjutan

- [ ] **TC-132 / T19** — OWNER membuat, membaca, mengubah, dan menghapus preferensi aroma dengan tipe valid; tenant/customer/product mismatch ditolak.
- [ ] **TC-133 / T19** — Preferensi mendukung LIKES, AVOIDS, FAMILY, CHARACTER, INTENSITY, CONTEXT; data tetap terhubung setelah profil merge.
- [ ] **TC-134 / T19** — OWNER membuat/mengubah/menonaktifkan segmen; nama duplikat dalam tenant ditolak; satu pelanggan dapat berada di beberapa segmen.
- [ ] **TC-135 / T19** — Add/remove membership idempoten; pelanggan nonaktif tidak otomatis diaktifkan; CASHIER ditolak dari mutasi segmen.
- [ ] **TC-136 / T19** — Preview CSV/XLSX memetakan kolom, menampilkan preview dan validasi baris tanpa membuat profil.
- [ ] **TC-137 / T19** — Commit impor memproses baris valid walau ada baris invalid; hasil per baris dan kode error tersimpan.
- [ ] **TC-138 / T19** — Nomor CST dibuat oleh generator; nomor dari file diabaikan/ditolak; consent pemasaran tidak pernah aktif otomatis.
- [ ] **TC-139 / T19** — Duplikat WhatsApp ternormalisasi ditolak per baris tanpa menimpa profil yang ada.
- [ ] **TC-140 / T19** — Retry hanya memproses baris FAILED; baris IMPORTED/SKIPPED_DUPLICATE dan file identik tidak membuat profil duplikat.
- [ ] **TC-141 / T19** — File rusak, mapping wajib hilang, format tidak didukung, dan izin file ditolak ditangani tanpa crash atau perubahan parsial.
- [ ] **TC-142 / T19** — Ekspor CSV/XLSX ditolak untuk CASHIER; OWNER harus konfirmasi; audit tercatat tanpa data pribadi berlebihan.
- [ ] **TC-143 / T19** — Merge membutuhkan OWNER, dua profil berbeda satu tenant, dan alasan; semua relasi historis berpindah ke primary secara atomik.
- [ ] **TC-144 / T19** — Merge mempertahankan snapshot transaksi/struk, ledger append-only, audit lama, dan nomor CST; nomor source tidak pernah digunakan ulang.
- [ ] **TC-145 / T19** — Merge dengan konflik/foreign key gagal rollback seluruh perubahan; tidak ada profil setengah tergabung.
- [ ] **TC-146 / T19** — Migrasi Room v11→v12 mempertahankan profil, transaksi, loyalty ledger, preferensi/segmen yang sudah ada; tidak destructive.

## Addendum Pengujian T21 — Perfume Blend Assistant

- [ ] T21-01 — Katalog pencarian hanya menampilkan aroma yang tersedia/berhak diakses tenant; item lokal dan pusat memakai identitas sumber yang benar.
- [ ] T21-02 — Notes yang kosong ditampilkan kosong; sistem tidak mengarang notes atau mengubah data katalog.
- [ ] T21-03 — Formula dengan 0 atau 1 komponen ditolak; minimal 2 aroma berbeda diwajibkan.
- [ ] T21-04 — Persentase hanya integer 1–100; total 99% atau 101% ditolak; total tepat 100% diterima.
- [ ] T21-05 — Volume target kosong diperbolehkan; jika diisi harus integer positif dan volume komponen Largest Remainder tepat sama dengan target.
- [ ] T21-06 — Penyimpanan tanpa customer profile aktif ditolak; draft tanpa pelanggan tidak meninggalkan data database.
- [ ] T21-07 — Satu pelanggan dapat menyimpan lebih dari satu formula; formula pelanggan lain tidak tercampur lintas tenant.
- [ ] T21-08 — Edit formula menghasilkan versi baru; versi sebelumnya dan snapshot nama/brand/notes/persentase/volume tetap identik.
- [ ] T21-09 — Katalog sumber berubah atau item dinonaktifkan setelah formula tersimpan; versi lama tetap dapat dibuka/direproduksi.
- [ ] T21-10 — Double tap, retry, dan dua penyimpanan bersamaan tidak membuat nomor versi ganda atau formula/komponen parsial.
- [ ] T21-11 — Modul tidak mengubah refill_recipe, cart, sale_transaction, inventory_ledger, stock_batch_allocation, harga, stok, atau HPP.
- [ ] T21-12 — Daftar, draft, formula tersimpan, snapshot, dan kalkulasi dapat dibuka offline; analisis AI cloud hanya saat online; error database tidak menyebabkan crash/data parsial.
- [ ] T21-13 — Migrasi Room v12→v13 (atau versi aktual→versi berikutnya) mempertahankan seluruh data T01–T19 dan tidak memakai destructive migration.
- [ ] T21-14 — Uji role/entitlement memastikan modul tidak dapat digunakan melalui bypass entitlement atau sesi/tenant lain.


## Addendum Pengujian T22 — Essential Oil Assistant

- [ ] T22-01 — OWNER mengaktifkan/menonaktifkan modul; saat nonaktif UI, deep link, dan pemanggilan use case ditolak.
- [ ] T22-02 — KASIR tidak dapat melihat menu, membaca data, atau memanggil mutasi T22; OWNER dapat mengelola.
- [ ] T22-03 — Bahan wajib memiliki nama umum; metadata botani/INCI/asal/ekstraksi yang kosong tidak diisi otomatis atau dikarang.
- [ ] T22-04 — Pencarian bahan berdasarkan nama umum, botani, dan INCI; tenant lain tidak pernah muncul.
- [ ] T22-05 — Referensi menolak source type/publisher/judul kosong; versi, tanggal, locator, dan URL opsional ditampilkan apa adanya.
- [ ] T22-06 — Referensi INCOMPLETE/UNREVIEWED/CONFLICT menampilkan warning non-dismissable; REVIEWED tidak pernah ditampilkan sebagai sertifikasi aman.
- [ ] T22-07 — Formula BLENDING menolak kurang dari dua bahan, bahan duplikat, persentase desimal/di luar 1–100, dan total selain 100%.
- [ ] T22-08 — BLENDING dengan target volume kosong diperbolehkan; target 0/negatif/desimal ditolak; target positif menghasilkan total ml komponen tepat sama dengan target melalui Largest Remainder.
- [ ] T22-09 — Formula LAYERING menerima minimal satu bahan dan urutan stabil; persentase, target volume, serta volume komponen harus NULL dan tidak ditampilkan.
- [ ] T22-10 — UI membedakan blending dari layering; tidak ada kalkulasi campuran atau persentase pada layering.
- [ ] T22-11 — Formula dengan sumber/metadata keselamatan tidak lengkap tetap hanya berstatus BELUM DITINJAU/PERLU VERIFIKASI; tidak muncul klaim aman/terapeutik atau rekomendasi konsentrasi.
- [ ] T22-12 — Edit formula membuat versi baru; versi lama, urutan, komposisi, metadata, warning, dan snapshot referensi tetap sama.
- [ ] T22-13 — Perubahan/nonaktif master bahan atau referensi tidak mengubah snapshot versi formula historis.
- [ ] T22-14 — Double tap/retry/concurrent save tidak membuat versi ganda atau data parsial; transaksi database rollback utuh saat gagal.
- [ ] T22-15 — Data bahan, referensi, formula, dan riwayat berjalan offline; analisis AI blending memerlukan Gateway online; kegagalan jaringan tidak menghapus draft/formula.
- [ ] T22-16 — Modul tidak mengubah inventory, batch, FIFO, HPP, harga, refill_recipe, cart, checkout, atau transaksi POS.
- [ ] T22-17 — Migrasi Room v13→v14 (atau versi aktual→versi berikutnya) mempertahankan seluruh data T01–T21 dan tidak memakai destructive migration.
- [ ] T22-18 — Uji data tenant mismatch, role bypass, module disabled, referensi konflik, DB penuh/SQLite failure, dan pemulihan setelah restart tidak menyebabkan crash atau data parsial.

 
## Addendum Pengujian AI Cloud T21/T22 — 2026-12-26

- [ ] AI-01 — Tidak ada provider API key/secret di APK, source Android, resource, BuildConfig, .env client, database, atau log.
- [ ] AI-02 — Android hanya memanggil AI Gateway HTTPS; tidak ada request langsung ke Gemini/OpenRouter.
- [ ] AI-03 — Gateway menolak token/device/tenant tidak valid, role tidak berhak, entitlement tidak aktif, request terlalu besar, dan rate limit terlampaui.
- [ ] AI-04 — Request tidak memuat PII pelanggan, nomor telepon, transaksi, pembayaran, stok, harga modal, atau HPP.
- [ ] AI-05 — Provider/model dipilih server-side; client tidak dapat mengganti endpoint/provider/model atau mengirim API key.
- [ ] AI-06 — Offline, Gateway unavailable, timeout, provider error, quota exhausted, cost limit, dan rate limit menghasilkan state/error yang jelas tanpa crash.
- [ ] AI-07 — Respons malformed, JSON tidak sesuai schema, ID bahan asing, rasio di luar rentang, atau total selain 100% ditolak dan tidak disimpan.
- [ ] AI-08 — Formula hanya tersimpan setelah konfirmasi eksplisit; retry/double tap tidak menggandakan versi.
- [ ] AI-09 — Formula/riwayat tersimpan dapat dibuka offline; kegagalan AI tidak mengubah POS atau data lokal.
- [ ] T21-AI-01 — Analisis hanya menerima tepat dua bibit parfum berbeda yang tersedia untuk tenant.
- [ ] T21-AI-02 — Notes kosong tidak dilengkapi sebagai fakta; missing_data ditampilkan.
- [ ] T21-AI-03 — Setiap rasio dua bibit total 100%; alasan dan prediksi diberi label inferensi AI, bukan fakta terverifikasi.
- [ ] T21-AI-04 — Perubahan katalog setelah analisis tidak mengubah snapshot formula yang telah dikonfirmasi.
- [ ] T22-AI-01 — Analisis hanya memakai essential oil yang dipilih dan metadata/referensi yang diberikan.
- [ ] T22-AI-02 — Formula usulan memiliki persentase integer valid dan total 100%; bahan di luar pilihan ditolak.
- [ ] T22-AI-03 — Referensi tidak lengkap/konflik tetap menghasilkan warning; AI tidak mengklaim aman atau REVIEWED.
- [ ] T22-AI-04 — Tidak ada safe-dose, batas dermal/inhalasi, kontraindikasi, diagnosis, klaim terapi, atau saran medis.
- [ ] T22-AI-05 — Output menampilkan missing data, uncertainty, sumber input, dan disclaimer eksperimen.
- [ ] AI-10 — Log hanya menyimpan metadata minimum; prompt/response lengkap dan data sensitif tidak dicatat secara default.
- [ ] AI-11 — Usage cap per tenant dan batas biaya Gateway bekerja; satu tenant tidak dapat menghabiskan kuota tenant lain.
- [ ] AI-12 — Mematikan AI Gateway/entitlement AI tidak mengunci POS, login, transaksi, katalog lokal, atau formula tersimpan.

## Addendum Pengujian Local Fragrance Knowledge Engine — Multi-Source — 2026-12-26

- [ ] KB-01 — Compendium adalah karya pengetahuan fragrance orisinal milik proyek; IFF bukan dataset, feed impor, sumber provenance, atau kerangka seleksi bahan.
- [ ] KB-02 — Repository dan asset tidak memuat hasil ekstraksi/penyalinan compendium pihak lain, teks deskriptif, tabel, atau struktur/seleksi khas pihak lain tanpa izin.
- [ ] KB-03 — Kandidat bahan ditentukan dan diverifikasi secara independen; setiap klaim memiliki evidence yang sesuai dan dapat ditelusuri.
- [ ] KB-04 — PubChem digunakan untuk identitas/identifier yang tersedia, bukan dianggap sebagai bukti karakter aroma.
- [ ] KB-05 — Klaim identitas kimia, deskripsi olfaktori, odor family, dan perfumery usage masing-masing memiliki evidence sumber yang sesuai.
- [ ] KB-06 — Lisensi, hak komersial, dan redistribusi offline diperiksa per sumber/dataset; sumber PENDING_REVIEW/METADATA_ONLY/NOT_ALLOWED tidak menyumbang konten deskriptif ke asset rilis.
- [ ] KB-07 — Tidak ada scraping/penyalinan TGSC atau sumber komersial tanpa izin eksplisit.
- [ ] KB-08 — Deskripsi Compendium ditulis orisinal berdasarkan bukti independen; tidak ada salinan, parafrasa dekat, teks sumber terlindungi, atau fakta yang diada-adakan.
- [ ] KB-09 — Satu bahan dapat memiliki banyak evidence per claim; konflik ditandai CONFLICT dan bukti tidak cukup ditandai INCOMPLETE/NULL.
- [ ] KB-10 — Compendium bahan baku tidak digunakan untuk mengisi missing notes parfum jadi T21.
- [ ] KB-11 — Fragrance knowledge tidak dipakai sebagai sumber keselamatan T22 atau menghasilkan safe-dose/batas paparan.
- [ ] KB-12 — Gateway (jika kelak diaktifkan) hanya menerima konteks terpilih dengan provenance dan rights status yang memenuhi syarat; tidak menerima dump dataset.
- [ ] KB-13 — Database read-only, query terbatas/lazy, dan tidak memuat seluruh dataset ke RAM.
- [ ] KB-14 — Asset size, cold-start, query latency, dan peak memory diukur pada perangkat target RAM 4 GB.
- [ ] KB-15 — Pembaruan dataset/version mismatch tidak merusak katalog, formula, atau data tenant.

- [ ] KB-16 — Metadata versi dataset, schema_version, content_hash, dan release_status tersedia serta integrity check menolak asset rusak/tidak cocok versi.
- [ ] KB-17 — Provenance per klaim dapat ditelusuri ke satu atau lebih evidence; hak sumber selain ALLOWED tidak masuk konten asset rilis.

## Addendum Scope Pengujian AI Cloud — 2026-12-27

- Checklist AI-01 sampai AI-07 dan pengujian Gateway/provider lainnya adalah **pengujian Backlog V2**, bukan gerbang kelulusan MVP/T23.
- Untuk MVP, yang wajib diuji adalah formula/data T21/T22 tetap dapat dibaca, dibuat, divalidasi, disimpan, dan digunakan offline sesuai kontrak lokal; kegagalan jaringan tidak boleh memengaruhi POS.
- Pengujian endpoint, autentikasi Gateway, rate limit, usage cap, provider, secret server, dan respons AI cloud baru dijalankan pada V2-10 setelah Gateway disetujui.

## P2 — Secure Central Catalog Key Provisioning

- [ ] POS menghasilkan device signing identity ECDSA P-256 non-exportable.
- [ ] POS membuat ECDH P-256 request key pair; public key tercakup dalam request signature.
- [ ] Pairing code tampil di POS dan sama dengan yang dihitung Admin; mismatch membatalkan enrollment.
- [ ] Request berikutnya ditandatangani device identity yang sudah terikat; key mismatch ditolak.
- [ ] POS memverifikasi signature Admin atas seluruh metadata dan envelope.
- [ ] Envelope valid dibuka hanya pada perangkat yang memiliki private key request terkait.
- [ ] Salah perangkat, private key hilang, response kedaluwarsa, replay, atau challenge mismatch menghasilkan penolakan fail-closed.
- [ ] AAD mismatch, metadata asset mismatch, ciphertext/tag/IV/salt/ephemeral-key tampering tidak menghasilkan key tersimpan.
- [ ] Catalog AES key disimpan melalui Android Keystore dan tidak pernah ditulis ke log/database biasa/SharedPreferences.
- [ ] Request ECDH private key sementara dihapus setelah response diterapkan atau request expired.
- [ ] Release APK tetap berisi encrypted central catalog asset dan tidak mengandung AES key plaintext.
- [ ] Jalur response v1 dengan `catalog_key_b64` ditolak; tidak ada fallback plaintext pada Release.
- [ ] Interoperability test Admin ↔ POS lulus sebelum secret produksi dibuat.

## P2-A — Sinkronisasi Kunci Build POS dan Administrator

- [ ] Workflow Administrator menolak secret hilang, Base64 malformed, atau hasil decode selain 32 byte.
- [ ] Workflow POS menolak secret hilang, Base64 malformed, atau hasil decode selain 32 byte.
- [ ] Kedua workflow memverifikasi fingerprint SHA-256 kunci yang sama terhadap metadata katalog.
- [ ] APK Administrator Release memuat material kunci untuk issuer; risiko ekstraksi reverse engineering diterima dan dicatat.
- [ ] APK POS hanya memuat asset katalog terenkripsi dan tidak memuat kunci AES plaintext.
- [ ] Tidak ada provisioning artifact, public key provisioning Admin, atau import file.
- [ ] Kunci tidak muncul di Git, log CI, artifact perantara, database, backup, atau log runtime.
- [ ] Fingerprint/version/hash mismatch menyebabkan build gagal tertutup.
- [ ] Envelope QR v2 hanya dapat dibuka perangkat POS yang terikat; tidak ada field plaintext `catalog_key_b64`.


## P2-C — Satu QR Aktivasi dan Katalog

- [ ] P2C-01 — POS membuat request v2 dengan 18 field sesuai urutan kontrak; metadata versi/hash katalog berasal dari asset lokal.
- [ ] P2C-02 — Device signing key stabil dan request ECDH key dibuat di Android Keystore; private key tidak dapat diekspor.
- [ ] P2C-03 — Pairing code POS sama dengan hasil Admin; pairing mismatch menghentikan binding.
- [ ] P2C-04 — Admin memverifikasi proof-of-possession, product/tenant/device, expiry, challenge, replay, dan P-256 sebelum binding.
- [ ] P2C-05 — Admin menyimpan SPKI perangkat; request berikutnya dengan SPKI berbeda ditolak sampai transfer/re-enrollment resmi.
- [ ] P2C-06 — Jika entitlement CENTRAL_CATALOG aktif, Admin menerbitkan response v2 berisi envelope 8 field sesuai kontrak dan signature mencakup seluruh payload.
- [ ] P2C-07 — Jika entitlement tidak aktif, Admin menerbitkan response v1 tanpa envelope dan tanpa plaintext catalog key; POS menerima hanya jika entitlement katalog tidak ada.
- [ ] P2C-08 — Release POS menolak setiap response yang memuat `catalog_key_b64` plaintext; jalur plaintext hanya untuk simulasi DEBUG.
- [ ] P2C-09 — POS memverifikasi signature Admin, binding, request/challenge, expiry, sequence, entitlement, metadata asset, fingerprint, GCM tag, dan panjang key sebelum commit.
- [ ] P2C-10 — Envelope wrong-device, AAD mismatch, curve bukan secp256r1, fingerprint/version/hash mismatch, salt/IV/ciphertext/tag tampered, atau private key hilang ditolak fail-closed.
- [ ] P2C-11 — Jika unwrap/penyimpanan key/DB commit gagal, aktivasi tidak dianggap sukses; key yang sempat tersimpan dibersihkan dan ECDH private key dipertahankan untuk retry.
- [ ] P2C-12 — Setelah commit sukses, request ECDH private key dihapus; request baru membersihkan alias lama yang tertinggal.
- [ ] P2C-13 — Retry request yang sama mengembalikan response tersimpan yang sama dan tidak menambah durasi langganan atau sequence.
- [ ] P2C-14 — Tidak ada plaintext key di QR, log, database biasa, DataStore, SharedPreferences, backup, atau file biasa.
- [ ] P2C-15 — Release APK POS hanya berisi asset katalog terenkripsi; tidak mengandung AES catalog key plaintext.
- [ ] P2C-16 — Uji fisik: POS request + pairing code → Admin scan → pairing cocok → satu response → POS tempel/pindai → aktivasi dan katalog Premium dapat dipakai offline.
- [ ] P2C-17 — Tidak ada layar, QR kedua, file import, atau langkah provisioning katalog terpisah.
- [ ] P2C-18 — Laundry tetap DISABLED_PENDING_CONTRACT dan tidak dapat memakai adapter POS.
