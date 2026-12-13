# MediCare Web — Pendaftaran Pasien Mandiri

Web (Spring Boot + Thymeleaf) untuk pasien mendaftar sendiri. Data **langsung ditulis** ke
database SQLite yang sama dengan aplikasi desktop MediCare, sehingga masuk ke tabel
`pasien` dan `kunjungan` dan bisa dilihat admin/dokter.

## Yang dibuat

| Halaman | Fungsi |
|---|---|
| `/` | Beranda: hero dengan antrean berjalan, 3 langkah, dan daftar poli |
| `/daftar` | Form pendaftaran + pencarian pasien lama (auto-isi) + pilih dokter |
| `/jadwal` | Jadwal dokter per poli, dengan filter Semua/Anak/Ibu Hamil/THT/Gigi/Umum |
| `/antrean` | Live antrean per poli + cek posisi antrean sendiri |
| `/sukses/{kode}` | Tiket berisi nomor RM, nomor antrean, kode tiket (bisa dicetak) |
| `/cek` | Cek status berdasarkan NIK atau kode tiket |
| `/admin` | Daftar pendaftaran dari web (password default `admin123`) |
| `/health` | Cek path database yang sedang dipakai |

Fitur tambahan yang mengikuti desain:

- **Pasien lama**: cari berdasarkan NIK, No. Rekam Medis, atau No. HP — data langsung
  mengisi form pendaftaran.
- **Pilih dokter**: pilihan dokter otomatis menyesuaikan poli; server memakai dokter
  yang dipilih bila memang bertugas di poli itu.
- **Live antrean**: nomor yang sedang dilayani/berikutnya dan jumlah antrean menunggu
  per poli, diperbarui otomatis tiap 10 detik.
- **Cek antrean saya**: masukkan nomor antrean atau NIK untuk melihat sisa antrean
  sebelum giliran.
- **Jadwal dokter**: hari dan jam dirapikan otomatis dari data `jadwal` desktop.


## Cara kerja saat pasien mendaftar

Dalam **satu transaksi**:

1. `counter_rm` dinaikkan → nomor rekam medis `RM-0001`
2. `INSERT INTO pasien ...`
3. `counter antrean_<POLI>` dinaikkan → nomor antrean `U-006`
4. `INSERT INTO kunjungan ...` dengan status `MENUNGGU_PEMERIKSAAN`
5. `INSERT INTO pendaftaran_web ...` (tabel baru, untuk tiket & cek status)

Karena memakai tabel `counters` yang sama dengan desktop, nomor tidak bentrok.

## Kebutuhan

- Java 17 (sudah ada di `D:\Users\T14S\Apache NetBeans\jdk`)
- Maven (sudah ada di `D:\Users\T14S\Apache NetBeans\java\maven\bin\mvn.cmd`)
- File `medicare.db` milik aplikasi desktop

## Menjalankan

### Cara 1 — klik `run.bat`

### Cara 2 — terminal

```bat
cd /d "D:\PBO\file pro\medicare-web"
set "JAVA_HOME=D:\Users\T14S\Apache NetBeans\jdk"
"D:\Users\T14S\Apache NetBeans\java\maven\bin\mvn.cmd" spring-boot:run
```

Buka <http://localhost:8080>.

## Mengatur path database (PENTING)

Secara default web memakai mode **otomatis**: ia mencari file `medicare.db` pada daftar
kandidat di `src/main/resources/application.properties`, lalu memilih yang **paling
terakhir diubah**.

```properties
medicare.db.path=${MEDICARE_DB:}
medicare.db.candidates=D:/PBO/file pro/Medicare-main_update_v2/Medicare-main/medicare.db,D:/MK PBO/Medicare_Update/medicare.db,${user.home}/.medicore/medicare.db,medicare.db
```

Ini penting karena di komputer ini ada beberapa salinan proyek. File yang terakhir
dipakai desktop akan otomatis dipilih. Path yang sedang aktif bisa dilihat di
<http://localhost:8080/health> atau di log saat aplikasi start:

```
Database SQLite yang dipakai: D:\...\medicare.db  (dipilih otomatis: file medicare.db terbaru)
```

Kalau ingin **mengunci** ke satu file tertentu (paling aman untuk presentasi), isi
salah satu:

```bat
set "MEDICARE_DB=D:\PBO\file pro\Medicare-main_update_v2\Medicare-main\medicare.db"
```

atau ubah `medicare.db.path` di `application.properties`:

```properties
medicare.db.path=D:/PBO/file pro/Medicare-main_update_v2/Medicare-main/medicare.db
```

atau lewat JVM argument (sama seperti desktop):

```bat
mvn spring-boot:run -Dspring-boot.run.jvmArguments="-Dmedicore.db=D:/PBO/file pro/Medicare-main_update_v2/Medicare-main/medicare.db"
```

Kalau path salah, aplikasi **sengaja gagal start** dengan pesan jelas — supaya tidak
diam-diam membuat database kosong.

> Catatan: mode otomatis hanya memilih saat aplikasi start. Kalau setelah itu kamu
> membuka desktop dari folder proyek yang berbeda, keduanya bisa memakai file berbeda.
> Untuk presentasi, kunci path-nya dengan `MEDICARE_DB`.

## Membuka dari HP

1. Cari IP laptop: `ipconfig` (mis. `192.168.1.10`).
2. HP harus di WiFi yang sama.
3. Buka `http://192.168.1.10:8080`.
4. Kalau tidak bisa, izinkan Java/port 8080 di Windows Firewall.

## Agar data web langsung terlihat di desktop

Desktop menyimpan data di memori dan hanya memuat ulang saat aplikasi dibuka.
Jadi setelah pasien mendaftar dari web, ada dua cara agar datanya muncul:

1. **Restart aplikasi desktop**, atau
2. Tekan tombol **Muat Ulang** di header aplikasi desktop.

Tombol **Muat Ulang** sudah ditambahkan ke dua salinan proyek desktop di komputer ini:

- `D:\MK PBO\Medicare_Update`
- `D:\PBO\file pro\Medicare-main_update_v2\Medicare-main`

Perubahannya:

**1. `KlinikService.java` — method `muatUlang()`**

```java
/** Memuat ulang seluruh data dari SQLite (mis. setelah ada pendaftaran dari web). */
public boolean muatUlang() {
    DataKlinik baru = penyimpanan.muat();
    if (baru == null) return false;
    DataKlinik lama = konteks.data;
    lama.getDaftarUser().clear();        lama.getDaftarUser().addAll(baru.getDaftarUser());
    lama.getDaftarDokter().clear();      lama.getDaftarDokter().addAll(baru.getDaftarDokter());
    lama.getDaftarObat().clear();        lama.getDaftarObat().addAll(baru.getDaftarObat());
    lama.getDaftarPasien().clear();      lama.getDaftarPasien().addAll(baru.getDaftarPasien());
    lama.getDaftarKunjungan().clear();   lama.getDaftarKunjungan().addAll(baru.getDaftarKunjungan());
    lama.getDaftarPenggantian().clear(); lama.getDaftarPenggantian().addAll(baru.getDaftarPenggantian());
    lama.getDaftarPengeluaran().clear(); lama.getDaftarPengeluaran().addAll(baru.getDaftarPengeluaran());
    lama.getCounterAntrean().clear();    lama.getCounterAntrean().putAll(baru.getCounterAntrean());
    lama.setCounterRM(baru.getCounterRM());
    lama.setCounterTransaksi(baru.getCounterTransaksi());
    return true;
}
```

**2. `MainFrame.java` — tombol di header**

`buatHeader(service, user)` diubah menjadi `buatHeader(service, user, tabs)`, lalu di
bagian `kanan` ditambahkan sebelum tombol Logout:

```java
JButton muatUlang = Tema.sekunder(new JButton("Muat Ulang"));
muatUlang.setToolTipText("Ambil data terbaru dari database (mis. pendaftaran dari web)");
muatUlang.addActionListener(e -> {
    if (!service.muatUlang()) {
        JOptionPane.showMessageDialog(this, "Tidak ada data yang bisa dimuat.",
                "Muat Ulang", JOptionPane.WARNING_MESSAGE);
        return;
    }
    Refreshable r = UiUtil.cariRefreshable(tabs.getSelectedComponent());
    if (r != null) r.refresh();
});
kanan.add(muatUlang);
```

Setelah menekan tombol, buka tab **Pendaftaran Pasien** — pasien dari web langsung
muncul di antrean dengan status **Menunggu Pemeriksaan**.

## Catatan keamanan

- **Jangan** taruh `medicare.db` di folder `src/main/resources/static` atau `public`.
  File itu akan bisa diunduh siapa saja.
- Web ini tidak punya login pasien; data yang ditampilkan di `/cek` hanya untuk
  NIK/kode tiket yang dimasukkan.
- Ganti password admin lewat `app.admin.password` atau env `MEDICARE_ADMIN_PASSWORD`.
- Untuk demo, jalankan di laptop. Untuk produksi, pasang HTTPS dan batasi akses.

## Troubleshooting

| Gejala | Penyebab / solusi |
|---|---|
| `File database SQLite tidak ditemukan` | Path di `application.properties` salah. Lihat `/health` dan samakan dengan desktop. |
| `Tidak ada file medicare.db pada daftar kandidat` | Semua path kandidat tidak ada. Set `MEDICARE_DB` ke file `.db` milik desktop. |
| `bukan database MediCare yang valid` | Path menunjuk file lain (bukan `medicare.db`). |
| `database is locked` | Pastikan WAL aktif (otomatis) dan desktop tidak menyimpan transaksi panjang. Coba ulang. |
| `Belum ada dokter untuk poli ...` | Tabel `dokter` kosong untuk poli itu. Tambah dokter dari desktop. |
| Data tidak muncul di desktop | Tekan tombol **Muat Ulang** di header desktop, atau restart desktop. |
| Data masuk ke DB yang salah | Web dan desktop memakai folder proyek berbeda. Kunci path dengan `MEDICARE_DB` (lihat atas). |
| Port 8080 dipakai | Ganti `server.port` di `application.properties`. |

## Sudah diuji

Pengujian dilakukan pada **salinan** database (bukan database asli):

- `GET /`, `/daftar`, `/cek`, `/admin`, `/health` → status 200.
- `POST /daftar` → membuat nomor RM, nomor antrean, dan kode tiket; tersimpan di
  `pasien`, `kunjungan`, `pendaftaran_web`; counter ikut naik.
- `/cek` berdasarkan NIK → status **Menunggu Pemeriksaan** muncul.
- Data yang dibuat web dibaca ulang oleh kode desktop (`PenyimpananDatabase.muat()`):
  nama, RM, antrean, poli, dokter, keluhan, dan status semuanya benar.
- Mode auto-detect memilih file `medicare.db` yang paling baru diubah.


## Reset data demo

Hapus pendaftaran yang dibuat dari web (tidak menyentuh data desktop lain):

```sql
DELETE FROM pendaftaran_web;
-- Hapus juga pasien/kunjungan yang dibuat web bila perlu:
-- DELETE FROM kunjungan WHERE nomor_antrean IN (SELECT nomor_antrean FROM pendaftaran_web);
-- DELETE FROM pasien WHERE no_rekam_medis IN (SELECT no_rekam_medis FROM pendaftaran_web);
```

Jangan jalankan perintah hapus di atas pada database yang sudah dipakai untuk demo
presentasi tanpa backup.
