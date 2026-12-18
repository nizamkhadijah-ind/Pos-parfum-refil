# 01 — PRODUCT REQUIREMENTS DOCUMENT (PRD)
# POS-PARFUM-REFILL

**Status:** Disetujui sebagai baseline kebutuhan produk  
**Fase:** 1 — Requirement & Product Definition  
**Platform awal:** Android  
**Target pasar:** Toko parfum refill independen di Indonesia  
**Model bisnis:** SaaS berlangganan

---

## 1. Ringkasan Produk

POS-Parfum-Refill adalah aplikasi Point of Sale (POS) Android untuk toko parfum refill independen. Produk menggabungkan transaksi penjualan dengan pengelolaan katalog aroma dan fondasi Fragrance Intelligence.

Arah diferensiasi produk: **POS + Fragrance Intelligence**.

Pengembangan dilakukan bertahap. MVP Utama membangun fondasi POS. MVP Lanjutan melengkapi kemampuan operasional dan diferensiasi produk. Aplikasi belum dipasarkan setelah MVP Utama saja; pemasaran/komersialisasi baru dilakukan setelah seluruh fitur MVP Lanjutan yang disepakati selesai dan aplikasi siap produksi.

## 2. Masalah yang Ingin Diselesaikan

1. Toko parfum refill membutuhkan POS yang menghitung harga parfum refill berdasarkan harga bibit per ml dan volume bibit dalam resep, serta mendukung penjualan barang pendukung seperti botol dan kantong parfum dengan harga satuan terpisah.
2. POS generik belum tentu mendukung kebutuhan katalog aroma dan informasi fragrance.
3. Katalog parfum besar membutuhkan pencarian dan penyimpanan lokal yang efisien.
4. Operasional dasar perlu tetap berjalan ketika internet terputus.
5. Pemilik membutuhkan kontrol harga, diskon, pembatalan, dan aktivitas kasir.
6. Toko membutuhkan pengelolaan stok, pelanggan, promosi, serta analisis penjualan.

## 3. Target Pengguna dan Aktor

### 3.1 Pemilik Toko
Mengelola toko, konfigurasi POS, harga, katalog lokal, hak akses kasir, langganan, dan laporan; menyetujui pembatalan yang diajukan kasir.

### 3.2 Kasir
Membuat transaksi, memilih parfum/ukuran, memproses pembayaran, dan membuat atau membagikan struk sesuai hak akses.

### 3.3 Administrator Platform
Aktor terpisah dari pemilik toko. Mengelola toko terdaftar, paket/langganan, katalog pusat, dan operasional platform. Bukan pengelola cabang toko.

## 4. Model Tenant, Paket, Demo, dan Hak Akses

### 4.1 Model Tenant
- Setiap toko merupakan tenant independen; toko bukan cabang satu sama lain.
- Data setiap tenant wajib terisolasi.
- Administrator platform memiliki hak administrasi terpisah dari pemilik toko.
- MVP Utama: satu perangkat aktif per toko.
- MVP Lanjutan: beberapa perangkat per toko.
- Fondasi data dan transaksi harus memungkinkan multi-perangkat tanpa membangun ulang sistem.

### 4.2 Paket Berbayar
Terdapat dua paket berbayar:
- **Biasa:** pilihan langganan bulanan dan tahunan.
- **Premium:** pilihan langganan bulanan dan tahunan.

Hak akses final setiap fitur pada paket Biasa dan Premium **belum ditentukan**. Pembagian fitur akan dipilih pada tahap finalisasi produk di akhir proyek, sebelum persiapan pemasaran/komersialisasi.

Ketentuan katalog yang sudah disepakati:
- Paket Biasa menggunakan katalog aroma yang dibuat toko sendiri.
- Premium dapat menggunakan katalog pusat dan tetap boleh menambahkan katalog sendiri.
- Pemilik toko menentukan harga jual sendiri, termasuk untuk parfum dari katalog pusat.
- Setiap toko dapat mengisi dan mengubah sendiri harga bibit per ml pada data parfum di katalog tokonya. Nilai ini bersifat harga toko, bukan harga baku katalog pusat.

### 4.3 Demo Gratis 14 Hari
- Setiap toko memperoleh demo gratis selama 14 hari.
- Demo memberikan akses Premium selama masa percobaan.
- Waktu mulai dan berakhir demo harus dicatat.
- Demo tidak otomatis menjadi langganan berbayar.
- Sistem perlu menampilkan sisa masa demo dan pemberitahuan menjelang/ketika demo berakhir.
- Kebijakan kelayakan demo (misalnya satu kali per toko/identitas) perlu ditetapkan dalam desain anti-penyalahgunaan; jangan mengasumsikan mekanisme identitas yang belum disepakati.

### 4.4 Penguncian Fitur dan Feature Entitlement
- Setelah demo 14 hari berakhir, hak akses Premium dari demo harus dihentikan jika tidak ada langganan Premium aktif.
- Sistem harus mampu mengunci fitur-fitur yang ditetapkan sebagai fitur Premium.
- Penguncian dilakukan berdasarkan konfigurasi hak akses/entitlement per fitur, bukan hardcode yang tersebar di UI.
- Fitur yang termasuk paket Biasa tetap dapat digunakan jika toko memiliki langganan Biasa aktif.
- Jika toko tidak memiliki langganan berbayar aktif, berlaku aturan pembatasan transaksi dan grace period pada bagian 4.5.
- Data yang dibuat selama demo tidak boleh dihapus karena demo berakhir.
- Penguncian fitur tidak boleh merusak transaksi, katalog, formula, atau riwayat.
- Daftar final fitur Biasa/Premium akan ditentukan pada akhir proyek. Arsitektur harus memungkinkan perubahan pemetaan fitur tanpa membangun ulang seluruh aplikasi.

### 4.5 Kedaluwarsa Langganan Berbayar
- Transaksi baru hanya dapat dilakukan ketika langganan berbayar aktif atau selama demo masih berlaku.
- Saat langganan berakhir, transaksi baru dikunci.
- Grace period berlangsung 30 hari untuk melihat dan mengekspor riwayat/laporan.
- Setelah 30 hari, aplikasi masuk Recovery Mode.
- Dalam Recovery Mode, pengguna tetap dapat memperpanjang langganan dan mengekspor backup; fitur lainnya terkunci.
- Data tidak dihapus otomatis.
- Ketentuan ini harus diselaraskan dengan entitlement fitur agar status paket, demo, dan masa tenggang tidak saling bertentangan.

### 4.6 Katalog Premium dan Offline
- Katalog pusat hanya tersedia bagi toko dengan entitlement Premium yang aktif, termasuk akses selama demo Premium.
- Ketika Premium tidak aktif/kedaluwarsa, akses katalog pusat dan fitur Premium terkait dikunci, termasuk ketika offline.
- Katalog lokal milik toko tetap tersedia sesuai entitlement paket dan status langganan.
- Status kedaluwarsa menggunakan waktu/status tersimpan dan divalidasi kembali ketika online.
- Manipulasi jam perangkat harus dimitigasi melalui validasi waktu server dan kebijakan offline yang ditentukan pada fase arsitektur.

## 5. Batas Fitur MVP

### 5.1 MVP Utama — Fondasi POS
Fokus pada fondasi tenant, langganan, akses, penyimpanan lokal, dan transaksi.

#### A. Transaksi POS
- Membuat transaksi penjualan dan mengelola keranjang.
- **Parfum refill:** setiap aroma memiliki harga bibit per ml yang diisi bebas oleh pemilik toko pada katalog tokonya. Sistem menghitung volume bibit berdasarkan resep/persentase racikan dan volume botol yang dipilih, kemudian menghitung harga parfum dengan rumus: `volume bibit hasil resep (ml) × harga bibit per ml pada katalog toko`. Tidak ada harga khusus parfum berdasarkan ukuran botol.
- **Barang pendukung:** botol, kantong parfum, dan barang/aksesori toko lainnya merupakan item produk terpisah dengan harga jual per unit; harga tidak dihitung menggunakan harga bibit per ml.
- Barang pendukung dapat dijual tersendiri tanpa pembelian parfum refill atau ditambahkan ke transaksi refill yang sama.
- Diskon nominal atau persentase yang diizinkan diterapkan sebagai pengurang total transaksi.
- Setiap baris item transaksi menyimpan jenis item, kuantitas/satuan, harga saat transaksi, dan subtotal agar riwayat tidak berubah ketika katalog atau harga diperbarui.
- Pembayaran tunai, non-tunai (transfer/QRIS), dan campuran.
- Total nilai metode pembayaran harus sama dengan tagihan.
- Diskon nominal dan persentase dengan batas/izin yang ditentukan pemilik.

#### B. Pembatalan Transaksi
- Kasir harus memperoleh persetujuan pemilik.
- Pemilik dapat membatalkan sendiri menggunakan PIN.
- Alasan pembatalan wajib.
- Transaksi tidak dihapus; pembatalan dicatat dalam audit trail dan laporan dikoreksi.

#### C. Struk
- Struk digital di aplikasi.
- Berbagi melalui WhatsApp.
- Cetak printer Bluetooth.
- Ekspor PDF.

#### D. Katalog Lokal
- Toko dapat membuat/mengelola katalog sendiri.
- Katalog lokal dapat digunakan untuk transaksi.
- Menghapus aroma dari katalog aktif tidak menghapus referensi/riwayat transaksi lama.

#### E. Fondasi Aplikasi
- Isolasi tenant.
- Penyimpanan lokal dan operasional POS offline.
- Satu perangkat aktif per toko pada MVP Utama.
- Manajemen status demo/langganan dan hak akses.
- Hak akses pemilik/kasir.
- Fondasi sinkronisasi yang dapat dikembangkan untuk multi-perangkat.
- Pencatatan aktivitas sensitif.

### 5.2 MVP Lanjutan

#### A. Katalog Parfum Pusat
- Target katalog sekitar 140.000 data parfum.
- Informasi dapat mencakup nama, top/middle/base notes, keluarga aroma, dan keterangan lain.
- Pencarian berdasarkan nama, notes, keluarga aroma, dan kata kunci.
- Premium memilih parfum tertentu untuk dimasukkan ke Koleksi/Katalog Aktif Toko.
- Tidak perlu mengunduh seluruh katalog ke perangkat.
- Data terpilih dapat disimpan lokal dan digunakan offline sesuai entitlement.
- Katalog pusat tidak dapat diedit pemilik toko.
- Pemilik dapat membuat/mengubah data lokal miliknya sendiri.
- Tidak ada fitur pengajuan koreksi katalog pusat dalam scope saat ini.
- Provenance/tingkat verifikasi harus jelas; data yang belum diverifikasi tidak boleh ditampilkan seolah-olah pasti.

#### B. Manajemen Stok
- Stok bahan bibit parfum dikelola terpisah berdasarkan aroma/bahan; stok botol, kantong parfum, dan barang pendukung dikelola sebagai stok item masing-masing.
- Stok masuk/keluar dan penyesuaian dicatat dengan alasan.
- Pembuatan parfum refill mengurangi stok bibit sesuai volume bibit yang dihitung dari resep.
- Penjualan botol, kantong parfum, atau barang pendukung mengurangi stok item terkait, baik dijual tersendiri maupun bersama transaksi refill.
- Pengurangan stok tidak boleh terjadi ganda untuk satu item/transaksi.
- Batch/lot dan tanggal kedaluwarsa jika diketahui.
- Laporan: aroma lambat laku, stok berlebih, mendekati/kedaluwarsa, rekomendasi pembelian ulang, dan nilai modal tertahan.
- Tanggal pembelian saja tidak cukup untuk menyimpulkan tanggal kedaluwarsa.

#### C. Laporan dan Analisis
- Laporan penjualan dan keuangan mencakup seluruh item transaksi, termasuk parfum refill dan barang pendukung.
- Nilai diskon diperhitungkan sebagai pengurang total penjualan.
- Analisis produk/aroma terlaris.
- Ringkasan performa penjualan dan operasional.
- Data harga dan biaya item yang tersedia digunakan dalam perhitungan laporan terkait; rincian formula laba/modal akan ditetapkan pada desain data dan laporan tanpa mengubah aturan harga jual yang telah ditetapkan.

#### D. Manajemen Pelanggan
- Data pelanggan dan riwayat pembelian.
- Fondasi loyalitas berbasis member/pelanggan masing-masing toko.

#### E. Multi-Perangkat
- Beberapa perangkat untuk satu toko.
- Konsistensi data dan penanganan konflik sinkronisasi.
- Isolasi tenant tetap berlaku.

#### F. Dashboard Administrator Pusat
- Mengelola toko, langganan, dan katalog pusat.
- Untuk administrator platform, bukan pemilik cabang.
- Tidak ada struktur cabang antar-toko.

#### G. Promosi dan Loyalitas
Promosi dikelola independen oleh masing-masing toko dan berbasis member/pelanggan toko. Tidak ada promosi lintas toko dan administrator platform tidak mengatur promosi toko.

Jenis yang direncanakan:
- Buy X Get Y.
- Diskon nominal/persentase.
- Merchandise.
- Bundling.
- Poin loyalitas.

Konfigurasi yang perlu didukung:
- Periode, produk/aroma, minimal transaksi/jumlah, batas per pelanggan, kuota hadiah, dan aturan penggabungan promosi.

Aturan integritas:
- Cegah hadiah/poin ganda.
- Pembatalan transaksi membalik progres/poin terkait.
- Hadiah gratis dicatat sebagai transaksi promosi.
- Riwayat penukaran disimpan.
- Konflik/priority antar-promosi memiliki aturan eksplisit.

#### H. Perfume Blend Assistant
- Membantu eksplorasi pencampuran dua atau lebih aroma berdasarkan data notes terstruktur.
- Saran adalah eksperimen, bukan jaminan hasil atau keselamatan.
- Satu pelanggan dapat menyimpan banyak formula.
- Formula dapat dipesan/dibuat ulang.
- Simpan komposisi, volume/persentase, tanggal, versi formula, dan catatan uji.

#### I. Essential Oil Assistant
- Modul terpisah dan dapat diaktif/nonaktifkan pemilik toko.
- Konteks penggunaan: parfum, aromaterapi, dan penggunaan lain yang sesuai.
- Rekomendasi wajib mempertimbangkan bukti ilmiah, data keselamatan bahan, tujuan penggunaan, konsentrasi, rute paparan, dan standar relevan.
- Sumber dapat mencakup SDS pemasok dan standar IFRA yang relevan.
- Jika data tidak cukup, jangan memberikan formula dengan klaim aman.
- Layering dan blending bukan konsep yang sama.
- Hindari AI generatif bebas pada tahap awal; prioritaskan data terstruktur dan rule-based recommendation.

## 6. Prinsip Offline dan Data
1. POS dasar harus dapat digunakan tanpa internet selama entitlement mengizinkan.
2. Data katalog yang sudah tersimpan lokal dapat digunakan offline sesuai hak akses.
3. Akses katalog pusat dan fitur Premium mengikuti masa berlaku entitlement, termasuk ketika offline.
4. Status dan waktu divalidasi ulang ketika online.
5. Berakhirnya demo/langganan tidak menghapus data.
6. Fondasi sinkronisasi mendukung pengembangan multi-perangkat.
7. Riwayat transaksi harus dapat ditelusuri.

## 7. Prinsip Keamanan dan Integritas
- Isolasi tenant pada seluruh lapisan.
- Least privilege untuk hak akses.
- Aktivitas sensitif memiliki audit trail.
- Transaksi tidak dihapus untuk menyembunyikan aktivitas.
- Perubahan harga dan pembatalan dapat ditelusuri.
- Hak akses diperiksa pada lapisan domain/data/API, bukan hanya menyembunyikan tombol UI.
- Status demo/langganan/entitlement tidak boleh hanya bergantung pada jam perangkat.
- Data katalog pusat memiliki sumber dan tingkat verifikasi.
- Hak penggunaan/distribusi katalog pusat harus dipastikan sebelum komersialisasi.
- Tidak melakukan scraping massal untuk katalog komersial tanpa hak/lisensi.

## 8. User Flow Utama

### 8.1 Pendaftaran dan Demo
1. Pemilik mendaftarkan toko.
2. Sistem membuat tenant dan mengaktifkan demo gratis 14 hari dengan akses Premium.
3. Sistem mencatat waktu mulai dan berakhir demo.
4. Pengguna melihat sisa masa demo dan dapat mencoba fitur yang tersedia.
5. Demo berakhir; sistem mengevaluasi langganan berbayar.
6. Jika Premium berbayar tidak aktif, entitlement Premium dari demo dihentikan dan fitur Premium dikunci sesuai konfigurasi.
7. Pengguna dapat memilih paket Biasa atau Premium.

### 8.2 Aktivasi Langganan
1. Pemilik memilih paket dan periode bulanan/tahunan.
2. Sistem memvalidasi pembayaran/status langganan.
3. Entitlement paket diterapkan.
4. Pemilik mengatur toko, katalog, harga, dan pengguna.
5. Toko dapat bertransaksi jika status mengizinkan.

### 8.3 Transaksi Penjualan
1. Kasir membuka POS.
2. Kasir dapat menambahkan item parfum refill atau barang pendukung ke keranjang.
3. Untuk parfum refill, kasir memilih aroma, resep/persentase racikan, volume/ukuran botol, dan jumlah; sistem menghitung volume bibit dari resep, lalu mengalikan volume bibit tersebut dengan harga bibit per ml yang diisi pemilik toko pada katalog.
4. Untuk barang pendukung seperti botol atau kantong parfum, sistem menggunakan harga jual per unit dan kuantitas item; item dapat dijual tanpa parfum refill.
5. Kasir dapat menggabungkan parfum refill dan barang pendukung dalam satu transaksi.
6. Sistem menghitung total dan diskon yang diizinkan.
7. Kasir memilih metode pembayaran.
8. Sistem memvalidasi jumlah pembayaran.
9. Transaksi disimpan dan struk dibuat.
10. Struk dapat dibagikan, dicetak, atau disimpan sebagai PDF.

### 8.4 Pembatalan
1. Kasir mengajukan pembatalan atau pemilik memulai pembatalan.
2. Persetujuan dan autentikasi PIN pemilik dilakukan sesuai aktor.
3. Alasan wajib dicatat.
4. Sistem mencatat pembatalan dan audit trail.
5. Laporan diperbarui tanpa menghapus transaksi asal.

### 8.5 Penggunaan Katalog Pusat
1. Toko memiliki entitlement Premium aktif (termasuk demo yang masih berlaku).
2. Pengguna mencari dan memilih parfum pusat.
3. Data terpilih disimpan ke Koleksi/Katalog Aktif Toko.
4. Data dapat digunakan offline selama entitlement dan kebijakan offline mengizinkan.

### 8.6 Demo/Langganan Berakhir
1. Sistem mendeteksi berakhirnya demo/langganan berdasarkan status dan waktu tervalidasi.
2. Sistem menghitung entitlement efektif.
3. Fitur Premium yang tidak lagi berhak diakses dikunci.
4. Jika tidak ada langganan berbayar aktif, transaksi baru dikunci dan grace period 30 hari dimulai sesuai aturan langganan.
5. Selama grace period, riwayat/laporan dapat dilihat dan diekspor.
6. Setelah 30 hari, Recovery Mode berlaku; perpanjangan dan ekspor backup tetap tersedia.
7. Data tidak dihapus otomatis.

## 9. Backlog V2 dan Kandidat yang Belum Menjadi Komitmen
- Aroma Finder berdasarkan preferensi pelanggan.
- Aroma Passport/QR pelanggan.
- Rekomendasi aroma serupa/alternatif.
- Pengayaan sinonim dan keluarga aroma.
- Integrasi AI generatif yang lebih luas.
- Fitur tambahan lain yang belum disepakati.

Daftar ini bukan komitmen implementasi. Setiap usulan baru dievaluasi berdasarkan manfaat, risiko, biaya, dependensi, performa perangkat, dan dampak jadwal.

## 10. Risiko dan Validasi

| Risiko | Penanganan |
|---|---|
| Manipulasi jam perangkat | Validasi waktu/status server dan kebijakan offline |
| Kebocoran data tenant | Isolasi tenant menyeluruh |
| Konflik multi-perangkat | Fondasi sinkronisasi dan aturan konflik |
| Katalog pusat besar | Pencarian dan unduh selektif |
| Kualitas data aroma | Provenance dan tingkat verifikasi |
| Hak distribusi katalog | Validasi lisensi sebelum komersialisasi |
| Klaim keselamatan formula | Bukti dan data keselamatan relevan |
| Penyalahgunaan pembatalan | PIN, alasan wajib, audit trail |
| Poin/hadiah ganda | Idempotensi dan pembalikan saat pembatalan |
| Penyalahgunaan demo | Kebijakan kelayakan dan validasi aktivasi |
| Fitur Premium tetap terbuka | Pemeriksaan entitlement pada domain/data/API |

## 11. Strategi Rilis
1. **MVP Utama:** fondasi POS dan transaksi.
2. **MVP Lanjutan:** seluruh fitur lanjutan yang disepakati.
3. **Verifikasi produksi:** pengujian fungsional, keamanan, integritas data, offline, perangkat fisik, dan kesiapan operasional.

Pemasaran/komersialisasi hanya setelah seluruh MVP Lanjutan yang disepakati selesai dan aplikasi siap produksi.

## 12. Pengendalian Perubahan Scope
- Usulan baru boleh diajukan kapan saja.
- Usulan dievaluasi sebelum dimasukkan ke scope.
- Fitur yang belum disepakati bukan kewajiban implementasi.
- Tambahan non-mendesak dicatat di Backlog V2.
- Perubahan keputusan memperbarui dokumen terkait.
- Delapan dokumen di folder `docs/` menjadi Single Source of Truth.
- Dilarang membuat dokumen proyek tambahan di luar delapan nama baku.

## 13. Status Persetujuan
PRD ini telah disetujui pengguna sebagai baseline kebutuhan Fase 1, termasuk tambahan demo gratis 14 hari dengan akses Premium dan penguncian fitur Premium setelah demo berakhir. Pembagian final fitur paket Biasa/Premium ditunda hingga tahap finalisasi produk di akhir proyek.
