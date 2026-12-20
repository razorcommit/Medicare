<div align="center">

<a id="top"></a>

<h1>MEDICARE</h1>

<h3>Daftarkan. Periksa. Layani. Laporkan.</h3>

<p><strong>Sistem Informasi Manajemen Klinik (MEDICORE)</strong> — aplikasi desktop Java Swing yang menghubungkan admin pendaftaran, dokter, apoteker, kasir, dan finance dalam satu alur kunjungan pasien yang tersimpan di SQLite, dilengkapi web pendaftaran mandiri untuk pasien.</p>

<p>Antarmuka memakai bahasa desain <em>glass</em> satu warna biru: latar gradasi lembut, panel transparan bersudut membulat, tabel dan kartu yang menyatu dengan latar, serta logo Medicare. Seluruh gaya dipusatkan di satu kelas tema sehingga semua layar terlihat konsisten.</p>

<p>
  <a href="https://openjdk.org/"><img src="docs/logos/java.png" alt="Java" width="44" height="44"></a>
  <a href="https://www.sqlite.org/"><img src="docs/logos/sqlite.png" alt="SQLite" width="44" height="44"></a>
  <a href="https://maven.apache.org/"><img src="docs/logos/maven.png" alt="Apache Maven" width="44" height="44"></a>
  <a href="https://spring.io/projects/spring-boot"><img src="https://skillicons.dev/icons?i=spring&amp;theme=dark" alt="Spring Boot" width="44" height="44"></a>
  <a href="https://git-scm.com/"><img src="https://skillicons.dev/icons?i=git&amp;theme=dark" alt="Git" width="44" height="44"></a>
  <a href="https://github.com/razorcommit/Medicare"><img src="https://skillicons.dev/icons?i=github&amp;theme=dark" alt="GitHub" width="44" height="44"></a>
</p>

<p>
  <a href="https://openjdk.org/"><img src="https://img.shields.io/badge/Java-17-007396?logo=openjdk&amp;logoColor=white" alt="Java 17"></a>
  <a href="https://www.sqlite.org/"><img src="https://img.shields.io/badge/Database-SQLite-003B57?logo=sqlite&amp;logoColor=white" alt="Database: SQLite"></a>
  <a href="https://maven.apache.org/"><img src="https://img.shields.io/badge/Build-Maven-8C2136?logo=apache-maven&amp;logoColor=white" alt="Build: Maven"></a>
  <a href="https://docs.oracle.com/javase/tutorial/uiswing/"><img src="https://img.shields.io/badge/UI-Java_Swing-0A47A3" alt="UI: Java Swing"></a>
  <a href="#keterbatasan"><img src="https://img.shields.io/badge/Status-prototype-6B9BF2" alt="Status: prototype"></a>
</p>

<p>
  <a href="https://github.com/razorcommit/Medicare">Repositori</a> ·
  <a href="https://github.com/razorcommit/Medicare/issues">Issues</a> ·
  <a href="#daftar-isi">Daftar isi</a> ·
  <a href="#tampilan-aplikasi">Tampilan</a> ·
  <a href="#instalasi">Mulai cepat</a>
</p>

</div>

---

<a id="daftar-isi"></a>

## Daftar Isi

1. [Ringkasan](#ringkasan)
2. [Fitur](#fitur)
3. [Tampilan Aplikasi](#tampilan-aplikasi)
4. [Teknologi](#teknologi)
5. [Arsitektur](#arsitektur)
6. [Database](#database)
7. [Instalasi](#instalasi)
8. [Web Pendaftaran Pasien](#web-pasien)
9. [Konsep OOP](#konsep-oop)
10. [Keterbatasan](#keterbatasan)
11. [Informasi Proyek](#informasi-proyek)

---

<a id="ringkasan"></a>

## Ringkasan

Aplikasi ini membantu klinik mengelola satu kunjungan pasien dari awal sampai akhir. Admin mendaftarkan pasien dan memilih poli serta dokter, dokter mengisi pemeriksaan dan resep, apoteker menyerahkan obat sesuai stok, kasir menerima pembayaran dan mencetak struk, lalu finance membaca laba rugi dan mencatat pengeluaran. Setiap kunjungan membawa status yang berpindah antarperan, dan semua angka pada dasbor dihitung dari data SQLite, bukan daftar tetap.

Antarmuka ditulis dengan Java Swing murni memakai tema kaca satu warna biru. Teks tetap solid di atas panel transparan agar mudah dibaca. Tidak ada server atau akun daring yang dibutuhkan untuk aplikasi desktop.

| Sekilas | |
| --- | --- |
| Jenis aplikasi | Desktop lokal (Java Swing) + web pendaftaran pasien (Spring Boot) |
| Pengguna | Admin, Dokter, Apoteker, Kasir, Finance |
| Penyimpanan | SQLite — `medicare.db` |
| Build | Apache Maven |
| Bahasa / runtime | Java 17 |
| Ekspor | CSV dan PDF (OpenPDF 1.3.30) |
| Status proyek | Prototype untuk tugas kuliah |
| Lisensi | Belum ditentukan di repositori |

---

<a id="fitur"></a>

## Fitur

### Akun dan peran

| | Fitur | Implementasi |
| --- | --- | --- |
| 🔐 | Login | Username dan password; password disimpan sebagai hash PBKDF2 dengan salt, bukan teks biasa |
| 👥 | Pemisahan peran | Role `ADMIN`, `DOKTER`, `APOTEKER`, `KASIR`, `FINANCE` menentukan tab yang tampil (`ui/MainFrame.java`) |
| 👁️ | Tampilkan password | Ikon mata pada kolom password di login, lupa password, tambah dokter, dan reset password |
| 🔁 | Lupa password | Dokter, apoteker, dan kasir memverifikasi username + NIK terdaftar lalu membuat password baru (min. 6 karakter) |
| 🚫 | Kunci percobaan | Setelah 5 kali gagal, username dikunci 5 menit; pesan gagal diseragamkan agar tidak membocorkan username |

| Peran | Tab |
| --- | --- |
| Admin | Pendaftaran Pasien · Jadwal & Pengganti Dokter · Kelola Dokter |
| Dokter | Pemeriksaan Pasien |
| Apoteker | Resep Masuk · Stok Obat |
| Kasir | Pembayaran · Riwayat Transaksi |
| Finance | Laporan Laba Rugi · Riwayat Transaksi · Pengeluaran |

### Alur kunjungan pasien

| | Tahap | Peran | Status kunjungan |
| --- | --- | --- | --- |
| 📝 | Pendaftaran: data pasien, BPJS/Reguler, poli, dokter dan jadwal; sistem memberi No. Rekam Medis dan No. Antrean | Admin | `MENUNGGU_PEMERIKSAAN` |
| 🩺 | Pemeriksaan: panggil pasien, isi diagnosis dan catatan, tambah resep | Dokter | `MENUNGGU_APOTEK` |
| 💊 | Penyerahan obat: cek stok, stok berkurang, Cetak Etiket | Apoteker | `MENUNGGU_PEMBAYARAN` |
| 💳 | Pembayaran: rincian tagihan, uang diterima, kembalian langsung, Bayar dan Cetak Struk | Kasir | `SELESAI` |
| 📊 | Pelaporan: laba rugi, riwayat transaksi, pencatatan pengeluaran | Finance | — |

### Pendaftaran dan dokter

| | Fitur | Implementasi |
| --- | --- | --- |
| 🧾 | Pendaftaran pasien | Nama, alamat, no HP, NIK, keluhan; pasien BPJS memakai No. BPJS, pasien Reguler membayar penuh |
| 🔄 | Antrean otomatis | Tabel pendaftaran memeriksa database tiap 5 detik dan memuat ulang bila ada kunjungan baru, termasuk dari web pasien; pencarian berdasarkan nama pasien |
| 📅 | Jadwal dokter | Dokter yang berhalangan hari ini tidak muncul di pendaftaran; dokter pengganti muncul |
| 🔄 | Dokter pengganti | Pilih dokter berhalangan, pengganti dari poli yang sama, tanggal, dan alasan; bisa dibatalkan |
| 👨‍⚕️ | Kelola dokter | Tambah dokter beserta akun login (password awal `dokter123`), ubah, hapus, dan reset password |
| 🛡️ | Perlindungan hapus | Dokter tidak bisa dihapus bila masih ada pasien menunggu di poli itu dan tidak ada dokter lain yang bertugas |

### Apotek dan stok

| | Fitur | Implementasi |
| --- | --- | --- |
| 💊 | Resep masuk | Tabel resep dan kartu detail; **Serahkan Obat** mengurangi stok dan memindahkan pasien ke kasir |
| 🏷️ | Etiket | **Cetak Etiket** menampilkan etiket obat pasien |
| 📦 | Stok obat | Tabel dan form **Data Obat** dua kolom dengan pencarian langsung; Simpan Stok, Obat Baru (kode `OB...` otomatis), Hapus |
| ⚠️ | Batas minimal | Setiap obat punya batas sendiri; status **Cukup / Menipis / Habis** dan peringatan saat apoteker login |

### Kasir dan finance

| | Fitur | Implementasi |
| --- | --- | --- |
| 💳 | Pembayaran | Kartu antrean di kiri, rincian tagihan dan form pembayaran di kanan; input uang menerima angka dengan atau tanpa pemisah |
| 🏥 | Potongan BPJS | Rincian menampilkan tarif layanan, tiap obat, subtotal, potongan BPJS, lalu total (`PasienBPJS.PERSEN_DITANGGUNG`, sekarang 100) |
| 🧾 | Riwayat dan Void | Pencarian, filter tanggal, ekspor CSV/PDF, Cetak ulang; Void lewat klik kanan dan stok resep dikembalikan |
| 📈 | Laporan laba rugi | Periode Mingguan/Bulanan/Tahunan, empat kartu KPI, grafik arus kas, ringkasan per kategori, Ekspor PDF |
| 💸 | Pengeluaran | Catat tanggal, kategori, keterangan, dan jumlah; langsung mengurangi laba bersih |

---

<a id="tampilan-aplikasi"></a>

## Tampilan Aplikasi

Seluruh layar memakai satu warna biru dengan efek kaca: latar gradasi, panel transparan bersudut membulat, tabel menyatu dengan latar, dan tab aktif berbentuk pil biru yang berada tepat di tengah.

> Tangkapan layar di bawah dibuat dari tampilan aplikasi dengan data demo. Ganti dengan tangkapan layar terbaru dari mesin Anda bila tampilan berubah.

<table>
  <tr>
    <td align="center">
      <img src="docs/screenshots/login.png" alt="Halaman login" width="400"><br>
      <em>Login — logo Medicare, fitur, dan kartu masuk</em>
    </td>
    <td align="center">
      <img src="docs/screenshots/admin-pendaftaran.png" alt="Admin: pendaftaran pasien" width="400"><br>
      <em>Admin — pendaftaran pasien</em>
    </td>
  </tr>
  <tr>
    <td align="center">
      <img src="docs/screenshots/admin-jadwal.png" alt="Admin: jadwal dan pengganti dokter" width="400"><br>
      <em>Admin — jadwal dan dokter pengganti</em>
    </td>
    <td align="center">
      <img src="docs/screenshots/admin-kelola-dokter.png" alt="Admin: kelola dokter" width="400"><br>
      <em>Admin — kelola dokter</em>
    </td>
  </tr>
  <tr>
    <td align="center">
      <img src="docs/screenshots/dokter.png" alt="Dokter: pemeriksaan pasien" width="400"><br>
      <em>Dokter — antrean dan pemeriksaan</em>
    </td>
    <td align="center">
      <img src="docs/screenshots/apoteker-resep.png" alt="Apoteker: resep masuk" width="400"><br>
      <em>Apoteker — resep masuk</em>
    </td>
  </tr>
  <tr>
    <td align="center">
      <img src="docs/screenshots/apoteker-stok.png" alt="Apoteker: stok obat" width="400"><br>
      <em>Apoteker — stok obat</em>
    </td>
    <td align="center">
      <img src="docs/screenshots/kasir-pembayaran.png" alt="Kasir: pembayaran" width="400"><br>
      <em>Kasir — pembayaran dan struk</em>
    </td>
  </tr>
  <tr>
    <td align="center">
      <img src="docs/screenshots/kasir-riwayat.png" alt="Kasir: riwayat transaksi" width="400"><br>
      <em>Kasir — riwayat transaksi</em>
    </td>
    <td align="center">
      <img src="docs/screenshots/finance-laba-rugi.png" alt="Finance: laporan laba rugi" width="400"><br>
      <em>Finance — laporan laba rugi</em>
    </td>
  </tr>
  <tr>
    <td align="center">
      <img src="docs/screenshots/finance-riwayat.png" alt="Finance: riwayat transaksi" width="400"><br>
      <em>Finance — riwayat transaksi</em>
    </td>
    <td align="center">
      <img src="docs/screenshots/finance-pengeluaran.png" alt="Finance: pengeluaran" width="400"><br>
      <em>Finance — pengeluaran</em>
    </td>
  </tr>
</table>

---

<a id="teknologi"></a>

## Teknologi

<div align="center">

<p>
  <a href="https://openjdk.org/"><img src="docs/logos/java.png" alt="Java" width="48" height="48"></a>
  <a href="https://maven.apache.org/"><img src="docs/logos/maven.png" alt="Apache Maven" width="48" height="48"></a>
  <a href="https://www.sqlite.org/"><img src="docs/logos/sqlite.png" alt="SQLite" width="48" height="48"></a>
  <a href="https://spring.io/projects/spring-boot"><img src="https://skillicons.dev/icons?i=spring&amp;theme=dark" alt="Spring Boot" width="48" height="48"></a>
  <a href="https://git-scm.com/"><img src="https://skillicons.dev/icons?i=git&amp;theme=dark" alt="Git" width="48" height="48"></a>
  <a href="https://github.com/razorcommit/Medicare"><img src="https://skillicons.dev/icons?i=github&amp;theme=dark" alt="GitHub" width="48" height="48"></a>
</p>

</div>

| Teknologi | Versi (dari `pom.xml`) | Peran dalam proyek |
| --- | --- | --- |
| [Java](https://openjdk.org/) | 17 | Bahasa dan runtime; UI Swing, `java.time`, `java.sql` |
| [Apache Maven](https://maven.apache.org/) | — | Build, dependensi, dan `exec:java` (kelas utama `com.medicare.Main`) |
| [SQLite JDBC](https://github.com/xerial/sqlite-jdbc) | 3.45.1.0 | Penyimpanan relasional dalam satu berkas lokal |
| [OpenPDF](https://github.com/LibrePDF/OpenPDF) | 1.3.30 | Ekspor PDF riwayat transaksi |
| [Spring Boot + Thymeleaf](https://spring.io/projects/spring-boot) | 3.3.5 | Modul `medicare-web` untuk pendaftaran pasien mandiri |
| [Git / GitHub](https://github.com/razorcommit/Medicare) | — | Kontrol versi dan hosting proyek |

Hanya dependensi yang dideklarasikan di `pom.xml` yang dicantumkan.

---

<a id="arsitektur"></a>

## Arsitektur

```mermaid
flowchart TB
    subgraph UI["Lapisan UI - com.medicare.ui"]
        A["LoginFrame, MainFrame, dan panel tiap peran"]
        D["Tema, PanelKaca, LatarKaca, UiUtil"]
        A --- D
    end
    subgraph SVC["Lapisan Service - com.medicare.service"]
        B["KlinikService, AuthService, PendaftaranService, PemeriksaanService, ObatService, KasirService, FinanceService"]
    end
    subgraph DATA["Lapisan Data - com.medicare.db"]
        C["PenyimpananData, DAO per tabel, KoneksiDatabase"]
    end
    DB[("SQLite - medicare.db")]
    W["medicare-web (Spring Boot)"]
    A --> B
    B --> C
    C --> DB
    W --> DB
```

| Lapisan | Tanggung jawab | Kelas utama |
| --- | --- | --- |
| Model | Entitas domain, enum, dan aturan biaya | `Orang`, `Pasien`, `PasienBPJS`, `PasienReguler`, `Dokter`, `Obat`, `Kunjungan`, `Pembayaran`, `Pengeluaran` |
| Data | Koneksi dan migrasi skema, DAO per tabel, pintu penyimpanan | `KoneksiDatabase`, `PenyimpananData`, `ObatDAO`, `KunjunganDAO`, `TransaksiDAO`, `PengeluaranDAO` |
| Service | Aturan bisnis, autentikasi, hitung tagihan dan laba rugi | `KlinikService` (pintu depan), `AuthService`, `KasirService`, `FinanceService` |
| UI | Layar, form, tabel, dan grafik | `LoginFrame`, `MainFrame`, `ApotekPanel`, `KasirPanel`, `LaporanLabaRugiPanel` |
| Desain | Warna, font, tombol, tab, tabel, efek kaca | `Tema`, `PanelKaca`, `LatarKaca`, `KolomPassword`, `KolomTanggal` |

`Main` memasang tema lewat `Tema.install()`, memuat data dari SQLite, mengisi data awal bila kosong, lalu membuka `LoginFrame`. Setiap perubahan saat aplikasi berjalan ditulis lewat DAO tabelnya; setelah itu hanya salinan cadangan yang diperbarui (`simpanBerkas`), sehingga SQLite tidak ditulis dua kali.

---

<a id="database"></a>

## Database

| Aspek | Detail |
| --- | --- |
| Nama database | `medicare.db` di folder kerja; lokasi bisa diganti dengan `-Dmedicore.db=/lokasi/medicare.db` |
| Inisialisasi | `KoneksiDatabase` membuat tabel bila belum ada dan menambah kolom/tabel baru pada database lama tanpa menghapus data |
| Pengaturan koneksi | `PRAGMA foreign_keys = ON` pada setiap koneksi |
| Tabel | `poli`, `dokter`, `users`, `obat`, `riwayat_stok`, `pasien`, `kunjungan`, `pemeriksaan`, `resep_item`, `pembayaran`, `penggantian_dokter`, `pengeluaran`, `counters` |
| Integritas | Tabel master `poli`, relasi kunjungan–pemeriksaan–pembayaran–stok, dan trigger referensial untuk database lama |
| Migrasi | Berkas serialisasi versi lama hanya diimpor saat database kosong; berkas sumber disimpan sebagai arsip, tanpa fallback diam-diam |
| Data awal | Akun demo, dokter, dan obat dibuat saat database belum berisi data |
| Skema SQL | Tersedia di `database/medicare_sqlite.sql` |

```mermaid
erDiagram
    POLI ||--o{ DOKTER : "bertugas di"
    POLI ||--o{ KUNJUNGAN : "dituju"
    DOKTER ||--o{ KUNJUNGAN : "menangani"
    PASIEN ||--o{ KUNJUNGAN : "melakukan"
    KUNJUNGAN ||--o| PEMERIKSAAN : "menghasilkan"
    PEMERIKSAAN ||--o{ RESEP_ITEM : "berisi"
    OBAT ||--o{ RESEP_ITEM : "dipakai"
    OBAT ||--o{ RIWAYAT_STOK : "tercatat"
    KUNJUNGAN ||--o| PEMBAYARAN : "dibayar"
```

Diagram menampilkan relasi utama alur kunjungan. Daftar tabel lengkap dan kolomnya ada di `database/medicare_sqlite.sql` dan `KoneksiDatabase`.

---

<a id="instalasi"></a>

## Instalasi

### Prasyarat

- JDK 17 atau lebih baru
- Apache Maven (atau Maven bawaan NetBeans)
- Lingkungan desktop grafis untuk UI Swing
- Opsional: Apache NetBeans dengan dukungan Maven

### Build dan jalankan

```bash
mvn compile exec:java
```

Atau membuat JAR lalu menjalankannya:

```bash
mvn clean package
java -jar target/medicare-1.0-SNAPSHOT.jar
```

### NetBeans

1. Pilih **File > Open Project** lalu pilih folder yang berisi `pom.xml`.
2. Biarkan NetBeans memuat proyek Maven dan dependensinya (jika ada error `lowagie` atau `sqlite`, klik kanan proyek lalu **Reload POM** dan **Clean and Build**).
3. Jika perlu, atur platform Java ke JDK 17 di **Project Properties > Build > Compile**.
4. Jalankan proyek dengan kelas utama `com.medicare.Main`.

Saat pertama dijalankan, aplikasi membuat `medicare.db` dan mengisi data awal. Untuk mengulang dari awal, tutup aplikasi lalu gunakan database kosong yang baru. Jalankan satu instance aplikasi saja pada satu waktu.

### Akun demo

| Peran | Username | Password |
| --- | --- | --- |
| Admin | `admin` | `admin123` |
| Dokter | `budi` (Anak), `rina` (Ibu Hamil), `hendra` (THT), `dewi` (Gigi), `sari` / `andi` (Umum) | `dokter123` |
| Apoteker | `apoteker` | `apoteker123` |
| Kasir | `kasir` | `kasir123` |
| Finance | `finance` | `finance123` |

NIK untuk fitur lupa password: dokter `3301000000000001` s.d. `3301000000000006`, apoteker `3301000000000007`, kasir `3301000000000008`, finance `3301000000000009`. Akun demo hanya untuk pengembangan; ganti passwordnya sebelum dipakai di luar lingkungan lokal.

---

<a id="web-pasien"></a>

## Web Pendaftaran Pasien

Folder `medicare-web` berisi aplikasi Spring Boot + Thymeleaf yang terpisah dari kode desktop. Pasien mendaftar sendiri dan data ditulis dalam satu transaksi ke SQLite yang sama dengan aplikasi desktop, sehingga langsung muncul di antrean admin dan dokter.

| Halaman | Fungsi |
| --- | --- |
| `/` | Beranda dengan antrean berjalan, langkah pendaftaran, dan daftar poli |
| `/daftar` | Form pendaftaran, pencarian pasien lama, dan pilihan dokter |
| `/jadwal` | Jadwal dokter per poli |
| `/antrean` | Antrean langsung per poli dan cek posisi antrean |
| `/sukses/{kode}` | Tiket berisi No. RM, No. antrean, dan kode tiket |
| `/cek` | Cek status berdasarkan NIK atau kode tiket |
| `/api/antrean` | Data ringkasan antrean per poli (JSON) untuk pembaruan otomatis |
| `/api/pasien` | Pencarian pasien lama (NIK, No. RM, atau No. HP) untuk mengisi form otomatis |
| `/health` | Memeriksa path database yang dipakai |

Jalankan dengan `run.bat` atau `mvn spring-boot:run` dari folder `medicare-web`, lalu buka <http://localhost:8080>. Secara bawaan web memakai `../medicare.db`; lokasinya bisa diganti lewat variabel lingkungan `MEDICARE_DB` atau `-Dmedicore.db=...`, dan path yang aktif terlihat di `/health`. Rincian ada di `medicare-web/README.md`.

> Sebelum web dipublikasikan: `/api/pasien` mengembalikan data pasien tanpa login sehingga perlu dibatasi, pasang HTTPS dan pembatasan percobaan, bersihkan daftar path `medicare.db.candidates` di `application.properties` (masih berisi lokasi di komputer pengembang), dan jangan unggah `medicare.db` yang berisi data pasien. Modul ini membaca berkas SQLite lokal sehingga tidak bisa dijalankan di hosting statis seperti Vercel.

---

<a id="konsep-oop"></a>

## Konsep OOP

| Konsep | Implementasi dalam proyek |
| --- | --- |
| Encapsulation | Atribut `private` dengan getter/setter; perubahan status kunjungan hanya lewat service |
| Inheritance | `Pasien` dan `Dokter` mewarisi `Orang`; `PasienBPJS` dan `PasienReguler` mewarisi `Pasien` |
| Polymorphism | `hitungBiaya()` — pasien BPJS ditanggung (Rp 0 sesuai `PERSEN_DITANGGUNG`), pasien Reguler membayar penuh |
| Abstraction | `Pasien` adalah kelas abstrak; panel tab mengimplementasikan `Refreshable` agar diperbarui seragam |
| Enum | `Poli`, `Role`, `Kunjungan.Status`, `MetodeBayar`, `KategoriPengeluaran` |

---

<a id="keterbatasan"></a>

## Keterbatasan

- Prototype lokal: aplikasi desktop berjalan pada satu komputer tanpa sinkronisasi antarperangkat.
- Belum ada pengujian otomatis (tidak ada folder `src/test`).
- `medicare.db` tidak dienkripsi; data pasien (NIK, nomor HP) bergantung pada keamanan sistem berkas komputer.
- Akun demo memakai password sederhana; ganti sebelum penggunaan nyata.
- Efek kaca dibuat dengan lapisan transparan dan gradasi; Swing tidak menyediakan blur latar yang andal.
- Belum ada installer; dibutuhkan JDK 17 dan lingkungan grafis untuk membangun dan menjalankan.
- Modul web belum siap dipublikasikan tanpa pengamanan tambahan (lihat catatan di bagian web).
- Belum ada berkas lisensi sehingga ketentuan pemakaian ulang belum ditentukan.

### Rencana pengembangan

- Pengujian unit untuk service dan DAO.
- Enkripsi penyimpanan data dan pemisahan data demo dari data nyata.
- Pembatasan akses pada endpoint `/api/pasien` di modul web.
- Paket installer.

---

<a id="informasi-proyek"></a>

## Informasi Proyek

| Item | Nilai |
| --- | --- |
| Repositori | [razorcommit/Medicare](https://github.com/razorcommit/Medicare) |
| Bahasa utama | Java |
| Cabang utama | `main` |
| Lisensi | Belum ditentukan |
| Skema database | `database/medicare_sqlite.sql` |
| Modul web | `medicare-web/` |

---

<div align="center">

<p><strong>MEDICARE</strong> — Daftarkan. Periksa. Layani. Laporkan.</p>

<p><a href="#top">Kembali ke atas ↑</a></p>

</div>
