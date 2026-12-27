# 01 — PRODUCT REQUIREMENTS DOCUMENT (PRD)
# POS-PARFUM-REFILL

**Status:** Baseline kebutuhan produk — Fase 1 selesai  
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

1. Toko parfum refill membutuhkan POS yang menghitung harga parfum refill berdasarkan volume bibit hasil resep dan harga bibit per ml yang ditetapkan toko.
2. Toko juga menjual barang pendukung seperti botol, kantong parfum, dan aksesori dengan harga satuan terpisah.
3. Operasional membutuhkan pencatatan pemakaian bibit, alkohol, DPG/fixative, dan stok barang pendukung secara akurat.
4. POS generik belum tentu mendukung kebutuhan katalog aroma dan informasi fragrance.
5. Katalog parfum terkurasi membutuhkan pencarian dan penyimpanan lokal yang efisien.
6. Operasional dasar perlu tetap berjalan ketika internet terputus.
7. Pemilik membutuhkan kontrol harga, diskon, pembatalan, penerimaan stok, dan aktivitas kasir.
8. Toko membutuhkan pengelolaan stok, pelanggan, promosi, loyalitas, serta analisis penjualan.

## 3. Target Pengguna dan Aktor

### 3.1 Pemilik Toko
Mengelola toko, konfigurasi POS, harga, katalog lokal, hak akses kasir, langganan, dan laporan; menerima pemberitahuan aktivitas pembatalan yang dilakukan kasir.

### 3.2 Kasir
Membuat transaksi, memilih aroma dan resep refill, memasukkan volume aktual campuran yang ingin diisi (ml), menambahkan barang pendukung bila diperlukan, memproses pembayaran, dan membuat atau membagikan struk sesuai hak akses.

### 3.3 Administrator Platform
Aktor terpisah dari pemilik toko. Mengelola toko terdaftar, paket/langganan, katalog pusat, dan operasional platform. Bukan pengelola cabang toko.

## 4. Model Tenant, Paket, Demo, dan Hak Akses

### 4.1 Model Tenant
- Setiap toko merupakan tenant independen; toko bukan cabang satu sama lain.
- Data setiap tenant wajib terisolasi.
- Administrator platform memiliki hak administrasi terpisah dari pemilik toko.
- MVP Utama: satu perangkat aktif per toko. Sistem harus mencegah dua perangkat mengklaim status perangkat utama aktif secara bersamaan.
- Jika perangkat utama diganti atau rusak, OWNER dapat memindahkan aktivasi ke perangkat baru melalui proses pemulihan/pergantian perangkat yang terautentikasi dan tercatat. Perangkat lama harus dinonaktifkan atau kehilangan hak sebagai perangkat aktif sebelum perangkat baru diaktifkan.
- Batas MVP dan MVP Lanjutan: satu perangkat aktif per toko; operasi POS dirancang offline-first dan tidak mensyaratkan koneksi internet untuk transaksi lokal.
- Multi-device dan sinkronisasi bukan prasyarat MVP maupun kesiapan produksi offline satu perangkat. Keduanya menjadi pekerjaan opsional paling akhir setelah kebutuhan, backend, API, keamanan, dan kebijakan konflik disetujui secara terpisah.
- Jangan menambahkan ketergantungan jaringan, backend, atau sinkronisasi ke task lain hanya untuk menyiapkan kemungkinan multi-device.

### 4.2 Paket Berbayar
Terdapat dua paket berbayar:
- **Biasa:** pilihan langganan bulanan dan tahunan.
- **Premium:** pilihan langganan bulanan dan tahunan.

Pembagian fitur berikut menjadi **baseline rekomendasi yang telah disetujui** untuk perencanaan MVP. Penyesuaian akhir tetap dapat dilakukan pada finalisasi produk sebelum komersialisasi, tetapi fitur operasional inti tidak boleh dikunci hanya untuk Premium.

| Fitur | Biasa | Premium |
|---|:---:|:---:|
| Kasir dan transaksi | Ya | Ya |
| Katalog buatan toko | Ya | Ya |
| Resep racikan | Ya | Ya |
| Pembelian dan stok | Ya | Ya |
| Laporan dasar | Ya | Ya |
| Data pelanggan | Ya | Ya |
| Katalog parfum pusat tertanam dan aktivasi pilihan per tenant | Tidak | Ya |
| Perfume Blend Assistant | Dasar | Lengkap |
| Essential Oil Assistant | Tidak | Ya |
| Promosi dan poin | Dasar | Lengkap |
| Laporan analisis lanjutan | Tidak | Ya |

Fitur "dasar" dan "lengkap" harus dibatasi secara eksplisit saat finalisasi entitlement; jangan mengunci fungsi transaksi, stok, atau laporan dasar yang dibutuhkan toko untuk beroperasi.

Ketentuan katalog yang sudah disepakati:
- Paket Biasa menggunakan katalog aroma yang dibuat toko sendiri.
- Premium dapat menggunakan katalog pusat dan tetap boleh menambahkan katalog sendiri.
- Data katalog pusat yang ditampilkan dalam hasil pencarian bersifat hanya-baca (read-only). OWNER tidak dapat mengubah, menghapus, atau menimpa data sumber katalog pusat.
- OWNER Premium hanya dapat mengaktifkan/nonaktifkan entri katalog pusat tertanam untuk tenant saat ini. Data sumber pusat tetap terpisah dan tidak berubah.
- Data operasional toko disimpan terpisah dari data sumber katalog pusat. Untuk entri yang berasal dari katalog pusat, OWNER dapat mengelola data operasional milik tokonya sendiri, termasuk harga jual per ml dan status aktif; perubahan tersebut tidak boleh mengubah data sumber pusat.
- Entri katalog lokal yang dibuat sendiri oleh OWNER harus ditambahkan melalui form khusus/t tersendiri, bukan dengan mengedit hasil pencarian katalog pusat. Entri lokal buatan toko dapat diedit oleh OWNER.
- Harga jual merupakan data toko, bukan harga baku katalog pusat. OWNER menentukan harga jual sendiri, termasuk untuk parfum dari katalog pusat. Harga jual bibit per ml pada katalog toko dapat diisi dan diubah oleh OWNER. Data bibit juga menyimpan harga modal pembelian dan volume kemasan yang dibeli; sistem menghitung harga modal per ml untuk pencatatan biaya dan analisis laba.
- KASIR hanya dapat mencari dan memilih entri katalog yang aktif serta melihat informasi harga jual yang diperlukan untuk transaksi; harga jual bersifat hanya-baca bagi KASIR. KASIR tidak dapat mengubah harga jual, data operasional toko, harga modal, pembelian, atau persediaan.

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
- Pemetaan fitur pada tabel Bagian 4.2 menjadi baseline perencanaan. Penyesuaian akhir hanya dilakukan saat finalisasi produk sebelum komersialisasi. Arsitektur harus memungkinkan perubahan entitlement tanpa membangun ulang seluruh aplikasi.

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
- Membuat transaksi penjualan dan mengelola keranjang. Transaksi dapat dilakukan tanpa memilih profil pelanggan (Pelanggan Umum); nama pelanggan dan nomor telepon/WhatsApp bersifat opsional dan bukan syarat checkout. Jika nomor diisi, sistem memvalidasi formatnya dan dapat menggunakannya untuk berbagi struk serta kebutuhan CRM. OWNER dapat melengkapi data pelanggan kemudian tanpa mengubah detail historis transaksi.
- Sebelum checkout, kasir boleh mengubah atau menghapus item pada keranjang, termasuk memperbaiki pilihan aroma/resep dan volume bibit atau volume total campuran. Perubahan keranjang hanya berlaku pada transaksi yang belum checkout dan belum menimbulkan settlement/pencatatan transaksi final.
- Kasir memilih aroma dari daftar katalog lokal toko dengan fasilitas pencarian berdasarkan nama; nama aroma untuk transaksi dipilih dari data katalog, bukan diketik bebas sebagai jalur utama.
- Form pencarian POS menyediakan kolom kata kunci/filter aroma agar kasir dapat mencari berdasarkan deskripsi kebutuhan pelanggan, bukan hanya nama parfum. Contoh: pelanggan meminta aroma green tea, kasir memasukkan `green tea` sebagai kata kunci; sistem mencari kecocokan pada Brand, Nama Parfum, Gender, karakter/keluarga aroma, Top Notes, Middle Notes, Base Notes, dan Keseluruhan Notes dari data katalog yang tersedia. Hasil tetap berupa entri parfum katalog yang dapat dipilih, bukan pembuatan aroma baru.
- Sistem mendukung penjualan parfum refill/racikan, bibit parfum murni, serta barang pendukung berupa botol, kantong parfum, dan perlengkapan/aksesori. Masing-masing mengikuti aturan harga, satuan, dan pemakaian stok yang sesuai.
- **Parfum refill:** setiap aroma memiliki harga jual bibit per ml yang diisi bebas oleh pemilik toko pada katalog tokonya. Harga modal bibit dicatat dari harga pembelian dan volume kemasan yang diterima; sistem menghitung harga modal per ml. Harga modal dan harga jual merupakan dua data berbeda. Input harga per ml menggunakan nilai bulat Rupiah. Harga jual komponen bibit dihitung dari `volume bibit hasil resep (ml) × harga jual bibit per ml`. Alkohol dan DPG/fixative memiliki harga modal berdasarkan harga pembelian dan volume kemasan; sistem menghitung harga modal per ml. Pemilik juga menetapkan harga jual per ml masing-masing bahan secara mandiri serta menentukan apakah pemakaian alkohol dan/atau DPG ditagihkan kepada pelanggan atau diberikan gratis. Jika ditagihkan, biaya dihitung dari volume aktual yang digunakan × harga jual per ml bahan tersebut dan ditambahkan ke tagihan refill. Jika gratis, biaya bahan tersebut tidak masuk tagihan, tetapi pemakaian dan biaya modalnya tetap dicatat. Total harga refill merupakan penjumlahan komponen bibit dan komponen alkohol/DPG yang ditagihkan. Tidak ada harga khusus parfum berdasarkan ukuran botol. OWNER menetapkan komposisi resep dalam persentase; jumlah persentase seluruh bahan wajib tepat 100%. KASIR memasukkan kapasitas botol/wadah dan volume aktual campuran yang ingin diisi. Volume aktual menjadi dasar perhitungan komposisi dan pemakaian stok, sedangkan kapasitas botol hanya menjadi batas maksimum.
- **Bibit parfum murni:** dijual berdasarkan volume yang dipilih dan harga jual per ml aroma yang ditetapkan toko; stok bibit aroma berkurang sesuai volume terjual. Harga modal bibit per ml tetap digunakan untuk menghitung biaya barang terjual dan analisis laba. Setiap penerimaan pembelian bibit dicatat sebagai batch tersendiri dengan harga beli, volume, tanggal, dan referensi pembelian jika tersedia. Perubahan harga beli hanya berlaku untuk batch baru; harga modal batch lama tidak ditimpa.
- **Barang pendukung:** botol, kantong parfum, dan barang/aksesori toko lainnya merupakan item produk terpisah dengan harga jual per unit; harga tidak dihitung menggunakan harga bibit per ml. Setiap penerimaan pembelian dicatat sebagai batch tersendiri, berisi harga beli total, jumlah unit/kemasan, tanggal, dan referensi pembelian jika tersedia; sistem menghitung harga modal per unit untuk batch tersebut. Pemilik menetapkan harga jual per unit secara terpisah dan bebas dari harga modal. Perubahan harga pembelian hanya berlaku pada batch baru dan tidak menimpa harga modal batch/stok lama. Riwayat batch dipertahankan untuk penelusuran biaya barang terjual, nilai persediaan, dan analisis laba.
- Barang pendukung dapat dijual tersendiri tanpa pembelian parfum refill atau ditambahkan ke transaksi refill yang sama.
- Pengaturan policy diskon dilakukan OWNER melalui halaman/form khusus **Diskon**. OWNER membuat, mengubah, dan menonaktifkan policy; menetapkan diskon nominal atau persentase, periode/ketentuan aktif, serta parfum/item sasaran yang berhak menerima diskon. Pada Checkout, sistem menampilkan hanya policy aktif yang syarat dan item sasarannya terpenuhi. KASIR boleh memilih tepat satu policy dari daftar yang tersedia untuk transaksi tersebut. KASIR dilarang membuat/mengubah policy atau mengetik nominal/persentase diskon sendiri. Tidak ada penumpukan beberapa policy diskon dasar dalam satu transaksi. Diskon hanya dihitung atas subtotal item yang termasuk sasaran policy terpilih.
- Setiap diskon yang diterapkan menyimpan snapshot nama policy, tipe diskon, nilai/parameter, kondisi dan cakupan item yang terpenuhi, serta manfaat nominal aktual pada transaksi. Diskon dialokasikan secara proporsional hanya ke baris item yang memenuhi sasaran policy dengan metode sisa terbesar agar jumlah alokasi tepat sama dengan total diskon. Perubahan atau penonaktifan policy tidak mengubah transaksi historis maupun dasar perhitungan refund.
- Setiap baris item transaksi menyimpan jenis item, kuantitas/satuan, harga satuan yang dikunci saat item dimasukkan ke keranjang, dan subtotal agar perubahan harga katalog setelahnya tidak mengubah harga item yang sudah berada di keranjang maupun riwayat transaksi. Harga baru hanya berlaku untuk item yang ditambahkan setelah perubahan harga.
- Untuk item refill, transaksi juga menyimpan snapshot resep dan komposisi bahan yang benar-benar digunakan agar perubahan resep di kemudian hari tidak mengubah transaksi historis.
- Pada transaksi refill, KASIR memilih salah satu resep/racikan yang telah dibuat OWNER. OWNER menginput persentase setiap bahan (misalnya bibit 50%, alkohol 40%, DPG 10%); total seluruh persentase bahan wajib tepat 100%. Resep yang totalnya kurang atau lebih dari 100% tidak dapat disimpan. Bahan opsional seperti DPG dapat tidak digunakan atau diberi persentase 0%; jika digunakan, persentasenya harus menjadi bagian dari total 100%. KASIR tidak dapat mengubah persentase atau komposisi resep. KASIR memasukkan kapasitas botol/wadah dan volume aktual campuran yang ingin diisi dalam ml. Volume aktual harus lebih dari 0 dan tidak boleh melebihi kapasitas wadah. Sistem menghitung volume setiap bahan secara otomatis berdasarkan persentase resep dikalikan volume aktual campuran (ml), lalu menggunakan hasil tersebut untuk menghitung harga dan pengurangan stok. Contoh: resep bibit 50% dan alkohol 50% untuk pengisian 20 ml menghasilkan bibit 10 ml dan alkohol 10 ml; jika kapasitas botol 30 ml, sisa kapasitas tidak ikut dihitung atau ditagihkan.
- Kapasitas botol/wadah adalah batas maksimum volume aktual campuran. Volume aktual yang ingin diisi tidak boleh melebihi kapasitas botol yang dipilih. Jika volume aktual melebihi kapasitas, sistem menolak validasi dan tombol Checkout dinonaktifkan sampai input diperbaiki. Tidak ada alur persetujuan OWNER untuk melampaui kapasitas.
- **Cuci botol menggunakan metanol (gratis):** OWNER mengaktifkan/menonaktifkan fitur dan menetapkan takaran metanol tetap dalam integer ml per botol. Jika fitur aktif, KASIR dapat memilih opsi **Cuci Botol** secara terpisah pada setiap cart line botol/refill; pilihan default nonaktif dan hanya botol yang dipilih yang dihitung. Takaran tidak berubah berdasarkan kapasitas botol. Cuci botol selalu gratis bagi pelanggan: tidak ada harga layanan, biaya tambahan, atau baris biaya yang menambah grand total. Halaman pembayaran hanya menampilkan keterangan **Cuci botol gratis** untuk item yang dipilih; volume metanol dan biaya modal metanol tidak ditampilkan kepada pelanggan. Pemakaian metanol dihitung dari takaran tetap dikalikan jumlah botol yang dipilih, dicatat terpisah dari komposisi resep, mengurangi stok melalui ledger dan alokasi batch FIFO saat checkout, serta masuk HPP. Checkout T09 wajib memvalidasi stok metanol secara atomik; jika stok tidak cukup, seluruh checkout ditolak tanpa pengurangan stok parsial. Tidak ada pengurangan stok atau reservasi selama item masih berada di keranjang.
- **Presisi resep dan volume:** OWNER hanya dapat memasukkan persentase resep dalam bilangan bulat (tanpa desimal), dan totalnya wajib tepat 100%. KASIR hanya dapat memasukkan kapasitas wadah dan volume aktual dalam bilangan bulat ml; keduanya tidak menerima desimal. Hasil hitung volume bahan dapat berupa pecahan, tetapi pemakaian stok dan rincian volume bahan transaksi wajib berupa bilangan bulat ml. Pembulatan biasa menggunakan ambang 0,5 (pecahan 0,5 atau lebih dibulatkan ke atas; di bawah 0,5 ke bawah). Namun, prioritas utama adalah jumlah volume seluruh bahan setelah pembulatan harus sama persis dengan volume aktual campuran. Karena pembulatan individual dapat menyebabkan total tidak cocok, sistem wajib menggunakan metode sisa terbesar sebagai mekanisme penyesuaian: hitung volume presisi tiap bahan, ambil bagian bulat ke bawah, lalu bagikan sisa ml satu per satu kepada bahan dengan pecahan terbesar sampai total tepat sama dengan volume aktual. Metode sisa terbesar mengesampingkan hasil pembulatan individual ketika diperlukan untuk menjaga total. Jika pecahan sama, gunakan urutan bahan pada definisi resep OWNER sebagai pemecah seri. Dengan demikian tidak boleh ada volume bahan yang hilang atau tercipta akibat pembulatan; total volume bahan pada struk, pemakaian stok, dan transaksi harus sama dengan volume aktual campuran.
- Resep racikan yang disediakan OWNER bersifat tetap dan tidak dapat diubah KASIR.
- **Batas pemakaian KASIR per bahan:** OWNER dapat menetapkan batas maksimum ml untuk setiap bahan inventori pada setiap baris refill. Batas diperiksa secara terpisah per bahan, bukan berdasarkan jumlah gabungan seluruh bahan. Pemakaian pada atau di bawah batas dapat diproses otomatis. Jika pemakaian satu bahan melebihi batas, permintaan pemakaian bahan tersebut harus menunggu persetujuan OWNER melalui autentikasi OWNER; permintaan yang masih menunggu tidak mengurangi stok. Setelah disetujui, checkout tetap wajib memvalidasi stok aktual. Jika stok tidak cukup, checkout ditolak seluruhnya dan persetujuan batas tidak boleh membuat stok negatif atau stok fiktif. Batas pemakaian tidak mengubah komposisi resep, volume aktual, atau batas kapasitas botol.
- Alkohol dan DPG/fixative masing-masing wajib memiliki form harga modal pembelian (harga beli dan volume kemasan) serta form harga jual per ml yang dapat ditetapkan pemilik toko; nilainya tidak boleh otomatis dianggap Rp0. Setiap penerimaan pembelian bahan dicatat sebagai batch tersendiri dengan harga beli, volume, tanggal, dan referensi pembelian jika tersedia. Perubahan harga beli hanya berlaku untuk batch baru dan tidak menimpa harga modal batch lama. Sistem menghitung harga modal per ml dari data pembelian. Pemilik menentukan secara terpisah apakah pemakaian tiap bahan ditagihkan kepada pelanggan atau gratis. Jika ditagihkan, biaya pemakaian aktual masuk ke tagihan refill berdasarkan harga jual per ml; jika gratis, biaya tidak ditambahkan ke tagihan tetapi tetap dicatat sebagai biaya internal dan pemakaian stok.
- Pembayaran tunai, non-tunai (transfer/QRIS), dan campuran.
- Pembayaran non-tunai pada MVP dicatat secara manual oleh kasir, meliputi metode pembayaran, nominal, dan referensi/keterangan transaksi pembayaran jika tersedia. Sistem tidak melakukan verifikasi otomatis ke rekening/bank/penyedia QRIS dan tidak menggunakan integrasi payment gateway pada MVP.
- Total nilai metode pembayaran harus sama dengan tagihan; seluruh tagihan wajib lunas pada saat checkout.
- Stok resmi baru dikurangi ketika checkout berhasil dan pembayaran telah lunas. Selama item masih berada di keranjang dan checkout belum berhasil, stok belum dikurangi maupun direservasi. Pada saat checkout, sistem wajib memvalidasi ulang ketersediaan stok; jika satu atau lebih item tidak mencukupi, checkout ditolak, tidak ada transaksi final/pengurangan stok parsial, dan sistem menampilkan item beserta jumlah kekurangannya. Proses validasi stok, pencatatan transaksi final, pencatatan pembayaran lunas, dan pengurangan stok wajib dilakukan secara atomik/serializable pada lingkup data stok yang terdampak. Jika dua atau lebih checkout bersamaan membutuhkan stok yang sama, hanya checkout yang lebih dahulu berhasil memperoleh validasi dan menyelesaikan commit yang boleh mengurangi stok; checkout berikutnya wajib membaca saldo stok terbaru dan ditolak bila tidak lagi mencukupi. Kegagalan di tengah proses harus membatalkan seluruh perubahan (rollback), sehingga tidak boleh ada transaksi settled tanpa pengurangan stok yang sesuai, pengurangan stok tanpa transaksi settled, atau pengurangan parsial. Setiap upaya checkout wajib memiliki ID checkout unik (idempotency key) yang dibuat sebelum permintaan diproses dan dipertahankan untuk seluruh percobaan ulang dari checkout yang sama. Sistem menyimpan status serta hasil pemrosesan ID tersebut secara persisten. Jika permintaan yang sama dikirim ulang akibat aplikasi tertutup, perangkat mati, koneksi terputus, atau respons tidak diterima, sistem mengembalikan hasil transaksi yang sudah tercatat atau status proses sebelumnya tanpa membuat transaksi, pembayaran, maupun pengurangan stok duplikat. ID yang sama tidak boleh digunakan untuk payload checkout berbeda; ketidaksesuaian payload harus ditolak dan dicatat. Setelah aplikasi dibuka kembali, kasir dapat memeriksa status checkout berdasarkan ID tersebut sebelum memulai checkout baru. Jika hasil checkout belum dapat dipastikan karena aplikasi tertutup, perangkat mati, koneksi terputus, atau respons belum diterima, status checkout harus tetap `PROCESSING / NEEDS_VERIFICATION`, bukan langsung dianggap gagal. Saat aplikasi dibuka kembali, sistem wajib memeriksa status menggunakan ID checkout yang sama. Selama status belum terselesaikan, kasir tidak boleh mengirim checkout baru untuk keranjang yang sama. Jika pemeriksaan menemukan transaksi telah berhasil, aplikasi menampilkan transaksi yang sudah ada; jika sistem memastikan proses gagal dan seluruh perubahan telah di-rollback, checkout boleh dicoba kembali dengan ID yang sama atau percobaan baru setelah kegagalan definitif. Tidak boleh dibuat transaksi, pembayaran, atau pergerakan stok duplikat.
- MVP tidak mendukung piutang pelanggan, pembayaran nanti, saldo tagihan terbuka, maupun pembayaran cicilan. Pembayaran campuran tetap diperbolehkan, tetapi seluruh metode pembayaran harus diselesaikan saat transaksi dan jumlah akhirnya harus sama dengan total tagihan.
- **Kas harian:** MVP Utama menggunakan sesi kas yang dibuka dan ditutup oleh KASIR.
- KASIR membuka sesi kas dengan memasukkan modal kas awal. Identitas KASIR pembuka melekat pada sesi dan menjadi penanggung jawab penutupan sesi tersebut.
- Jika terjadi pergantian KASIR, sesi kas KASIR sebelumnya wajib ditutup terlebih dahulu; KASIR berikutnya kemudian membuka sesi baru dengan modal kas awalnya sendiri. Satu sesi tidak boleh berpindah kepemilikan diam-diam kepada KASIR lain.
- OWNER dapat melihat seluruh sesi kas dan melakukan koreksi bila diperlukan melalui mekanisme penyesuaian khusus yang mencatat alasan, pelaku, waktu, nilai sebelum/sesudah, serta audit trail. OWNER tidak mengubah atau menghapus riwayat sesi secara langsung.
- Sistem menghitung kas tunai yang seharusnya tersedia dari modal kas awal, penerimaan pembayaran tunai, kas masuk non-penjualan, serta pengeluaran/refund tunai dan kas keluar operasional/pengambilan uang pemilik selama sesi. Pembayaran non-tunai tidak dihitung sebagai saldo kas fisik.
- Setiap pergerakan kas non-penjualan wajib memuat jenis (masuk/keluar), kategori, nominal, waktu, pelaku, dan keterangan/alasan. Catatan kas tidak boleh mengubah nilai penjualan atau pembayaran transaksi. Koreksi catatan harus melalui mekanisme beralasan dan audit trail; catatan asal tidak dihapus.
- Saat tutup kas, KASIR yang bertanggung jawab memasukkan jumlah uang tunai fisik hasil penghitungan. Sistem menampilkan saldo yang seharusnya, saldo fisik, dan selisih lebih/kurang.
- Jika terdapat selisih, alasan wajib dicatat. Hasil buka/tutup kas, nilai modal awal, perhitungan, identitas KASIR, waktu, dan alasan selisih disimpan serta dapat ditelusuri.
- Sesi kas yang sudah ditutup tidak boleh diubah diam-diam; koreksi hanya melalui catatan penyesuaian OWNER yang memiliki alasan dan audit trail.

#### B. Pembatalan Transaksi
- Kasir berwenang membatalkan transaksi yang belum berhasil checkout/settlement tanpa harus menunggu kehadiran atau persetujuan langsung OWNER dan tanpa PIN OWNER.
- Transaksi yang sudah berhasil dibayar/settled tidak dapat dibatalkan melalui fungsi pembatalan kasir. Koreksi pengembalian uang untuk transaksi tersebut wajib melalui prosedur Refund oleh OWNER.
- OWNER dapat membatalkan transaksi yang belum settled melalui autentikasi akunnya sendiri.
- Setiap pembatalan wajib mencatat alasan, identitas pelaku, waktu, transaksi asal, serta rincian dampak terhadap pembayaran dan stok.
- Sistem memberi pemberitahuan kepada OWNER mengenai pembatalan yang dilakukan kasir. Jika perangkat sedang offline, pemberitahuan dikirim setelah koneksi/sinkronisasi tersedia; catatan pembatalan tetap tersimpan lokal.
- Karena pembatalan kasir hanya berlaku sebelum checkout/settlement berhasil, pembatalan tidak boleh membuat pembayaran final atau pengurangan stok baru. Jika belum ada pembayaran maupun pengurangan stok, keduanya tetap tidak berubah. Jika terdapat proses checkout berstatus `PROCESSING / NEEDS_VERIFICATION`, pembatalan ditahan sampai status checkout dipastikan melalui ID checkout yang sama. Pembalikan stok hanya relevan untuk perubahan stok yang benar-benar telah tercatat dan tidak boleh dilakukan dua kali.
- Transaksi tidak dihapus; pembatalan dicatat dalam audit trail dan laporan dikoreksi.

#### C. Struk
- Setiap transaksi yang berhasil memperoleh nomor transaksi yang dibuat otomatis dan unik dalam lingkup setiap toko/tenant. Nomor transaksi bersifat tetap dan tidak dapat diubah setelah transaksi berhasil.
- Struk digital tersedia di aplikasi, dapat dibagikan melalui WhatsApp, dicetak menggunakan printer Bluetooth, dan diekspor sebagai PDF.
- Struk dapat dibuka kembali dari riwayat transaksi dan dicetak/diekspor ulang tanpa membuat transaksi baru atau mengubah data transaksi, pembayaran, maupun stok. Setiap hasil cetak/ekspor ulang diberi penanda **SALINAN** yang terlihat jelas.
- Struk memuat identitas toko berupa nama toko, alamat toko, dan nomor telepon/WhatsApp toko, nomor transaksi, tanggal/waktu transaksi, nama kasir, rincian setiap item, kuantitas dan satuan, harga satuan, subtotal item, diskon, rincian metode serta nominal pembayaran, dan total tagihan/pembayaran. Data nama, alamat, dan nomor telepon/WhatsApp toko dikelola OWNER pada pengaturan profil toko dan digunakan konsisten pada struk digital, PDF, serta cetak Bluetooth. Informasi pajak/NPWP tidak diwajibkan dan tidak perlu ditampilkan pada struk MVP.
- Untuk item parfum refill/racikan, struk menampilkan nama aroma, resep yang dipilih, volume aktual campuran (ml), rincian volume setiap bahan hasil perhitungan resep (misalnya bibit 10 ml dan alkohol 10 ml), serta total tagihan refill. Rincian bahan harus sesuai dengan snapshot komposisi yang benar-benar digunakan pada transaksi, sehingga dapat ditelusuri dan direkonsiliasi dengan pemakaian stok.
- Untuk bibit murni, struk menampilkan aroma dan volume yang dijual. Untuk botol, kantong, dan aksesori, struk menampilkan nama item, kuantitas, serta harga satuan.
- Jika pembayaran campuran digunakan, setiap metode dan nominalnya ditampilkan terpisah; total seluruh pembayaran harus sama dengan total tagihan.
- Informasi yang tampil pada struk harus berasal dari snapshot transaksi agar struk historis tidak berubah ketika data katalog atau harga diperbarui.

#### D. Katalog Lokal dan Data Operasional Toko
- Toko dapat membuat/mengelola katalog lokal sendiri atau mengaktifkan data katalog pusat tertanam sesuai entitlement.
- Identitas/informasi parfum dipisahkan dari data operasional toko. Data operasional disimpan per tenant dan dihubungkan ke identitas parfum melalui ID Parfum.
- Harga jual bibit per ml merupakan data operasional milik toko, diatur OWNER, dan dapat berbeda antar-toko. Harga jual tidak disimpan atau dibagikan sebagai bagian dari katalog pusat.
- OWNER dapat mengelola harga jual bibit per ml dan status aktif aroma.
- Kasir dapat mencari dan memilih aroma dari katalog, tetapi tidak dapat mengakses atau mengubah pengaturan harga. Harga yang relevan ditampilkan otomatis di layar POS sebagai nilai hanya-baca.
- Menghapus/nonaktifkan aroma dari katalog aktif tidak menghapus referensi atau riwayat transaksi lama.

#### E. Fondasi Aplikasi
- Isolasi tenant.
- Penyimpanan lokal dan operasional POS offline.
- Setiap kasir memiliki akun/identitas dan PIN unik masing-masing; dilarang menggunakan satu akun atau PIN bersama.
- OWNER dapat membuat akun kasir, menonaktifkan akun, dan mereset PIN kasir. Setiap transaksi dan aktivitas operasional wajib merekam identitas akun pelaku.
- PIN minimal 6 digit dan tidak boleh disimpan sebagai teks biasa; penyimpanan menggunakan mekanisme hash/KDF dengan salt. Tidak boleh ada PIN universal atau PIN bawaan.
- Percobaan PIN salah dibatasi dengan penguncian bertahap. Pemulihan akses kasir dilakukan oleh OWNER melalui proses reset PIN yang tercatat dalam audit log.
- Hak akses ditolak secara default; akun kasir yang dinonaktifkan tidak dapat masuk atau melakukan operasi.
- Satu perangkat aktif per toko pada MVP Utama; pergantian perangkat oleh OWNER wajib melalui proses pemulihan terautentikasi, menonaktifkan/mencabut status aktif perangkat lama, dan mencatat aktivitasnya.
- Manajemen status demo/langganan dan hak akses.
- Hak akses pemilik/kasir.
- Fondasi sinkronisasi yang dapat dikembangkan untuk multi-perangkat.
- Pencatatan aktivitas sensitif.

#### F. Inventori Minimum untuk Operasional Transaksi (MVP Utama)
- MVP Utama mencakup inventori minimum yang wajib agar transaksi refill, bibit murni, barang pendukung, dan cuci botol gratis (metanol) dapat menghitung HPP serta mencegah stok negatif.
- Cakupan MVP Utama: master item inventori dasar; pencatatan pembelian multi-baris langsung oleh OWNER; penerimaan stok yang otomatis membentuk batch; biaya tambahan langsung; supplier/catatan opsional; ledger append-only; alokasi FIFO; perhitungan HPP; koreksi nota append-only; dan penyesuaian stok OWNER dengan alasan serta audit.
- Seluruh stok yang dibutuhkan transaksi harus tersedia dan divalidasi secara atomik saat checkout. Tanpa pembelian, batch, ledger, dan FIFO minimum ini, transaksi yang mengonsumsi stok tidak boleh dianggap selesai.
- Stock opname, pengeluaran stok non-penjualan yang memerlukan alur persetujuan, analisis stok lanjutan, rekomendasi pembelian ulang, dan laporan stok mendalam tetap MVP Lanjutan.

### 5.2 MVP Lanjutan

#### A. Katalog Parfum Pusat
- Target katalog pusat yang digunakan aplikasi adalah 3.000 data parfum.
- Katalog pusat hanya memuat tepat 11 kolom: ID Parfum (kode PMTX), Brand, Nama Parfum, Gender, Karakter/Keluarga Aroma, Top Notes, Middle Notes, Base Notes, Keseluruhan Notes, Rekomendasi Musim, dan Waktu Pemakaian.
- Kolom Nama Alternatif/Alias, Nama Tampilan, Tahun Rilis, Potensi Refill, Tingkat Keyakinan, Sumber Data, dan Status Verifikasi Data dihapus dari workbook katalog pusat.
- Keseluruhan Notes dibentuk otomatis dari Top Notes, Middle Notes, dan Base Notes; tidak perlu diinput ulang secara manual. Jika salah satu bagian notes kosong, proses impor dan penayangan tetap berjalan.
- Kolom informasi parfum yang opsional, termasuk Gender, karakter/keluarga aroma, dan notes, boleh kosong tanpa menggagalkan impor atau penayangan.
- Data operasional milik toko tidak digabungkan ke dalam katalog pusat. Data tersebut disimpan terpisah per tenant dan dihubungkan menggunakan UUID parfum, bukan kode PMTX, sehingga harga dan pengaturan satu toko tidak tercampur dengan toko lain.
- Data operasional toko mencakup harga jual bibit per ml dan status aktif aroma. Harga jual diatur OWNER dan bukan bagian dari data katalog pusat; stok dan supplier dikelola melalui inventori/pembelian.
- Kasir memiliki akses pencarian dan pemilihan data katalog, tetapi tidak memiliki akses ke pengelolaan harga jual, harga modal, pembelian, atau persediaan. Pada layar POS, harga jual ditampilkan otomatis sebagai informasi hanya-baca untuk perhitungan transaksi; kasir tidak dapat mengubahnya.
- Pencarian katalog berdasarkan Brand, Nama Parfum, Gender, notes, keluarga aroma, dan kata kunci.
- Pencarian berdasarkan kebutuhan aroma menggunakan kolom kata kunci/filter pada form pencarian. Kata kunci seperti `green tea` dicocokkan terhadap Brand, Nama Parfum, Gender, karakter/keluarga aroma, serta seluruh field notes (Top, Middle, Base, dan Keseluruhan Notes), sehingga kasir dapat menemukan kandidat parfum meskipun pelanggan tidak mengetahui nama parfumnya.
- Proses sortir, kurasi, atau verifikasi dataset merupakan proses pengelolaan data katalog, bukan fitur pencocokan parfum di dalam alur transaksi POS.
- Seluruh 3.000 record tertanam di aplikasi; Premium memilih parfum tertentu untuk diaktifkan pada Katalog Aktif Toko tenant.
- Data terpilih disimpan lokal dan dapat digunakan offline sesuai entitlement.
- Katalog pusat adalah sumber terpusat yang tidak dapat diedit pemilik toko. Pemilik dapat membuat/mengubah data lokal miliknya sendiri, termasuk harga bibit per ml.
- Pembaruan katalog pusat tidak boleh menimpa perubahan lokal toko secara diam-diam; identitas sumber pusat dan data/kustomisasi lokal harus tetap dapat dibedakan.
- Tidak ada fitur pengajuan koreksi katalog pusat dalam scope saat ini.

#### B. Manajemen Stok Lanjutan
**Batas tahap:** pembelian OWNER, batch penerimaan, ledger, FIFO/HPP, koreksi nota, dan penyesuaian stok dasar adalah MVP Utama sebagaimana dirinci pada Bagian 5.1.F. Bagian ini menjadi spesifikasi lanjutan untuk stock opname, pengeluaran stok non-penjualan, analisis stok, dan laporan/rekomendasi inventori lanjutan. Rincian pembelian dan FIFO di bawah tetap menjadi aturan bisnis acuan MVP Utama, bukan pemindahan fiturnya ke MVP Lanjutan.
- Stok bahan bibit parfum dikelola terpisah berdasarkan aroma/bahan; stok alkohol dan DPG/fixative dicatat sebagai bahan inventori tersendiri; stok botol, kantong parfum, dan barang pendukung dikelola sebagai stok item masing-masing.
- Pemakaian bibit, alkohol, dan DPG/fixative untuk produksi refill dihitung dari snapshot komposisi resep. Alkohol/DPG yang gratis kepada pelanggan tetap mengurangi stok.
- Setiap catatan pembelian kulakan stok dibuat langsung oleh OWNER melalui satu form/nota pembelian dan boleh memuat beberapa baris item/bahan sekaligus, misalnya beberapa aroma bibit, alkohol, DPG/fixative, botol, kantong, atau perlengkapan. Setiap baris item menyimpan item/bahan, jumlah dan satuan atau volume kemasan, serta harga beli. Tanggal/waktu pembelian dicatat pada nota. Nama pemasok diisi manual oleh OWNER hanya jika ingin dicatat; kolom pemasok bersifat opsional dan boleh dikosongkan tanpa menghalangi penyimpanan pembelian atau penambahan stok. Catatan/nomor nota juga bersifat opsional. Harga beli yang dimasukkan OWNER adalah nilai pembelian aktual per item setelah negosiasi atau potongan pemasok; tidak ada form maupun mekanisme diskon pemasok terpisah. Biaya tambahan pembelian bersifat opsional. Biaya tambahan langsung terkait pembelian (misalnya ongkos kirim atau bongkar muat) dialokasikan secara proporsional terhadap nilai harga beli item yang dicatat; jika nota hanya berisi satu item, seluruh biaya tambahan dialokasikan ke item tersebut. Biaya operasional yang tidak terkait langsung dengan perolehan barang tidak dimasukkan ke harga modal stok. Setiap baris item membentuk batch/lot baru dengan rincian kuantitas, satuan, harga beli yang dicatat OWNER, alokasi biaya tambahan, dan harga modal akhir. Setelah OWNER menyimpan nota, stok resmi setiap item otomatis bertambah sesuai kuantitas barisnya dan batch baru terbentuk. Sistem menghitung harga modal per ml atau per unit dari nilai modal batch dan kuantitasnya. Harga modal batch lama tidak ditimpa oleh pembelian baru. Pemakaian stok dan HPP wajib menggunakan metode FIFO: batch tertua yang masih memiliki saldo digunakan terlebih dahulu. Detail struktur data, presisi perhitungan, dan implementasi alokasi ditetapkan pada desain database tanpa mengubah metode FIFO yang telah disepakati.
- Tidak ada alur pengajuan/persetujuan penerimaan stok terpisah pada MVP. OWNER adalah pencatat pembelian; stok resmi bertambah langsung setelah nota pembelian berhasil disimpan.
- Stok masuk/keluar dan penyesuaian dicatat dengan alasan.
- Stok fisik yang berbeda dari catatan sistem boleh dikoreksi melalui proses penyesuaian stok oleh OWNER. Koreksi wajib memuat alasan, waktu, pelaku, jumlah stok sebelum dan sesudah, serta persetujuan/autentikasi PIN OWNER. Catatan stok asal tidak dihapus atau ditimpa; koreksi disimpan sebagai pergerakan penyesuaian dengan audit trail.
- Setiap penyesuaian stok wajib memilih kategori penyebab: rusak, hilang, kedaluwarsa, kesalahan pencatatan, atau lainnya. Kategori tidak menggantikan keterangan; alasan/penjelasan rinci tetap wajib diisi. Penyesuaian tetap hanya dapat dilakukan OWNER dengan autentikasi PIN, serta menyimpan item/batch terkait jika diketahui, jumlah, stok sebelum dan sesudah, pelaku, waktu, dan audit trail. Kategori digunakan untuk memisahkan analisis kehilangan/kerusakan stok dari koreksi kesalahan pencatatan.
- **Stock opname (MVP Lanjutan):** OWNER atau pegawai yang diberi izin dapat memulai opname dan memasukkan jumlah fisik per item. Sistem menyimpan snapshot saldo sistem saat opname dimulai, jumlah fisik, dan selisih. Hasil hitung tidak langsung mengubah stok resmi. OWNER meninjau dan menyetujui koreksi; sebelum posting, sistem merekonsiliasi seluruh pergerakan ledger yang terjadi setelah snapshot agar transaksi baru tidak tertimpa. Koreksi yang disetujui menghasilkan stock adjustment dan inventory ledger baru dengan alasan serta audit trail.
- **Pengeluaran stok non-penjualan (MVP Lanjutan):** pengeluaran untuk rusak/tumpah, operasional, sampel/tester, hilang, atau lainnya dicatat sebagai transaksi stok non-sale dengan item, kuantitas, kategori, alasan rinci, pelaku, waktu, dan persetujuan OWNER sebelum ledger OUT diposting. Pengeluaran non-sale tidak boleh mengubah angka penjualan atau pembayaran.

- Arah penyesuaian untuk kategori rusak, hilang, dan kedaluwarsa hanya boleh mengurangi stok. Kategori kesalahan pencatatan dapat menambah atau mengurangi stok sesuai hasil pemeriksaan fisik. Kategori lainnya dapat menambah atau mengurangi stok, tetapi wajib disertai alasan rinci dan persetujuan OWNER. Sistem harus memvalidasi arah perubahan terhadap kategori yang dipilih dan menolak kombinasi yang tidak diperbolehkan.
- **Penyesuaian IN wajib memiliki dasar biaya:** OWNER memasukkan total nilai modal Rupiah untuk kuantitas tambahan yang dikoreksi (bukan harga jual). Sistem membuat batch penyesuaian terpisah yang terhubung ke catatan stock adjustment, menghitung rate modal presisi menggunakan `COST_SCALE=1_000_000`, dan memasukkannya ke urutan FIFO berdasarkan waktu penerimaan penyesuaian. Nilai modal batch dan nilai modal tersisa mengikuti aturan integer Rupiah/FIFO yang sama dengan batch pembelian; seluruh kuantitas batch harus habis dialokasikan tepat sebesar nilai modal total. Untuk mencegah stok tanpa HPP, nilai modal total wajib lebih besar dari 0 untuk setiap penyesuaian IN. Penyesuaian OUT tidak menerima nilai modal dari OWNER dan mengeluarkan stok melalui alokasi batch FIFO. Penyesuaian IN/OUT tetap memerlukan autentikasi PIN OWNER, kategori, dan alasan rinci.
- Pembuatan parfum refill mengurangi stok bibit sesuai volume bibit yang digunakan serta alkohol/DPG sesuai komposisi resep. Jika stok salah satu bahan atau item yang dibutuhkan tidak mencukupi, sistem menolak penyelesaian transaksi dan menampilkan nama item serta jumlah kekurangannya; stok tidak boleh menjadi negatif.
- Penjualan bibit parfum murni mengurangi stok aroma sesuai volume yang dijual.
- Penjualan botol, kantong parfum, atau barang pendukung mengurangi stok item terkait, baik dijual tersendiri maupun bersama transaksi refill.
- Pengurangan stok tidak boleh terjadi ganda untuk satu item/transaksi.
- Batch/lot dan tanggal kedaluwarsa jika diketahui.
- Laporan: aroma lambat laku, stok berlebih, mendekati/kedaluwarsa, rekomendasi pembelian ulang, dan nilai modal tertahan.
- Tanggal pembelian saja tidak cukup untuk menyimpulkan tanggal kedaluwarsa.

#### C. Laporan dan Analisis
- Laporan penjualan dan keuangan mencakup seluruh item transaksi, termasuk parfum refill dan barang pendukung.
- Laporan operasional stok mencakup pembelian/penerimaan stok, pemakaian bahan untuk refill, penjualan item stok, dan penyesuaian stok.
- Nilai diskon diperhitungkan sebagai pengurang total penjualan.
- Analisis produk/aroma terlaris.
- Ringkasan performa penjualan dan operasional.
- Seluruh laporan penjualan, keuangan, laba, harga modal, pembelian, dan persediaan hanya dapat diakses OWNER. KASIR tidak memiliki akses ke halaman laporan maupun nilai harga modal/nilai persediaan; KASIR tetap dapat membuka riwayat transaksi untuk mencari transaksi dan mencetak ulang struk sesuai kewenangan operasional. Administrator platform tidak otomatis memperoleh akses ke laporan keuangan tenant.
- Data harga jual dan harga modal digunakan secara terpisah dalam laporan. Harga modal bibit, alkohol, dan DPG dihitung dari harga pembelian serta volume kemasan; biaya bahan yang terpakai dihitung berdasarkan volume aktual dan harga modal per ml. Harga jual komponen yang ditagihkan mengikuti harga jual per ml yang ditetapkan pemilik. Formula laporan keuangan ditetapkan sebagai berikut: **Penjualan Kotor** = jumlah subtotal seluruh item yang berhasil terjual sebelum diskon; **Diskon** = total diskon transaksi yang benar-benar diterapkan; **Penjualan Bersih** = Penjualan Kotor − Diskon − total refund yang telah diselesaikan. **HPP** dihitung dari biaya modal aktual bahan/barang yang terpakai atau terjual berdasarkan batch dan metode alokasi biaya persediaan yang ditetapkan pada desain database. Untuk refill, HPP mencakup bibit, alkohol, dan DPG/fixative sesuai volume aktual resep, termasuk bahan yang diberikan gratis kepada pelanggan. Untuk bibit murni dan barang pendukung, HPP mengikuti biaya modal batch yang benar-benar keluar. Refund tidak otomatis membalik HPP; HPP hanya dikoreksi jika barang benar-benar diterima kembali, dinyatakan layak jual, dan stoknya dipulihkan melalui catatan yang sesuai. **Laba Kotor** = Penjualan Bersih − HPP. Biaya operasional lain di luar HPP dicatat terpisah dan digunakan untuk menghitung **Laba Operasional** = Laba Kotor − biaya operasional lain. Biaya operasional tidak boleh dicampur ke HPP atau mengubah nilai Penjualan Kotor.

**Presisi biaya modal dan HPP:** Harga pembelian, harga jual, nilai transaksi, diskon, pembayaran, dan nilai laporan ditampilkan/disimpan sebagai nilai Rupiah bulat sesuai aturan pembulatan yang berlaku. Namun, biaya modal per ml atau per unit harus mempertahankan presisi internal yang memadai dan tidak dibulatkan menjadi Rupiah bulat pada setiap tahap perhitungan. HPP dihitung berdasarkan kuantitas aktual yang keluar dari setiap batch dengan metode FIFO (batch tertua yang masih memiliki saldo digunakan lebih dahulu). Biaya per ml/per unit tiap batch berasal dari total biaya perolehan batch, termasuk alokasi biaya tambahan langsung, dibagi kuantitas batch. Perhitungan internal mempertahankan presisi agar pembulatan berulang tidak menimbulkan bias. Ketika seluruh kuantitas suatu batch telah habis dialokasikan, sistem wajib memastikan akumulasi HPP yang dibebankan dari batch tersebut tepat sama dengan total biaya perolehan batch; selisih pembulatan yang tersisa diselesaikan pada alokasi terakhir batch. Nilai HPP pada transaksi dan laporan disajikan dalam Rupiah bulat, dengan aturan pembulatan konsisten. Metode dan presisi teknis penyimpanan ditetapkan pada desain database, tanpa mengubah prinsip bisnis ini.

#### D. Manajemen Pelanggan
- Data pelanggan dan riwayat pembelian (T16 mencakup profil dasar dan nomor member; preferensi aroma, segmen, penggabungan profil, dan impor/ekspor CSV/XLSX berada pada T19).
- Fondasi loyalitas berbasis member/pelanggan masing-masing toko.
- Format nomor member menggunakan prefix tetap `CST` yang dibuat otomatis, unik per tenant, immutable, dan tidak pernah digunakan ulang (termasuk setelah profil dinonaktifkan). OWNER tidak dapat mengubah prefix, nomor awal, maupun jumlah digit.
- Nama pelanggan wajib; nomor WhatsApp dan alamat bersifat opsional. Nomor WhatsApp dinormalisasi sebelum pemeriksaan duplikasi; duplikasi nomor WhatsApp dalam tenant yang sama wajib ditolak tanpa override OWNER.
- Persetujuan pemasaran WhatsApp (`whatsapp_marketing_consent`) default `false` dan terpisah dari nomor kontak maupun kontak transaksi.
- Transaksi yang awalnya dicatat sebagai Pelanggan Umum dapat kemudian dihubungkan ke profil pelanggan oleh OWNER melalui tindakan khusus yang tercatat dalam audit log.
- Pengaitan tersebut tidak membuat transaksi baru dan tidak boleh mengubah/menghilangkan detail transaksi, snapshot historis, pembayaran, stok, promosi, maupun histori asal.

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

Jenis promosi yang perlu dapat diakomodasi:
- Diskon nominal atau persentase.
- Promosi untuk aroma/produk tertentu, termasuk produk yang ingin ditingkatkan penjualannya.
- Gratis refill atau parfum.
- Bonus aroma/parfum.
- Hadiah berdasarkan minimum isi ulang atau nilai pembelian, termasuk kantong dan merchandise.
- Bundling.
- Poin dan program loyalitas serta penukaran reward.

Konfigurasi promosi:
- OWNER mengatur periode aktif, produk/aroma sasaran, syarat minimum isi ulang atau nilai/jumlah transaksi, batas penggunaan per pelanggan, kuota hadiah, serta aturan penggabungan.
- Promosi dikelola independen oleh masing-masing toko dan berbasis pelanggan/member toko; tidak ada promosi lintas toko dan administrator platform tidak mengelola promosi toko.
- Secara default, promosi tidak ditumpuk. Jika beberapa promosi memenuhi syarat pada transaksi yang sama, sistem otomatis memilih satu promosi dengan nilai keuntungan pelanggan terbesar. OWNER dapat menetapkan prioritas khusus untuk promosi tertentu.
- Promosi hadiah gratis (produk/aroma/refill/merchandise) tidak digabung dengan diskon lain secara default. Kombinasi hanya boleh terjadi jika OWNER mengaktifkan aturan kombinasi secara eksplisit.
- Diskon tidak boleh membuat nilai transaksi negatif. Potongan dibatasi paling tinggi sebesar nilai transaksi yang memenuhi syarat.
- Sistem menerapkan promosi secara otomatis berdasarkan konfigurasi; KASIR tidak memilih atau mengubah promosi secara manual.
- Setiap transaksi menyimpan snapshot promosi, syarat yang terpenuhi, manfaat yang diberikan, dan nilai diskon/hadiah. Perubahan konfigurasi promosi tidak mengubah transaksi historis.

Aturan program BISI (loyalitas kunjungan refill):
- Program BISI berlaku per tenant dan per profil member pelanggan; transaksi Pelanggan Umum tanpa customer_profile tidak menambah progres.
- Setiap 10 transaksi refill yang memenuhi syarat menghasilkan hak reward 1 kali refill gratis. Satu transaksi settled yang memenuhi syarat dihitung sebagai tepat satu kunjungan, terlepas dari jumlah item, botol, atau kuantitas refill pada transaksi tersebut.
- Transaksi harus lunas/settled dan memuat minimal satu item refill yang memenuhi syarat. Transaksi batal atau belum settled tidak dihitung. Item non-refill saja tidak menambah progres.
- Progres kunjungan dan reward harus terhubung ke customer_profile serta tenant aktif. Pemberian reward untuk siklus yang sama hanya boleh terjadi satu kali.
- Reward yang diperoleh dicatat terpisah dari poin dan tidak dapat diuangkan. OWNER wajib mengatur batas maksimal volume (ml) refill gratis per penukaran melalui Pengaturan Loyalitas; tidak ada angka batas baku dari sistem. Jika batas belum diatur atau tidak valid, penukaran tidak dapat dilakukan. Saat checkout/penukaran, volume refill gratis tidak boleh melebihi batas tenant; volume di atas batas harus dipisah dan diproses sebagai refill berbayar sesuai harga toko. Perubahan batas hanya berlaku untuk penukaran berikutnya dan tidak mengubah snapshot penukaran historis. Penukaran reward dicatat sebagai pergerakan ledger; retry tidak boleh menggandakan penukaran.
- Refund penuh membalik kontribusi kunjungan transaksi asal. Refund parsial tidak otomatis membalik satu kunjungan. Pembatalan sebelum settled tidak pernah menghasilkan kunjungan/reward.
- Jika koreksi refund membuat jumlah kunjungan aktif tidak lagi memenuhi ambang reward, sistem mencatat reversal reward. Jika reward sudah ditukar, catat saldo penyesuaian negatif; jangan menghapus histori perolehan maupun penukaran.
- Riwayat kunjungan, perolehan reward, penukaran, dan reversal bersifat append-only/auditable. Perubahan konfigurasi program tidak mengubah transaksi atau histori lama.

Aturan poin loyalitas:
- OWNER menentukan rasio perolehan poin, misalnya 1 poin untuk setiap Rp10.000 nilai transaksi bersih yang memenuhi syarat. Nilai contoh bukan nilai baku sistem.
- Poin dihitung dari nilai setelah diskon, bukan subtotal sebelum diskon.
- Transaksi batal tidak menghasilkan poin. Refund mengurangi poin secara proporsional terhadap nilai transaksi yang dikembalikan, berdasarkan catatan perolehan poin transaksi asal.
- OWNER menentukan nilai konversi penukaran poin dan jenis reward yang tersedia. Penukaran dapat berupa potongan transaksi atau hadiah yang ditentukan OWNER.
- OWNER menentukan masa berlaku poin; pilihan awal yang direkomendasikan adalah tidak kedaluwarsa sampai OWNER mengubah kebijakannya. Perubahan kebijakan tidak boleh menghapus atau mengubah histori poin yang sudah tercatat secara retroaktif.
- Poin tidak dapat diuangkan atau ditarik sebagai uang tunai.
- Koreksi manual saldo poin hanya dapat dilakukan OWNER, wajib mengisi alasan, dan tercatat dalam audit trail.
- Setiap perolehan, pengurangan, koreksi, dan penukaran poin dicatat sebagai ledger/pergerakan tersendiri; saldo tidak boleh diubah tanpa riwayat.

Aturan integritas:
- Cegah pemberian poin atau hadiah ganda untuk transaksi yang sama melalui identitas transaksi dan idempotensi.
- Pembatalan membalik progres/poin yang terkait; refund mengoreksi poin sesuai nilai refund.
- Jika poin yang sudah digunakan kemudian dikoreksi akibat refund/pembatalan, sistem mencatat penyesuaian/debit saldo dan tidak menghapus histori penukaran.
- Hadiah gratis dicatat sebagai transaksi/manfaat promosi.
- Riwayat penukaran dan penggunaan promosi disimpan.

#### H. Perfume Blend Assistant
- Membantu OWNER menganalisis pencampuran tepat dua bibit parfum berdasarkan notes yang benar-benar tersedia, dengan AI generatif melalui AI Gateway cloud.
- Saran adalah eksperimen, bukan jaminan hasil atau keselamatan.
- Satu pelanggan dapat menyimpan banyak formula.
- Formula dapat dipesan/dibuat ulang.
- Simpan komposisi, volume/persentase, tanggal, versi formula, dan catatan uji.
- Formula yang disimpan harus dapat dibedakan per pelanggan dan memiliki riwayat versi agar formula lama tetap dapat direproduksi.
- Setiap analisis AI T21 wajib menggunakan tepat dua aroma parfum berbeda yang dipilih dari katalog toko (termasuk entri katalog pusat yang aktif/berhak diakses). Data notes yang tersedia menjadi input; field kosong tetap kosong dan tidak boleh diisi atau ditebak sebagai fakta. Formula manual/hasil AI tetap dapat memuat komposisi dua aroma sesuai aturan domain.
- Komposisi setiap formula menggunakan persentase integer 1–100 dengan total tepat 100%. Volume target campuran dalam integer ml bersifat opsional; jika diisi harus lebih dari 0 dan volume setiap aroma dihitung dengan metode sisa terbesar agar total tepat sama dengan volume target.
- Formula tersimpan terikat pada satu profil pelanggan terdaftar. Eksplorasi tanpa profil pelanggan boleh dilakukan sebagai draft sementara, tetapi tidak dapat disimpan sebagai formula pelanggan.
- Perubahan formula membuat versi baru; versi lama dan snapshot nama/brand/notes/komposisi tetap dapat dibuka dan direproduksi meskipun katalog berubah atau item dinonaktifkan.
- Data katalog, draft, formula tersimpan, snapshot, dan kalkulasi T21 tersedia lokal/offline. Analisis generatif baru memerlukan internet dan AI Gateway; kegagalannya tidak mengganggu fungsi lokal. T21 tidak mengubah katalog, harga, stok, HPP, resep refill, keranjang, checkout, atau transaksi POS. Output AI adalah inferensi/eksperimen, bukan fakta terverifikasi, jaminan hasil penciuman, atau klaim keselamatan.

#### I. Essential Oil Assistant
- Modul terpisah dari racikan parfum refill biasa dan dapat diaktif/nonaktifkan OWNER.
- MVP mencakup pencatatan jenis essential oil/bahan, data sumber dan keselamatan yang tersedia, penyimpanan formula campuran, komposisi/persentase, kalkulasi kebutuhan volume bahan, tujuan penggunaan, karakter aroma, serta catatan formula.
- Formula dapat disimpan dan digunakan ulang; perubahan formula menghasilkan versi baru dan tidak mengubah formula historis.
- Sistem memberi peringatan jika data keselamatan bahan atau sumber pendukung belum lengkap.
- AI generatif melalui AI Gateway dapat membantu OWNER menyusun opsi blending essential oil dari bahan yang dipilih dan metadata/referensi yang tersedia. Output adalah ide eksperimen aroma, bukan penilaian keselamatan. Data keselamatan harus berasal dari referensi terpisah yang berwenang seperti SDS pemasok dan standar IFRA yang relevan; AI tidak boleh menyimpulkan keselamatan dari karakter aroma.
- Jika data tidak cukup, sistem tidak boleh memberikan formula dengan klaim aman atau menyatakan suatu campuran aman untuk kulit, terapi, maupun rute penggunaan tertentu.
- Layering (penggunaan berlapis) dan blending (pencampuran bahan) adalah aktivitas berbeda dan harus dijelaskan/diperlakukan secara terpisah.
- Analisis AI cloud memerlukan internet dan Gateway; pencatatan bahan, referensi, formula, snapshot, dan riwayat tetap lokal/offline. AI dilarang memberi dosis/batas aman, klaim aman untuk kulit atau rute paparan, kontraindikasi, diagnosis, rekomendasi kesehatan, atau klaim terapi. Formula hanya disimpan setelah konfirmasi eksplisit OWNER.

## 5.3 Aturan Resep dan Komposisi Refill
- Pemilik toko membuat dan mengelola resep racikan dengan menentukan komposisi bahan secara eksplisit.
- Penjualan yang dicakup sistem meliputi refill/racikan, bibit parfum murni, botol, kantong parfum, dan perlengkapan/aksesori. Masing-masing menggunakan aturan harga dan stok sesuai jenisnya.
- Label seperti 70%, 50%, 30%, 10%, atau 100%/murni adalah nama/menu resep, bukan rumus universal yang otomatis menentukan komposisi.
- Komposisi bibit, alkohol, dan DPG/fixative ditentukan pemilik untuk setiap resep. Resep dapat menggunakan alkohol tanpa DPG, alkohol bersama DPG, atau bibit murni tanpa alkohol dan DPG.
- KASIR memilih preset resep yang disediakan OWNER. OWNER menetapkan persentase setiap bahan dan total persentase wajib tepat 100%; resep dengan total kurang atau lebih dari 100% tidak dapat disimpan. KASIR memasukkan kapasitas botol/wadah serta volume aktual campuran yang ingin diisi (ml), yang harus lebih dari 0 dan tidak melebihi kapasitas. Sistem menghitung volume masing-masing bahan secara otomatis dari persentase resep × volume aktual campuran, kemudian menghitung tagihan dari komponen bibit dan komponen alkohol/DPG yang ditagihkan menurut kebijakan toko. Contoh pengisian 20 ml dengan resep bibit 50% dan alkohol 50% menghasilkan 10 ml bibit dan 10 ml alkohol, meskipun kapasitas botol 30 ml.
- Alkohol dan DPG/fixative masing-masing memiliki form harga modal pembelian (harga beli dan volume kemasan) dan form harga jual per ml yang dapat ditetapkan pemilik toko; keduanya tidak boleh otomatis dianggap bernilai Rp0. Sistem menghitung harga modal per ml untuk biaya internal/nilai persediaan. Kebijakan penagihan ditentukan toko untuk masing-masing bahan: jika ditagihkan, biaya pemakaian aktual ditambahkan ke tagihan refill memakai harga jual per ml; jika gratis, tidak ditambahkan ke tagihan tetapi tetap mengurangi stok dan dicatat sebagai biaya internal.
- Kapasitas botol menjadi validasi maksimum volume aktual campuran. Volume aktual yang melebihi kapasitas menyebabkan Checkout nonaktif sampai diperbaiki. Tidak ada persetujuan OWNER untuk melampaui kapasitas. Tanggung jawab atas pemakaian bahan di luar validasi kapasitas sistem mengikuti kebijakan masing-masing toko dan menjadi tanggung jawab KASIR sesuai ketentuan OWNER.
- Perubahan resep hanya berlaku untuk transaksi berikutnya. Transaksi lama mempertahankan snapshot komposisi yang digunakan saat transaksi.

#### 5.4 Pengembalian Dana (Refund)
- MVP mendukung refund penuh maupun sebagian untuk transaksi yang sudah dibayar.
- Refund wajib terhubung ke transaksi asal; refund tidak boleh dibuat sebagai transaksi lepas.
- Refund memerlukan persetujuan OWNER dan alasan yang wajib dicatat.
- Sistem mencatat nilai refund, metode pengembalian dana, waktu, pelaksana, pemberi persetujuan, dan alasan dalam riwayat serta audit trail.
- Nilai refund dicatat sebagai arus uang keluar dan diperhitungkan dalam laporan agar nilai penjualan bersih tidak keliru.
- **Refund sebagian berbasis item dan kuantitas:** OWNER memilih item transaksi asal yang dikembalikan serta jumlah/kuantitasnya. Sistem menghitung nilai refund berdasarkan snapshot harga dan diskon pada transaksi asal; OWNER tidak memasukkan nominal refund bebas untuk menggantikan pemilihan item/kuantitas. Nominal diskon persentase dihitung dari dasar diskon yang memenuhi syarat, lalu hasil nominal diskon dibulatkan ke Rupiah penuh dengan aturan pecahan 0,5 atau lebih dibulatkan ke atas dan di bawah 0,5 dibulatkan ke bawah. Diskon tingkat transaksi dialokasikan secara proporsional ke setiap item berdasarkan subtotal item sebelum diskon. Sistem menggunakan metode sisa terbesar agar total alokasi diskon seluruh item tepat sama dengan total diskon transaksi. Jika sisa pecahan sama, urutan item saat pertama kali dimasukkan ke keranjang menjadi pemecah seri. Hasil alokasi diskon per item wajib disimpan sebagai snapshot transaksi. Refund menggunakan snapshot alokasi diskon tersebut dan tidak menghitung ulang alokasi berdasarkan aturan atau data terbaru, sehingga nilai refund parsial tetap konsisten dengan transaksi asal. Nilai refund tidak boleh melebihi nilai item/kuantitas yang masih dapat dikembalikan dan sisa pembayaran transaksi asal yang belum pernah direfund. Sistem mencegah kuantitas refund kumulatif melebihi kuantitas item asal dan mencegah total refund kumulatif melebihi pembayaran transaksi asal.
- Stok hanya dikembalikan jika barang benar-benar diterima kembali dan dinyatakan layak dijual; barang yang tidak kembali atau tidak layak jual tidak menambah stok.
- Untuk bahan refill yang telah dicampur/digunakan, pengembalian stok tidak dilakukan secara otomatis. Penyesuaian stok harus mengikuti kondisi fisik bahan dan dicatat dengan alasan serta otorisasi OWNER.
- Transaksi asal dan seluruh detail historisnya tidak dihapus atau ditimpa. Refund disimpan sebagai catatan koreksi yang merujuk transaksi asal.
- Sistem harus mencegah refund ganda atau total refund kumulatif yang melebihi pembayaran transaksi asal.

## 6. Prinsip Offline dan Data
1. POS dasar harus dapat digunakan tanpa internet selama entitlement mengizinkan.
2. Data katalog yang sudah tersimpan lokal dapat digunakan offline sesuai hak akses.
3. Akses katalog pusat dan fitur Premium mengikuti masa berlaku entitlement, termasuk ketika offline.
4. Status dan waktu divalidasi ulang ketika online.
5. Berakhirnya demo/langganan tidak menghapus data.
6. Fondasi sinkronisasi mendukung pengembangan multi-perangkat.
7. Riwayat transaksi harus dapat ditelusuri.

- Setiap pengaitan transaksi Pelanggan Umum ke profil pelanggan dilakukan oleh OWNER dan dicatat dalam audit trail; transaksi asal tidak dibuat ulang atau dihapus.

## 7. Prinsip Keamanan dan Integritas
- Isolasi tenant pada seluruh lapisan.
- Least privilege untuk hak akses.
- Aktivitas sensitif memiliki audit trail.
- Transaksi tidak dihapus untuk menyembunyikan aktivitas.
- Perubahan harga dan pembatalan dapat ditelusuri.
- Kasir memiliki kewenangan membatalkan transaksi tanpa PIN OWNER; setiap pembatalan wajib beralasan, tercatat, dan diberitahukan kepada OWNER ketika koneksi tersedia.
- Hak akses diperiksa pada lapisan domain/data/API, bukan hanya menyembunyikan tombol UI.
- OWNER memiliki hak mengelola katalog lokal, harga jual, harga modal, pembelian, dan persediaan.
- KASIR hanya memiliki hak mencari/memilih katalog dan menjalankan transaksi sesuai kewenangannya. Harga jual pada POS hanya-baca; kasir tidak dapat mengubah harga atau mengakses data harga modal, pembelian, dan pengelolaan persediaan.
- Status demo/langganan/entitlement tidak boleh hanya bergantung pada jam perangkat.
- Data katalog pusat memiliki sumber dan tingkat verifikasi.
- Hak penggunaan/distribusi katalog pusat harus dipastikan sebelum komersialisasi.
- Tidak melakukan scraping massal untuk katalog komersial tanpa hak/lisensi.

## 8. User Flow Utama

### 8.1 Pendaftaran dan Demo
1. Pemilik mengisi nama toko dan nama pemilik (wajib), nomor WhatsApp (wajib), serta alamat toko (opsional).
2. Sistem membuat Tenant ID permanen dan mencatat tanggal registrasi; identitas toko disimpan sebagai data tenant.
3. Sistem mengaktifkan demo gratis 14 hari dengan akses Premium.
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
1. Kasir membuka POS dan menggunakan pencarian katalog lokal toko untuk membantu menjawab pertanyaan pelanggan mengenai ketersediaan parfum.
2. Kasir menggunakan form pencarian yang menyediakan kolom nama parfum dan kolom kata kunci/filter aroma. Jika pelanggan menyebut karakter atau notes yang diinginkan, misalnya `green tea`, kasir memasukkan kata kunci tersebut; sistem mencocokkannya dengan Brand, Nama Parfum, Gender, karakter/keluarga aroma, Top Notes, Middle Notes, Base Notes, dan Keseluruhan Notes. Hasil pencarian menampilkan entri parfum yang tersedia/aktif dalam katalog toko. Informasi ketersediaan stok fisik harus mengikuti data persediaan aktual dan tidak boleh disimpulkan hanya dari keberadaan entri katalog.
3. Kasir memilih salah satu hasil pencarian, misalnya Parfum A. Aplikasi membuka halaman keterangan/detail parfum yang menampilkan informasi parfum dan informasi operasional yang memang boleh dilihat kasir; harga jual ditampilkan hanya-baca dan data harga modal/pembelian tetap tidak boleh diakses kasir.
4. Pada halaman keterangan/detail parfum terdapat tombol **Cek Out**. Dalam konteks halaman ini, tombol tersebut berfungsi untuk memasukkan parfum yang dipilih ke keranjang, bukan menyelesaikan checkout atau pembayaran.
5. Setelah item masuk, kasir dapat membuka keranjang dan menambahkan item lain, termasuk parfum refill/racikan, bibit parfum murni, botol, kantong parfum, atau aksesori. Berbagai jenis item dapat digabungkan dalam satu keranjang/transaksi.
6. Untuk parfum refill, KASIR memilih preset resep yang disediakan OWNER, lalu memasukkan kapasitas botol/wadah dan volume aktual campuran yang ingin diisi (ml). Sistem menghitung volume bibit, alkohol, dan DPG secara otomatis berdasarkan persentase resep OWNER (total wajib 100%) dikalikan volume aktual campuran. Volume aktual harus lebih dari 0 dan tidak boleh melebihi kapasitas botol. Jika melebihi kapasitas, tombol Checkout nonaktif dan transaksi tidak dapat dilanjutkan sampai input diperbaiki. Contoh: botol berkapasitas 30 ml yang hanya ingin diisi 20 ml dihitung berdasarkan 20 ml, bukan 30 ml. Tidak ada persetujuan OWNER untuk melampaui kapasitas.
7. Untuk bibit parfum murni, sistem menggunakan harga per ml aroma dan volume yang dijual; stok aroma berkurang sesuai volume tersebut.
8. Untuk barang pendukung seperti botol atau kantong parfum, sistem menggunakan harga jual per unit dan kuantitas item; item dapat dijual tanpa parfum refill.
9. Sebelum checkout final, kasir dapat meninjau, mengubah, atau menghapus item keranjang serta memperbaiki input aroma/resep dan volume. Setelah checkout berhasil, detail transaksi tidak dapat diedit atau dihapus langsung; koreksi wajib mengikuti pembatalan untuk transaksi yang belum settled atau prosedur Refund oleh OWNER untuk transaksi yang sudah dibayar/settled.
10. Sistem memeriksa policy diskon aktif dan menampilkan kepada KASIR hanya policy yang memenuhi periode, ketentuan, serta item sasaran pada keranjang. KASIR memilih paling banyak satu policy yang tersedia; sistem menghitung diskon dari item yang memenuhi sasaran. KASIR tidak membuat/mengubah policy atau memasukkan nominal/persentase diskon manual. Jika tidak ada policy yang dipilih, transaksi berjalan tanpa diskon dasar.
11. Kasir memilih metode pembayaran.
12. Sistem memvalidasi jumlah pembayaran.
13. Setelah pembayaran lunas dan checkout berhasil, transaksi disimpan dengan nomor transaksi otomatis yang unik dalam lingkup toko dan bersifat tetap; struk dibuat dari snapshot transaksi.
14. Struk dapat dibagikan, dicetak, atau disimpan sebagai PDF. Dari riwayat transaksi, struk dapat dibuka dan dicetak/diekspor ulang sebagai **SALINAN** tanpa membuat transaksi baru atau mengubah transaksi, pembayaran, maupun stok.

### 8.4 Buka dan Tutup Kas Harian
1. KASIR membuka sesi kas dengan memasukkan modal kas awal; identitas KASIR pembuka menjadi penanggung jawab sesi.
2. Selama sesi berjalan, sistem mengakumulasi penerimaan tunai, kas masuk non-penjualan, pengeluaran/refund tunai, dan kas keluar operasional/pengambilan pemilik; transaksi non-tunai tidak menambah saldo kas fisik. Setiap pergerakan kas dicatat dengan jenis, kategori, nominal, waktu, pelaku, dan alasan/keterangan.
3. KASIR yang membuka sesi melakukan tutup kas dengan memasukkan jumlah uang tunai fisik hasil penghitungan.
4. Sistem menghitung saldo kas yang seharusnya dan membandingkannya dengan jumlah fisik.
5. Jika ada selisih lebih atau kurang, alasan wajib dicatat.
6. Jika KASIR berganti, sesi KASIR sebelumnya harus ditutup sebelum KASIR berikutnya membuka sesi baru.
7. OWNER dapat melihat seluruh sesi. Koreksi OWNER dilakukan melalui penyesuaian tercatat yang menyimpan alasan, pelaku, waktu, nilai sebelum/sesudah, dan audit trail; riwayat sesi tidak boleh diubah atau dihapus langsung.
8. Sistem menyimpan ringkasan sesi kas, nilai pembukaan, nilai penutupan, selisih, identitas KASIR penanggung jawab, pelaku koreksi bila ada, waktu, dan alasan untuk audit serta laporan.

### 8.5 Pembatalan
1. Kasir atau OWNER memilih transaksi yang belum berhasil checkout/settled dan menjalankan pembatalan sesuai hak aksesnya.
2. Kasir dapat menyelesaikan pembatalan tanpa persetujuan langsung maupun PIN OWNER; OWNER menggunakan autentikasi akunnya sendiri.
3. Transaksi yang sudah berhasil dibayar/settled tidak dapat dibatalkan melalui fungsi ini; pengembalian uang untuk transaksi tersebut mengikuti prosedur Refund oleh OWNER.
4. Alasan pembatalan wajib dicatat sebelum pembatalan diselesaikan.
5. Sistem mencatat identitas pelaku, waktu, transaksi asal, alasan, serta dampak pembayaran dan stok dalam audit trail.
6. Sistem memberi pemberitahuan kepada OWNER. Jika toko/perangkat sedang offline, pemberitahuan dikirim setelah koneksi/sinkronisasi tersedia.
7. Karena transaksi yang boleh dibatalkan belum berhasil checkout/settled, pembatalan normal tidak membuat pengembalian stok atau pembalikan pembayaran final. Jika status checkout masih `PROCESSING / NEEDS_VERIFICATION`, pembatalan ditahan sampai status dipastikan. Jika pemeriksaan membuktikan checkout gagal dan seluruh perubahan telah di-rollback, pembatalan menutup transaksi tanpa pergerakan stok. Jika ternyata checkout berhasil/settled, jalurnya bukan pembatalan, melainkan Refund oleh OWNER. Setiap koreksi stok yang memang telah tercatat harus idempoten dan tidak boleh diterapkan dua kali.
8. Laporan diperbarui tanpa menghapus transaksi asal.

### 8.6 Pengembalian Dana (Refund)
1. OWNER membuka transaksi asal yang telah dibayar dan memilih proses refund.
2. Untuk refund penuh, OWNER memilih pengembalian seluruh transaksi. Untuk refund sebagian, OWNER memilih item dan kuantitas yang dikembalikan; sistem menghitung nominal refund berdasarkan snapshot harga dan diskon transaksi asal. OWNER memilih metode pengembalian dana dan mengisi alasan wajib. Nominal refund tidak dimasukkan sebagai angka bebas.
3. Sistem memvalidasi bahwa nilai refund tidak melebihi sisa pembayaran transaksi asal yang belum dikembalikan.
4. Sistem mencatat refund yang terhubung ke transaksi asal beserta pelaksana, waktu, persetujuan, dan audit trail.
5. Nilai refund dicatat sebagai arus uang keluar dan diperhitungkan dalam laporan.
6. Jika barang dikembalikan secara fisik, OWNER menentukan apakah barang layak dijual kembali; hanya barang yang diterima dan layak jual yang boleh menambah stok.
7. Transaksi asal tetap utuh dan tidak dihapus.

### 8.7 Penggunaan Katalog Pusat
1. Toko memiliki entitlement Premium aktif (termasuk demo yang masih berlaku).
2. OWNER mencari parfum pusat berdasarkan nama, notes, keluarga aroma, atau kata kunci.
3. Hasil pencarian katalog pusat ditampilkan sebagai data read-only; OWNER tidak dapat mengedit atau menghapus data sumber tersebut.
4. OWNER memilih entri yang diperlukan untuk dimasukkan ke Katalog Aktif Toko. Entri terpilih ditautkan ke identitas sumber pusat, sedangkan data operasional toko disimpan terpisah.
5. OWNER mengisi/mengelola data operasional toko untuk entri tersebut, seperti harga jual per ml dan status aktif. Perubahan ini hanya berlaku pada tenant tersebut dan tidak mengubah sumber katalog pusat.
6. Jika OWNER ingin menambahkan parfum yang tidak berasal dari katalog pusat, OWNER membuka form khusus Tambah Katalog Lokal dan mengisi data baru. Entri lokal yang dibuat sendiri oleh toko dapat diedit oleh OWNER.
7. KASIR dapat mencari dan memilih entri katalog aktif serta melihat harga jual yang diperlukan untuk transaksi, tetapi tidak dapat mengubah data katalog atau harga.
8. Data terpilih disimpan secara lokal dan dapat digunakan offline selama entitlement dan kebijakan offline mengizinkan.
9. Perubahan lokal toko tetap terpisah dari sumber katalog pusat dan tidak dikirim sebagai perubahan ke katalog pusat.

### 8.8 Pembelian dan Penerimaan Stok
1. OWNER membuka satu form/nota pembelian stok.
2. OWNER menambahkan satu atau beberapa baris item/bahan; setiap baris memuat item, kuantitas, satuan/volume kemasan, dan harga beli.
3. OWNER mengisi tanggal/waktu pembelian. Nama pemasok dan catatan/nomor nota boleh diisi manual jika diperlukan, atau dibiarkan kosong.
4. OWNER memasukkan harga beli aktual setiap item secara manual; harga yang dicatat sudah mencerminkan hasil negosiasi atau potongan pemasok. Tidak ada input diskon pemasok terpisah. Jika ada biaya tambahan langsung terkait pembelian, OWNER dapat mengisinya; jika tidak ada, bagian tersebut dibiarkan kosong.
5. Sistem mengalokasikan biaya tambahan langsung secara proporsional terhadap nilai harga beli yang dicatat pada setiap baris item. Jika hanya ada satu baris item, seluruh biaya tambahan dialokasikan ke baris tersebut.
6. Saat nota disimpan, sistem membuat catatan pembelian dan batch/lot baru untuk setiap baris, menghitung harga modal per ml/per unit, lalu otomatis menambah stok resmi setiap item sesuai kuantitasnya.
7. Riwayat pembelian menyimpan rincian nota dan seluruh baris item, kuantitas, harga, harga beli dan alokasi biaya tambahan, tanggal/waktu, pemasok, dan catatan. Pembelian baru tidak mengubah harga modal batch lama.
8. Nota pembelian yang sudah disimpan tidak boleh diedit atau dihapus langsung. Jika terdapat kesalahan, OWNER menggunakan form koreksi khusus dan wajib mengisi alasan koreksi.
9. Koreksi menyimpan referensi nota asal, nilai sebelum dan sesudah, identitas OWNER, waktu, alasan, serta dampaknya terhadap batch dan saldo stok. Riwayat nota dan koreksi harus dapat ditelusuri; catatan asal tidak dihapus atau ditimpa.
10. Jika sebagian atau seluruh stok dari nota asal sudah terpakai, sistem tidak boleh mengubah atau menulis ulang riwayat pemakaian/penjualan yang telah terjadi. Sistem menghitung dan mencatat dampak koreksi terhadap sisa stok dan batch terkait secara terpisah sehingga saldo, nilai persediaan, dan HPP tetap dapat direkonsiliasi. Koreksi kuantitas tidak boleh membuat kuantitas penerimaan terkoreksi lebih kecil daripada kuantitas yang telah terpakai; kondisi tersebut ditolak dan harus diselesaikan melalui proses rekonsiliasi stok terpisah, tanpa menulis ulang transaksi historis.

### 8.9 Menghubungkan Transaksi ke Pelanggan
1. Transaksi dapat dibuat tanpa memilih profil pelanggan (Pelanggan Umum); nama pelanggan dan nomor telepon/WhatsApp bersifat opsional dan bukan syarat transaksi.
2. Jika nomor telepon/WhatsApp diisi, sistem menormalisasi dan memvalidasi formatnya serta dapat menggunakannya untuk berbagi struk. Pemberian nomor kontak tidak mengaktifkan consent pemasaran WhatsApp.
3. Transaksi baru untuk pelanggan terdaftar menyimpan snapshot `customer_id`, nomor member (`CST...`), dan nama pelanggan sehingga perubahan profil berikutnya tidak mengubah histori/struk lama.
4. OWNER dapat memilih transaksi historis Pelanggan Umum dan menghubungkannya ke profil pelanggan yang benar hanya dengan memperbarui relasi `customer_id`, tanpa mengubah detail transaksi maupun snapshot historis yang sudah tersimpan.
5. Sistem mencatat pelaku dan waktu pengaitan dalam audit log.
6. Transaksi yang sama tetap dipertahankan; tidak dibuat ulang dan seluruh detail historisnya tidak berubah.

### 8.10 Demo/Langganan Berakhir
1. Sistem mendeteksi berakhirnya demo/langganan berdasarkan status dan waktu tervalidasi.
2. Sistem menghitung entitlement efektif.
3. Fitur Premium yang tidak lagi berhak diakses dikunci.
4. Jika tidak ada langganan berbayar aktif, transaksi baru dikunci dan grace period 30 hari dimulai sesuai aturan langganan.
5. Selama grace period, riwayat/laporan dapat dilihat dan diekspor.
6. Setelah 30 hari, Recovery Mode berlaku; perpanjangan dan ekspor backup tetap tersedia.
7. Data tidak dihapus otomatis.

### 8.11 Pengelolaan Karyawan/Kasir
1. Menu **Pengguna & Hak Akses** hanya dapat dikelola OWNER dan tersedia dari menu Lainnya.
2. OWNER dapat melihat daftar akun CASHIER beserta nama tampilan dan status aktif/nonaktif.
3. OWNER dapat membuat akun CASHIER baru dengan nama tampilan dan PIN individual minimal 6 digit. Sistem menyimpan PIN hanya dalam bentuk hash/KDF + salt.
4. OWNER dapat mengubah nama tampilan akun CASHIER, mengaktifkan kembali akun yang sebelumnya dinonaktifkan, dan menonaktifkan akun.
5. OWNER dapat mereset PIN CASHIER melalui autentikasi OWNER; PIN lama tidak ditampilkan atau dapat dibaca kembali.
6. OWNER dapat mengatur permission override per akun CASHIER hanya untuk permission yang memang boleh diberikan kepada CASHIER. Permission OWNER-only tidak dapat diberikan melalui override. Default tetap deny.
7. Akun CASHIER yang dinonaktifkan tidak dapat login atau menjalankan operasi baru. Histori transaksi, sesi kas, dan audit yang terkait tetap dipertahankan.
8. Akun yang pernah memiliki histori tidak dapat dihapus permanen. Penghapusan akun bukan bagian MVP.
9. Akun OWNER dibuat pada onboarding; modul ini tidak menyediakan pembuatan akun OWNER tambahan, perubahan role CASHIER menjadi OWNER, atau penonaktifan OWNER.
10. Pembuatan akun, perubahan nama, aktivasi/nonaktif, reset PIN, dan perubahan permission dicatat pada audit log dengan aktor, waktu, dan ringkasan perubahan tanpa menyimpan PIN atau secret.
11. Jika tidak ada akun CASHIER, OWNER tetap dapat menjalankan operasional toko sendiri.

## 9. Backlog V2 dan Kandidat yang Belum Menjadi Komitmen

Seluruh item di bagian ini berada di luar MVP dan tidak boleh menjadi prasyarat rilis MVP offline satu perangkat. Urutan implementasi dan kelayakan teknis dirinci pada `docs/07-TASK-ROADMAP.md`, bagian Roadmap Tambahan V2. Setiap item tetap memerlukan persetujuan scope dan desain sebelum implementasi.

- Pengayaan kamus aroma: normalisasi notes, sinonim, keluarga aroma, dan pemetaan istilah.
- AI-assisted matching untuk mencocokkan data katalog parfum pusat dengan katalog produsen/refill dari sumber eksternal; hasil hanya kandidat untuk ditinjau manusia, bukan perubahan otomatis pada katalog pusat.
- Aroma Finder berdasarkan preferensi pelanggan.
- Rekomendasi aroma serupa/alternatif.
- Pengayaan lanjutan Local Fragrance Knowledge Engine di luar dataset fragrance independen MVP.
- Dukungan provider AI tambahan selain Gemini, setelah evaluasi biaya, privasi, dan kualitas.
- Aroma Passport/QR pelanggan.
- Segmentasi otomatis dan analisis perilaku pelanggan, melengkapi segmentasi manual T19.
- Piutang pelanggan: transaksi bayar nanti, pencatatan saldo tagihan terbuka, pembayaran cicilan, dan pelacakan sisa tagihan. Fitur ini tidak termasuk MVP; MVP mewajibkan pelunasan penuh saat checkout.
- Fitur AI generatif di luar dua use case T21/T22 yang telah disepakati.
- Multi-device dan sinkronisasi antarperangkat untuk satu toko; opsional dan ditempatkan paling akhir. Tidak boleh mengubah atau menghambat operasi offline-first satu perangkat.
- Kandidat lain hanya setelah disepakati dan dicatat di dokumen ini.
## 10. Risiko dan Validasi

| Risiko | Penanganan |
|---|---|
| Manipulasi jam perangkat | Validasi waktu/status server dan kebijakan offline |
| Kebocoran data tenant | Isolasi tenant menyeluruh |
| Konflik multi-perangkat | Fondasi sinkronisasi dan aturan konflik |
| Katalog pusat besar | Pencarian dan unduh selektif |
| Kualitas data katalog | Kurasi katalog pusat sebelum dipublikasikan |
| Hak distribusi katalog | Validasi lisensi sebelum komersialisasi |
| Klaim keselamatan formula | Bukti dan data keselamatan relevan |
| Penyalahgunaan pembatalan | Kewenangan kasir dibatasi pada transaksi yang belum settled; alasan wajib, identitas pelaku, audit trail, dan notifikasi OWNER |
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
PRD ini menjadi baseline kebutuhan produk Fase 1 dan telah diaudit terhadap keputusan pengguna yang tersedia. Cakupan MVP Utama, MVP Lanjutan, aturan transaksi, harga, stok, pembelian OWNER-only, hak akses kasir, pembatalan, refund, katalog, serta alur utama dicatat sebagai kebutuhan produk.

Detail teknis yang memang menjadi ranah fase berikutnya tetap ditunda: struktur penyimpanan dan presisi FIFO/HPP pada desain database; konflik multi-perangkat pada arsitektur sinkronisasi; serta kontrol teknis anti-penyalahgunaan demo pada desain pendaftaran/entitlement. Aturan bisnis promosi, poin, pembalikan reward, dan batas operasional Essential Oil Assistant yang telah disetujui menjadi baseline PRD dan tidak boleh ditafsirkan ulang saat implementasi.

Demo gratis 14 hari dengan akses Premium dan penguncian fitur Premium setelah demo berakhir telah disepakati. Pemetaan paket pada Bagian 4.2 adalah baseline yang disetujui untuk perencanaan; penyesuaian akhir dapat dilakukan sebelum komersialisasi.

## Keputusan Tambahan — Dashboard dan Identitas Katalog (2026-12-21)

### Dashboard OWNER/KASIR
- OWNER dan KASIR menggunakan satu dashboard/struktur Beranda yang sama. Komponen, angka, detail, dan tindakan mengikuti hak akses role; bukan dua desain terpisah.
- Dashboard menjadi pusat ringkasan operasional: penjualan hari ini dan bulan berjalan, jumlah transaksi, performa aroma (terlaris dan paling sedikit terjual berdasarkan periode), volume bibit terjual per aroma, transaksi terakhir, serta `Akses Cepat` (termasuk pintasan **Katalog Parfum** dan **Kelola Harga**) menuju Transaksi, Laporan, Katalog, Pembelian, Stok & Batch, Resep, dan Sesi Kas. Bagian ringkasan **Operasional Katalog & Harga** (ringkasan jumlah katalog, harga belum diatur, resep aktif, dan stok pada Beranda) tidak ditampilkan di Beranda.
- Layanan berbayar **Layanan Cuci Botol Metanol** (`service_pricing`) dihapus dari UI, konfigurasi menu `Transaksi & Layanan`, dan perhitungan tagihan transaksi baru; tabel lama tetap dipertahankan aman di skema database lokal untuk kompatibilitas histori. Fitur **Cuci Botol Gratis** (T07) dan persediaan bahan metanol tetap aktif dan berfungsi normal.
- Informasi keuangan sensitif (HPP, modal, laba, nilai persediaan, pengeluaran dan laporan keuangan) hanya terlihat OWNER. KASIR hanya melihat ringkasan operasional yang diizinkan.
- Semua angka dan peringkat berasal dari transaksi/ledger aktual. Tidak boleh ada angka dummy. Periode tanpa transaksi menampilkan empty state.
- Shortcut hanya membuka modul tersedia dan diizinkan; modul belum tersedia tidak boleh membuka placeholder atau alur palsu.

### Harga parfum katalog pusat tertanam
- Aktivasi katalog pusat hanya membuat pilihan tenant; aktivasi tidak menetapkan harga jual.
- Parfum pusat terpilih tanpa harga jual per ml otomatis masuk halaman/daftar **Harga Belum Diatur**.
- OWNER dapat menetapkan harga satu per satu atau massal untuk item yang dipilih; harga massal dapat dikoreksi per item.
- Parfum tanpa harga jual per ml valid tidak boleh dipilih untuk transaksi, tidak boleh dianggap bernilai nol, dan tidak boleh lolos checkout.
- Harga jual, harga modal, stok, pemasok, status aktif, dan penyesuaian/nama lokal berada di data operasional tenant; pembaruan pusat tidak boleh menimpanya.

### Identitas parfum dan kode PMTX
- Setiap item parfum memiliki UUID permanen sebagai primary key/identitas relasional database.
- Kode bisnis internal menggunakan format PMTX diikuti enam digit nomor urut, contoh PMTX000001. Kode dibuat otomatis dan tidak ditampilkan pada UI.
- Alokasi kode PMTX lokal menggunakan allocator aman terhadap konflik; PMTX bukan identitas utama dan jumlah item pilihan tenant tidak memengaruhi identitas.
- Kode PMTX bukan primary key atau foreign key. Semua relasi harga, stok, resep, transaksi, dan histori menggunakan UUID.
- Jika pembaruan pusat menimbulkan benturan kode dengan item lokal, sistem boleh mengalokasikan ulang kode PMTX item lokal yang bertabrakan. UUID dan seluruh relasi/data operasional wajib tetap sama.
- Item pusat dikenali menggunakan identitas sumber yang stabil dan versi sumber; pembaruan harus idempoten dan tidak membuat duplikasi.
- Item pusat yang tidak lagi tersedia pada sumber terbaru tidak otomatis dihapus dari toko, terutama jika pernah digunakan dalam transaksi. Histori tetap dapat dibaca.

**Status keputusan katalog:** standar workbook katalog pusat telah ditetapkan secara final pada Addendum — Standar Final Katalog Pusat dan Identitas Parfum di bawah ini: tepat 11 kolom dengan urutan yang ditentukan. Pemetaan database, UUID/PMTX, pemisahan data operasional toko, dan aturan pembaruan pusat mengikuti addendum tersebut. Catatan atau uraian terdahulu yang bertentangan harus dianggap digantikan oleh addendum ini.

## Addendum — Standar Final Katalog Pusat dan Identitas Parfum

Addendum ini menjadi ketentuan terbaru dan menggantikan ketentuan terdahulu yang bertentangan mengenai jumlah kolom katalog, alias/nama tampilan, dan identitas parfum.

### Standar workbook katalog pusat
Workbook katalog pusat tepat memiliki 11 kolom berikut, dengan urutan tetap:
1. `ID Parfum` — berisi kode `PMTX` + enam digit, contoh `PMTX000001`.
2. `Brand`.
3. `Nama Parfum`.
4. `Gender`.
5. `Karakter / Keluarga Aroma`.
6. `Top Notes`.
7. `Middle Notes`.
8. `Base Notes`.
9. `Keseluruhan Notes`.
10. `Rekomendasi Musim`.
11. `Waktu Pemakaian`.

Kolom `ID Parfum` yang sebelumnya berisi nomor urut file asal diganti nilainya menjadi kode PMTX. PMTX bukan kolom tambahan. Hapus dari workbook pusat: `Nama Alternatif / Alias`, `Nama Tampilan`, `Tahun Rilis`, `Potensi Refill`, `Tingkat Keyakinan`, `Sumber Data`, dan `Status Verifikasi Data`. Tidak membuat alias otomatis.

### Identitas database dan sinkronisasi
- Setiap parfum memiliki UUID permanen sebagai primary key database lokal. UUID tidak menjadi kolom workbook dan tidak ditampilkan kepada pengguna.
- PMTX adalah kode parfum sekunder yang berasal dari kolom `ID Parfum`; bukan primary key/foreign key database.
- Sistem menyimpan metadata identitas sumber internal yang stabil untuk mencocokkan rekaman saat impor/pembaruan katalog. Metadata ini bukan kolom workbook dan tidak ditampilkan.
- PMTX pusat dikelola oleh katalog pusat. Kode PMTX untuk entri lokal harus mengikuti allocator yang aman terhadap konflik; jika kode sekunder lokal perlu dialokasikan ulang, UUID dan seluruh relasi/riwayat tetap tidak berubah.

### Pemisahan data toko
- Data katalog pusat bersifat read-only. OWNER Premium hanya mengaktifkan/nonaktifkan pilihan item per tenant.
- Harga jual bibit per ml, status aktif lokal, stok, resep, dan hubungan pemasok/pembelian disimpan di data operasional toko, bukan di workbook pusat.
- Pemasok dicatat pada transaksi pembelian/batch karena satu parfum dapat dibeli dari pemasok berbeda pada waktu berbeda; jangan memaksakan satu supplier permanen sebagai atribut katalog.
- Tidak ada kolom alias atau nama tampilan lokal sebagai kebutuhan MVP. Pencarian menggunakan Brand, Nama Parfum, dan metadata aroma yang tersedia.
- Item pusat terpilih tanpa harga per ml valid masuk daftar turunan `Harga Belum Diatur`; bukan tabel/duplikasi parfum baru. NULL/kosong bukan Rp0 dan item tidak boleh dipakai transaksi sampai harga valid ditetapkan.
- Update katalog pusat tidak boleh menimpa harga, stok, status aktif, resep, data pembelian/pemasok, atau riwayat transaksi lokal.

## Addendum — Keputusan Final Model Katalog Tertanam (T15)

Addendum ini menggantikan seluruh ketentuan terdahulu yang menyebut download/unduh selektif, cache hasil download, atau distribusi baris katalog per tenant.

- Seluruh 3.000 record katalog pusat tertanam di paket aplikasi sebagai asset offline read-only. Gunakan format runtime efisien (mis. SQLite/JSON terkompresi); aplikasi tidak membaca XLSX saat runtime.
- Katalog pusat tetap tersedia secara fisik di aplikasi saat Premium tidak aktif, tetapi halaman pengelolaan dan penggunaan katalog pusat dikunci oleh entitlement Premium. Ini adalah kontrol fitur, bukan kerahasiaan data: isi asset secara teknis dapat diekstrak dari APK.
- OWNER Premium memilih parfum dari katalog tertanam untuk diaktifkan pada tenant miliknya. Pilihan disimpan sebagai relasi UUID per tenant; tidak ada penyalinan seluruh record katalog ke tabel operasional tenant.
- Pilihan setiap tenant independen. Item yang tidak dipilih tidak muncul pada katalog operasional atau pencarian POS.
- Saat Premium kedaluwarsa/nonaktif, seluruh item pusat disembunyikan dari pencarian POS dan penggunaan kasir. Pilihan OWNER tidak dihapus. Saat Premium aktif kembali, item terpilih otomatis tersedia kembali.
- Katalog lokal yang dibuat OWNER tetap terpisah dan tidak ikut disembunyikan oleh entitlement katalog pusat.
- Data pusat read-only. Harga jual/ml, harga modal, stok, supplier/pembelian, resep, dan status operasional adalah data tenant dan tidak boleh ditulis ke asset pusat.
- Item pusat yang telah diaktifkan tetapi belum memiliki harga jual/ml valid masuk daftar turunan Harga Belum Diatur. Hanya OWNER dapat mengisi harga satuan atau massal. Item tanpa harga valid tidak dapat masuk transaksi/checkout.
- UUID permanen setiap record pusat ditetapkan sekali dan disimpan dalam manifest mapping eksplisit PMTX → UUID. PMTX tetap bukan PK/FK. Jika PMTX berubah pada versi sumber berikutnya, perubahan wajib memiliki mapping migrasi eksplisit ke UUID lama; jangan memakai fuzzy matching atau nama/brand/gender sebagai identitas.
- Pembaruan katalog pada MVP dilakukan melalui pembaruan versi aplikasi/asset. Migrasi wajib mempertahankan UUID dan seluruh relasi tenant, harga, resep, stok, serta histori. Tidak boleh melakukan fuzzy matching atau mengganti UUID karena perubahan deskripsi.
- Distribusi paket katalog bertanda tangan melalui CDN/static hosting merupakan opsi V2, bukan scope T15.

Alur OWNER: buka Katalog Pusat (Premium) → cari/tinjau record tertanam → aktifkan/nonaktifkan pilihan tenant → isi harga/ml yang belum diatur. Alur POS: entitlement Premium aktif + pilihan tenant aktif + harga valid → item dapat dicari/dipakai transaksi.


## Addendum — Simulasi Langganan Selama Pengembangan

- Selama pengembangan dan pengujian T15, status langganan/entitlement Premium boleh disimulasikan melalui jalur DEBUG yang terisolasi.
- Simulasi hanya untuk pengujian developer; tidak mengubah model bisnis, durasi demo, masa aktif, grace period, atau aturan entitlement produksi.
- Build DEBUG harus menampilkan label yang jelas bahwa status Premium dan akses katalog merupakan SIMULASI DEBUG.
- Build RELEASE tidak boleh menerima status Premium, signature, kunci katalog, atau bypass yang berasal dari simulator DEBUG. Jika otorisasi resmi belum tersedia, akses katalog pusat harus fail-closed.
- Simulasi menggunakan kontrak dan pemeriksaan domain yang sama dengan alur lisensi normal; yang diganti hanya sumber penerbit bukti uji, bukan aturan verifikasi atau entitlement.

## Addendum — Hak Katalog Pusat Selama Demo

Ketentuan ini memperjelas Bagian 4.2–4.6 dan menjadi acuan implementasi T15:
- Demo gratis 14 hari memberikan entitlement Premium penuh selama periode demo aktif, termasuk akses katalog pusat tertanam.
- Akses katalog selama Demo dan Premium berbayar menggunakan satu entitlement capability yang sama; tidak boleh ada pemeriksaan yang mensyaratkan status pembayaran Premium berbayar saja.
- Selama Demo aktif, OWNER dapat mencari dan memilih katalog pusat, dan KASIR dapat menggunakan item terpilih sesuai validasi harga/status operasional. Akses katalog tersedia offline selama entitlement lokal Demo masih valid.
- Saat Demo berakhir, entitlement Premium dari Demo berakhir. Akses katalog mengikuti aturan expiry/grace/recovery yang berlaku; jangan memperpanjang akses katalog hanya karena data pilihan masih tersimpan.
- Demo tidak membuat jalur lisensi, kunci enkripsi, atau simulator terpisah. Enkripsi asset dan verifikasi entitlement tetap sama dengan Premium.


## Addendum — Ruang Lingkup CRM Lanjutan (T19)

- OWNER dapat mencatat preferensi aroma pelanggan: aroma/produk tertentu, keluarga atau karakter aroma, intensitas, konteks pemakaian, serta preferensi disukai/dihindari. Satu pelanggan boleh memiliki banyak preferensi; preferensi bukan transaksi dan tidak mengubah katalog.
- OWNER dapat membuat, mengubah, dan mengarsipkan segmen pelanggan dengan nama/uraian bebas serta menambahkan atau mengeluarkan pelanggan secara manual. Satu pelanggan dapat menjadi anggota beberapa segmen. Segmentasi otomatis/perilaku tetap Backlog V2.
- Impor CSV/XLSX berjalan offline melalui pemetaan kolom, preview, validasi per baris, deteksi duplikasi, hasil sukses/gagal, dan retry hanya untuk baris gagal. Nomor member CST selalu dibuat oleh aplikasi; nomor dari file tidak diimpor sebagai nomor resmi. Baris duplikat/invalid tidak boleh menimpa profil yang sudah ada secara diam-diam.
- Ekspor data pelanggan hanya OWNER, dengan konfirmasi eksplisit dan pencatatan audit. Ekspor tidak boleh mengubah data atau consent.
- Merge hanya OWNER, memerlukan pemilihan profil utama dan profil sumber serta alasan wajib. Semua relasi historis dipindahkan secara atomik; snapshot transaksi tidak ditulis ulang. Profil sumber menjadi nonaktif/merged dan nomor CST-nya tidak pernah digunakan ulang.
- Consent pemasaran tetap false jika kosong/tidak valid pada impor. Nomor WhatsApp bukan bukti consent. Tidak ada kampanye otomatis pada T19.


## Addendum T22 — Essential Oil Assistant (Fondasi Terstruktur)

T22 adalah modul pencatatan dan kalkulasi lokal/offline, bukan mesin pemberi rekomendasi keselamatan atau terapi.

- OWNER dapat mengaktifkan/menonaktifkan modul; status per tenant disimpan pada key `essential_oil_module_enabled:<tenant_id>` di `app_metadata`. Pengelolaan master bahan, referensi keselamatan, dan formula bersifat OWNER-only; KASIR tidak memperoleh akses melalui UI maupun pemanggilan domain langsung.
- Data bahan mencatat nama umum, nama botani/INCI bila tersedia, bagian tanaman, metode ekstraksi, pemasok/merek, dan catatan. Field yang tidak diketahui tetap kosong; aplikasi tidak mengarang identitas atau karakteristik bahan.
- Referensi pendukung dicatat manual dengan jenis sumber, penerbit/pemasok, judul, nomor versi/tanggal terbit, tanggal ditinjau, bagian/halaman relevan, dan URL opsional. Referensi dapat berupa SDS pemasok, dokumen teknis pemasok, atau standar resmi yang relevan. T22 tidak membundel tabel batas keselamatan atau menyalin standar berlisensi.
- Status referensi hanya menyatakan kelengkapan proses dokumentasi: `INCOMPLETE`, `UNREVIEWED`, `REVIEWED`, atau `CONFLICT`. Status `REVIEWED` berarti referensi telah ditinjau/dicatat, bukan sertifikasi bahwa bahan atau formula aman.
- Formula memiliki tipe `BLENDING` atau `LAYERING`. Blending adalah pencampuran bahan dan memakai persentase integer 1–100 dengan total tepat 100%; volume target integer ml opsional dan volume komponen dihitung dengan Largest Remainder. Layering adalah urutan pemakaian berlapis, bukan campuran; simpan urutan bahan tanpa persentase atau kalkulasi volume campuran.
- Setiap formula mencatat tujuan/catatan penggunaan, konteks dan rute paparan yang dipilih pengguna (mis. topical, inhalation, diffusion, atau unspecified), peringatan yang ditampilkan, serta catatan uji. Isian tujuan/rute adalah metadata pengguna, bukan rekomendasi aplikasi.
- Setiap komponen formula menyimpan snapshot nama bahan dan data referensi keselamatan yang terkait pada saat versi dibuat. Formula dan versi lama tetap dapat dibuka walau master bahan atau referensi berubah.
- Peringatan wajib tampil jika data identitas, referensi, tanggal tinjau, atau status keselamatan belum lengkap/masih konflik. Jika ada kekurangan atau konflik, aplikasi hanya boleh menyimpan dan menampilkan catatan sebagai BELUM DITINJAU / PERLU VERIFIKASI; jangan menyebutnya aman atau merekomendasikan konsentrasi/rute.
- T22 tidak menghitung dosis aman, batas dermal, batas inhalasi, kontraindikasi medis, atau efektivitas terapi. Tidak ada diagnosis, klaim medis/terapeutik, rekomendasi untuk anak/ibu hamil/kondisi kesehatan, atau klaim aman untuk kulit.
- Tidak ada AI generatif, remote API, internet, integrasi stok/inventori, transaksi, harga, HPP, atau pengurangan stok. Data dan kalkulasi yang sudah tersimpan dapat dibaca offline.
- Sumber keselamatan wajib berasal dari dokumen yang benar-benar dimasukkan/ditinjau oleh OWNER; aplikasi tidak membuat sumber, kutipan, atau hasil verifikasi palsu.

 
## Addendum Keputusan AI Fragrance Intelligence — 2026-12-26 (Menggantikan batas AI T21/T22 sebelumnya)

Keputusan ini menjadi acuan terbaru dan mengesampingkan kalimat terdahulu yang menyatakan T21/T22 tidak menggunakan AI generatif atau menempatkan AI keduanya hanya di Backlog V2.

### A. Dua fitur AI dalam MVP Lanjutan
1. **AI Perfume Blend (T21):** pengguna memilih tepat dua bibit parfum dari katalog toko/katalog pusat yang boleh diakses tenant. Sistem mengirim nama, brand, serta Top/Middle/Base/Overall Notes yang memang tersedia. AI menganalisis hubungan notes dan mengusulkan beberapa rasio campuran beserta prediksi karakter aroma dan alasan. Notes kosong tidak boleh dilengkapi dengan tebakan. AI tidak mengubah master katalog.
2. **AI Essential Oil Blend (T22):** OWNER memilih bahan essential oil yang tersedia dan memasukkan preferensi/tujuan aroma. AI menganalisis karakter bahan berdasarkan metadata dan referensi yang tersedia, lalu menyusun beberapa usulan formula eksperimen, rasio, alasan, dan hal yang belum diketahui. AI bukan alat diagnosis, terapi, atau sertifikasi keselamatan.

### B. Provider dan arsitektur
- Provider awal: **Google Gemini API**, model Flash-Lite sebagai pilihan biaya rendah default; model Flash dapat dipilih untuk permintaan lebih kompleks bila kuota/biaya mengizinkan. Nama model harus dikonfigurasi di server, bukan ditanam di APK.
- Aplikasi Android memanggil **AI Gateway backend** milik platform melalui HTTPS. Gateway menyimpan API key/provider secret di server, melakukan autentikasi tenant/perangkat, entitlement, rate limit, validasi payload, pemilihan model, timeout, dan normalisasi respons.
- API key tidak boleh berada di APK, source Android, resource, BuildConfig, .env client, log, atau database lokal.
- OpenRouter hanya kandidat provider cadangan masa depan; jangan aktifkan fallback otomatis atau mengirim data ke provider kedua tanpa konfigurasi, evaluasi privasi, dan persetujuan.
- Free tier dapat dipakai untuk pengembangan/pilot jika ketentuan provider mengizinkan. Gratis tidak dijamin untuk produksi/komersial; kuota, harga, retensi, dan penggunaan data harus diverifikasi sebelum rilis. Jangan menjanjikan layanan AI tanpa batas/gratis.
- Tidak mengirim nama/nomor pelanggan, transaksi, pembayaran, stok, harga modal, HPP, atau data sensitif POS. Kirim hanya data aroma minimum yang diperlukan.

### C. Offline-first dan batas kegagalan
- POS, katalog lokal, formula tersimpan, riwayat, dan kalkulasi deterministik tetap dapat dipakai offline.
- Pembuatan analisis AI baru membutuhkan internet dan entitlement fitur; saat offline, kuota habis, timeout, atau provider gagal, tampilkan status yang jelas dan sediakan jalur manual/lokal tanpa menghapus draft/formula.
- Hasil AI adalah usulan eksperimen, bukan fakta terverifikasi. UI membedakan data sumber katalog/referensi, inferensi AI, dan input pengguna.
- Respons AI harus tervalidasi terhadap skema, daftar bahan yang dikirim, batas jumlah komponen, angka persentase, dan total 100% untuk formula blending. Respons invalid ditolak, tidak disimpan, dan dapat dicoba ulang.
- Formula hanya disimpan setelah konfirmasi OWNER/pengguna sesuai hak akses. AI tidak pernah menulis otomatis ke katalog pusat, resep refill POS, harga, stok, HPP, keranjang, checkout, atau transaksi.
- Untuk essential oil, jangan mengeluarkan dosis/batas aman, klaim aman untuk kulit/rute paparan, kontraindikasi medis, klaim terapi, atau rekomendasi bagi anak/ibu hamil/kondisi kesehatan. Bila referensi keselamatan tidak cukup/bertentangan, tampilkan peringatan dan batasi hasil menjadi ide aroma eksperimen tanpa klaim keselamatan.

### D. Privasi dan komersialisasi
Sebelum rilis komersial, wajib ada peninjauan ketentuan penggunaan komersial provider, pemrosesan/retensi data, lokasi pemrosesan, consent/pemberitahuan pengguna, batas biaya per tenant, rate limit, monitoring penggunaan agregat tanpa prompt sensitif, serta mekanisme mematikan AI. Free tier hanya untuk pengembangan/pilot sesuai syarat penyedia.

## Addendum PRD — Local Fragrance Knowledge Engine Multi-Source Independen — 2026-12-26

### Prinsip sumber dan kepemilikan dataset
- Dataset Local Fragrance Knowledge Engine disusun independen dari beberapa sumber yang hak penggunaannya telah diperiksa; tidak ada satu compendium komersial yang menjadi sumber data utama.
- IFF 14th Edition Fragrance Ingredients Perfumer’s Compendium hanya boleh menjadi referensi cakupan internal untuk memahami kategori/jenis bahan perfumery. IFF bukan feed impor, bukan provenance konten aplikasi, dan tidak boleh disalin/diekstrak secara massal ke repository, asset, atau APK.
- Kandidat bahan harus ditemukan dan diverifikasi secara independen melalui sumber yang sah. Daftar kandidat tidak diterima hanya karena nama tersebut muncul di IFF.
- PubChem dapat digunakan untuk identitas kimia dan identifier; bukan sebagai bukti karakter aroma.
- Literatur ilmiah, sumber olfaktori yang mengizinkan penggunaan komersial, serta dokumen supplier digunakan sesuai fungsi dan hak penggunaannya. TGSC/sumber komersial lain tidak boleh di-scrape/disalin tanpa izin eksplisit.
- Setiap sumber dan klaim wajib memiliki provenance, locator, lisensi/hak penggunaan, status verifikasi, serta tanggal review. Deskripsi olfaktori ditulis independen berdasarkan bukti yang sah, bukan parafrasa dekat dari sumber.
- Jika hak komersial dan redistribusi offline tidak jelas, data tidak boleh masuk asset rilis.
- Dataset bahan baku tidak boleh dianggap sebagai katalog parfum jadi atau sumber keselamatan essential oil. T21 notes tetap dari katalog produk; T22 safety tetap dari sumber keselamatan terpisah.
## Keputusan Final Compendium Fragrance Milik Proyek — 2026-12-27

Keputusan ini menggantikan addendum sumber Local Fragrance Knowledge tanggal 2026-12-26 yang sebelumnya menyebut IFF sebagai referensi cakupan internal.

- Produk pengetahuan yang dibangun adalah Compendium fragrance orisinal milik proyek, diteliti, diverifikasi, dan ditulis sendiri.
- IFF bukan dataset, feed impor, sumber provenance, atau kerangka seleksi kandidat bahan. Tidak melakukan ekstraksi atau penyalinan isi/struktur compendium pihak lain.
- Kandidat bahan ditentukan dari kebutuhan domain perfumery dan diverifikasi secara independen melalui sumber yang penggunaannya sah.
- Setiap klaim memiliki provenance dan evidence sesuai jenis klaim. Deskripsi olfaktori ditulis dengan redaksi orisinal berdasarkan bukti independen.
- Hak penggunaan komersial dan redistribusi offline harus jelas sebelum konten dimasukkan ke asset rilis.
- Compendium ini khusus pengetahuan bahan baku fragrance; bukan katalog parfum jadi dan bukan referensi keselamatan essential oil.
- Pencarian lokal/offline bersifat read-only, lazy, dan tidak memuat seluruh dataset ke RAM. Pekerjaan ini tidak memerlukan aplikasi, repository, backend, atau Gateway baru.


## Addendum Keputusan Scope AI Gateway — 2026-12-27

Keputusan terbaru ini **menggantikan addendum AI Gateway 2026-12-26 sejauh menyatakan Gateway sebagai bagian MVP atau prasyarat T23**.

- AI Gateway dan seluruh integrasi AI cloud T21/T22 dipindahkan ke **Backlog V2**.
- Tidak ada repository/backend baru, deployment Gateway, secret server, atau infrastruktur cloud yang dibuat dalam penyelesaian MVP Pos-Parfum-Refill.
- T21/T22 tetap mencakup fungsi lokal/offline, penyimpanan formula, pembacaan data lokal, validasi, dan seluruh perilaku yang tidak memerlukan AI cloud.
- Analisis generatif melalui Gateway bukan acceptance criterion MVP dan tidak menghalangi T23 maupun uji kesiapan produksi POS offline satu perangkat.
- Pengembangan Gateway hanya dapat dimulai setelah MVP selesai dan scope V2, provider, biaya, privasi, keamanan, serta operasionalnya disetujui terpisah.
