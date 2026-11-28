# MEDICORE - Sistem Informasi Manajemen Klinik (Prototype)

Aplikasi desktop Java (Swing) berbasis OOP. Data disimpan ke file di komputer sehingga **tetap ada setelah
aplikasi ditutup**; database ditambahkan setelah UTS.

## Penyimpanan data
- Lokasi file: `~/.medicore/medicore-data.dat` (folder home pengguna). Bisa diganti dengan
  `java -Dmedicore.data=/lokasi/file.dat -jar ...`.
- Data disimpan otomatis setiap ada perubahan (pendaftaran, pemeriksaan, stok, pembayaran, kelola dokter, dst).
- Saat pertama dijalankan (file belum ada) dibuat data awal (akun demo, dokter, obat).
- Untuk mengulang dari data awal: tutup aplikasi lalu hapus file data tersebut.
- Jika file rusak, file dipindahkan menjadi `*.rusak-<waktu>` dan aplikasi mulai dari data awal.
- Password disimpan sebagai hash (PBKDF2 + salt), bukan teks biasa.
- Jalankan satu instance aplikasi saja pada satu waktu.

## Cara menjalankan
Prasyarat: JDK 17+ dan Maven.

    mvn compile exec:java
    # atau
    mvn clean package
    java -jar target/medicare-1.0-SNAPSHOT.jar

Di Apache NetBeans: File > Open Project > pilih folder `medicare` > Run.

## Akun demo
| Role     | Username | Password |
|----------|----------|----------|
| Admin    | admin | admin123 |
| Dokter   | budi (Anak), rina (Ibu Hamil), hendra (THT), dewi (Gigi), sari / andi (Umum) | dokter123 |
| Apoteker | apoteker | apoteker123 |
| Kasir    | kasir | kasir123 |

## Lupa password & tampilkan password
- **Ikon mata** pada setiap kolom password (login, lupa password, tambah dokter, reset password dokter): klik untuk
  menampilkan / menyembunyikan password yang diketik. Komponennya `ui/KolomPassword.java`.
- **Lupa password** (tautan di bawah kolom password pada halaman login) untuk **dokter, apoteker, dan kasir**.
  Pengguna mengisi *username* + *NIK terdaftar*, lalu membuat password baru sendiri (min. 6 karakter).
  - NIK dokter = NIK pada data dokter; NIK apoteker/kasir disimpan pada akun (akun demo: apoteker `3301000000000007`,
    kasir `3301000000000008`; dokter demo `3301000000000001` s.d. `...06`, lihat tab Kelola Dokter).
  - Setelah 5 kali gagal, username tersebut dikunci 5 menit. Akun Admin tidak bisa memakai fitur ini.
  - Pesan gagal dibuat seragam ("Username atau NIK tidak cocok") agar tidak membocorkan username yang ada.

## Harga obat & potongan BPJS
- Tab **Stok Obat** dan resep selalu menampilkan **harga asli** obat. Potongan baru dihitung di kasir.
- Rincian kasir dan struk menampilkan: tarif layanan, tiap obat (harga asli), **subtotal**, **potongan BPJS**, lalu **total tagihan**.
  Pasien reguler tidak ada baris potongan.
- Besar potongan diatur di satu tempat: `PasienBPJS.PERSEN_DITANGGUNG` (sekarang 100 = seluruhnya ditanggung BPJS, tagihan Rp0).

## Peringatan stok menipis (apoteker)
- Obat dengan stok **20 atau kurang** dianggap menipis (`Obat.BATAS_MENIPIS`).
- Muncul sebagai: pop-up saat apoteker login, spanduk kuning di tab *Resep Masuk* dan *Stok Obat*, kolom **Status**
  (Aman / Menipis / Habis) pada tabel stok, serta peringatan setelah penyerahan obat bila stok obat itu menjadi menipis.

## Alur (sesuai flowchart)
1. **Admin**: input pasien (nama, alamat, no HP, NIK, keluhan) -> BPJS/Reguler -> pilih poli -> pilih dokter & jadwal
   -> simpan -> sistem memberi No. Rekam Medis dan No. Antrean. Status: MENUNGGU_PEMERIKSAAN.
   Dokter yang berhalangan hari ini tidak muncul di pilihan; dokter pengganti muncul.
   Admin juga mengelola dokter (tab di bawah).
2. **Dokter**: lihat antrean **hanya untuk poli yang menjadi tugasnya hari ini** -> panggil pasien -> input tinggi, berat, tekanan darah, alergi, riwayat penyakit
   -> diagnosis -> resep -> simpan. Status: MENUNGGU_APOTEK.
3. **Apoteker**: lihat resep -> cek stok. Jika tidak tersedia, muncul informasi ke dokter/pasien (stok bisa
   ditambah di tab Stok Obat, dan jenis obat baru bisa ditambahkan lewat tombol "Tambah Obat Baru"; obat juga bisa dihapus selama tidak ada di resep yang masih menunggu apotek). Jika tersedia, stok dikurangi dan penyerahan dicatat. Status: MENUNGGU_PEMBAYARAN.
4. **Kasir**: hitung biaya layanan + obat -> input pembayaran (Cash/Transfer). Jika kurang, tampil kekurangan
   dan input ulang. Jika cukup: simpan transaksi, cetak bukti (opsional). Status: SELESAI.

## Fitur admin: kelola dokter
- **Tab "Kelola Dokter"**: tambah dokter baru beserta *username* dan *password* login-nya (dibuat admin, lalu
  disampaikan ke dokter), hapus dokter (akun loginnya ikut terhapus; riwayat kunjungan tetap), dan reset password dokter.
  Dokter tidak bisa dihapus bila masih ada pasien menunggu di poli itu dan tidak ada dokter lain yang bertugas di poli tersebut.
- **Tab "Jadwal & Pengganti Dokter"**: bila dokter A tidak bisa masuk, pilih A di tabel, pilih dokter pengganti B,
  tentukan tanggal dan alasan. Pada tanggal itu A tidak melihat antrean dan tidak muncul di pendaftaran,
  sedangkan B melihat antrean poli A. Dokter pengganti hanya bisa dipilih dari **poli yang sama** dengan dokter yang berhalangan (mis. dokter Umum hanya diganti dokter Umum) (selain antrean poli B sendiri). Penggantian bisa dibatalkan.

## Struktur
- `model`   : Orang, Pasien (abstract), PasienBPJS, PasienReguler, Dokter, User, Role, Poli, Obat, ItemResep,
              Resep, Pemeriksaan, Kunjungan (+ Status), Pembayaran, MetodeBayar, PenggantianDokter
- `service` : KlinikService (login, pendaftaran, pemeriksaan, apotek, pembayaran, kelola dokter & penggantian),
              Penyimpanan (baca/tulis file), DataKlinik (seluruh data yang disimpan)
- `ui`      : LoginFrame, MainFrame, AdminPanel, DokterPanel, ApotekPanel, StokObatPanel, KasirPanel,
              RiwayatPanel, JadwalDokterPanel, KelolaDokterPanel

## Konsep OOP
- Inheritance: Pasien/Dokter extends Orang; PasienBPJS/PasienReguler extends Pasien
- Polymorphism: `hitungBiaya()` - BPJS ditanggung (Rp0), Reguler bayar penuh
- Encapsulation: atribut private + getter/setter; perubahan status lewat KlinikService
- Abstract class: Pasien
- Enum: Poli, Role, Kunjungan.Status, MetodeBayar

## Tema tampilan (UI)
Seluruh gaya ada di `ui/Tema.java` (warna, font, tombol, tab, tabel, form) dan dipasang sekali lewat `Tema.install()` di `Main`.
- Tombol: tinggi 38 px, sudut 10 px. Utama (terisi teal) = aksi pokok; `Tema.sekunder(btn)` = putih berbingkai; `Tema.bahaya(btn)` = bingkai merah untuk hapus/batalkan.
- Panel berjudul memakai `Tema.kartu("Judul")`; tabel lewat `UiUtil.table(model)` (status tampil sebagai lencana berwarna).
