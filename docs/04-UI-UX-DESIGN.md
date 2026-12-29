# 04 — UI/UX DESIGN
# POS-PARFUM-REFILL

**Status:** Fase 3 selesai — baseline UI/UX diselaraskan dengan PRD dan schema. **Consistency Gate: GATE PASSED.**  
**Acuan utama:** `docs/01-PRD.md`, `docs/02-ARCHITECTURE.md`, `docs/03-DATABASE-SCHEMA.md`.  
**Platform:** Android phone dan tablet, Jetpack Compose.

## 1. Arah Desain Produk

UI harus terasa seperti aplikasi komersial modern yang matang dan profesional, dengan kualitas pengalaman setara aplikasi perdagangan digital besar seperti Shopee/Tokopedia dalam hal kejelasan hierarki, konsistensi komponen, kemudahan pencarian, keterbacaan informasi, dan respons interaksi.

Referensi tersebut adalah standar kualitas/pola interaksi, bukan instruksi menyalin identitas visual, warna merek, layout marketplace, atau fitur marketplace.

Karakter visual:
- Modern, profesional, bersih, tegas, dan terpercaya.
- Informasi padat tetapi tidak sesak; utamakan keterbacaan dan tindakan utama.
- Komponen konsisten pada seluruh modul.
- Navigasi mudah dipahami pengguna toko yang tidak terbiasa dengan aplikasi kompleks.
- Transaksi kasir cepat dengan langkah minimum dan umpan balik langsung.
- Layar OWNER berorientasi pengelolaan data; layar KASIR berorientasi kecepatan transaksi.
- Hindari dekorasi, animasi, gradien, dan efek visual yang mengganggu pekerjaan operasional.

## 2. Design System

### 2.1 Palet warna identitas Emerald Luxe — Classic Jade / Imperial Jade

**Keputusan merek yang mengikat:**
- **Tema Dark:** Classic Jade `#00A86B` menjadi warna latar header dan seluruh area navigasi utama.
- **Tema Light:** Imperial Jade `#00A878` menjadi warna latar header dan seluruh area navigasi utama.
- Teks dan ikon pada header/menu wajib **putih `#FFFFFF`**, bukan hijau. Jangan gunakan teks hijau di atas latar Jade.
- Teks konten memakai warna netral terang pada Dark dan netral gelap pada Light. Warna brand tidak boleh mengorbankan keterbacaan.

| Token | Hex | Pemakaian |
|---|---|---|
| Header / Navigation Dark — Classic Jade | #00A86B | Latar header, bottom navigation, navigation rail/sidebar Dark |
| Header / Navigation Light — Imperial Jade | #00A878 | Latar header, bottom navigation, navigation rail/sidebar Light |
| Header/Menu Text — Both | #FFFFFF | Semua judul, label, ikon, dan kontrol pada header/menu Jade |
| Header/Menu Disabled | #D7E9E1 | Teks/ikon nonaktif pada header/menu; tetap terbaca |
| Background Light | #F3F7F1 | Latar utama Light |
| Surface Light | #E1EEE5 | Kartu, dialog, dan panel utama Light |
| Surface Elevated Light | #FFFFFF | Dialog/permukaan yang perlu pemisahan |
| Selected Surface Light | #D9EADF | Latar item terpilih di area konten |
| Text Primary Light | #252525 | Teks utama konten Light |
| Text Secondary Light | #666666 | Label/keterangan konten Light |
| Border Light | #C4D9CA | Garis pembatas Light |
| Background Dark | #102A24 | Latar utama Dark |
| Surface Dark | #193A30 | Kartu, dialog, dan panel utama Dark |
| Surface Elevated Dark | #285344 | Permukaan tingkat kedua Dark |
| Selected Surface Dark | #285344 | Latar item terpilih di area konten Dark |
| Text Primary Dark | #F5F5F5 | Teks utama konten Dark |
| Text Secondary Dark | #C4D0CA | Label/keterangan konten Dark |
| Border Dark | #386B57 | Garis pembatas Dark |
| Primary Action | #047857 | Latar tombol utama pada konten |
| Primary Action Text | #FFFFFF | Teks/ikon tombol utama |
| Selection Accent | #A8E6CF | Indikator/sorotan pilihan |
| Selection Text | #123D2D | Teks pada sorotan terang |
| Success | #16865B | Status berhasil |
| Warning | #B7791F | Peringatan |
| Error | #C93636 | Error/destruktif |

**Aturan teks dan kontras:**
- Header dan menu Jade: teks, judul, label, ikon, badge netral, serta ikon navigasi menggunakan putih `#FFFFFF`. State nonaktif menggunakan `#D7E9E1`; jangan memakai hijau pada latar hijau.
- Konten Light: teks utama `#252525`, sekunder `#666666`; jangan mewarnai semua tulisan menjadi hijau.
- Konten Dark: teks utama `#F5F5F5`, sekunder `#C4D0CA`.
- Tombol utama pada konten memakai latar `#047857` dengan teks/ikon putih. Teks tombol tidak boleh hijau di atas tombol hijau.
- Sorotan/selected di area konten boleh memakai tint Jade/Sage dengan teks gelap yang kontras. Jangan menerapkan warna teks sorotan ke header/menu.
- Status Success/Warning/Error tetap semantik, tidak diganti warna brand, dan disertai teks/ikon.
- Semua kombinasi teks/latar wajib diperiksa kontrasnya; bila token tertentu gagal, gelapkan/terangkan token latarnya atau gunakan teks netral yang memenuhi kontras tanpa mengubah keputusan warna header/menu.

### 2.2 Tipografi

- Gunakan Roboto atau font sans-serif sistem Android.
- Terapkan skala konsisten: Display untuk angka ringkasan penting saja; Headline untuk judul layar; Title untuk bagian/kartu; Body untuk isi; Label untuk tombol, chip, dan metadata.
- Angka uang, volume ml, nomor transaksi, dan stok menggunakan alignment yang mudah dibandingkan; gunakan tabular numerals bila tersedia.
- Hindari terlalu banyak variasi ukuran/ketebalan.

### 2.3 Bentuk dan spacing

- Grid dasar 4 dp; spacing utama 8, 12, 16, 20, 24 dp.
- Radius kartu 12–16 dp; input 10–12 dp; tombol 10–12 dp.
- Tinggi target sentuh minimum 48 dp.
- Ikon konsisten dari satu keluarga ikon; gunakan label teks untuk aksi penting.
- Elevation/shadow tipis dan hanya untuk pemisahan layer, bukan dekorasi.
- Hindari tombol kecil, teks abu-abu berkontras rendah, dan kontrol yang terlalu rapat.

### 2.4 Tema dan ukuran layar

- Sediakan Light, Dark, dan System.
- Tema harus menjaga konsistensi status, grafik, dialog, input, dan komponen.
- Layout adaptif untuk HP portrait/landscape dan tablet.
- HP: navigasi bawah atau pola navigasi ringkas untuk area utama; halaman detail menggunakan top app bar dan tombol aksi yang mudah dijangkau.
- Tablet: manfaatkan ruang dengan navigation rail/sidebar dan konten dua kolom bila membantu; jangan sekadar memperbesar layout HP.
- Tidak boleh ada horizontal overflow, tombol tertutup keyboard, atau dialog yang terpotong.
- Uji pada lebar layar kecil dan perangkat target RAM 4 GB.

### 2.5 Pola Visual dan Komposisi UI Modern (WAJIB)

Standar ini mengikat seluruh layar POS. Referensi kualitas UX adalah aplikasi perdagangan digital modern seperti Shopee/Tokopedia: navigasi jelas, pencarian mudah ditemukan, kategori visual, konten berbasis daftar/kartu yang ringkas, filter chip, aksi kontekstual, dan hierarki informasi yang kuat. Terapkan pola interaksi yang relevan untuk POS; jangan meniru fitur marketplace.

**Larangan tampilan generik:**
- Jangan membuat setiap kelompok field menjadi kartu berbingkai sendiri. Hindari nested cards, panel bertumpuk, dan border pada setiap elemen.
- Jangan menjadikan layar sebagai rangkaian judul + kotak input + tombol yang monoton.
- Jangan memakai wizard/stepper besar yang menghabiskan area konten. Progres multi-langkah harus ringkas dan tidak mendominasi.
- Jangan menampilkan ID teknis, metadata internal, atau istilah database sebagai konten utama pengguna. Letakkan pada detail/diagnostik bila memang diperlukan.
- Jangan memakai dashboard berupa kumpulan kartu angka tanpa prioritas, konteks, atau tindakan yang jelas.
- Jangan membuat menu berupa daftar panjang tombol besar yang seragam tanpa pengelompokan dan hierarki.

**Pola layar yang wajib dipilih sesuai konteks:**
- **App shell:** top app bar ringkas; identitas toko dan status sistem tidak mengambil alih ruang. Area utama memakai bottom navigation untuk tujuan utama pada HP (maksimal 4–5 tujuan tingkat atas) dan navigation rail/sidebar pada tablet. Tujuan sekunder dikelompokkan di halaman "Lainnya"/Pengaturan, bukan dijejalkan ke navigasi utama.
- **Beranda:** salam/konteks toko seperlunya, satu aksi utama yang paling sering dipakai, ringkasan operasional yang relevan, lalu aktivitas/shortcut dalam kelompok visual. Prioritaskan tindakan, bukan dekorasi atau angka dummy.
- **Katalog/produk:** search bar menonjol di bagian atas, filter kategori/brand/status dalam chip atau filter sheet, hasil dalam list/card produk yang mudah dipindai, informasi utama dan harga jelas, aksi sekunder melalui menu kontekstual.
- **Daftar data:** gunakan search + filter + sort bila relevan; baris/list lebih diutamakan daripada kartu besar berulang. Tampilkan status sebagai chip ringkas dan sediakan empty state dengan satu tindakan yang relevan.
- **Form:** kelompokkan field berdasarkan makna dengan section heading dan jarak yang cukup; gunakan satu surface utama bila perlu. Field opsional/lanjutan dapat dilipat. Label, bantuan, validasi, dan error berada dekat field terkait.
- **Wizard/onboarding:** satu langkah fokus per layar; indikator langkah berupa progress tipis/label "Langkah X dari Y", bukan panel stepper besar. Tampilkan hanya data yang dibutuhkan pada langkah itu. Ringkasan teknis disembunyikan dari alur normal.
- **Detail:** identitas/summary di bagian atas, informasi dikelompokkan di bawahnya, dan aksi utama konsisten pada posisi yang mudah dijangkau (sticky bottom action bila sesuai).
- **Dialog/sheet:** gunakan untuk pilihan cepat, filter, konfirmasi, dan aksi kontekstual; jangan memindahkan form panjang ke dialog sempit.

**Aturan komposisi:**
- Setiap layar harus memiliki satu fokus visual utama dan satu aksi primer yang jelas.
- Gunakan whitespace untuk memisahkan kelompok; jangan mengganti whitespace dengan border/kartu tambahan.
- Batasi surface/kartu besar hanya untuk kelompok yang benar-benar perlu dipisahkan. Gunakan divider halus atau spacing untuk pemisah biasa.
- Gunakan ikon bersama label untuk navigasi; jangan mengandalkan ikon tanpa label pada tujuan utama.
- Gunakan thumbnail hanya jika membantu identifikasi aroma/produk; jangan menambah gambar dekoratif yang memperlambat perangkat.
- Aksi destruktif/sekunder tidak boleh bersaing secara visual dengan aksi primer.
- Terapkan pola yang sama pada OWNER dan KASIR, dengan konten/aksi disesuaikan role.

**Definition of visual acceptance untuk setiap layar:**
1. Dalam 3 detik pengguna dapat mengenali tujuan layar dan aksi utamanya.
2. Navigasi dan hierarki konten terlihat jelas tanpa membaca seluruh teks.
3. Konten utama tidak tenggelam oleh header, stepper, kartu dekoratif, atau metadata teknis.
4. Pencarian/filter/list mengikuti pola aplikasi perdagangan digital modern bila konteksnya berupa katalog atau daftar.
5. Tidak ada tumpukan kartu/panel yang tidak memiliki alasan informasi.
6. Layout nyaman pada HP; tidak sekadar mengecilkan layout tablet.
7. Pada tahap implementasi, layout diverifikasi melalui preview, automated UI/layout test, atau emulator untuk memastikan tidak terpotong saat keyboard terbuka/font scaling meningkat. Verifikasi perangkat fisik dilakukan satu kali pada fase uji akhir setelah seluruh aplikasi selesai.

### 2.6 Identitas Visual Emerald Luxe — Classic Jade / Imperial Jade (WAJIB)

- Tema Dark memakai Classic Jade `#00A86B` sebagai latar header dan navigasi; tema Light memakai Imperial Jade `#00A878` sebagai latar header dan navigasi.
- Teks dan ikon di atas kedua latar Jade wajib putih `#FFFFFF`. Dilarang memakai teks hijau di atas header/menu hijau.
- Konten Light memakai latar `#F3F7F1`, surface `#E1EEE5`, elevated surface `#FFFFFF`, teks utama `#252525`, teks sekunder `#666666`.
- Konten Dark memakai latar `#102A24`, surface `#193A30`, elevated surface `#285344`, teks utama `#F5F5F5`, teks sekunder `#C4D0CA`.
- Tombol utama konten memakai `#047857` dengan teks/ikon putih. Sorotan pilihan memakai tint `#A8E6CF` / `#D9EADF` dan teks gelap yang kontras.
- Header dan bottom navigation menggunakan warna identitas tema yang sama. Terapkan juga pada navigation rail/sidebar di tablet.
- Warna Jade adalah warna latar brand, bukan warna default seluruh teks. Teks konten tidak boleh semuanya hijau.
- Jangan mewarnai seluruh layar dengan satu warna; permukaan header/menu, background, kartu, dialog, dan konten harus punya hierarki yang jelas.
- Tidak boleh ada Royal Plum, Orchid, atau hitam–gold sebagai identitas visual.
- Status Success/Warning/Error tetap memakai warna semantik sendiri dan selalu disertai teks/ikon.
- Verifikasi kontras teks/ikon, selected, disabled, focus, tombol, badge, dan chip pada Light maupun Dark.

### 2.7 Penerapan Tema Sejak Pembukaan Aplikasi (WAJIB)

- Theme resolver dan design tokens harus tersedia sebelum layar aplikasi pertama dirender; hindari flash of unthemed content atau kilatan warna default.
- Splash/launch, loading awal, onboarding, registrasi toko, setup OWNER, login, aktivasi QR/lisensi, dan workspace memakai sistem warna Emerald Luxe yang sama.
- Preferensi tema Light/Dark/System disimpan secara lokal. Instalasi baru memakai System sebagai default; preferensi tersimpan diterapkan sebelum UI utama tampil.
- Light memakai header/navigation Imperial Jade #00A878 dengan teks/ikon putih #FFFFFF; background #F3F7F1, surface #E1EEE5, elevated surface #FFFFFF, selected tint #D9EADF, teks konten #252525/#666666. Dark memakai header/navigation Classic Jade #00A86B dengan teks/ikon putih #FFFFFF; background #102A24, surface #193A30, elevated surface #285344, selected surface #285344, teks konten #F5F5F5/#C4D0CA.
- Header dan bottom navigation menggunakan token yang sama pada seluruh workspace. Hindari hardcoded putih/hitam pada top bar/navigation bila memutus kesatuan palet.
- Jangan membuat onboarding/aktivasi dengan palet terpisah. Komponen form, field focus, tombol, progress, dialog, status, dan navigasi mengikuti token yang sama.
- Perubahan tema tidak boleh mengubah alur onboarding, autentikasi, lisensi, data, atau izin. Status Success/Warning/Error tetap semantik dan kontras teks harus terjaga.

## 3. Navigasi dan Hak Akses

### 3.1 Prinsip navigasi

Navigasi hanya menampilkan modul yang relevan dengan role, tetapi pemeriksaan izin tetap wajib dilakukan pada domain/use case. Menyembunyikan menu bukan mekanisme keamanan.

**KASIR** berfokus pada:
- Beranda/aktivitas kasir yang relevan.
- POS / transaksi baru.
- Riwayat transaksi sesuai izin.
- Profil/sesi pengguna dan pengaturan yang diizinkan.

**OWNER** memiliki akses ke area:
- Ringkasan toko.
- POS dan riwayat transaksi.
- Katalog dan harga.
- Resep racikan.
- Pembelian dan persediaan.
- Diskon.
- Kas, refund, dan audit sesuai PRD.
- Pengguna/hak akses.
- Langganan/lisensi, backup, dan pengaturan.

Daftar menu final mengikuti modul MVP pada PRD dan tidak boleh menciptakan fitur baru.

### 3.2 Pola navigasi

### 3.3 App Shell Operasional Setelah Login (WAJIB)

- Setelah autentikasi dan pemeriksaan tenant/perangkat/lisensi berhasil, pengguna masuk ke workspace operasional; layar status lisensi bukan dashboard harian. Recovery Mode tetap mengikuti gate dan pembatasan PRD.
- **Bottom navigation HP wajib berisi 5 tujuan yang sama untuk OWNER dan KASIR**, berurutan: **Beranda, Transaksi, Riwayat, Pelanggan, Lainnya**. Jangan menyembunyikan menu berdasarkan role.
- **Lainnya** adalah pintu ke seluruh menu pendukung dan pengaturan, termasuk pengaturan khusus pemilik. Daftar menu terlihat oleh OWNER maupun KASIR. Item yang khusus OWNER tetap tampil pada akun KASIR tetapi nonaktif/tidak dapat dibuka, disertai label ringkas **Khusus Pemilik** atau ikon kunci. Jangan menyamarkan menu sebagai tersedia bagi KASIR.
- OWNER dapat membuka item OWNER-only. KASIR tidak dapat membuka atau menjalankan tindakan OWNER-only. Pembatasan wajib ditegakkan pada domain/use case/repository sesuai arsitektur; disabled state UI bukan mekanisme keamanan.
- Header Beranda menampilkan **nama toko dan label role akun aktif (OWNER/KASIR) berdampingan**. Label role hanya indikator identitas sesi, bukan kontrol pergantian role. Search bar **Cari produk/aroma** ditempatkan di bagian atas header, mudah ditemukan dan dapat membuka alur pencarian yang relevan.
- Area tengah Beranda memuat ringkasan operasional dan aktivitas yang bersumber dari data nyata. Prioritaskan informasi yang berguna; jangan menampilkan angka/aktivitas dummy. Jika modul/sumber data belum tersedia, jangan mengarang metrik atau membuat shortcut aktif palsu.
- Tablet dapat memakai navigation rail/sidebar, tetapi lima tujuan dan aturan visibilitas/otorisasi tetap konsisten; adaptasikan komposisi tanpa mengubah model navigasi.
- Status lisensi, aktivasi QR, profil toko, perangkat, dan logout tetap dapat dijangkau dari area akun/pengaturan yang sesuai.
- Pertahankan state pencarian/form yang relevan ketika pengguna membuka detail lalu kembali. Tombol kembali Android mengikuti hierarki: tutup dialog/sheet → kembali dari detail → kembali ke Beranda; jangan langsung keluar workspace tanpa aksi jelas.
- Nama menu harus konkret dan familiar. Semua operasi tetap memvalidasi role pada domain/use case, bukan hanya UI.

## 4. Struktur Layar dan Wireframe Teks

Wireframe berikut menetapkan struktur dan prioritas informasi, bukan pixel-perfect mockup.

### 4.1 Aktivasi, setup, dan login

**Pendaftaran Toko Baru (HP):**
- Gunakan satu kolom konten utama yang fokus, bukan layout dua panel atau kartu informasi teknis di samping form.
- Header ringkas: logo/nama produk kecil, judul "Buat Toko", dan deskripsi satu kalimat yang menjelaskan tujuan.
- Progres 2 tahap ditampilkan sebagai indikator tipis/label "1 dari 2 — Data Toko"; jangan gunakan stepper besar atau panel terpisah.
- Kelompok utama "Informasi Toko": Nama Toko, Nama Pemilik, dan WhatsApp Pemilik. Ketiganya terlihat berurutan dalam satu alur form yang bersih.
- Kelompok "Informasi Struk (Opsional)" dibuat sebagai bagian sekunder yang dapat dibuka/tutup; field alamat, nama tampilan struk, telepon toko, dan WhatsApp toko tidak boleh mendominasi layar awal.
- Tombol utama "Lanjutkan" ditempatkan konsisten di bawah konten atau sticky bottom action yang tidak tertutup keyboard.
- Jangan tampilkan Tenant ID, UUID, ID perangkat instalasi, atau penjelasan permanen ID pada proses pendaftaran normal. Informasi teknis hanya muncul di halaman detail/diagnostik setelah tenant terbentuk dan bila memang dibutuhkan.
- Banner validasi/error muncul dekat bagian atas konten dan tidak mengubah urutan input.
- Jangan membungkus setiap kelompok field ke dalam kartu berbingkai. Gunakan spacing, heading, dan divider halus.
- Pada HP, hindari supporting pane. Pada tablet, boleh gunakan komposisi dua kolom hanya bila benar-benar memberi manfaat; form tetap menjadi fokus utama.

**Setup OWNER:**
- Pertahankan pola visual onboarding yang sama.
- Tampilkan nama toko sebagai konteks ringkas; kode/ID tenant tidak menjadi headline dan dapat ditempatkan pada detail teknis.
- Kelompokkan nama tampilan dan PIN pada satu form fokus. Penjelasan keamanan PIN cukup berupa helper text singkat; detail algoritma hash tidak ditampilkan kepada pengguna awam.
- Indikator progres tetap ringkas; satu aksi utama jelas.

**Aktivasi QR dan Login:**
- Form aktivasi/QR sesuai alur lisensi dengan status, instruksi, dan aksi utama yang jelas; informasi teknis/challenge hanya ditampilkan bila diperlukan untuk proses QR.
- Login/PIN menampilkan identitas toko dan pemilihan pengguna dengan hierarki jelas; jangan tampilkan detail lisensi yang tidak diperlukan untuk login.
- Tampilkan error aktivasi, lisensi, atau PIN secara spesifik tanpa membocorkan detail rahasia.
- Jangan tampilkan halaman transaksi sebelum tenant, perangkat, dan sesi pengguna valid.

#### Aktivasi perangkat v2 dan pencocokan Admin

- Setelah membuat QR Request, layar menampilkan QR dan **Kode pencocokan perangkat 8 digit** dalam tipografi monospace tepat di bawah QR.
- Tampilkan instruksi singkat: "Cocokkan kode ini dengan kode pada Aplikasi Administrator sebelum perangkat diikat."
- Kode tidak dapat diedit. Jangan tampilkan private key, ECDH material, atau katalog key.
- Form tempel QR Response menerima response v1/v2. Untuk entitlement katalog Premium, response v2 wajib; kegagalan verifikasi tidak mengaktifkan lisensi atau katalog.
- Setelah aktivasi berhasil, tampilkan status lisensi dan akses katalog sesuai entitlement. Tidak ada langkah scan QR katalog kedua.

### 4.2 Beranda Operasional (OWNER dan KASIR)

Susunan HP:
1. **Header paling atas:** nama toko dan badge/label role aktif (OWNER atau KASIR) berdampingan. Jangan tampilkan nama toko dan role sebagai dua panel/kartu besar.
2. **Pencarian produk:** search bar tepat di bawah/menyatu dengan header, berlabel "Cari produk / aroma parfum...". Pencarian harus mengarah ke katalog lokal yang tersedia; hasil tetap mengikuti izin dan status item.
3. **Area tengah:** ringkasan operasional yang nyata dan relevan, misalnya jumlah transaksi hari ini, penjualan hari ini, pelanggan, dan peringatan stok hanya setelah modul/sumber datanya tersedia. Setiap ringkasan dapat membuka detail terkait bila modul tersedia.
4. **Aktivitas terbaru/pemberitahuan:** tampilkan hanya bila sumber data tersedia; empty state harus informatif dan tidak memakai angka contoh.
5. Jangan menjadikan Beranda kumpulan kartu statistik besar yang seragam. Gunakan hierarki, ukuran, dan kepadatan informasi yang seimbang; satu fokus visual utama dan ruang konten yang cukup.

OWNER dan KASIR menggunakan struktur Beranda yang sama. Perbedaan hanya pada data/tindakan yang diizinkan; jangan membuat dashboard terpisah yang menghilangkan konteks operasional kasir.

### 4.3 Navigasi Bawah dan Menu Lainnya

**Lima menu bottom navigation, urutan tetap:**
1. **Beranda** — ringkasan operasional dan pencarian produk.
2. **Transaksi** — alur penjualan/refill. Menu boleh tampil sebelum modul POS tersedia, tetapi harus menunjukkan status belum tersedia/nonaktif dan tidak boleh membuka halaman placeholder atau transaksi palsu. Aktifkan hanya setelah task POS lulus.
3. **Riwayat** — riwayat transaksi dan nota; aktif hanya ketika modul/sumber riwayat tersedia.
4. **Pelanggan** — pencarian dan profil pelanggan; aktif hanya ketika modul pelanggan tersedia.
5. **Lainnya** — daftar menu pendukung, pengelolaan, dan pengaturan.

Kelima menu tampil konsisten untuk OWNER dan KASIR. Status aktif/nonaktif ditentukan kesiapan modul; hak akses tindakan ditentukan role.

**Isi Lainnya:**
- Katalog parfum.
- Resep dan komposisi.
- Batas penggunaan bahan.
- Stok/persediaan dan pembelian ketika modul tersedia.
- Pengaturan toko dan pengguna.
- Lisensi, aktivasi QR, perangkat, profil, dan logout.

Semua item pengaturan tetap terlihat pada OWNER dan KASIR. Item OWNER-only pada akun KASIR tampil nonaktif dengan label **Khusus Pemilik**/ikon kunci. Ketika diketuk, tidak menjalankan navigasi atau mutasi; berikan penjelasan singkat bahwa akses hanya untuk pemilik. Jangan menyembunyikan item OWNER-only dan jangan mengandalkan disabled UI sebagai pengamanan.

### 4.3.1 Baseline Modul dan Perilaku Navigasi

- Beranda: header nama toko + label role, pencarian produk/aroma, dan ringkasan nyata yang tersedia.
- Transaksi, Riwayat, dan Pelanggan: tujuan navigasi sudah ditetapkan, tetapi jangan membuat fungsi/halaman palsu sebelum modul terkait tersedia.
- Lainnya: menampilkan Katalog, Resep, Batas Bahan, serta menu pendukung yang sudah tersedia. Resep, Katalog, dan Batas Bahan adalah area pengelolaan/pengaturan, bukan menu kerja utama kasir.
- Pada baseline T05, Katalog/Resep/Batas Bahan tetap dapat dibuka dari Lainnya sesuai role. Item OWNER-only terlihat namun terkunci bagi KASIR.
- Status lisensi, aktivasi QR, profil toko, dan logout tetap dapat diakses dari kelompok akun/pengaturan di Lainnya.
- Tidak ada data dummy, shortcut aktif palsu, atau perubahan perilaku bisnis.

### 4.4 POS — pencarian dan pemilihan aroma

1. Header transaksi dan indikator pelanggan umum/pelanggan terpilih.
2. Search field besar dan mudah ditemukan.
3. Filter/hasil pencarian berdasarkan Brand, Nama Parfum, Gender, deskripsi, family, Top/Middle/Base/Overall Notes sesuai data katalog.
4. Setiap hasil menampilkan nama aroma, brand bila tersedia, informasi pembeda yang relevan, dan status aktif.
5. Hasil pencarian selalu mengarah ke satu identitas parfum katalog; jangan membuat produk duplikat dari variasi kata kunci.
6. Hasil kosong menjelaskan kata kunci tidak ditemukan dan menyediakan cara memperbaiki pencarian. Tidak boleh otomatis membuat aroma baru.
7. Saat offline, pencarian katalog pusat memakai asset tertanam dan pilihan tenant lokal; jangan menampilkan hasil yang tidak memenuhi entitlement/pilihan tenant.

### 4.5 Detail aroma dan konfigurasi item refill

- Identitas aroma dan informasi notes yang tersedia.
- Harga jual per ml dan informasi lain yang boleh dilihat KASIR.
- Pemilihan resep OWNER yang aktif.
- Input kapasitas wadah dan volume aktual campuran dalam integer ml.
- Rincian hasil komposisi bahan dalam integer ml setelah largest remainder.
- Rincian harga komponen yang ditagihkan (bibit serta alkohol/DPG/fixative jika ditagihkan) dan total item.
- Jika OWNER mengaktifkan fitur cuci botol dan mengatur takaran tetap ml/botol, tampilkan opsi **Cuci Botol** pada setiap baris botol/refill. KASIR memilihnya secara terpisah per botol; default nonaktif. Tidak ada harga atau biaya layanan.
- Halaman pembayaran menampilkan keterangan **Cuci botol gratis** pada setiap item yang dipilih. Jangan tampilkan takaran ml, total metanol, biaya modal, atau HPP kepada pelanggan; keterangan ini tidak menambah subtotal maupun grand total.
- T07 hanya menghitung snapshot kebutuhan metanol internal dan tidak mengurangi/mereservasi stok. T09 memvalidasi stok aktual secara atomik saat checkout; jika stok kurang, seluruh checkout ditolak tanpa pengurangan parsial.
- Validasi volume > 0 dan tidak melebihi kapasitas.
- Aksi menambahkan item ke keranjang.
- KASIR tidak dapat mengubah persentase resep, harga jual, harga modal, atau aturan bahan ditagihkan/gratis.

Untuk PURE_SEED, tampilkan volume bibit dan harga per ml tanpa form resep refill. Untuk BOTTLE, PERFUME_BAG, dan ACCESSORY, tampilkan kuantitas PCS dan harga per unit.

### 4.6 Keranjang

- Daftar item dengan nama, jenis, volume/kuantitas, resep ringkas, harga, diskon otomatis, dan subtotal.
- Aksi edit/hapus hanya untuk item sebelum checkout.
- Ringkasan subtotal, diskon, dan grand total.
- Informasi pelanggan opsional; pelanggan umum tetap dapat checkout.
- Tombol menuju checkout aktif hanya bila keranjang valid.
- Perubahan harga master tidak boleh mengubah snapshot harga item yang sudah berada di keranjang.

### 4.7 Checkout dan pembayaran

1. Ringkasan item dan total.
2. Sistem menampilkan policy OWNER yang eligible berdasarkan item keranjang dan ketentuannya; KASIR boleh memilih satu policy atau melanjutkan tanpa diskon. Nilai diskon dihitung sistem, bukan diketik KASIR.
3. Pilihan CASH, TRANSFER, QRIS; dukung kombinasi beberapa metode.
4. Input nominal setiap metode dan referensi/keterangan opsional sesuai PRD.
5. Validasi total pembayaran sama persis dengan grand total.
6. Status pembayaran non-tunai adalah pencatatan manual, bukan verifikasi bank otomatis.
7. Tombol checkout hanya aktif jika semua validasi lolos.
8. Saat proses berlangsung, cegah submit ganda dan tampilkan status proses.
9. Hasil sukses menampilkan nomor transaksi dan ringkasan; kegagalan menampilkan pesan dan tindakan aman untuk mencoba kembali.

### 4.8 Detail transaksi dan refund

- Tampilkan nomor transaksi, waktu, nama kasir snapshot, identitas toko snapshot, item dan komposisi snapshot, diskon, metode/nominal pembayaran, serta status.
- Struk digital dapat dibuka ulang, dibagikan melalui WhatsApp, dicetak melalui printer Bluetooth, dan diekspor sebagai PDF. Cetak/ekspor ulang diberi label **SALINAN** dan tidak membuat transaksi baru.
- Untuk pelanggan terdaftar, struk menampilkan nomor member dan nama snapshot; pelanggan umum tidak memerlukan identitas pelanggan.
- Transaksi settled tidak menyediakan aksi hapus atau cancel langsung.
- Refund hanya OWNER, wajib alasan, dan menampilkan batas nominal/kuantitas yang masih dapat direfund.
- Riwayat transaksi/struk tidak boleh berubah akibat perubahan profil toko, pelanggan, kasir, harga, resep, atau katalog terbaru.

### 4.9 Katalog dan harga OWNER

- Tab/segmen Katalog Aktif Toko, pencarian katalog pusat tertanam (jika Premium), dan katalog lokal sesuai PRD.
- Katalog pusat read-only; OWNER Premium hanya mengaktifkan/nonaktifkan pilihan untuk tenant saat ini.
- Form katalog lokal terpisah dari hasil pencarian katalog pusat.
- Form harga jual per ml dan harga modal/pembelian ditampilkan sebagai konsep berbeda.
- KASIR hanya melihat harga jual yang diperlukan untuk transaksi.

### 4.10 Resep OWNER

- Daftar resep dengan nama, status aktif, dan ringkasan komposisi.
- Form tambah/edit resep menampilkan komponen bahan dan persentase integer.
- Total persentase harus tepat 100%; tampilkan total berjalan.
- Bahan 0% dapat dihilangkan atau disimpan sebagai komponen nonaktif sesuai model data; jangan mengubah total.
- Resep yang sudah digunakan transaksi historis tidak boleh mengubah snapshot historis.

### 4.11 Pembelian dan persediaan OWNER

- Daftar nota pembelian yang sudah diposting; nota yang tersimpan langsung menambah stok dan tidak menyediakan status penerimaan menunggu persetujuan.
- Form pembelian multi-item, supplier opsional, harga aktual, biaya tambahan bila berlaku.
- Penyimpanan nota oleh OWNER langsung mem-posting penerimaan, membuat batch, dan menambah stok secara atomik; tidak ada antrean persetujuan penerimaan.
- Detail batch dan histori pergerakan stok termasuk bibit, alkohol, DPG, fixative, metanol, botol, kantong, dan aksesori.
- Detail nota menyediakan tindakan Koreksi khusus OWNER; nota asal read-only dan tidak menyediakan edit/hapus langsung.
- Form koreksi memisahkan metadata header (supplier/catatan) dari baris item (kuantitas/harga beli total); wajib alasan serta nilai lama dan baru.
- Konfirmasi menampilkan kuantitas terpakai/tersisa, delta nilai persediaan tersisa, delta HPP terpakai, dan dampak ledger. Kuantitas baru di bawah jumlah terpakai ditolak dengan alasan jelas.
- Riwayat koreksi menampilkan status, nomor, pelaku, waktu, alasan, perubahan sebelum/sesudah, dan dampak stok/HPP; koreksi ditolak tetap dapat dibuka.
- Detail batch membedakan biaya perolehan awal (histori) dan nilai modal efektif stok tersisa; jangan menyajikan biaya awal sebagai dasar HPP berikutnya setelah koreksi harga.
- Penyesuaian stok wajib alasan dan otorisasi OWNER.
- Saldo stok berasal dari ledger; UI tidak menyediakan edit saldo langsung.

### 4.12 Kas, backup, lisensi, dan pengaturan

- Kas: sesi, saldo yang diharapkan, hitung fisik, selisih, dan riwayat movement.
- Backup: status backup terakhir, backup manual OWNER, ekspor, dan hasil verifikasi restore.
- Lisensi: paket, masa berlaku, status validasi, dan instruksi QR sesuai status.
- Pengaturan: profil toko, pengguna/hak akses, tema, dan preferensi yang benar-benar termasuk PRD.
- Konfigurasi OWNER untuk layanan Cuci Botol dengan Metanol: aktif/nonaktif dan takaran tetap integer ml per botol. Layanan selalu gratis; tidak ada field harga layanan. Takaran tidak mengikuti kapasitas botol.

### 4.12.1 Pengguna & Hak Akses (OWNER-only)
- Lokasi: Lainnya → Pengguna & Hak Akses. Menu tetap terlihat untuk OWNER dan KASIR; pada KASIR tampil nonaktif dengan label Khusus Pemilik.
- Daftar pengguna menampilkan nama tampilan, role, dan status aktif/nonaktif. Sediakan empty state yang menjelaskan OWNER dapat menambahkan kasir.
- Aksi OWNER: Tambah Kasir, ubah nama tampilan, aktifkan/nonaktifkan, reset PIN, dan atur hak akses.
- Form Tambah/Ubah Kasir berisi nama tampilan; pembuatan akun juga meminta PIN dan konfirmasi PIN minimal 6 digit. Reset PIN memakai form terpisah dan tidak pernah menampilkan PIN lama.
- Hak akses ditampilkan sebagai daftar permission yang memang dapat diberikan kepada CASHIER. Permission OWNER-only tidak boleh muncul sebagai opsi yang dapat diaktifkan.
- Aksi sensitif (reset PIN, nonaktif/aktifkan akun, perubahan hak akses) meminta konfirmasi/autentikasi OWNER sesuai kontrak keamanan.
- Setelah simpan, tampilkan status berhasil/gagal secara jelas. Saat offline, seluruh pengelolaan berjalan pada database lokal terenkripsi.
- Jangan sediakan tombol hapus permanen, pembuatan OWNER tambahan, atau pengubahan role CASHIER menjadi OWNER.
- KASIR tidak dapat membuka layar atau menjalankan mutasi, termasuk melalui deep link/callback langsung.

### 4.13 Diskon OWNER
- Layar Diskon OWNER: daftar policy, status aktif/periode, tipe nominal/persentase, nilai, item/parfum sasaran, syarat, dan form tambah/edit/nonaktif.
- Pada keranjang/checkout, KASIR melihat daftar policy yang sedang eligible dan boleh memilih maksimal satu. Tampilkan nilai/manfaat hasil perhitungan sebelum transaksi diselesaikan. KASIR tidak dapat membuat/mengubah policy atau mengetik nominal/persentase diskon sendiri; pilihan policy divalidasi ulang oleh domain.

### 4.14 Katalog Pusat Premium (MVP Lanjutan)
- Search/filter Brand, Nama Parfum, Gender, notes, keluarga aroma, dan keyword.
- Hasil sumber pusat selalu read-only; OWNER memilih entri untuk mengaktifkan/nonaktifkan pada katalog aktif tenant.
- Tampilkan status entitlement Premium dan status pilihan tenant; jangan tampilkan kontrol/progres download.
- Empty/error state membedakan tidak ditemukan dan entitlement tidak aktif; dataset sudah tertanam sehingga tidak ada status belum diunduh.

### 4.15 Pelanggan dan Member (MVP Lanjutan — T16)
- Daftar dan pencarian member berdasarkan nomor member (`CST...`), nama, dan WhatsApp (dinormalisasi); hasil menampilkan status aktif/nonaktif.
- Form profil memuat nomor member otomatis & read-only berformat tetap `CST` (tanpa pengaturan prefix/nomor awal/jumlah digit), nama wajib, WhatsApp opsional (tolak duplikasi dalam tenant tanpa override), alamat opsional, dan consent pemasaran WhatsApp terpisah (default tidak dicentang).
- Tampilkan riwayat transaksi yang terkait sesuai hak akses. Preferensi aroma, segmen pelanggan, penggabungan profil (merge), dan impor/ekspor CSV/XLSX merupakan bagian T19 dan tidak ditampilkan pada T16.
- Tambah/ubah/nonaktifkan profil dan pengaitan transaksi Pelanggan Umum ke profil hanya OWNER dengan konfirmasi dan audit log; histori transaksi dan snapshot lama tidak ditulis ulang. KASIR dapat mencari/melihat daftar aktif untuk kebutuhan transaksi POS (T09).

### 4.16 Promosi dan Loyalitas (MVP Lanjutan)
- OWNER mengelola periode, sasaran produk/aroma, syarat minimum, kuota, benefit, prioritas, dan kebijakan kombinasi.
- KASIR hanya melihat manfaat yang diterapkan otomatis; tidak memilih atau mengubah promosi.
- Ringkasan menampilkan poin, kunjungan, hadiah, penukaran, dan histori ledger; saldo tidak dapat diedit langsung.

### 4.17 Stock Opname dan Pengeluaran Non-Penjualan (MVP Lanjutan)
- Form opname menampilkan snapshot stok sistem saat mulai dan input jumlah fisik per item.
- Selisih ditampilkan sebagai variance; tidak langsung mengubah stok.
- OWNER meninjau hasil, melihat pergerakan ledger setelah snapshot, lalu menyetujui/menolak koreksi.
- Form pengeluaran non-sale meminta kategori, kuantitas, alasan rinci, dan persetujuan OWNER sebelum ledger OUT diposting.

### 4.18 Laporan dan Analisis (MVP Lanjutan)
- OWNER-only: penjualan kotor, diskon, refund, penjualan bersih, HPP, laba kotor, biaya operasional, laba operasional, dan laporan stok.
- Filter tanggal/periode dan detail drill-down ke transaksi, batch, ledger, atau biaya sumber.
- Analisis aroma terlaris/lambat, stok berlebih/kedaluwarsa, rekomendasi pembelian ulang, dan nilai modal tertahan sesuai data tersedia.
- CASHIER tidak melihat laporan keuangan, HPP, harga modal, atau nilai persediaan.

### 4.19 Perfume Blend Assistant (MVP Lanjutan)
- Pilih dua atau lebih aroma dari katalog dengan notes terstruktur.
- Tampilkan eksplorasi komposisi sebagai saran eksperimen, bukan jaminan hasil atau keselamatan.
- Formula dapat disimpan per pelanggan, diberi versi, catatan uji, dan dibuka ulang.

### 4.20 Essential Oil Assistant (MVP Lanjutan)
- Form bahan essential oil, sumber data, data keselamatan, tujuan penggunaan, dan komposisi.
- Tampilkan kalkulasi kebutuhan volume, catatan, serta peringatan jika data keselamatan/sumber belum lengkap.
- Formula tersimpan berversi dan dapat digunakan ulang; tidak menampilkan klaim medis/terapeutik atau jaminan aman.
- Modul dapat diaktif/nonaktifkan OWNER.

### 4.21 Platform Administrator App (aplikasi terpisah)
- Bukan bagian navigasi POS dan bukan layar OWNER toko.
- Konsep layar minimum: dashboard platform, registry produk, registry tenant, paket/plan, perangkat, payment ledger, license issuance, QR request/response, audit, dan ekspor.
- Database, login admin, kunci signing, dan distribusi APK terpisah dari POS. Detail implementasi mengikuti Architecture dan task/repository terpisah.

## 5. Komponen UI Standar

Buat komponen reusable untuk:
- AppShell dan navigasi berbasis role.
- TopAppBar, NavigationBar/NavigationRail.
- Primary/Secondary/Destructive button.
- SearchField dan filter chip.
- DataCard, SummaryCard, ListRow.
- FormField, numeric ml input, currency input.
- StatusChip dan inline validation.
- EmptyState, LoadingState, ErrorState, OfflineBanner.
- ConfirmationDialog dan PIN authorization dialog.
- Checkout summary dan payment method row.
- Snackbar/toast untuk hasil operasi singkat.

Komponen tidak boleh memuat aturan bisnis penting yang hanya berjalan di UI.

## 6. Loading, Empty, Error, dan Offline State

### Loading
- Gunakan progress indicator dekat area yang sedang dimuat.
- Hindari spinner layar penuh untuk operasi lokal singkat.
- Untuk pencarian, gunakan debounce yang wajar dan tampilkan hasil lokal dengan cepat.
- Tombol aksi yang sedang memproses harus disabled untuk mencegah submit ganda.

### Empty
- Jelaskan apa yang belum tersedia.
- Berikan satu tindakan relevan, misalnya tambah katalog lokal atau buat pembelian pertama, jika role berhak.
- Jangan gunakan data contoh/dummy sebagai data operasional.

### Error
- Bahasa singkat dan dapat ditindaklanjuti.
- Bedakan validasi input, izin ditolak, stok tidak cukup, lisensi terkunci, database gagal, dan perangkat eksternal gagal.
- Jangan menampilkan stack trace, SQL, PIN hash, token, signature, atau secret.

### Offline
- Tampilkan indikator offline yang konsisten namun tidak menghalangi transaksi lokal yang sah.
- Fitur lokal tetap dapat dipakai sesuai entitlement terakhir yang valid.
- Fitur yang membutuhkan koneksi harus menjelaskan bahwa koneksi belum tersedia.
- Jangan menyatakan sinkronisasi/validasi server berhasil saat offline.

## 7. Aksesibilitas dan Kinerja

- Semua aksi penting dapat dijangkau dengan satu tangan pada HP.
- Ukuran teks dapat dibaca; jangan mengandalkan warna saja.
- Mendukung font scaling Android tanpa clipping.
- Hindari memuat seluruh katalog besar ke memori sekaligus; gunakan query/paging lokal yang sesuai.
- Pencarian harus memanfaatkan index/strategi pencarian yang ditetapkan arsitektur.
- Hindari animasi berat, blur besar, video, dan gambar dekoratif yang tidak diperlukan.
- Perubahan layar tidak boleh memicu query besar berulang tanpa kebutuhan.
- UI harus tetap responsif pada perangkat target RAM 4 GB.

## 8. Batas Scope

- Tidak membuat layar fitur yang belum termasuk MVP pada PRD.
- Tidak membuat dashboard analitik lanjutan, CRM lengkap, promosi kompleks, sinkronisasi cloud, atau marketplace.
- Fitur MVP Lanjutan ditampilkan hanya saat modul tersebut masuk roadmap implementasi.
- Detail visual dapat disempurnakan selama implementasi tanpa mengubah alur bisnis, aturan akses, atau kontrak data.

## 9. Status

Dokumen ini menetapkan standar pengalaman UI profesional modern dan wireframe tekstual untuk modul POS sesuai PRD. Detail implementasi Compose, komponen, dan navigasi akan dikerjakan bertahap mengikuti Roadmap. Dokumen belum menjadi izin mulai coding.

## Keputusan UI Tambahan — Dashboard dan Pengelolaan Harga

### Beranda bersama OWNER/KASIR
- Satu layout dashboard untuk kedua role; isi kartu, data sensitif, dan shortcut mengikuti permission.
- Ringkasan menampilkan penjualan hari ini, penjualan bulan ini, dan jumlah transaksi dari data aktual.
- Performa aroma menampilkan aroma terlaris dan paling sedikit terjual pada periode terpilih, beserta volume bibit terjual.
- Area operasional menampilkan transaksi terakhir dan peringatan stok/bahan.
- Shortcut: Transaksi Baru, Laporan, Riwayat, Katalog, Pelanggan, dan Inventori. Hanya modul tersedia/terotorisasi yang aktif.
- Kartu HPP, laba, pengeluaran, nilai persediaan, dan laporan keuangan hanya tampil untuk OWNER.
- Tanpa transaksi/data, tampilkan empty state; jangan tampilkan angka contoh/grafik palsu atau katalog kosong sebagai satu-satunya isi Beranda.
- Prioritaskan ringkasan dan shortcut di bagian atas; konten lain dapat digulir.

### Katalog dan form
- Daftar katalog mempertahankan seluruh data standar yang akhirnya disepakati; di HP boleh memakai list/card dengan detail yang dapat dibuka.
- Form tambah parfum lokal mengikuti standar katalog setelah pembahasan kolom selesai, ditambah field operasional lokal yang relevan. Jangan mengarang atau mengunci daftar kolom sebelum keputusan final.
- ID PMTX dan UUID tidak ditampilkan pada daftar, detail, atau form.
- Setelah aktivasi pilihan, tampilkan shortcut/status Harga Belum Diatur beserta jumlah item.
- Halaman Harga Belum Diatur menampilkan nama parfum dan harga/ml; OWNER dapat mengisi individual atau massal. KASIR tidak dapat mengubah harga.
- Item tanpa harga valid tidak dapat dipilih pada transaksi.
- Pengaturan cuci botol/metanol tetap di pengaturan operasional, bukan produk/item jual katalog.

## Addendum — UI Katalog Pusat dan Operasional Toko

Ketentuan ini menggantikan desain lama yang menampilkan 14 kolom, alias/nama tampilan, atau tahun rilis sebagai kebutuhan katalog.

- Daftar/pencarian katalog pusat menggunakan informasi: PMTX (kode internal; tidak ditampilkan kepada pengguna), Brand, Nama Parfum, Gender, Karakter/Keluarga Aroma, Top/Middle/Base Notes, Keseluruhan Notes, Rekomendasi Musim, dan Waktu Pemakaian.
- PMTX dan UUID tidak ditampilkan di UI kasir/pemilik. Tidak ada kolom alias atau nama tampilan lokal pada form standar MVP.
- Katalog pusat bersifat read-only; alur pengguna adalah mencari, melihat detail, lalu mengaktifkan/nonaktifkan pilihan tenant.
- Setelah aktivasi, item tanpa harga bibit/ml valid tampil pada halaman/daftar `Harga Belum Diatur`. Ini adalah filter, bukan entri duplikat.
- OWNER dapat mengisi harga per ml untuk satu item atau beberapa item terpilih; setelah harga massal, setiap item tetap dapat diedit sendiri. KASIR tidak dapat mengubah harga.
- Item dengan harga NULL/kosong tidak dapat dipilih untuk transaksi. UI harus memberi alasan yang jelas dan mengarahkan OWNER ke pengaturan harga.
- Stok, supplier/pembelian, dan resep dikelola melalui modul operasional masing-masing, bukan kolom pada katalog pusat. Supplier ditampilkan dalam konteks riwayat pembelian/penerimaan.
- Empty/loading/error state katalog dan harga harus menggunakan data lokal nyata; tidak ada data dummy.

## Addendum — UI Katalog Tertanam T15

Ketentuan ini menggantikan alur download/progress download terdahulu.

- Halaman Katalog Pusat hanya dapat dibuka OWNER dengan entitlement Premium aktif. Dataset sudah tertanam; jangan tampilkan tombol download, progres download, status belum diunduh, atau ketergantungan internet.
- OWNER dapat mencari/meninjau seluruh record asset read-only, lalu mengaktifkan atau menonaktifkan pilihan untuk tenant saat ini. Tampilkan status pilihan dengan jelas.
- Katalog Aktif Toko/POS hanya menampilkan item pusat yang dipilih tenant, entitlement Premium aktif, status operasional aktif, dan harga/ml valid.
- Item terpilih tanpa harga/ml valid ditampilkan pada Harga Belum Diatur; OWNER dapat mengisi harga individual atau massal.
- Saat Premium kedaluwarsa, tampilkan status akses terkunci. Pilihan tidak hilang dan tidak dapat diubah saat terkunci. Item pusat tidak muncul pada pencarian POS; katalog lokal tetap berjalan sesuai paket.
- Setelah Premium aktif kembali, pilihan tersimpan otomatis aktif lagi tanpa proses impor/download.
- Kasir tidak melihat halaman pengelolaan katalog pusat dan tidak dapat mengubah pilihan, harga, atau status.

## Addendum — Struktur Navigasi Kategori Menu Lainnya

Halaman bottom navigation **Lainnya** disederhanakan menjadi navigasi dua tingkat agar ringkas, mudah dipindai pada layar HP maupun tablet, dan tidak menumpuk seluruh pengaturan dalam satu halaman panjang.

### Halaman Utama Lainnya
Menampilkan **hanya** 7 kategori pengaturan dengan ikon, judul, deskripsi singkat, dan indikator buka:
1. **Pengaturan Toko**: Profil Toko & Pengaturan Struk, Status Lisensi & Hak Akses, Aktivasi / Perpanjang QR, dan Backup & Restore Data.
2. **Karyawan & Hak Akses**: satu entri **Pengguna & Hak Akses** untuk pengelolaan akun kasir, PIN individual, ubah nama, reset PIN, status aktif/nonaktif, dan izin individual.
3. **Produk & Racikan**: Katalog & Harga Jual, Katalog Pusat Premium, Harga Belum Diatur, dan Resep Racikan.
4. **Transaksi & Layanan**: Diskon Dasar (OWNER), Cuci Botol Gratis (T07), dan Sesi Kas Kasir (T10). Layanan berbayar **Layanan Cuci Botol Metanol** dihapus dari menu ini maupun dari layar Katalog.
5. **Manajemen Stok**: hub tunggal **Manajemen Stok** (`Tambah Stok`, `Riwayat Pembelian`, `Saldo & Batch` FIFO, dan `Riwayat Stok`), ditambah `Penyesuaian Stok`, `Stock Opname`, dan `Pengeluaran Non-Penjualan`. Menu terpisah `Catat Pembelian` dihapus agar penambahan stok dilakukan langsung dari `Manajemen Stok → Tambah Stok → Form Pembelian → Konfirmasi`. Halaman **Katalog** hanya mengelola identitas & informasi produk tanpa aksi pembelian atau penambahan stok.
6. **Laporan**: Laporan Keuangan & Stok.
7. **Tampilan Aplikasi**: pilihan tema Light, Dark, dan System.

Tombol **Keluar dari Sesi** ditempatkan terpisah di bagian paling bawah Halaman Utama Lainnya (tidak masuk ke dalam kategori mana pun).

### Halaman Detail Kategori & Hak Akses
- Mengetuk kategori membuka halaman detail khusus yang hanya menampilkan pengaturan milik kategori tersebut beserta tombol Kembali di TopAppBar dan `BackHandler` untuk kembali ke Halaman Utama Lainnya.
- Membuka modul dari dalam kategori tetap menyimpan konteks kategori sehingga tombol Kembali dari sub-layar modul mengembalikan pengguna ke halaman detail kategori terkait, sedangkan mengetuk tab **Lainnya** pada bottom navigation/rail akan kembali ke Halaman Utama Lainnya.
- Entri `Pengguna & Hak Akses` tidak diduplikasi. Aturan akses `OWNER` dan `KASIR` tetap dipertahankan: fitur khusus `OWNER` tetap terlihat bagi `KASIR` dengan status terkunci (`Khusus Pemilik`) dan tidak memberi akses baru ke fitur terlarang.

## Addendum — Penyederhanaan Beranda, Form Tambah Pesanan Search-First, dan Filter Modal Katalog Pusat

- **Beranda (`WorkspaceBerandaScreen`):**
  - Beranda tidak lagi menampilkan kotak pencarian katalog, chip filter katalog, daftar kartu item katalog parfum, maupun bagian **Operasional Katalog & Harga** (ringkasan jumlah katalog, harga belum diatur, resep, dan stok).
  - Komponen Beranda nyata (**Ringkasan Penjualan**, peringatan lisensi, dan **Akses Cepat** termasuk pintasan menuju **Katalog Parfum** dan **Kelola Harga**) tetap dipertahankan dan berfungsi normal; fitur pengelolaan katalog lengkap tetap berada di menu `Katalog & Harga Jual`.
- **Form Tambah Pesanan (`AddCartItemDialog`):**
  - Saat dialog tambah pesanan dibuka, daftar seluruh parfum tidak langsung ditampilkan. Dialog menampilkan area pencarian (`UnifiedSearchFilterRow` dengan tombol **Filter** tersendiri) serta petunjuk singkat agar pengguna mencari parfum terlebih dahulu.
  - Hasil pilihan item katalog toko (mencakup parfum lokal beserta profil aroma/alias dan katalog pusat aktif berharga) hanya ditampilkan setelah kata kunci pencarian diisi.
  - Tombol **Filter** membuka bottom sheet kriteria yang relevan untuk pemilihan pesanan (`Urutkan`, `Jenis Produk & Parfum`, `Gender`, `Keluarga Aroma`) tanpa mengubah alur pemilihan jenis penjualan, input `ml`/`jumlah`, opsi cuci botol gratis, perhitungan harga, maupun checkout.
- **Katalog Pusat (`T15CentralCatalogScreen`):**
  - Seluruh daftar, baris, dan chip filter permanen (`Semua`, `Dipilih Toko`, `Belum Dipilih`, gender, waktu pemakaian, musim, keluarga aroma) dihilangkan dari area utama layar Katalog Pusat.
  - Area atas berfokus pada header informasi katalog dan baris pencarian berpasangan dengan tombol **Filter** (`UnifiedSearchFilterRow`). Seluruh kriteria filter Katalog Pusat tetap dipertahankan penuh di dalam modal bottom sheet (`CentralCatalogFilterBottomSheet`) yang hanya terbuka ketika tombol **Filter** ditekan.



## Addendum — UI CRM Lanjutan T19

### Profil pelanggan
- Tambahkan bagian/tab `Preferensi Aroma` pada detail profil: daftar preferensi, tipe (disukai/dihindari/keluarga/karakter/intensitas/konteks), pilihan produk opsional, nilai, dan waktu pembaruan.
- OWNER dapat tambah/ubah/hapus preferensi. KASIR hanya melihat informasi minimum yang relevan; tidak mengelola preferensi.
- Tambahkan bagian `Segmen`: daftar segmen yang diikuti pelanggan. OWNER dapat menambah/mengeluarkan pelanggan dari segmen.

### Pengelolaan segmen
- OWNER melihat daftar segmen aktif/nonaktif, membuat/mengubah, membuka anggota, menambah/mengeluarkan anggota, dan menonaktifkan segmen.
- Segmen kosong menampilkan empty state; tidak ada data dummy. Satu pelanggan boleh masuk beberapa segmen.

### Impor pelanggan
- OWNER memilih CSV/XLSX lokal → mapping kolom → preview beberapa baris → validasi per baris → konfirmasi impor.
- Ringkasan hasil menampilkan jumlah berhasil, gagal, dan duplikat. Daftar gagal menampilkan nomor baris, kode/alasan, dan aksi retry hanya untuk baris gagal.
- Nomor CST tidak dapat dimapping dari file. Consent pemasaran tidak dicentang otomatis.
- File rusak, format tidak didukung, ukuran/row limit terlampaui, atau permission file ditolak harus menampilkan pesan yang dapat ditindaklanjuti tanpa crash.

### Ekspor dan merge
- Ekspor tersedia hanya untuk OWNER, menampilkan konfirmasi data yang akan diekspor dan tujuan file melalui Android document picker/share flow.
- Merge: OWNER memilih profil utama, profil sumber, meninjau ringkasan relasi yang akan dipindah, mengisi alasan wajib, lalu konfirmasi eksplisit. Tampilkan hasil atau alasan penolakan; jangan menampilkan tombol merge kepada KASIR.

## Addendum T21 — Alur UI Perfume Blend Assistant

- Modul dapat dibuka dari navigasi/menu yang sesuai pola aplikasi yang sudah ada; jangan mengubah bottom navigation utama atau menambah tab baru.
- Daftar formula menampilkan nama formula, pelanggan, versi terbaru, dan waktu perubahan; sediakan empty state saat belum ada formula.
- Aksi Buat Formula membuka pencarian katalog fragrance yang tersedia untuk tenant. Pengguna memilih minimal dua aroma; tampilkan nama, brand, dan notes yang benar-benar tersedia. Jangan menampilkan notes rekaan untuk field kosong.
- Form komposisi menampilkan setiap aroma terpilih, input persentase integer, ringkasan total persentase, dan input volume target integer ml yang opsional. Total harus tepat 100%; tombol simpan nonaktif jika jumlah komponen kurang dari dua atau total tidak tepat 100%.
- Tampilkan volume hasil per komponen jika volume target diisi. Gunakan Largest Remainder agar jumlahnya tepat sama dengan volume target.
- Profil pelanggan wajib dipilih sebelum penyimpanan. Eksplorasi tanpa pelanggan hanya draft sementara; tampilkan alasan mengapa formula belum dapat disimpan.
- Detail formula menampilkan versi dan snapshot komposisi. Mengedit versi tersimpan menghasilkan versi baru; versi sebelumnya dapat dibuka.
- Loading, empty, validation, error, dan success state mengikuti komponen serta pola UI aplikasi yang sudah ada. Layout adaptif untuk HP/tablet dan target sentuh minimal 48 dp.
- Jangan menampilkan tombol checkout, harga, stok, pengurangan stok, klaim keselamatan, atau tombol AI generatif pada modul ini.


### 4.22 Essential Oil Assistant — Detail T22

1. **Pengaturan modul (OWNER-only):** toggle aktif/nonaktif. Saat nonaktif, entry point disembunyikan dan deep link/use case tetap ditolak.
2. **Daftar Bahan:** pencarian nama umum/botani/INCI, status aktif, indikator referensi (Lengkap, Belum Ditinjau, Konflik). Detail bahan menampilkan identitas yang benar-benar diinput.
3. **Detail Bahan & Referensi:** form identitas bahan dan daftar referensi keselamatan. Form referensi memuat jenis sumber, penerbit, judul, versi/tanggal terbit, tanggal ditinjau, locator halaman/bagian, URL opsional, status, dan catatan tinjau. Tampilkan label jelas bahwa status tinjau bukan sertifikasi aman.
4. **Daftar Formula:** nama, tipe (Blending/Layering), tujuan metadata, konteks paparan, status, versi terbaru, dan indikator peringatan.
5. **Editor Blending:** pilih minimal dua bahan berbeda; input persentase integer; total persentase terlihat dan harus tepat 100%. Volume target ml opsional; hasil kalkulasi komponen memakai Largest Remainder.
6. **Editor Layering:** pilih satu atau lebih bahan dan atur urutan lapisan. Jangan tampilkan input persentase atau kalkulasi volume campuran.
7. **Detail/riwayat versi:** tampilkan snapshot komposisi, urutan, metadata, sumber keselamatan, catatan, dan peringatan pada saat versi dibuat. Versi lama read-only.
8. **Peringatan:** banner non-dismissable saat bahan tanpa referensi, referensi belum ditinjau, metadata wajib tidak lengkap, atau ada konflik sumber. Jangan tampilkan label "Aman", "Direkomendasikan untuk kulit", atau klaim terapeutik.
9. **Empty/loading/error state:** daftar kosong menampilkan instruksi menambah bahan/formula; loading tidak mengunci navigasi; error database menampilkan pesan aman dan opsi coba lagi.
10. **Hak akses:** semua layar dan mutasi T22 OWNER-only pada MVP. KASIR tidak melihat menu, data, maupun detail formula.

 
## Addendum UI AI Fragrance Intelligence — 2026-12-26

### AI Perfume Blend (T21)
- Entry point dari Perfume Blend Assistant. Pengguna memilih tepat dua bibit parfum yang tersedia/berhak diakses.
- Tampilkan panel ringkas masing-masing parfum beserta notes asli yang tersedia (Top, Middle, Base, Overall). Field kosong ditandai "Data notes tidak tersedia", bukan diisi AI sebagai fakta.
- Input preferensi/karakter hasil yang diinginkan bersifat opsional.
- Tombol "Analisis dengan AI" hanya aktif jika dua parfum valid dipilih dan koneksi tersedia.
- Hasil memuat ringkasan kecocokan, beberapa opsi rasio, prediksi karakter aroma, alasan berbasis notes yang dikirim, dan keterbatasan data. Label jelas "Saran AI — perlu uji sampel".
- Pengguna memilih satu usulan untuk mengedit/menyimpan sebagai versi formula; tidak ada auto-save.

### AI Essential Oil Blend (T22)
- OWNER memilih bahan essential oil dari master lokal dan memasukkan preferensi aroma/tujuan eksperimen.
- Hasil AI memuat opsi formula, rasio, alasan berdasarkan metadata yang tersedia, informasi yang belum diketahui, dan peringatan referensi.
- Label "Saran eksperimen AI — bukan penilaian keamanan". Peringatan keselamatan tidak boleh disembunyikan/dismiss bila referensi tidak lengkap/konflik.
- Pengguna meninjau dan mengonfirmasi sebelum formula disimpan.

### State dan aksesibilitas
- State wajib tersedia: idle, validating, loading, success, empty/insufficient-data, offline, quota-exhausted, timeout, provider-error, invalid-response, entitlement-denied.
- Tampilkan pesan yang dapat ditindaklanjuti; jangan tampilkan stack trace, API key, token, atau respons mentah provider.
- Offline: tombol AI dinonaktifkan dengan penjelasan; pengguna tetap dapat membuka/mengedit formula tersimpan dan menggunakan kalkulasi lokal.
- AI result tidak boleh tampak seperti fakta katalog terverifikasi; pisahkan "Data sumber" dari "Interpretasi AI".

## Addendum UI/UX — AI Blend Assistant dan Local Fragrance Knowledge — 2026-12-26

### 4.19 Perfume Blend Assistant — revisi AI
- OWNER memilih tepat dua parfum berbeda dari katalog yang berhak diakses tenant.
- Tampilkan ringkasan nama, brand, dan notes yang benar-benar tersedia; field kosong ditandai "Data notes belum tersedia", tidak diisi otomatis.
- Aksi primer "Analisis dengan AI" hanya aktif saat dua item valid dipilih dan koneksi tersedia. Tampilkan state offline/Gateway gagal/kuota/timeout dengan tombol coba lagi; draft dan formula tersimpan tidak hilang.
- Hasil menampilkan ringkasan interaksi notes, opsi rasio dua bahan (total 100%), alasan, prediksi karakter sebagai inferensi, data yang kurang, ketidakpastian, dan disclaimer eksperimen.
- Jika Local Fragrance Knowledge Engine menemukan referensi IFF yang relevan dan legal untuk ditampilkan, tampilkan ringkasan sumber serta locator; bedakan jelas data referensi dari inferensi AI.
- Pengguna memilih dan mengonfirmasi satu opsi sebelum menyimpan versi formula. Tidak ada auto-save, perubahan katalog, atau efek ke POS.

### 4.20 Essential Oil Assistant — revisi AI
- OWNER memilih bahan essential oil yang akan dipertimbangkan; AI tidak boleh menambahkan bahan di luar pilihan.
- Tampilkan metadata dan status referensi keselamatan setiap bahan. Status INCOMPLETE/UNREVIEWED/CONFLICT memunculkan warning yang tidak disamarkan.
- Aksi "Analisis dengan AI" memerlukan internet; pencatatan bahan, referensi, formula dan riwayat tetap lokal/offline.
- Hasil menampilkan opsi blending, persentase integer total 100%, profil aroma, alasan, missing data, uncertainty, warning keselamatan, dan disclaimer eksperimen.
- Jangan tampilkan angka safe-dose, batas dermal/inhalasi, klaim aman, kontraindikasi, diagnosis, atau klaim terapi. UI tidak boleh memberi kesan bahwa formula telah dinyatakan aman.
- OWNER wajib mengonfirmasi sebelum menyimpan versi formula; hasil AI tidak otomatis menjadi formula.

### 4.22 Local Fragrance Compendium

- Tidak perlu layar pengelolaan Compendium untuk OWNER/KASIR pada MVP.
- Compendium fragrance orisinal milik proyek tersedia sebagai referensi lokal read-only; bukan dataset IFF atau salinan compendium pihak lain.
- Jika detail pengetahuan ditampilkan, pisahkan klaim, status verifikasi, dan evidence/provenance yang mendukungnya. Klaim CONFLICT/INCOMPLETE wajib terlihat sebagai belum pasti.
- Jangan tampilkan klaim aroma sebagai fakta terverifikasi jika evidence tidak mendukungnya. Deskripsi harus berasal dari konten orisinal yang hak penggunaan dan redistribusi offline-nya telah diperiksa.
- Tidak ada PDF viewer atau unduhan compendium di alur POS. Query dilakukan lokal secara lazy dan tidak boleh menahan startup, login, atau checkout.
