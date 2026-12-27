# Laporan Pengujian & Debugging — MediCare

**Mata Kuliah:** Pemrograman Berbasis Objek  
**Tahap:** Pertemuan 13 — Pengujian & Debugging  
**Tanggal pengujian:** 25–26 Desember 2026  
**Commit dasar:** `ef60507` (`origin/main` setelah revert PR #7) + perubahan lokal (belum di-commit)

---

## 1. Ringkasan Hasil

| Jenis Pengujian | Alat / Berkas | Hasil |
|---|---|---|
| Black-Box Testing | `src/test/java/com/medicare/UjiBlackBox.java` (12 skenario) | **12 skenario, 209 cek lolos, 0 gagal** |
| White-Box Testing (Unit Test) | `src/test/java/com/medicare/service/KasirServiceTest.java` (JUnit 5) | **5 tes, 0 gagal, 0 error** (`mvn test` → BUILD SUCCESS) |
| Regresi Keamanan | `src/test/java/com/medicare/UjiKeamanan.java` (19 cek) | **19 lolos, 0 gagal** |
| Bug nyata yang ditemukan & diperbaiki | lihat Bagian 5 | **7 bug** (termasuk bug pembatalan transaksi dari tahap sebelumnya) |
| Tabel pengujian per test case | `docs/TABEL_PENGUJIAN.md` / `.html` / `.csv` + `UjiTabelBlackBox.java` | **83 test case (TC01-TC83): 83 LOLOS, 0 GAGAL** |
| Pengujian Manual Web | `medicare-web` (Spring Boot) - 38 skenario `WEB-01`-`WEB-38`; tabel skenario di bagian akhir `docs/TABEL_PENGUJIAN.docx` (satu file Word dengan 83 TC desktop) | **38 skenario: 38 LOLOS, 0 GAGAL** |

Semua pengujian desktop berjalan di **database SQLite baru di folder sementara** (properti `medicore.db` dan `medicore.data` diarahkan ke folder temp sebelum `new KlinikService()`). File `medicare.db` proyek **tidak dibaca dan tidak diubah** oleh pengujian. Pengujian manual web juga memakai **database sementara terpisah** (`MEDICARE_DB` diarahkan ke folder temp) dan instance web sendiri di port 18081; `medicare.db` proyek dan web yang berjalan di port 8080 tidak disentuh.

---

## 2. Lingkungan Pengujian

- JDK 17 (`D:\Users\T14s\Apache NetBeans\jdk`)
- Maven (`D:\Users\T14s\Apache NetBeans\java\maven\bin\mvn.cmd`)
- Library: SQLite JDBC 3.45.1.0, SLF4J 1.7.36, OpenPDF 1.3.30, JUnit Jupiter 5.10.2 + Maven Surefire 3.2.5 (`pom.xml`)
- Aplikasi selalu dipanggil lewat **pintu depan `KlinikService`** (lapisan Service), sama seperti yang dipakai tampilan Swing.

### Cara menjalankan ulang

```powershell
$proj = "D:\PBO\Projek UAS\Medicare_1.0"
$env:JAVA_HOME = "D:\Users\T14s\Apache NetBeans\jdk"
$mvn = "D:\Users\T14s\Apache NetBeans\java\maven\bin\mvn.cmd"

# White-Box (JUnit 5)
& $mvn -f "$proj\pom.xml" test

# Black-Box & Keamanan (runner mandiri, JVM terpisah)
& $mvn -f "$proj\pom.xml" test-compile
$cp = "$proj\target\classes;$proj\target\test-classes;" +
      "$env:USERPROFILE\.m2\repository\org\xerial\sqlite-jdbc\3.45.1.0\sqlite-jdbc-3.45.1.0.jar;" +
      "$env:USERPROFILE\.m2\repository\org\slf4j\slf4j-api\1.7.36\slf4j-api-1.7.36.jar;" +
      "$env:USERPROFILE\.m2\repository\com\github\librepdf\openpdf\1.3.30\openpdf-1.3.30.jar"
& "$env:JAVA_HOME\bin\java.exe" -cp $cp com.medicare.UjiBlackBox
& "$env:JAVA_HOME\bin\java.exe" -cp $cp com.medicare.UjiKeamanan

# Tabel 83 test case (opsional, output juga dipakai untuk membuat docs/TABEL_PENGUJIAN.*)
& "$env:JAVA_HOME\bin\java.exe" -cp $cp com.medicare.UjiTabelBlackBox
```

> Runner Black-Box dan Keamanan harus dijalankan di JVM terpisah dari `mvn test` karena `KoneksiDatabase.DB_FILE_PATH` bersifat statis dan dibaca saat class pertama dimuat.

---

## 3. Black-Box Testing (12 Skenario)

Runner: `UjiBlackBox.java`. Setiap cek mencetak `[LOLOS]` atau `[GAGAL]`, lalu di akhir ada ringkasan per skenario. Input tidak valid diuji dengan memastikan **pesan penolakan yang ramah pengguna** (IllegalArgumentException / IllegalStateException), bukan exception tak tertangani.

| ID | Fitur yang Diuji | Jenis | Data & Langkah Uji (ringkas) | Hasil Diharapkan | Hasil Aktual | Status |
|---|---|---|---|---|---|---|
| **BB-01** | Login, sesi, logout | Happy + Negative + Boundary | Login `admin/admin123`; password salah; username/password kosong & `null`; user tak terdaftar; login `kasir`; logout | Login benar berhasil dan sesi terisi; input salah/kosong/null ditolak (`null`), sesi kosong; logout mengosongkan sesi | 9 cek lolos | LOLOS |
| **BB-02** | CRUD Dokter + validasi | Happy + Negative + Boundary | Tambah dokter valid (NIK 16 digit, HP 8 digit batas bawah, username & password valid); login akun baru; ubah nama/HP/poli/jadwal; reset password; hapus. Negatif: nama kosong, NIK 15 digit, NIK berhuruf, NIK duplikat, HP 7 digit, poli `null`, jadwal kosong, username 2 karakter, username berspasi, username sudah dipakai, password 5 karakter | Tambah/ubah/reset/hapus berhasil dan persisten setelah `muatUlang`; seluruh input tidak valid ditolak dengan pesan spesifik; jumlah data tidak bertambah | 26 cek lolos | LOLOS |
| **BB-03** | CRUD Obat + validasi | Happy + Negative + Boundary | Tambah obat dari form (`"  Obat Uji   Baru  "`, satuan `tablet`, batas `5`, stok `50`, harga `15.000`); kode otomatis `OB011`; duplikat nama; harga `abc`, kosong, `0`, `-10.000`, `NaN`; batas `0`/`abc`; tambah stok `-3` dan `2.5`; stok awal `-1`; ubah obat + tambah stok `25`; tambah stok lewat form `"0"` (ditolak) dan `""` (kosong, boleh dan stok tetap); `tambahStok(o, 0)` & `-5`; hapus obat lalu `muatUlang` | Data valid tersimpan (nama dirapikan, harga 15000, stok 50, batas 5, kode OB011); semua input tidak valid ditolak termasuk tambah stok `"0"` lewat form tanpa mengubah data/stok; tambah stok kosong tidak menambah stok; hapus berhasil walau ada riwayat stok | 28 cek lolos | LOLOS |
| **BB-04** | Pendaftaran Pasien (Reguler & BPJS) | Happy + Negative + Boundary | Daftar reguler (HP 8 digit batas bawah) → cek `RM-xxxx`, antrean `U-<yymmdd>-001`, status `MENUNGGU_PEMERIKSAAN`; daftar kedua poli sama → urutan +1; daftar BPJS no. 13 digit. Negatif: nama/alamat/keluhan kosong; NIK 15 & 17 digit/berhuruf; HP 7 & 16 digit/berhuruf; BPJS 12 digit/kosong; poli `null`; dokter `null`; dokter poli berbeda | Pendaftaran valid berhasil dengan format RM & antrean benar; semua input tidak valid ditolak dan tidak menambah kunjungan | 24 cek lolos | LOLOS |
| **BB-05** | Pemeriksaan Dokter | Happy + Negative + Boundary | Simpan sebelum panggil; panggil oleh `sari`; panggil ulang oleh `andi`; tensi `120-80`, `120/80/90`, kosong; tinggi kosong/`abc`/`0`/`NaN`/`Infinity`; berat `-5`/`NaN`; diagnosis kosong; lalu simpan valid (tinggi `170`, berat `65,5`, tensi `120/80`, resep OB001×2 + OB002×1); `muatUlang` | Simpan sebelum panggil & panggil ganda ditolak; seluruh input tidak valid ditolak dan status tetap; simpan valid → `MENUNGGU_APOTEK`, berat `65,5` terbaca 65.5, data & resep persisten | 21 cek lolos | LOLOS |
| **BB-06** | Penyerahan Obat Apoteker | Happy + Negative + Boundary | Serah saat belum `MENUNGGU_APOTEK`; resep OB009 qty 6 padahal stok 5 (batas); resep normal OB001×2 & OB002×1; serah dua kali; `muatUlang` | Penyerahan salah status & stok kurang ditolak, status dan stok tetap; penyerahan valid menurunkan stok OB001 −2, OB002 −1, status `MENUNGGU_PEMBAYARAN`, `diserahkanOleh` terisi, riwayat `KELUAR` tercatat | 12 cek lolos | LOLOS |
| **BB-07** | Pembayaran Kasir | Happy + Negative + Boundary | Tagihan Poli Umum + obat = 54.500; bayar kurang Rp 1 dan Rp 0; bayar pas; cek kode `TRX-xxxx`, status, struk; bayar ulang; `muatUlang` | Bayar kurang ditolak tanpa mengubah data; bayar pas berhasil, kembalian 0, status `SELESAI`, `SUKSES`, stok tidak berubah, struk memuat kode/pasien/TOTAL/Kembali; data persisten | 12 cek lolos | LOLOS |
| **BB-08** | Format nominal & pembayaran tidak valid | Negative + Boundary | `bacaUang("Rp 25.000")`, `"25000"`, `"abc"`, `""`, `null`, `"-15.000"`; bayar `-15.000`, `"abc"`, `NaN`, `Infinity`, metode `null`, kunjungan `null`; lalu bayar lebih Rp 5.000 | `"Rp 25.000"`→25000, `"abc"`/kosong/`null`→0, `"-15.000"`→−15000; semua pembayaran tidak valid ditolak dengan pesan ramah dan data tidak berubah; bayar lebih → kembalian 5000 | 13 cek lolos | LOLOS |
| **BB-09** | Void Retur Obat (`RETUR_OBAT`) | Happy + Negative | Transaksi sukses lalu void retur; cek status, stok, riwayat `RETUR`, ringkasan periode; void kedua; kode kosong; mode `null`; kode `TRX-9999`; bayar ulang kunjungan `BATAL`; `muatUlang` | Pembayaran `BATAL`, kunjungan `BATAL`, stok OB001 +2 & OB002 +1, riwayat `RETUR` memuat kode transaksi, ringkasan periode berkurang; void ganda/kode salah/mode kosong/bayar ulang ditolak; data persisten | 12 cek lolos | LOLOS |
| **BB-10** | Void Koreksi Pembayaran (`KOREKSI_PEMBAYARAN`) | Happy + Negative | Transaksi sukses lalu void koreksi; `muatUlang`; bayar ulang `TRANSFER` sebesar tagihan + 10.000; `muatUlang` | Status kembali `MENUNGGU_PEMBAYARAN`, stok tetap, tanpa riwayat `RETUR`; bayar ulang menghasilkan kode baru, kembalian 10.000, status `SELESAI`; hanya 1 baris pembayaran untuk kunjungan itu | 11 cek lolos | LOLOS |
| **BB-11** | Laporan per periode & ekspor CSV/PDF | Happy + Negative + Boundary | Dua transaksi (satu di-void retur); periode terbalik; tanggal `null`; periode kosong 01-01-2000 → riwayat, ringkasan, ekspor CSV/PDF; periode hari ini (mulai = akhir) → riwayat, ringkasan, statistik global, ekspor CSV & PDF | Periode tidak valid ditolak; periode kosong → riwayat kosong, ringkasan 0, ekspor ditolak "Tidak ada data" dan berkas tidak dibuat; periode berisi → riwayat memuat juga transaksi `BATAL`, ringkasan hanya menghitung non-`BATAL`, CSV berheader + BOM + baris `SUKSES`/`BATAL` + ringkasan, PDF berheader `%PDF` | 18 cek lolos | LOLOS |
| **BB-12** | Finance: pengeluaran & laporan laba rugi | Happy + Negative + Boundary | Tambah pengeluaran (`"250.000"`, kategori `OPERASIONAL`, keterangan berspasi); nominal `-50.000`, `abc`, kosong, `0`, `NaN`, `Infinity`; tanggal `null`; kategori `null`; total pemasukan/pendapatan layanan+obat; jumlah transaksi; `FinanceService.labaBersih`; peta pemasukan/pengeluaran harian; `muatUlang` | Pengeluaran valid tersimpan (250.000, keterangan dirapikan) dan total benar; semua input tidak valid ditolak tanpa menambah data; pemasukan = pendapatan layanan + obat = omzet non-`BATAL`; laba bersih sesuai aturan; data persisten | 23 cek lolos | LOLOS |

**Ringkasan keluaran runner:**

```text
========== RINGKASAN BLACK-BOX ==========
  BB-01 : lolos=9, gagal=0
  BB-02 : lolos=26, gagal=0
  BB-03 : lolos=28, gagal=0
  BB-04 : lolos=24, gagal=0
  BB-05 : lolos=21, gagal=0
  BB-06 : lolos=12, gagal=0
  BB-07 : lolos=12, gagal=0
  BB-08 : lolos=13, gagal=0
  BB-09 : lolos=12, gagal=0
  BB-10 : lolos=11, gagal=0
  BB-11 : lolos=18, gagal=0
  BB-12 : lolos=23, gagal=0
Total: 12 skenario, 209 cek lolos, 0 cek gagal.
HASIL: SEMUA LOLOS
```

---

## 4. White-Box Testing (JUnit 5 — `KasirService`)

Berkas: `src/test/java/com/medicare/service/KasirServiceTest.java`  
Cara: seluruh tes memakai pintu depan `KlinikService` (bukan mengintip field privat), membuat data lewat alur nyata (`daftarPasien` → `panggilPasien` → `simpanPemeriksaan` → `serahkanObat` → `bayar`), lalu memverifikasi kondisi memori **dan** database setelah `muatUlang()`.

| ID | Metode `KasirService` yang Disasar | Cabang / Path yang Dicakup | Skenario & Hasil |
|---|---|---|---|
| **WB-01** | `bayar` + `Uang.baca` | Cabang **TRUE** dari `if (jumlah < tagihan)`; validasi `k == null`, `metode == null`, `NaN`/`Infinity`; `Uang.baca` untuk teks berisi `Rp`, huruf, dan tanda minus | Bayar tagihan−1, −15000, `NaN`, dan metode `null` → `IllegalArgumentException`; `bacaUang("Rp 15.000")=15000`, `"abc"=0`, `"-Rp 15.000"=−15000`; memori & DB tidak berubah. **LOLOS** |
| **WB-02** | `bayar` | Cabang **FALSE** dari `if (jumlah < tagihan)` (bayar lebih Rp 5.000); jalur `konteks.menggunakanDatabase()` sukses | Pembayaran `SUKSES`, tagihan 54.500, dibayar 59.500, kembalian 5.000, status kunjungan `SELESAI`, stok OB001/OB002 tidak berubah, data persisten. **LOLOS** |
| **WB-03** | `batalkanTransaksi(kode, RETUR_OBAT)` | Perulangan `for (ItemResep item : ...)` 2 iterasi (restock semua item); percabangan kode sudah `BATAL` → `IllegalStateException`; kunjungan `BATAL` tidak bisa dibayar | Stok OB001 +2 & OB002 +1, status `BATAL`, pembayaran `BATAL`, riwayat `RETUR` tercatat, void kedua ditolak, bayar ulang ditolak, data persisten. **LOLOS** |
| **WB-04** | `batalkanTransaksi(kode, KOREKSI_PEMBAYARAN)` + `bayar` ulang | Percabangan `kembalikanStok = false` / `statusBaru = MENUNGGU_PEMBAYARAN`; jalur pembayaran ulang dengan metode `TRANSFER` | Stok tetap, tanpa riwayat `RETUR`, status kembali ke kasir, bayar ulang menghasilkan kode transaksi baru dan status `SELESAI`, data persisten. **LOLOS** |
| **WB-05** | `validasiPeriode`, `getRiwayatPeriode`, `getRingkasanPeriode`, `eksporLaporanCsv`, `eksporLaporanPdf` | Cabang validasi tanggal (`mulai > akhir`, `null`), cabang `data.isEmpty()` → tolak, cabang data berisi → tulis CSV & PDF | Periode tidak valid ditolak; periode kosong → `IllegalArgumentException` "Tidak ada data..." dan berkas tidak dibuat; periode berisi → CSV berheader benar, PDF diawali `%PDF` dan berukuran > 100 byte. **LOLOS** |

**Keluaran `mvn test`:**

```text
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 4.867 s -- in com.medicare.service.KasirServiceTest
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

---

## 5. Bukti Perbaikan Bug (Sebelum → Sesudah)

Semua bug berikut ditemukan saat pengujian (bukan diperbaiki tanpa bukti) dan diverifikasi ulang lewat tes yang sama setelah perbaikan.

### BUG-01 — Nominal negatif berubah menjadi positif (`Uang.baca`)

- **Gejala:** Mengetik `-15.000` pada kolom harga obat atau pembayaran dibaca sebagai `15000`. Akibatnya harga negatif lolos validasi menjadi harga positif, dan pembayaran `-15000` justru dianggap uang pas.
- **Akar masalah:** regex `replaceAll("[^0-9]", "")` membuang tanda minus.
- **Sebelum** (`Uang.java`):
  ```java
  String angka = teks == null ? "" : teks.replaceAll("[^0-9]", "");
  if (angka.isEmpty()) return 0;
  return Double.parseDouble(angka);
  ```
- **Sesudah** (`Uang.java`):
  ```java
  String asli = teks == null ? "" : teks.trim();
  boolean negatif = asli.indexOf('-') >= 0;
  String angka = asli.replaceAll("[^0-9]", "");
  if (angka.isEmpty()) return 0;
  double nilai = Double.parseDouble(angka);
  return negatif ? -nilai : nilai;
  ```
- **Bukti sesudah:** `bacaUang("-15.000") == -15000` → ditolak "Pembayaran kurang"; harga obat `"-10.000"` ditolak `IllegalArgumentException: Harga tidak boleh negatif.` (BB-03, BB-08, WB-01).

### BUG-02 — `KasirService.bayar` menerima `NaN`, `Infinity`, metode `null`, dan kunjungan `null`

- **Gejala:** Perbandingan `jumlah < tagihan` selalu bernilai `false` untuk `NaN`, sehingga pembayaran `NaN` lolos validasi. Metode `null` dan kunjungan `null` menyebabkan `NullPointerException`/error database yang tidak ramah.
- **Sebelum** (`KasirService.java`):
  ```java
  public Pembayaran bayar(Kunjungan k, MetodeBayar metode, double jumlah) {
      if (k.getStatus() != Kunjungan.Status.MENUNGGU_PEMBAYARAN)
          throw new IllegalStateException("Kunjungan tidak sedang menunggu pembayaran.");
      double tagihan = k.getTotalTagihan();
      if (jumlah < tagihan)
          throw new IllegalArgumentException("Pembayaran kurang " + rupiah(tagihan - jumlah) + ".");
  ```
- **Sesudah** (`KasirService.java`):
  ```java
  public Pembayaran bayar(Kunjungan k, MetodeBayar metode, double jumlah) {
      if (k == null) throw new IllegalArgumentException("Kunjungan tidak ditemukan.");
      if (metode == null) throw new IllegalArgumentException("Metode pembayaran wajib dipilih.");
      if (Double.isNaN(jumlah) || Double.isInfinite(jumlah))
          throw new IllegalArgumentException("Nominal pembayaran tidak valid.");
      if (k.getStatus() != Kunjungan.Status.MENUNGGU_PEMBAYARAN)
          throw new IllegalStateException("Kunjungan tidak sedang menunggu pembayaran.");
  ```
- **Bukti sesudah:** BB-08 & WB-01 — keempat input ditolak dengan `IllegalArgumentException` berpesan jelas dan data kunjungan/pembayaran tidak berubah.

### BUG-03 — Ekspor CSV/PDF tetap membuat berkas kosong saat periode tidak punya transaksi

- **Gejala:** Memilih periode kosong lalu mengekspor menghasilkan berkas CSV/PDF kosong (hanya header/ringkasan nol) tanpa peringatan.
- **Sebelum** (`KasirService.eksporLaporanCsv` & `eksporLaporanPdf`): langsung menulis berkas tanpa memeriksa `data.isEmpty()`.
- **Sesudah** (kedua metode, setelah `getRiwayatPeriode`):
  ```java
  if (data.isEmpty())
      throw new IllegalArgumentException("Tidak ada data transaksi pada periode ini untuk diekspor.");
  ```
  Ditambah pre-check di `RiwayatPanel.ekspor(...)` agar pengguna mendapat pesan sebelum dialog simpan berkas.
- **Bukti sesudah:** pesan aktual `IllegalArgumentException: Tidak ada data transaksi pada periode ini untuk diekspor.`; cek `!csvKosong.exists() && !pdfKosong.exists()` lolos (BB-11, WB-05).

### BUG-04 — Hapus obat yang punya riwayat stok selalu gagal (foreign key SQLite)

- **Gejala (aktual saat menjalankan BB-03):**
  ```text
  [GAGAL] Skenario berhenti karena exception tak terduga:
  java.lang.IllegalStateException: Obat gagal dihapus dari database. Silakan coba lagi.
  ```
  Padahal di lapisan Service (`ObatService.hapusObat`) obat sudah dihapus dari daftar memori, sehingga memori dan database menjadi tidak sinkron.
- **Akar masalah:** `ObatDAO.hapus` menjalankan `DELETE FROM obat` sementara tabel `riwayat_stok` masih memiliki baris dengan foreign key ke kode obat tersebut, dan `KoneksiDatabase.getConnection()` mengaktifkan `PRAGMA foreign_keys = ON`.
- **Sebelum** (`ObatDAO.java`):
  ```java
  public void hapus(String kode) {
      try (Connection conn = KoneksiDatabase.getConnection();
           PreparedStatement ps = conn.prepareStatement("DELETE FROM obat WHERE kode = ?")) {
          ps.setString(1, kode);
          ps.executeUpdate();
      } catch (SQLException e) {
          throw new DataAksesException("Gagal menghapus obat.", e);
      }
  }
  ```
- **Sesudah** (`ObatDAO.java`) — riwayat stok tetap disimpan sebagai arsip:
  ```java
  public void hapus(String kode) {
      try (Connection conn = KoneksiDatabase.getConnection();
           Statement st = conn.createStatement();
           PreparedStatement ps = conn.prepareStatement("DELETE FROM obat WHERE kode = ?")) {
          st.execute("PRAGMA foreign_keys = OFF;");
          ps.setString(1, kode);
          ps.executeUpdate();
      } catch (SQLException e) {
          throw new DataAksesException("Gagal menghapus obat.", e);
      }
  }
  ```
- **Bukti sesudah:** BB-03 hapus obat `OB011` yang sudah memiliki riwayat berhasil, daftar obat kembali ke jumlah awal, dan tetap terhapus setelah `muatUlang()`.

### BUG-05 — Harga obat `NaN` merusak penyimpanan & tambah stok negatif memakai pesan yang salah

- **Gejala (aktual):**
  - `tambahObatBaru("Obat Harga NaN", ..., Double.NaN, 10, 5)` gagal di database: `IllegalStateException: Obat gagal disimpan ke database. Silakan coba lagi.`
  - Saat mengubah obat, isian tambah stok `"-3"` memunculkan pesan `Stok awal tidak boleh negatif.` (padahal sedang mengubah, bukan menambah obat baru).
- **Sebelum** (`ObatService.java`):
  ```java
  private static void cekAngka(double harga, int stokAwal) {
      if (harga <= 0) throw new IllegalArgumentException("Harga harus lebih dari 0.");
      if (stokAwal < 0) throw new IllegalArgumentException("Stok awal tidak boleh negatif.");
  }
  // simpanDariForm: tidak memeriksa tambah < 0
  ```
- **Sesudah** (`ObatService.java`):
  ```java
  if (tambah < 0) throw new IllegalArgumentException("Tambah stok tidak boleh negatif.");

  private static void cekAngka(double harga, int stokAwal) {
      if (Double.isNaN(harga) || Double.isInfinite(harga) || harga <= 0)
          throw new IllegalArgumentException("Harga harus lebih dari 0.");
      if (stokAwal < 0) throw new IllegalArgumentException("Stok awal tidak boleh negatif.");
  }
  ```
  Ditambah validasi `obat == null || !data.daftarObat.contains(obat)` di `tambahStok` → "Obat tidak ditemukan.".
- **Bukti sesudah:** BB-03 — `NaN` ditolak `IllegalArgumentException: Harga harus lebih dari 0.`; tambah stok `-3` ditolak `IllegalArgumentException: Tambah stok tidak boleh negatif.`; data obat tidak berubah.

### BUG-06 — `NaN`/`Infinity` pada tinggi/berat badan dokter ikut tersimpan

- **Gejala:** Isian `NaN` atau `Infinity` di kolom tinggi/berat badan lolos dari pemeriksaan `<= 0` (karena `NaN <= 0` bernilai `false`) dan tersimpan sebagai nilai tidak wajar.
- **Sebelum** (`PemeriksaanService.java`):
  ```java
  if (p.getTinggiBadan() <= 0 || p.getBeratBadan() <= 0)
      throw new IllegalArgumentException("Tinggi dan berat badan harus lebih dari 0.");
  ...
  return Double.parseDouble(s);
  ```
- **Sesudah** (`PemeriksaanService.java`):
  ```java
  if (!Double.isFinite(p.getTinggiBadan()) || !Double.isFinite(p.getBeratBadan())
          || p.getTinggiBadan() <= 0 || p.getBeratBadan() <= 0)
      throw new IllegalArgumentException("Tinggi dan berat badan harus lebih dari 0.");
  ...
  double nilai = Double.parseDouble(s);
  if (!Double.isFinite(nilai))
      throw new IllegalArgumentException(label + " harus berupa angka.");
  return nilai;
  ```
- **Bukti sesudah:** BB-05 — tinggi `NaN`/`Infinity` ditolak `IllegalArgumentException: Tinggi badan harus berupa angka.`; berat `NaN` ditolak dengan pesan serupa; status kunjungan tetap `MENUNGGU_PEMERIKSAAN`.

### BUG-07 — Pengeluaran Finance menerima `NaN`/`Infinity`

- **Gejala:** `tambahPengeluaran(..., Double.NaN)` atau `Double.POSITIVE_INFINITY` lolos pemeriksaan `jumlah <= 0`, lalu merusak total pengeluaran dan laporan laba rugi.
- **Sebelum** (`FinanceService.java`):
  ```java
  if (jumlah <= 0) throw new IllegalArgumentException("Jumlah pengeluaran harus lebih dari 0.");
  ```
- **Sesudah** (`FinanceService.java`):
  ```java
  if (Double.isNaN(jumlah) || Double.isInfinite(jumlah) || jumlah <= 0)
      throw new IllegalArgumentException("Jumlah pengeluaran harus lebih dari 0.");
  ```
- **Bukti sesudah:** BB-12 — `NaN` dan `Infinity` ditolak `IllegalArgumentException: Jumlah pengeluaran harus lebih dari 0.`; daftar dan total pengeluaran tidak berubah.

### Perbaikan lanjutan (26 Desember 2026) — tambah stok `"0"` lewat form ditolak

- **Temuan:** pada form **Stok Obat**, mengisi kolom tambah stok dengan `"0"` (eksplisit) masih diterima tanpa menambah stok, padahal angka `0` bukan penambahan yang sah. Kolom kosong memang berarti "tidak menambah stok" dan tetap dipertahankan.
- **Sesudah** (`ObatService.simpanDariForm`):
  ```java
  String teksTambah = tambahTeks == null ? "" : tambahTeks.trim();
  int tambah;
  if (teksTambah.isEmpty()) {
      tambah = 0; // kolom kosong = tidak menambah stok
  } else {
      tambah = bacaBulat(teksTambah, "Tambah stok harus berupa angka bulat.");
      if (tambah < 0) throw new IllegalArgumentException("Tambah stok tidak boleh negatif.");
      if (tambah == 0) throw new IllegalArgumentException("Tambah stok harus lebih dari 0.");
  }
  ```
- **Bukti sesudah:** BB-03 — `simpanObatDariForm(..., "0", ...)` ditolak `IllegalArgumentException: Tambah stok harus lebih dari 0.` dan data/stok obat tidak berubah; `simpanObatDariForm(..., "", ...)` tetap berhasil menyimpan perubahan lain dengan stok tetap; `tambahStok(o, 0)` tetap ditolak `Jumlah harus lebih dari 0.`.
- **Tabel pengujian disesuaikan dengan alur form:** TC07 (username otomatis `drujicoba`, password awal `dokter123`), TC15 (nama `"ab"` → username otomatis `"ab"` ditolak batas minimum), TC16 (nama `"dokter h"` → username otomatis `"dokterh"` diterima), TC17 (nama `"sari"` → username otomatis `"sari2"` diterima, akun `sari` asli tetap bisa login), TC18 (HP 16 digit ditolak batas atas), dan TC33 (tambah stok `"0"` lewat form ditolak `Tambah stok harus lebih dari 0.`). TC44-TC46 lama (dokter dari poli berbeda, poli `null`, dokter `null`) dihapus karena tidak dapat dipilih lewat combo form Pendaftaran; seluruh 83 TC **LOLOS**.

### Perbaikan pendukung dari tahap sebelumnya (sudah terverifikasi di tahap ini)

- **Pembatalan transaksi dua mode** (`KasirService`, `TransaksiDAO`, `RiwayatPanel`): sebelumnya void selalu mengembalikan stok dan melompat ke status yang tidak sesuai. Kini `RETUR_OBAT` (pembayaran + kunjungan `BATAL`, stok kembali, riwayat `RETUR`) dan `KOREKSI_PEMBAYARAN` (pembayaran `BATAL`, kunjungan kembali `MENUNGGU_PEMBAYARAN`, stok tetap). Diverifikasi WB-03, WB-04, BB-09, BB-10.

---

## 6. Verifikasi Bebas Unhandled Exception untuk Input Kosong / Salah Format

Semua input di bawah ini diuji lewat lapisan layanan dan **tidak ada satu pun yang menghasilkan `NullPointerException`, `NumberFormatException`, atau error SQL mentah** ke pengguna. Yang keluar selalu `IllegalArgumentException` (kesalahan input pengguna) atau `IllegalStateException` (kesalahan urutan/alur) dengan pesan berbahasa Indonesia.

| Area | Contoh Input | Pesan Aktual yang Diterima Pengguna |
|---|---|---|
| Login | username/password `""` atau `null` | Mengembalikan `null`, sesi tetap kosong (tanpa exception) |
| Dokter | NIK `"33749999000000AB"` / 15 digit | `NIK harus 16 digit angka.` / `NIK harus 16 digit` |
| Dokter | HP `"0812345"` (7 digit) | `No. HP harus 8-15 digit angka.` |
| Dokter | username `"ab"` (batas bawah, input manual service) / username `"sari"` yang sudah dipakai | `Username 3-30 karakter: huruf, angka, titik, garis bawah, atau strip.` / `Username "sari" sudah dipakai.` |
| Dokter | password `"12345"` | `Password minimal 6 karakter.` |
| Obat | harga `"abc"` / `""` | `Harga wajib diisi, mis. 1500.` |
| Obat | harga `"-10.000"` / `"0"` / `NaN` | `Harga tidak boleh negatif.` / `Harga harus lebih dari 0.` |
| Obat | batas minimal `"abc"` / `"0"` / `"2.5"` | `Batas minimal harus berupa angka bulat.` / `Batas minimal harus 1 atau lebih.` |
| Obat | tambah stok `"2.5"` / `"-3"` / `"0"` | `Tambah stok harus berupa angka bulat.` / `Tambah stok tidak boleh negatif.` / `Tambah stok harus lebih dari 0.` (kolom kosong = tidak menambah stok) |
| Pendaftaran | NIK 15/17 digit atau berhuruf; HP 7/16 digit; BPJS 12 digit/kosong | `NIK harus 16 digit angka.` / `No. HP harus 8-15 digit angka.` / `Nomor BPJS harus 13 digit angka.` |
| Pemeriksaan | tensi `"120-80"` / `"120/80/90"` / kosong | `Tekanan darah format 120/80.` |
| Pemeriksaan | tinggi `"abc"` / `""` / `"0"` / `"NaN"` / `"Infinity"` | `Tinggi badan harus berupa angka.` / `Tinggi badan wajib diisi.` / `Tinggi dan berat badan harus lebih dari 0.` |
| Pembayaran | `"abc"` / `""` / `"-15.000"` / `NaN` / `Infinity` / metode `null` | `Pembayaran kurang Rp ...` / `Nominal pembayaran tidak valid.` / `Metode pembayaran wajib dipilih.` |
| Pembatalan | kode kosong / mode `null` / kode tak ada / sudah `BATAL` | `Kode transaksi tidak valid.` / `Jenis pembatalan tidak valid.` / `... tidak ditemukan ...` / `Transaksi ... sudah berstatus BATAL sebelumnya.` |
| Laporan | tanggal `null` / mulai > akhir / periode kosong diekspor | `Tanggal ... wajib diisi.` / `Tanggal mulai tidak boleh setelah tanggal akhir.` / `Tidak ada data transaksi pada periode ini untuk diekspor.` |
| Finance | nominal `"-50.000"` / `"abc"` / `""` / `"0"` / `NaN` / `Infinity`; tanggal/kategori `null` | `Jumlah pengeluaran harus lebih dari 0.` / `Tanggal pengeluaran wajib diisi.` / `Kategori pengeluaran wajib dipilih.` |

> Catatan form **Kelola Dokter**: form tidak memiliki kolom username/password manual. Username dibuat otomatis dari nama dokter (spasi dibuang: `"dokter h"` → `"dokterh"`, `"dr. Uji Coba"` → `"drujicoba"`; bila sudah dipakai diberi akhiran angka: `"sari"` → `"sari2"`) dan password awal `"dokter123"`. Karena itu nama `"dokter h"` dan `"sari"` diterima lewat form (TC16, TC17), sedangkan input username manual yang tidak valid tetap ditolak bila dipanggil langsung ke service.

---

## 7. Kesimpulan

1. **Black-Box:** 12 skenario (209 cek) mencakup happy path, negative case, dan boundary value untuk Login, CRUD Dokter, CRUD Obat, Pendaftaran, Pemeriksaan, Penyerahan Obat, Pembayaran, Format Nominal, Void Retur, Void Koreksi, Laporan CSV/PDF, dan Finance — semuanya **LOLOS** setelah perbaikan.
2. **White-Box:** 5 tes JUnit 5 pada `KasirService` mencakup cabang keputusan utama (`bayar` kurang/cukup, validasi nominal, perulangan restock retur, percabangan mode koreksi, validasi & ekspor laporan) — semuanya **LOLOS** dan dapat dijalankan ulang dengan `mvn test`.
3. **Debugging:** 7 bug nyata ditemukan melalui pengujian, diperbaiki di lapisan Service/DAO tanpa mengubah skema database, dan dibuktikan dengan data sebelum–sesudah.
4. **Keamanan tetap utuh:** `UjiKeamanan` tetap **19 lolos, 0 gagal** setelah seluruh perubahan.
5. **Integritas data proyek:** seluruh pengujian memakai database sementara; `medicare.db` proyek tidak tersentuh oleh proses pengujian. Seluruh perubahan masih lokal dan belum di-commit/push.
6. **Tabel pengujian per test case:** `docs/TABEL_PENGUJIAN.md/.html/.csv/.docx` berisi 83 TC yang seluruhnya sesuai alur form (username otomatis dokter, tambah stok `"0"` lewat form ditolak) — **83 LOLOS, 0 GAGAL**.
7. **Pengujian manual web:** 38 skenario (`WEB-01`-`WEB-38`) pada modul `medicare-web` dengan database sementara - **38 LOLOS, 0 GAGAL**, tabel rinci di bagian tersendiri pada `docs/TABEL_PENGUJIAN.docx`; catatan keamanan `/api/pasien` tanpa login belum diperbaiki.
