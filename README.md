# MEDICORE - Sistem Informasi Manajemen Klinik (Prototype)

Aplikasi desktop Java (Swing) berbasis OOP. **SQLite/JDBC (`medicare.db`) adalah sumber data utama**.
Data serialisasi dari versi lama hanya dibaca untuk migrasi satu kali dan tidak lagi digunakan sebagai fallback.

## Penyimpanan data
- **Database**: `medicare.db` di folder kerja aplikasi. Lokasi bisa diganti dengan
  `java -Dmedicore.db=/lokasi/medicare.db -jar ...`.
- Data disimpan otomatis setiap ada perubahan (pendaftaran, pemeriksaan, stok, pembayaran, kelola dokter, pengeluaran, dst).
- Saat pertama dijalankan (database belum berisi data) dibuat data awal: akun demo, dokter, dan obat.
- Untuk mengulang dari data awal: tutup aplikasi lalu gunakan database kosong yang baru.
- Database lama dimigrasikan otomatis: kolom/tabel baru ditambahkan **tanpa menghapus data**.
  Migrasi mencakup `obat.batas_minimal`, tabel `pengeluaran`, dan akun role `finance`.
- Jika ada berkas serialisasi dari versi lama, aplikasi mengimpornya ke database hanya saat database kosong;
  berkas sumber tetap tersimpan sebagai arsip. Kegagalan koneksi/penyimpanan SQLite tidak dialihkan diam-diam ke file.
- Foreign key SQLite diaktifkan pada setiap koneksi. Skema baru memiliki tabel master `poli` serta relasi
  kunjungan, pemeriksaan/resep, pembayaran, dan stok. Trigger referensial juga dipasang agar database lama
  yang tabelnya sudah terlanjur dibuat tanpa constraint tetap menolak referensi baru yang tidak valid.
- Password disimpan sebagai hash (PBKDF2 + salt), bukan teks biasa.
- Jalankan satu instance aplikasi saja pada satu waktu.

## Cara menjalankan
Prasyarat: JDK 17+ dan Maven.

```
mvn compile exec:java
# atau
mvn clean package
java -jar target/medicare-1.0-SNAPSHOT.jar
```

Di Apache NetBeans: File > Open Project > pilih folder proyek > Run.

## Akun demo
| Role     | Username | Password |
|----------|----------|----------|
| Admin    | admin    | admin123 |
| Dokter   | budi (Anak), rina (Ibu Hamil), hendra (THT), dewi (Gigi), sari / andi (Umum) | dokter123 |
| Apoteker | apoteker | apoteker123 |
| Kasir    | kasir    | kasir123 |
| Finance  | finance  | finance123 |

## Role dan tab
| Role | Tab |
|------|-----|
| Admin | Pendaftaran Pasien, Jadwal & Pengganti Dokter, Kelola Dokter |
| Dokter | Pemeriksaan Pasien |
| Apoteker | Resep Masuk, Stok Obat |
| Kasir | Pembayaran, Riwayat Transaksi |
| Finance | Laporan Laba Rugi, Riwayat Transaksi, Pengeluaran |

Finance adalah role terpisah, bukan lagi tab di bawah Admin. Pemetaan tab ada di `ui/MainFrame.java`.

## Alur utama
1. **Admin**: input pasien (nama, alamat, no HP, NIK, keluhan) -> BPJS/Reguler -> pilih poli -> pilih dokter & jadwal
   -> simpan -> sistem memberi No. Rekam Medis dan No. Antrean. Status: `MENUNGGU_PEMERIKSAAN`.
   Dokter yang berhalangan hari ini tidak muncul di pilihan; dokter pengganti muncul.
2. **Dokter**: lihat antrean poli yang menjadi tugasnya hari ini -> panggil pasien -> isi diagnosis dan catatan
   -> tambah resep -> simpan. Status: `MENUNGGU_APOTEK`.
3. **Apoteker**: lihat resep -> cek stok. Jika stok tidak cukup, tampil peringatan. Stok ditambah lewat tab
   **Stok Obat**. Jika cukup, klik **Serahkan Obat**: stok berkurang, penyerahan dicatat, pasien pindah ke kasir.
   Status: `MENUNGGU_PEMBAYARAN`. **Cetak Etiket** menampilkan etiket obat pasien.
4. **Kasir**: pilih antrean -> rincian tagihan (jasa poli, obat, potongan BPJS) -> masukkan uang diterima
   -> kembalian dihitung langsung -> **Bayar dan Cetak Struk**. Status: `SELESAI`.
5. **Finance**: melihat laba rugi, seluruh transaksi, dan mencatat pengeluaran operasional.

## Stok Obat (apoteker)
- Tampilan dua kolom: tabel **Stok Obat** (kiri) dan form **Data Obat** (kanan).
- Tabel: `Nama obat`, `Satuan`, `Stok`, `Batas minimal`, `Harga`, `Status`, dengan pencarian langsung.
- Setiap obat punya **batas minimal sendiri** (`Obat.batasMinimal`, bawaan `Obat.BATAS_MENIPIS` = 20).
  Data awal memakai batas berbeda per obat, mis. Paracetamol 50, Amoxicillin 50, Antasida 15, Dekongestan 10.
- Status: **Cukup** (di atas batas), **Menipis** (di bawah/sama dengan batas), **Habis** (stok 0).
- Peringatan muncul saat apoteker login, sebagai spanduk di tab Resep Masuk/Stok Obat, dan setelah penyerahan
  obat bila stok menjadi menipis.
- **Obat Baru** mengosongkan form (kode `OB...` otomatis). **Hapus Obat** tetap tersedia meskipun tidak ada
  di rancangan PDF, selama obat tidak sedang dipakai resep yang menunggu apotek.

## Kasir dan riwayat
- **Pembayaran**: kartu antrean di kiri, rincian tagihan dan form pembayaran di kanan. Input uang menerima
  angka dengan/tanpa pemisah; kembalian dihitung langsung.
- **Riwayat Transaksi**: pencarian nama/No. RM, filter rentang tanggal (Filter/Semua), ekspor CSV dan PDF (OpenPDF 1.3.30), ringkasan transaksi hari ini, tabel transaksi,
  dan tautan **Cetak ulang**.
- **Void** tetap tersedia lewat klik kanan pada baris tabel -> **Batalkan transaksi (Void)**. Stok obat pada
  resep transaksi yang dibatalkan otomatis dikembalikan.

## Finance
- **Laporan Laba Rugi** (`LaporanLabaRugiPanel`): pemilih periode Mingguan/Bulanan/Tahunan, empat kartu KPI
  (pemasukan, pengeluaran, laba bersih, transaksi selesai), grafik arus kas harian, ringkasan laba rugi per
  kategori, dan **Ekspor PDF**.
- **Riwayat Transaksi** (`FinanceRiwayatPanel`): seluruh transaksi kasir dengan pencarian, rentang tanggal,
  ringkasan jumlah/total, tabel, dan ekspor PDF.
- **Pengeluaran** (`PengeluaranPanel`): filter tanggal, total pengeluaran periode, tabel pengeluaran, dan form
  catat pengeluaran (tanggal, kategori, keterangan, jumlah).
- Pengeluaran disimpan di tabel SQLite `pengeluaran` melalui `Pengeluaran`/`KategoriPengeluaran` dan
  `FinanceService`. Nilainya langsung mengurangi laba bersih di Laporan Laba Rugi.
- Ekspor PDF memakai `ui/EksporPdf.java`, penulis PDF minimal tanpa pustaka tambahan.

## Kelola dokter dan jadwal
- **Kelola Dokter**: tambah dokter baru beserta akun login (username dibuat otomatis dari nama, password awal
  `dokter123`), ubah data, hapus dokter, dan tautan **Reset password akun dokter**.
- Dokter tidak bisa dihapus bila masih ada pasien menunggu di poli itu dan tidak ada dokter lain yang bertugas.
- **Jadwal & Pengganti Dokter**: pilih dokter yang berhalangan, pilih pengganti dari poli yang sama, tentukan
  tanggal dan alasan. Pada tanggal itu dokter asal tidak muncul di pendaftaran dan pengganti mengambil antreannya.
  Penggantian bisa dibatalkan.

## Lupa password & tampilkan password
- Ikon mata pada kolom password (login, lupa password, tambah dokter, reset password dokter) untuk
  menampilkan/menyembunyikan password. Komponennya `ui/KolomPassword.java`.
- **Lupa password** di halaman login untuk dokter, apoteker, dan kasir: isi username + NIK terdaftar, lalu buat
  password baru (min. 6 karakter).
- NIK apoteker demo `3301000000000007`, kasir `3301000000000008`, finance `3301000000000009`;
  NIK dokter demo `3301000000000001` s.d. `...06`.
- Setelah 5 kali gagal, username dikunci 5 menit. Akun Admin tidak memakai fitur ini.
- Pesan gagal diseragamkan ("Username atau NIK tidak cocok") agar tidak membocorkan username yang ada.

## Harga obat & potongan BPJS
- Tab Stok Obat dan resep menampilkan **harga asli** obat. Potongan dihitung di kasir.
- Rincian kasir/struk: tarif layanan, tiap obat (harga asli), subtotal, potongan BPJS, lalu total tagihan.
- Pasien reguler tidak mendapat baris potongan.
- Besar potongan diatur di `PasienBPJS.PERSEN_DITANGGUNG` (sekarang 100 = seluruhnya ditanggung BPJS, tagihan Rp0).

## Perbaikan visual
- **Login terpusat**: blok logo dan kartu masuk disusun sebagai satu kelompok yang dipusatkan tepat di
  tengah jendela (`LoginFrame.buatIsiTengah`), logo beserta daftar fitur juga dipusatkan di kolomnya
  masing-masing, dan tinggi kartu mengikuti isinya agar tidak terpotong.
- **Scroll touchpad**: panel tab dibungkus `JScrollPane` dengan unit scroll 24 px. Tabel/daftar di dalam halaman
  memakai `UiUtil.teruskanGulirDiUjung`/`teruskanRoda`, sehingga saat tabel mentok roda mouse melanjutkan
  menggulir halaman. Halaman Apoteker bisa digulir halus tanpa harus menarik scrollbar.
- **Tab aktif**: teks tab (termasuk pil biru) diukur dan dipusatkan memakai `getTabBounds` serta metrik font
  bold 13.5f, jadi tidak lagi bergeser ke kiri/kanan.
- **Login tanpa halo putih**: huruf seperti `d`, `e`, dan `a` tidak lagi memiliki inti/halo putih. Rendering
  memakai grayscale text anti-aliasing (`awt.useSystemAAFontSettings=gasp`) yang dipasang global.
- **Logo**: counter putih pada wordmark PNG dibuat transparan dengan memproses piksel near-white di `ui/Logo.java`.
  File asli tetap disimpan sebagai cadangan.
- **Harga**: `KlinikService.rupiah` menampilkan rupiah tanpa sen, mis. `Rp 2.500`.
- **Tabel**: kolom angka (tagihan/total/jumlah) rata kanan lewat `UiUtil.kanan`; status memakai lencana berwarna.

## Struktur paket
- `model`: Orang, Pasien (abstract), PasienBPJS/PasienReguler, Dokter, User, Role, Poli, Obat, ItemResep,
  Resep, Pemeriksaan, Kunjungan (+ Status), Pembayaran, MetodeBayar, PenggantianDokter, RiwayatStok,
  KategoriPengeluaran, Pengeluaran.
- `service`: `KlinikService` sebagai pintu depan, lalu `AuthService`, `DokterService`, `PendaftaranService`,
  `PemeriksaanService`, `ObatService`, `KasirService`, dan `FinanceService`; `DataKlinik`, `DataAwalKlinik`,
  `KonteksKlinik`.
- `db`: `KoneksiDatabase` (koneksi + migrasi skema SQLite), `PenyimpananData` (pilihan database/file),
  `PenyimpananDatabase` (muat data & penyimpanan awal/migrasi), DAO per tabel: `ObatDAO`, `RiwayatStokDAO`,
  `TransaksiDAO`, `KunjunganDAO`, `PasienDAO`, `DokterDAO`, `UserDAO`, `PemeriksaanDAO`, `PengeluaranDAO`,
  `PenggantianDokterDAO`, `CounterDb`.
  Setiap perubahan saat aplikasi berjalan ditulis lewat DAO khusus tabelnya; setelah itu hanya file cadangan
  yang diperbarui (`simpanBerkas`), sehingga SQLite tidak ditulis dua kali. Penyimpanan snapshot penuh hanya
  dipakai saat membuat data awal dan migrasi file lama.
- `db`: `KoneksiDatabase` (koneksi + migrasi skema SQLite), `PenyimpananData` (sumber data SQLite dan migrasi legacy),
  `PenyimpananDatabase` (simpan/muat seluruh data), DAO per tabel: `ObatDAO`, `RiwayatStokDAO`,
  `TransaksiDAO`, `KunjunganDAO`, `PasienDAO`, `DokterDAO`, `CounterDb`.
- `ui`: LoginFrame, MainFrame, AdminPanel, DokterPanel, ApotekPanel, StokObatPanel, KasirPanel, RiwayatPanel,
  JadwalDokterPanel, KelolaDokterPanel, LaporanLabaRugiPanel, FinanceRiwayatPanel, PengeluaranPanel.
- Ringkasan di panel pendaftaran menampilkan jumlah kunjungan BPJS/Reguler dan pendapatan Reguler dari agregasi SQL.
- Helper UI: `Tema`, `UiUtil`, `PanelKaca`, `LatarKaca`, `KolomTanggal`, `KolomPassword`, `EksporPdf`, `Logo`.

## Konsep OOP
- Inheritance: `Pasien`/`Dokter` extends `Orang`; `PasienBPJS`/`PasienReguler` extends `Pasien`.
- Polymorphism: `hitungBiaya()` - BPJS ditanggung (Rp0), Reguler bayar penuh.
- Encapsulation: atribut private + getter/setter; perubahan status lewat service.
- Abstract class: `Pasien`.
- Enum: `Poli`, `Role`, `Kunjungan.Status`, `MetodeBayar`, `KategoriPengeluaran`.

## Tema dan build
- Seluruh gaya ada di `ui/Tema.java` (warna, font, tombol, tab, tabel, form), dipasang sekali lewat
  `Tema.install()` di `Main`.
- Tombol: tinggi 38 px, sudut 10 px. Utama (biru) untuk aksi pokok; `Tema.sekunder(btn)` putih berbingkai;
  `Tema.bahaya(btn)` bingkai merah untuk hapus/batal.
- `mvn compile` dipakai sebagai pemeriksaan build. `target/classes` ikut diperbarui saat compile.

## Demo dan pengujian tampilan
- `SeedDemo` (harness sementara) mengisi salinan database dengan 6 kunjungan dan 6 pengeluaran agar semua
  halaman punya isi saat tangkapan layar. Seed dilewati bila data pengeluaran sudah ada.
- `Capture` (harness sementara) membuka setiap role dan setiap tab, lalu menyimpan tangkapan layar pada
  1400×840 dan 1100×640. Database demo dipakai lewat `-Dmedicore.db=<salinan>` sehingga database asli tidak berubah.
