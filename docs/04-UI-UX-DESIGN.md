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

### 2.1 Palet warna baseline

| Token | Hex | Pemakaian |
|---|---|---|
| Brand Black | #111111 | Identitas utama, top bar, navigasi, teks/ikon utama |
| Brand Black Surface | #1B1B1B | Surface gelap, panel, bottom navigation |
| Brand Gold Bright | #FFC928 | Aksen merek, indikator aktif, ikon/garis penekanan, detail premium |
| Brand Gold Deep | #D99A00 | Gold untuk state pressed dan elemen yang perlu kontras lebih kuat |
| Background Light / Ivory | #F7F5EF | Latar tema terang bernuansa ivory hangat |
| Surface Light | #FFFFFF | Kartu, dialog, form |
| Header / Navigation Light | #F0E9DC | Header atas dan bottom navigation; warm sand agar menyatu dengan ivory tanpa menjadi putih polos |
| Navigation Selected Light | #F2E6C8 | Latar indikator menu aktif; teks/ikon memakai hitam atau Gold Deep sesuai kontras |
| Text Primary Light | #171717 | Teks utama tema terang |
| Text Secondary Light | #68645C | Label dan keterangan tema terang |
| Border Light | #E6E1D6 | Garis pemisah dan outline tema terang |
| Background Dark | #111111 | Latar tema gelap |
| Surface Dark | #1B1B1B | Kartu, dialog, dan panel tema gelap |
| Header / Navigation Dark | #211E17 | Header atas dan bottom navigation; charcoal hangat bernuansa bronze yang menyatu dengan background gelap |
| Navigation Selected Dark | #3A301C | Latar indikator menu aktif; ikon/label Bright Gold dengan kontras terjaga |
| Text Primary Dark | #F5F2EA | Teks utama tema gelap |
| Text Secondary Dark | #B9B3A6 | Label dan keterangan tema gelap |
| Border Dark | #39352D | Outline tema gelap |
| Success | #16865B | Status berhasil |
| Warning | #B7791F | Peringatan |
| Error | #C93636 | Error/destruktif |

**Arah merek wajib: hitam + gold, bukan biru tua.** Hapus penggunaan biru tua/biru terang sebagai warna brand, primary action, selected navigation, atau highlight. Pertahankan Light, Dark, dan System dengan pasangan identitas yang konsisten: tema terang **Ivory–Bright Gold–Black** (background #F7F5EF, surface #FFFFFF, teks #171717, aksen #FFC928/#D99A00); tema gelap **Black–Gold** (background #111111, surface #1B1B1B, teks #F5F2EA, aksen #FFC928/#D99A00). Keduanya harus terasa sebagai satu merek yang sama, bukan dua desain terpisah. Header dan bottom navigation tidak memakai putih murni/hitam permukaan yang kontras terpisah; gunakan token Header / Navigation masing-masing tema agar menyatu dengan area konten.

Gold Bright #FFC928 menjadi aksen utama yang lebih terang dan hidup, bukan gold pucat. Gold Deep #D99A00 dipakai untuk teks/ikon kecil di latar terang dan pressed state. Gold tetap aksen terarah, bukan warna semua permukaan atau semua teks. Gunakan gold terang untuk indikator navigasi aktif, garis/ikon penekanan, badge premium, dan CTA utama terpilih. Pada tema terang, gunakan Gold Deep untuk teks/ikon kecil agar kontras cukup; pada tombol ber-background Gold Bright gunakan teks hitam. Tombol utama dapat memakai latar hitam dengan teks gold/putih atau latar gold dengan teks hitam; pilih berdasarkan kontras dan hierarki. Jangan membuat semua tombol gold.

Jangan gunakan gold untuk teks kecil di atas latar putih jika kontras tidak memadai. Jangan mengubah warna status Success/Warning/Error menjadi gold; status tetap memiliki warna semantik sendiri dan selalu disertai teks/ikon. Jangan memakai efek glow/blur berat atau gradien metalik; kesan menyala berasal dari warna gold yang lebih cerah dan kontras kuat, bukan efek dekoratif. Hasil harus terasa premium, bersih, modern, dan mudah dibaca.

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
7. Tampilan diuji pada perangkat fisik dan tidak terpotong saat keyboard terbuka/font scaling meningkat.

### 2.6 Identitas Visual Hitam–Gold (WAJIB)

- Seluruh workspace dan layar operasional mengikuti pasangan tema pada bagian 2.1: **Light = Ivory–Bright Gold–Black** dan **Dark = Black–Gold**; warna biru tua sebelumnya tidak boleh tersisa sebagai warna brand/aksi utama.
- Warna brand harus konsisten pada onboarding, login, Beranda, bottom navigation, Lainnya, katalog, form, dialog, dan layar transaksi.
- Header atas dan bottom navigation memakai surface hangat khusus: Light #F0E9DC dan Dark #211E17. Keduanya harus terasa menyatu dengan area tengah, bukan bidang putih/hitam terpisah.
- Bottom navigation memakai warna dasar yang sama dengan header. Gunakan divider tipis saja bila pemisahan diperlukan; hindari shadow tebal atau garis kontras keras.
- Selected navigation memakai latar indikator Light #F2E6C8 / Dark #3A301C, dengan ikon dan label aktif berkontras tinggi. Bright Gold #FFC928 menjadi aksen aktif terutama pada tema gelap; jangan mewarnai seluruh bottom bar dengan gold.
- State nonaktif memakai warna netral sekunder yang tetap terbaca, bukan abu-abu terlalu pucat. Menu disabled harus jelas berbeda dari menu aktif tanpa tampak rusak.
- Gunakan hitam/charcoal sebagai anchor visual dan gold sebagai aksen premium terukur. Jaga ruang kosong, hierarki, dan keterbacaan; bukan sekadar mengganti semua elemen biru menjadi gold.
- Uji kontras pada tema terang dan gelap, termasuk teks tombol, ikon, chip, badge, field focus, disabled state, dan selected state.

### 2.7 Penerapan Tema Sejak Pembukaan Aplikasi (WAJIB)

- Theme resolver dan design tokens harus tersedia sebelum layar aplikasi pertama dirender; hindari flash of unthemed content atau kilatan warna biru/default.
- Splash/launch, loading awal, onboarding, registrasi toko, setup OWNER, login, aktivasi QR/lisensi, dan workspace memakai sistem warna yang sama. Layar yang belum memiliki akses ke preferensi tersimpan tetap memakai fallback brand yang sesuai System, bukan warna default framework.
- Preferensi tema Light/Dark/System disimpan secara lokal. Instalasi baru memakai System sebagai default; bila preferensi sudah ada, terapkan sebelum UI utama tampil.
- Light menggunakan Ivory #F7F5EF, surface kartu #FFFFFF, header/bottom navigation #F0E9DC, selected navigation #F2E6C8, teks #171717, aksen Bright Gold #FFC928 dan Gold Deep #D99A00. Dark menggunakan Black #111111, surface kartu #1B1B1B, header/bottom navigation #211E17, selected navigation #3A301C, teks #F5F2EA, aksen Bright Gold #FFC928 dan Gold Deep #D99A00 yang sama.
- Header dan bottom navigation harus memakai token warna yang sama pada seluruh layar workspace. Hindari hardcoded putih/hitam pada komponen top bar/navigation jika menyebabkan bidang terpisah dari konten.
- Jangan membuat halaman onboarding/aktivasi dengan palet terpisah. Komponen form, field focus, tombol, progress, dialog, status, dan navigasi mengikuti Material color scheme/token yang sama.
- Perubahan tema tidak boleh mengubah alur onboarding, autentikasi, lisensi, data, atau izin. Pastikan status Success/Warning/Error tetap semantik dan kontras semua teks memenuhi aksesibilitas.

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
3. Filter/hasil pencarian berdasarkan nama, brand, alias, deskripsi, family, Top/Middle/Base/Overall Notes sesuai data katalog.
4. Setiap hasil menampilkan nama aroma, brand bila tersedia, informasi pembeda yang relevan, dan status aktif.
5. Alias hanya mengarahkan ke identitas aroma yang sama; jangan menampilkan alias sebagai produk duplikat.
6. Hasil kosong menjelaskan kata kunci tidak ditemukan dan menyediakan cara memperbaiki pencarian. Tidak boleh otomatis membuat aroma baru.
7. Saat offline, pencarian memakai data lokal yang tersedia; jangan menampilkan hasil yang belum diunduh seolah tersedia.

### 4.5 Detail aroma dan konfigurasi item refill

- Identitas aroma dan informasi notes yang tersedia.
- Harga jual per ml dan informasi lain yang boleh dilihat KASIR.
- Pemilihan resep OWNER yang aktif.
- Input kapasitas wadah dan volume aktual campuran dalam integer ml.
- Rincian hasil komposisi bahan dalam integer ml setelah largest remainder.
- Rincian harga komponen yang ditagihkan (bibit serta alkohol/DPG/fixative jika ditagihkan) dan total item.
- Opsi **Cuci Botol dengan Metanol** untuk setiap baris botol/refill, terpisah antarbotol; satu transaksi dapat memilih sebagian botol saja. Tampilkan takaran metanol tetap ml/botol dan harga layanan/botol sebagai informasi hanya-baca bagi KASIR, serta biaya layanan yang ditambahkan jika harga di atas 0.
- Pemakaian metanol dan ketersediaan stok harus divalidasi sebelum checkout; jika stok kurang, tampilkan jumlah kekurangan dan blokir seluruh checkout.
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
2. Diskon aktif diterapkan otomatis dari policy OWNER; kasir tidak memasukkan/memilih diskon manual.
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

- Tab/segmen Katalog Aktif Toko, pencarian katalog pusat (jika Premium), dan katalog lokal sesuai PRD.
- Katalog pusat read-only; tindakan yang tersedia hanya pilih/download ke katalog aktif toko.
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
- Penyesuaian stok wajib alasan dan otorisasi OWNER.
- Saldo stok berasal dari ledger; UI tidak menyediakan edit saldo langsung.

### 4.12 Kas, backup, lisensi, dan pengaturan

- Kas: sesi, saldo yang diharapkan, hitung fisik, selisih, dan riwayat movement.
- Backup: status backup terakhir, backup manual OWNER, ekspor, dan hasil verifikasi restore.
- Lisensi: paket, masa berlaku, status validasi, dan instruksi QR sesuai status.
- Pengaturan: profil toko, pengguna/hak akses, tema, dan preferensi yang benar-benar termasuk PRD.
- Konfigurasi OWNER untuk layanan Cuci Botol dengan Metanol: takaran tetap ml per botol dan harga layanan per botol. Nilai harga 0 berarti gratis. Takaran tidak mengikuti kapasitas botol.

### 4.13 Diskon OWNER dan batas pemakaian bahan
- Layar Diskon OWNER: daftar policy, status aktif/periode, tipe nominal/persentase, nilai, syarat, dan form tambah/edit/nonaktif.
- KASIR tidak melihat menu pengaturan diskon dan tidak dapat memasukkan/memilih diskon manual; hasil diskon otomatis terlihat di keranjang/checkout.
- Pengaturan batas pemakaian: OWNER menetapkan batas integer ml per bahan untuk setiap sale line refill.
- Antrian persetujuan pemakaian: tampilkan bahan, volume yang diminta, batas, kasir, transaksi/cart terkait, dan aksi setujui/tolak dengan autentikasi OWNER.
- Status pending tidak mengurangi stok. Jika stok tidak cukup, checkout tetap ditolak meskipun batas pemakaian disetujui.

### 4.14 Katalog Pusat Premium (MVP Lanjutan)
- Search/filter nama, brand, alias, notes, keluarga aroma, dan keyword.
- Hasil sumber pusat selalu read-only; OWNER memilih entri untuk download selektif ke katalog aktif toko.
- Tampilkan status entitlement Premium dan progres download; jangan mengunduh seluruh katalog tanpa pilihan.
- Empty/error state membedakan tidak ditemukan, entitlement tidak aktif, dan data belum diunduh.

### 4.15 Pelanggan dan Member (MVP Lanjutan)
- Daftar dan pencarian member berdasarkan nomor, nama, dan WhatsApp; hasil menampilkan status aktif/nonaktif.
- Form profil memuat nomor member otomatis, nama, kontak opsional, preferensi, segmen, dan consent pemasaran WhatsApp terpisah (default tidak dicentang).
- Tampilkan riwayat transaksi, preferensi, program/loyalitas, dan audit perubahan sesuai hak akses.
- Penggabungan profil dan pengaitan transaksi anonim hanya OWNER dengan alasan/konfirmasi; histori tidak ditulis ulang.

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
