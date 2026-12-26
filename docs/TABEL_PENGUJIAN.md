# Tabel Pengujian Black-Box MediCare (TC01 - TC83)

**Mata Kuliah:** Pemrograman Berbasis Objek  
**Aplikasi:** MediCare - Sistem Informasi Manajemen Klinik  
**Tanggal pengujian:** 26 Desember 2026  
**Runner:** `src/test/java/com/medicare/UjiTabelBlackBox.java` (database SQLite sementara, `medicare.db` proyek tidak tersentuh)  
**Hasil:** 83 test case, **83 LOLOS**, **0 GAGAL**

| ID | Kategori | Fitur | Skenario | Input | Expected | Actual | Status |
|---|---|---|---|---|---|---|---|
| TC01 | Negatif | Login | Username dan password kosong | username="" password="" | Ditolak: login mengembalikan null, sesi tetap kosong | Ditolak: login mengembalikan null, sesi tetap kosong | **LOLOS** |
| TC02 | Negatif | Login | Password salah | username="admin" password="salah" | Ditolak: login mengembalikan null, sesi tetap kosong | Ditolak: login mengembalikan null, sesi tetap kosong | **LOLOS** |
| TC03 | Negatif | Login | Username tidak terdaftar | username="tidakada" password="apapun" | Ditolak: login mengembalikan null, sesi tetap kosong | Ditolak: login mengembalikan null, sesi tetap kosong | **LOLOS** |
| TC04 | Happy | Login | Login admin dengan data benar | username="admin" password="admin123" | OK: login berhasil, pengguna aktif admin (ADMIN) | OK: login berhasil, pengguna aktif admin (ADMIN) | **LOLOS** |
| TC05 | Happy | Login | Login dokter dengan data benar | username="sari" password="dokter123" | OK: login berhasil, pengguna aktif sari (DOKTER) | OK: login berhasil, pengguna aktif sari (DOKTER) | **LOLOS** |
| TC06 | Happy | Login | Logout mengosongkan sesi | klik Logout setelah login | OK: sesi kosong (pengguna aktif null) | OK: sesi kosong (pengguna aktif null) | **LOLOS** |
| TC07 | Happy | Kelola Dokter | Tambah dokter dengan data valid | nama="dr. Uji Coba", NIK="3374999900000001", HP="08123456" (8 digit, batas minimum), poli=UMUM, jadwal="Senin-Jumat 08:00-12:00" (username otomatis "drujicoba", password awal "dokter123") | OK: dokter tersimpan, akun login otomatis drujicoba aktif | OK: dokter tersimpan, akun drujicoba aktif | **LOLOS** |
| TC08 | Negatif | Kelola Dokter | Nama dokter kosong | nama="   " | Ditolak: Nama dokter wajib diisi. | Ditolak: Nama dokter wajib diisi. | **LOLOS** |
| TC09 | Boundary | Kelola Dokter | NIK 15 digit (di bawah batas) | NIK="337499990000009" | Ditolak: NIK harus 16 digit angka. | Ditolak: NIK harus 16 digit angka. | **LOLOS** |
| TC10 | Negatif | Kelola Dokter | NIK 16 digit mengandung huruf | NIK="33749999000000AB" | Ditolak: NIK harus 16 digit angka. | Ditolak: NIK harus 16 digit angka. | **LOLOS** |
| TC11 | Negatif | Kelola Dokter | NIK sudah terdaftar | NIK="3374999900000001" (milik dr. Uji Coba) | Ditolak: NIK sudah terdaftar atas nama dr. Uji Coba. | Ditolak: NIK sudah terdaftar atas nama dr. Uji Coba. | **LOLOS** |
| TC12 | Boundary | Kelola Dokter | No. HP 7 digit (di bawah batas) | HP="0812345" | Ditolak: No. HP harus 8-15 digit angka. | Ditolak: No. HP harus 8-15 digit angka. | **LOLOS** |
| TC13 | Negatif | Kelola Dokter | Poli tidak dipilih | poli=null | Ditolak: Poli wajib dipilih. | Ditolak: Poli wajib dipilih. | **LOLOS** |
| TC14 | Negatif | Kelola Dokter | Jadwal praktik kosong | jadwal="   " | Ditolak: Jadwal praktik wajib diisi (mis. Senin-Jumat 08:00-12:00). | Ditolak: Jadwal praktik wajib diisi (mis. Senin-Jumat 08:00-12:00). | **LOLOS** |
| TC15 | Boundary | Kelola Dokter | Username otomatis 2 karakter (di bawah batas) | nama="ab" (username otomatis "ab") | Ditolak: Username 3-30 karakter: huruf, angka, titik, garis bawah, atau strip. | Ditolak: Username 3-30 karakter: huruf, angka, titik, garis bawah, atau strip. | **LOLOS** |
| TC16 | Happy | Kelola Dokter | Nama dokter mengandung spasi (username otomatis tanpa spasi) | nama="dokter h" | OK: dokter tersimpan, username otomatis "dokterh" (spasi dibuang) | OK: dokter tersimpan, username otomatis "dokterh" (spasi dibuang) | **LOLOS** |
| TC17 | Happy | Kelola Dokter | Nama sama dengan akun yang sudah ada (username otomatis diberi akhiran) | nama="sari" | OK: dokter tersimpan, username otomatis "sari2" (tidak bentrok dengan akun sari) | OK: dokter tersimpan, username otomatis "sari2" (tidak bentrok dengan akun sari) | **LOLOS** |
| TC18 | Boundary | Kelola Dokter | No. HP 16 digit (di atas batas) | HP="0812345678901234" | Ditolak: No. HP harus 8-15 digit angka. | Ditolak: No. HP harus 8-15 digit angka. | **LOLOS** |
| TC19 | Happy | Kelola Dokter | Ubah data dokter | nama="dr. Uji Coba Baru", HP="08987654321", poli=ANAK, jadwal="Selasa-Kamis 09:00-13:00" | OK: data dokter berhasil diubah | OK: data dokter berhasil diubah (nama, HP, poli, jadwal) | **LOLOS** |
| TC20 | Happy | Kelola Dokter | Reset password dokter | password baru="sandiBaru1" | OK: password lama ditolak, password baru diterima | OK: password lama ditolak, password baru diterima | **LOLOS** |
| TC21 | Happy | Kelola Dokter | Hapus dokter | pilih dr. Uji Coba Baru lalu Hapus | OK: dokter dan akunnya terhapus | OK: dokter dr. Uji Coba Baru dan akunnya terhapus | **LOLOS** |
| TC22 | Happy | Stok Obat | Tambah obat dengan data valid | nama="  Obat Uji   Baru  ", satuan="tablet", batas="5", stok="50", harga="15.000" | OK: obat tersimpan (kode OB011, nama dirapikan, harga 15000, stok 50, batas 5) | OK: obat tersimpan (kode OB011, nama "Obat Uji Baru", harga 15000, stok 50, batas 5) | **LOLOS** |
| TC23 | Negatif | Stok Obat | Nama obat duplikat | nama="obat uji baru", satuan="tablet", batas="5", stok="10", harga="1000" | Ditolak: Obat "Obat Uji Baru" sudah ada (OB011). Gunakan Tambah Stok. | Ditolak: Obat "Obat Uji Baru" sudah ada (OB011). Gunakan Tambah Stok. | **LOLOS** |
| TC24 | Negatif | Stok Obat | Nama obat kosong | nama="   " | Ditolak: Nama obat wajib diisi. | Ditolak: Nama obat wajib diisi. | **LOLOS** |
| TC25 | Negatif | Stok Obat | Satuan kosong | satuan="   " | Ditolak: Satuan wajib diisi (mis. tablet, kapsul, botol). | Ditolak: Satuan wajib diisi (mis. tablet, kapsul, botol). | **LOLOS** |
| TC26 | Negatif | Stok Obat | Harga berisi huruf | harga="abc" | Ditolak: Harga wajib diisi, mis. 1500. | Ditolak: Harga wajib diisi, mis. 1500. | **LOLOS** |
| TC27 | Boundary | Stok Obat | Harga 0 (batas bawah) | harga="0" | Ditolak: Harga harus lebih dari 0. | Ditolak: Harga harus lebih dari 0. | **LOLOS** |
| TC28 | Negatif | Stok Obat | Harga negatif (tanda minus) | harga="-10.000" | Ditolak: Harga tidak boleh negatif. | Ditolak: Harga tidak boleh negatif. | **LOLOS** |
| TC29 | Boundary | Stok Obat | Batas minimal 0 (batas bawah) | batas="0" | Ditolak: Batas minimal harus 1 atau lebih. | Ditolak: Batas minimal harus 1 atau lebih. | **LOLOS** |
| TC30 | Negatif | Stok Obat | Tambah stok negatif | tambah stok="-3" | Ditolak: Tambah stok tidak boleh negatif. | Ditolak: Tambah stok tidak boleh negatif. | **LOLOS** |
| TC31 | Negatif | Stok Obat | Tambah stok desimal | tambah stok="2.5" | Ditolak: Tambah stok harus berupa angka bulat. | Ditolak: Tambah stok harus berupa angka bulat. | **LOLOS** |
| TC32 | Happy | Stok Obat | Ubah obat dan tambah stok | nama="Obat Uji Baru 2", satuan="kapsul", batas="10", harga="16.500", tambah stok="25" | OK: perubahan tersimpan, stok menjadi 75 | OK: perubahan tersimpan, stok menjadi 75 | **LOLOS** |
| TC33 | Boundary | Stok Obat | Ubah obat dengan tambah stok 0 (batas bawah) | tambah stok="0" (form ubah obat) | Ditolak: Tambah stok harus lebih dari 0. | Ditolak: Tambah stok harus lebih dari 0. | **LOLOS** |
| TC34 | Happy | Stok Obat | Hapus obat yang sudah punya riwayat stok | pilih Obat Uji Baru 2 lalu Hapus | OK: obat terhapus, riwayat stok tetap tersimpan | OK: obat terhapus, riwayat stok tetap tersimpan | **LOLOS** |
| TC35 | Happy | Pendaftaran Pasien | Daftar pasien reguler dengan data valid | nama="Budi Santoso", NIK 16 digit, HP="08123456" (8 digit, batas minimum), alamat="Jl. Mawar No. 1", keluhan="Demam", poli=UMUM, dokter=dr. Sari | OK: pasien terdaftar, nomor RM dan antrean U-yyMMdd-nnn terbentuk, status MENUNGGU_PEMERIKSAAN | OK: antrean U-261226-001, RM RM-0001, status MENUNGGU_PEMERIKSAAN | **LOLOS** |
| TC36 | Happy | Pendaftaran Pasien | Daftar kedua di poli sama mendapat nomor urut berikutnya | nama="Siti Aminah", NIK 16 digit, HP="081234567890", poli=UMUM, dokter=dr. Sari | OK: nomor antrean berurutan (+1) | OK: antrean U-261226-002 (urut +1 dari U-261226-001) | **LOLOS** |
| TC37 | Happy | Pendaftaran Pasien | Daftar pasien BPJS dengan nomor 13 digit | nama="Ani Lestari", noBPJS="3301000000001" (13 digit, batas minimum), poli=ANAK, dokter=dr. Budi | OK: pasien BPJS tersimpan, nomor BPJS 13 digit, antrean berawalan A- | OK: pasien BPJS tersimpan, antrean A-261226-001 | **LOLOS** |
| TC38 | Negatif | Pendaftaran Pasien | Nama pasien kosong | nama="  " | Ditolak: Nama, alamat, NIK, dan keluhan wajib diisi. | Ditolak: Nama, alamat, NIK, dan keluhan wajib diisi. | **LOLOS** |
| TC39 | Boundary | Pendaftaran Pasien | NIK 15 digit (di bawah batas) | NIK="337400000000001" | Ditolak: NIK harus 16 digit angka. | Ditolak: NIK harus 16 digit angka. | **LOLOS** |
| TC40 | Boundary | Pendaftaran Pasien | NIK 17 digit (di atas batas) | NIK="33740000000000001" | Ditolak: NIK harus 16 digit angka. | Ditolak: NIK harus 16 digit angka. | **LOLOS** |
| TC41 | Boundary | Pendaftaran Pasien | No. HP 7 digit (di bawah batas) | HP="0812345" | Ditolak: No. HP harus 8-15 digit angka. | Ditolak: No. HP harus 8-15 digit angka. | **LOLOS** |
| TC42 | Boundary | Pendaftaran Pasien | No. HP 16 digit (di atas batas) | HP="0812345678901234" | Ditolak: No. HP harus 8-15 digit angka. | Ditolak: No. HP harus 8-15 digit angka. | **LOLOS** |
| TC43 | Boundary | Pendaftaran Pasien | No. BPJS 12 digit (di bawah batas) | noBPJS="330100000000" | Ditolak: Nomor BPJS harus 13 digit angka. | Ditolak: Nomor BPJS harus 13 digit angka. | **LOLOS** |
| TC44 | Negatif | Pemeriksaan Dokter | Simpan pemeriksaan sebelum memanggil pasien | klik Simpan tanpa Panggil | Ditolak: Panggil pasien terlebih dahulu. | Ditolak: Panggil pasien terlebih dahulu. | **LOLOS** |
| TC45 | Happy | Pemeriksaan Dokter | Panggil pasien di antrean | pilih U-261226-003 lalu Panggil | OK: pasien dipanggil oleh dr. Sari | OK: pasien dipanggil, dokterPemeriksa = dr. Sari | **LOLOS** |
| TC46 | Negatif | Pemeriksaan Dokter | Dokter lain memanggil pasien yang sama | login andi lalu Panggil U-261226-003 | Ditolak: Pasien ini sudah dipanggil oleh dr. Sari. | Ditolak: Pasien ini sudah dipanggil oleh dr. Sari. | **LOLOS** |
| TC47 | Negatif | Pemeriksaan Dokter | Format tekanan darah salah | tensi="120-80" | Ditolak: Tekanan darah format 120/80. | Ditolak: Tekanan darah format 120/80. | **LOLOS** |
| TC48 | Negatif | Pemeriksaan Dokter | Tinggi badan berisi huruf | tinggi="abc" | Ditolak: Tinggi badan harus berupa angka. | Ditolak: Tinggi badan harus berupa angka. | **LOLOS** |
| TC49 | Boundary | Pemeriksaan Dokter | Tinggi badan 0 (batas bawah) | tinggi="0" | Ditolak: Tinggi dan berat badan harus lebih dari 0. | Ditolak: Tinggi dan berat badan harus lebih dari 0. | **LOLOS** |
| TC50 | Negatif | Pemeriksaan Dokter | Berat badan negatif | berat="-5" | Ditolak: Tinggi dan berat badan harus lebih dari 0. | Ditolak: Tinggi dan berat badan harus lebih dari 0. | **LOLOS** |
| TC51 | Negatif | Pemeriksaan Dokter | Diagnosis kosong | diagnosis="   " | Ditolak: Diagnosis wajib diisi. | Ditolak: Diagnosis wajib diisi. | **LOLOS** |
| TC52 | Happy | Pemeriksaan Dokter | Simpan pemeriksaan valid dengan resep | tinggi="170", berat="65,5", tensi="120/80", diagnosis="Demam virus", resep=Paracetamol (OB001) x2 + Amoxicillin (OB002) x1 | OK: status MENUNGGU_APOTEK, berat 65.5, resep 2 item tersimpan | OK: status MENUNGGU_APOTEK, berat 65.5, resep 2 item tersimpan | **LOLOS** |
| TC53 | Negatif | Penyerahan Obat | Serahkan obat untuk pasien yang belum diperiksa | pasien status MENUNGGU_PEMERIKSAAN lalu Serahkan | Ditolak: Kunjungan tidak sedang menunggu apotek. | Ditolak: Kunjungan tidak sedang menunggu apotek. | **LOLOS** |
| TC54 | Boundary | Penyerahan Obat | Stok obat kurang (butuh 6, stok 5) | resep Dekongestan (OB009) x6, stok OB009=5 | Ditolak: Obat tidak tersedia / stok kurang: - Dekongestan (butuh 6, stok 5) | Ditolak: Obat tidak tersedia / stok kurang: - Dekongestan (butuh 6, stok 5) | **LOLOS** |
| TC55 | Happy | Penyerahan Obat | Serahkan obat dengan stok cukup | resep Paracetamol (OB001) x2 + Amoxicillin (OB002) x1, apoteker="Apoteker Uji" | OK: status MENUNGGU_PEMBAYARAN, stok OB001 -2 & OB002 -1, riwayat KELUAR tercatat | OK: status MENUNGGU_PEMBAYARAN, stok OB001 -2 & OB002 -1, riwayat KELUAR tercatat | **LOLOS** |
| TC56 | Negatif | Penyerahan Obat | Serahkan obat dua kali untuk pasien yang sama | serahkan ulang antrean U-261226-003 | Ditolak: Kunjungan tidak sedang menunggu apotek. | Ditolak: Kunjungan tidak sedang menunggu apotek. | **LOLOS** |
| TC57 | Boundary | Pembayaran Kasir | Bayar kurang Rp 1 | metode=CASH, jumlah=54499 (tagihan 54500) | Ditolak: Pembayaran kurang Rp 1. | Ditolak: Pembayaran kurang Rp 1. | **LOLOS** |
| TC58 | Boundary | Pembayaran Kasir | Bayar Rp 0 | metode=CASH, jumlah=0 | Ditolak: Pembayaran kurang Rp 54.500. | Ditolak: Pembayaran kurang Rp 54.500. | **LOLOS** |
| TC59 | Negatif | Pembayaran Kasir | Nominal berisi huruf dibaca 0 | nominal="abc" (bacaUang = 0) | Ditolak: Pembayaran kurang Rp 54.500. | Ditolak: Pembayaran kurang Rp 54.500. | **LOLOS** |
| TC60 | Negatif | Pembayaran Kasir | Nominal negatif dipertahankan | nominal="-15.000" (bacaUang = -15000) | Ditolak: Pembayaran kurang Rp 69.500. | Ditolak: Pembayaran kurang Rp 69.500. | **LOLOS** |
| TC61 | Negatif | Pembayaran Kasir | Nominal NaN | jumlah=Double.NaN | Ditolak: Nominal pembayaran tidak valid. | Ditolak: Nominal pembayaran tidak valid. | **LOLOS** |
| TC62 | Negatif | Pembayaran Kasir | Metode pembayaran tidak dipilih | metode=null | Ditolak: Metode pembayaran wajib dipilih. | Ditolak: Metode pembayaran wajib dipilih. | **LOLOS** |
| TC63 | Happy | Pembayaran Kasir | Bayar pas sejumlah tagihan (batas bawah) | metode=CASH, jumlah=54500 | OK: pembayaran sukses, kode TRX-xxxx, kembalian Rp 0, status SELESAI | OK: pembayaran sukses (TRX-0001), kembalian Rp 0, status SELESAI | **LOLOS** |
| TC64 | Happy | Pembayaran Kasir | Bayar lebih Rp 5.000 dari tagihan | metode=CASH, jumlah=59500 (tagihan 54500) | OK: kembalian Rp 5000, status SELESAI | OK: kembalian Rp 5000, status SELESAI | **LOLOS** |
| TC65 | Negatif | Pembayaran Kasir | Bayar ulang transaksi yang sudah SELESAI | bayar lagi antrean U-261226-003 | Ditolak: Kunjungan tidak sedang menunggu pembayaran. | Ditolak: Kunjungan tidak sedang menunggu pembayaran. | **LOLOS** |
| TC66 | Happy | Void Transaksi | Void retur obat / pasien batal | pilih TRX-0001 lalu Batalkan - Retur obat / pasien batal | OK: pembayaran BATAL, kunjungan BATAL, stok OB001 +2 & OB002 +1, riwayat RETUR tercatat | OK: pembayaran BATAL, kunjungan BATAL, stok OB001 +2 & OB002 +1, riwayat RETUR tercatat | **LOLOS** |
| TC67 | Negatif | Void Transaksi | Void transaksi yang sudah BATAL | void ulang TRX-0001 mode retur obat | Ditolak: Transaksi TRX-0001 sudah berstatus BATAL sebelumnya. | Ditolak: Transaksi TRX-0001 sudah berstatus BATAL sebelumnya. | **LOLOS** |
| TC68 | Negatif | Void Transaksi | Kunjungan BATAL tidak bisa dibayar lagi | bayar antrean U-261226-003 setelah BATAL | Ditolak: Kunjungan tidak sedang menunggu pembayaran. | Ditolak: Kunjungan tidak sedang menunggu pembayaran. | **LOLOS** |
| TC69 | Happy | Void Transaksi | Void koreksi pembayaran | pilih TRX-0002 lalu Batalkan - Koreksi pembayaran | OK: pembayaran lama BATAL, kunjungan kembali MENUNGGU_PEMBAYARAN, stok tetap | OK: pembayaran lama BATAL, kunjungan kembali MENUNGGU_PEMBAYARAN, stok tetap | **LOLOS** |
| TC70 | Happy | Void Transaksi | Bayar ulang setelah koreksi pembayaran | metode=TRANSFER, jumlah=64500 (tagihan 54500 + 10000) | OK: kode transaksi baru, kembalian Rp 10.000, status SELESAI | OK: kode transaksi baru TRX-0003, kembalian Rp 10.000, status SELESAI | **LOLOS** |
| TC71 | Negatif | Laporan & Ekspor | Periode terbalik (mulai setelah akhir) | mulai=hari ini, akhir=kemarin | Ditolak: Tanggal mulai tidak boleh setelah tanggal akhir. | Ditolak: Tanggal mulai tidak boleh setelah tanggal akhir. | **LOLOS** |
| TC72 | Negatif | Laporan & Ekspor | Ekspor CSV pada periode kosong | periode 01/01/2000 s.d. 01/01/2000 lalu Ekspor CSV | Ditolak: Tidak ada data transaksi pada periode ini untuk diekspor. | Ditolak: Tidak ada data transaksi pada periode ini untuk diekspor. | **LOLOS** |
| TC73 | Negatif | Laporan & Ekspor | Ekspor PDF pada periode kosong | periode 01/01/2000 s.d. 01/01/2000 lalu Ekspor PDF | Ditolak: Tidak ada data transaksi pada periode ini untuk diekspor. | Ditolak: Tidak ada data transaksi pada periode ini untuk diekspor. | **LOLOS** |
| TC74 | Happy | Laporan & Ekspor | Riwayat dan ringkasan periode hari ini | periode hari ini s.d. hari ini | OK: riwayat memuat transaksi SUKSES dan BATAL, ringkasan hanya non-BATAL | OK: riwayat 2 transaksi (SUKSES & BATAL); ringkasan 1 transaksi non-BATAL, omzet Rp 54.500 | **LOLOS** |
| TC75 | Happy | Laporan & Ekspor | Ekspor CSV periode berisi data | periode hari ini s.d. hari ini lalu Ekspor CSV | OK: file CSV dibuat, header lengkap, baris SUKSES & BATAL, ringkasan omzet | OK: file laporan-uji.csv dibuat: header lengkap, baris SUKSES & BATAL, ringkasan 1 transaksi / Rp 54.500 | **LOLOS** |
| TC76 | Happy | Laporan & Ekspor | Ekspor PDF periode berisi data | periode hari ini s.d. hari ini lalu Ekspor PDF | OK: file PDF dibuat, berheader %PDF | OK: file laporan-uji.pdf dibuat (1621 byte), berheader %PDF | **LOLOS** |
| TC77 | Happy | Finance | Tambah pengeluaran dengan data valid | tanggal=hari ini, kategori=OPERASIONAL, keterangan="  Listrik Januari  ", jumlah="25.000" | OK: pengeluaran tersimpan Rp 25.000, keterangan dirapikan, total hari ini Rp 25.000 | OK: pengeluaran tersimpan Rp 25.000 (Listrik Januari), total pengeluaran hari ini Rp 25.000 | **LOLOS** |
| TC78 | Negatif | Finance | Nominal pengeluaran negatif | jumlah="-50.000" | Ditolak: Jumlah pengeluaran harus lebih dari 0. | Ditolak: Jumlah pengeluaran harus lebih dari 0. | **LOLOS** |
| TC79 | Negatif | Finance | Nominal pengeluaran berisi huruf | jumlah="abc" | Ditolak: Jumlah pengeluaran harus lebih dari 0. | Ditolak: Jumlah pengeluaran harus lebih dari 0. | **LOLOS** |
| TC80 | Boundary | Finance | Nominal pengeluaran 0 (batas bawah) | jumlah="0" | Ditolak: Jumlah pengeluaran harus lebih dari 0. | Ditolak: Jumlah pengeluaran harus lebih dari 0. | **LOLOS** |
| TC81 | Negatif | Finance | Tanggal pengeluaran kosong | tanggal=null | Ditolak: Tanggal pengeluaran wajib diisi. | Ditolak: Tanggal pengeluaran wajib diisi. | **LOLOS** |
| TC82 | Negatif | Finance | Kategori pengeluaran kosong | kategori=null | Ditolak: Kategori pengeluaran wajib dipilih. | Ditolak: Kategori pengeluaran wajib dipilih. | **LOLOS** |
| TC83 | Happy | Finance | Laporan laba rugi periode hari ini | periode hari ini s.d. hari ini | OK: pemasukan = pendapatan layanan + obat = omzet non-BATAL, laba bersih = pemasukan - pengeluaran | OK: pemasukan Rp 54.500 = layanan Rp 50.000 + obat Rp 4.500; laba bersih Rp 29.500 | **LOLOS** |

## Ringkasan per Fitur

| Fitur | Jumlah Test Case | LOLOS | GAGAL |
|---|---|---|---|
| Login | 6 | 6 | 0 |
| Kelola Dokter | 15 | 15 | 0 |
| Stok Obat | 13 | 13 | 0 |
| Pendaftaran Pasien | 9 | 9 | 0 |
| Pemeriksaan Dokter | 9 | 9 | 0 |
| Penyerahan Obat | 4 | 4 | 0 |
| Pembayaran Kasir | 9 | 9 | 0 |
| Void Transaksi | 5 | 5 | 0 |
| Laporan & Ekspor | 6 | 6 | 0 |
| Finance | 7 | 7 | 0 |
| **Total** | **83** | **83** | **0** |

> Catatan: seluruh test case dijalankan otomatis lewat lapisan layanan `KlinikService` dengan database uji baru di folder sementara. Untuk mencoba ulang, buka `UjiTabelBlackBox.java` di NetBeans lalu klik kanan -> **Run File (Shift+F6)**.
