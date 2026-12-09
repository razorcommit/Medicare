package com.medicare.db;

import com.medicare.model.*;
import com.medicare.service.DataKlinik;

import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Layer persistensi data klinik ke SQLite via JDBC.
 * Menyimpan seluruh data sistem ke dalam file database lokal `medicare.db`.
 */
public class PenyimpananDatabase {

    public boolean adaData() {
        if (!KoneksiDatabase.isTersedia()) return false;
        KoneksiDatabase.inisialisasiSkema();
        try (Connection conn = KoneksiDatabase.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM dokter")) {
            return rs.next() && rs.getInt(1) > 0;
        } catch (SQLException e) {
            return false;
        }
    }

    public DataKlinik muat() throws SQLException {
        KoneksiDatabase.inisialisasiSkema();
        DataKlinik data = new DataKlinik();

        try (Connection conn = KoneksiDatabase.getConnection()) {
            // 1. Muat Dokter
            Map<String, Dokter> dokterByNik = new HashMap<>();
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT nama, nik, no_hp, poli, jadwal FROM dokter")) {
                while (rs.next()) {
                    String nama = rs.getString("nama");
                    String nik = rs.getString("nik");
                    String noHp = rs.getString("no_hp");
                    Poli poli = Poli.valueOf(rs.getString("poli"));
                    String jadwal = rs.getString("jadwal");
                    Dokter d = new Dokter(nama, nik, noHp, poli, jadwal);
                    data.getDaftarDokter().add(d);
                    dokterByNik.put(nik, d);
                }
            }

            // 2. Muat Users
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT username, password_salt, password_hash, nama_tampil, role, dokter_nik, nik FROM users")) {
                while (rs.next()) {
                    String username = rs.getString("username");
                    String salt = rs.getString("password_salt");
                    String hash = rs.getString("password_hash");
                    String namaTampil = rs.getString("nama_tampil");
                    Role role = Role.valueOf(rs.getString("role"));
                    String dNik = rs.getString("dokter_nik");
                    String nik = rs.getString("nik");
                    Dokter dokter = dNik != null ? dokterByNik.get(dNik) : null;
                    User u = new User(username, salt, hash, namaTampil, role, dokter, nik);
                    data.getDaftarUser().add(u);
                }
            }

            // 3. Muat Obat
            Map<String, Obat> obatByKode = new HashMap<>();
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT kode, nama, satuan, harga, stok, batas_minimal FROM obat")) {
                while (rs.next()) {
                    String kode = rs.getString("kode");
                    String nama = rs.getString("nama");
                    String satuan = rs.getString("satuan");
                    double harga = rs.getDouble("harga");
                    int stok = rs.getInt("stok");
                    int batasMinimal = rs.getInt("batas_minimal");
                    Obat o = new Obat(kode, nama, satuan, harga, stok, batasMinimal);
                    data.getDaftarObat().add(o);
                    obatByKode.put(kode, o);
                }
            }

            // 4. Muat Pasien
            Map<String, Pasien> pasienByRm = new HashMap<>();
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT no_rekam_medis, nama, nik, no_hp, alamat, keluhan, jenis_pasien, no_bpjs FROM pasien")) {
                while (rs.next()) {
                    String noRm = rs.getString("no_rekam_medis");
                    String nama = rs.getString("nama");
                    String nik = rs.getString("nik");
                    String noHp = rs.getString("no_hp");
                    String alamat = rs.getString("alamat");
                    String keluhan = rs.getString("keluhan");
                    String jenis = rs.getString("jenis_pasien");
                    String noBpjs = rs.getString("no_bpjs");

                    Pasien p = "BPJS".equalsIgnoreCase(jenis)
                            ? new PasienBPJS(noRm, nama, nik, noHp, alamat, keluhan, noBpjs)
                            : new PasienReguler(noRm, nama, nik, noHp, alamat, keluhan);
                    data.getDaftarPasien().add(p);
                    pasienByRm.put(noRm, p);
                }
            }

            // 5. Muat Penggantian Dokter
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT dokter_asal_nik, dokter_pengganti_nik, tanggal, alasan FROM penggantian_dokter")) {
                while (rs.next()) {
                    Dokter asal = dokterByNik.get(rs.getString("dokter_asal_nik"));
                    Dokter pengganti = dokterByNik.get(rs.getString("dokter_pengganti_nik"));
                    String tglStr = rs.getString("tanggal");
                    LocalDate tgl = (tglStr != null && !tglStr.isEmpty()) ? LocalDate.parse(tglStr) : LocalDate.now();
                    String alasan = rs.getString("alasan");
                    if (asal != null && pengganti != null) {
                        data.getDaftarPenggantian().add(new PenggantianDokter(asal, pengganti, tgl, alasan));
                    }
                }
            }

            // 6. Muat Kunjungan
            Map<String, Kunjungan> kunjunganByAntrean = new HashMap<>();
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT nomor_antrean, pasien_rm, dokter_nik, poli, dokter_pemeriksa_nik, waktu_daftar, status, dipanggil, diserahkan_oleh FROM kunjungan ORDER BY id ASC")) {
                while (rs.next()) {
                    String noAntrean = rs.getString("nomor_antrean");
                    Pasien p = pasienByRm.get(rs.getString("pasien_rm"));
                    Dokter d = dokterByNik.get(rs.getString("dokter_nik"));
                    Poli poli = Poli.valueOf(rs.getString("poli"));
                    if (p != null && d != null) {
                        Kunjungan k = new Kunjungan(noAntrean, p, d, poli);
                        String pmNik = rs.getString("dokter_pemeriksa_nik");
                        if (pmNik != null) k.setDokterPemeriksa(dokterByNik.get(pmNik));
                        String waktuStr = rs.getString("waktu_daftar");
                        if (waktuStr != null && !waktuStr.isEmpty()) {
                            try {
                                k.setWaktuDaftar(LocalDateTime.parse(waktuStr));
                            } catch (Exception ignored) {}
                        }
                        k.setStatus(Kunjungan.Status.valueOf(rs.getString("status")));
                        k.setDipanggil(rs.getInt("dipanggil") == 1);
                        k.setDiserahkanOleh(rs.getString("diserahkan_oleh"));
                        data.getDaftarKunjungan().add(k);
                        kunjunganByAntrean.put(noAntrean, k);
                    }
                }
            }

            // 7. Muat Pemeriksaan & Resep
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT id, kunjungan_antrean, tinggi_badan, berat_badan, tekanan_darah, alergi, riwayat_penyakit, diagnosis FROM pemeriksaan")) {
                while (rs.next()) {
                    int pId = rs.getInt("id");
                    String noAntrean = rs.getString("kunjungan_antrean");
                    Kunjungan k = kunjunganByAntrean.get(noAntrean);
                    if (k != null) {
                        double tb = rs.getDouble("tinggi_badan");
                        double bb = rs.getDouble("berat_badan");
                        String tensi = rs.getString("tekanan_darah");
                        String alergi = rs.getString("alergi");
                        String riwayat = rs.getString("riwayat_penyakit");
                        String diagnosis = rs.getString("diagnosis");

                        Resep resep = new Resep();
                        try (PreparedStatement pst = conn.prepareStatement("SELECT obat_kode, jumlah, aturan_pakai FROM resep_item WHERE pemeriksaan_id = ?")) {
                            pst.setInt(1, pId);
                            try (ResultSet rsItem = pst.executeQuery()) {
                                while (rsItem.next()) {
                                    Obat ob = obatByKode.get(rsItem.getString("obat_kode"));
                                    if (ob != null) {
                                        resep.tambah(new ItemResep(ob, rsItem.getInt("jumlah"), rsItem.getString("aturan_pakai")));
                                    }
                                }
                            }
                        }
                        Pemeriksaan pem = new Pemeriksaan(tb, bb, tensi, alergi, riwayat, diagnosis, resep);
                        k.setPemeriksaan(pem);
                    }
                }
            }

            // 8. Muat Pembayaran
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT kunjungan_antrean, kode_transaksi, metode, tagihan, dibayar, waktu, status FROM pembayaran")) {
                while (rs.next()) {
                    String noAntrean = rs.getString("kunjungan_antrean");
                    Kunjungan k = kunjunganByAntrean.get(noAntrean);
                    if (k != null) {
                        String kode = rs.getString("kode_transaksi");
                        MetodeBayar metode = MetodeBayar.valueOf(rs.getString("metode"));
                        double tagihan = rs.getDouble("tagihan");
                        double dibayar = rs.getDouble("dibayar");
                        String waktuStr = rs.getString("waktu");
                        LocalDateTime waktu = LocalDateTime.now();
                        if (waktuStr != null && !waktuStr.isEmpty()) {
                            try {
                                waktu = LocalDateTime.parse(waktuStr);
                            } catch (Exception ignored) {}
                        }
                        Pembayaran bayar = new Pembayaran(kode, metode, tagihan, dibayar, waktu,
                                rs.getString("status"));
                        k.setPembayaran(bayar);
                    }
                }
            }

            // 9. Muat Pengeluaran
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT id, tanggal, kategori, keterangan, jumlah FROM pengeluaran")) {
                while (rs.next()) {
                    LocalDate tanggal = LocalDate.parse(rs.getString("tanggal"));
                    KategoriPengeluaran kategori = KategoriPengeluaran.valueOf(rs.getString("kategori"));
                    data.getDaftarPengeluaran().add(new Pengeluaran(rs.getString("id"), tanggal, kategori,
                            rs.getString("keterangan"), rs.getDouble("jumlah")));
                }
            }

            // 10. Muat Counters
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT kunci, nilai FROM counters")) {
                while (rs.next()) {
                    String k = rs.getString("kunci");
                    int val = rs.getInt("nilai");
                    if ("counter_rm".equals(k)) data.setCounterRM(val);
                    else if ("counter_transaksi".equals(k)) data.setCounterTransaksi(val);
                    else if (k.startsWith("antrean_")) {
                        try {
                            Poli p = Poli.valueOf(k.substring(8));
                            data.getCounterAntrean().put(p, val);
                        } catch (IllegalArgumentException ignored) {}
                    }
                }
            }
        }

        return data;
    }

    public void simpan(DataKlinik data) throws SQLException {
        KoneksiDatabase.inisialisasiSkema();
        try (Connection conn = KoneksiDatabase.getConnection()) {
            conn.setAutoCommit(false);
            try {
                // Simpan / update Dokter
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO dokter (nama, nik, no_hp, poli, jadwal) VALUES (?, ?, ?, ?, ?) " +
                        "ON CONFLICT(nik) DO UPDATE SET nama=excluded.nama, no_hp=excluded.no_hp, poli=excluded.poli, jadwal=excluded.jadwal")) {
                    for (Dokter d : data.getDaftarDokter()) {
                        ps.setString(1, d.getNama());
                        ps.setString(2, d.getNik());
                        ps.setString(3, d.getNoHp());
                        ps.setString(4, d.getPoli().name());
                        ps.setString(5, d.getJadwal());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }

                // Simpan / update Users
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO users (username, password_salt, password_hash, nama_tampil, role, dokter_nik, nik) VALUES (?, ?, ?, ?, ?, ?, ?) " +
                        "ON CONFLICT(username) DO UPDATE SET password_salt=excluded.password_salt, password_hash=excluded.password_hash, nama_tampil=excluded.nama_tampil, role=excluded.role, dokter_nik=excluded.dokter_nik, nik=excluded.nik")) {
                    for (User u : data.getDaftarUser()) {
                        ps.setString(1, u.getUsername());
                        ps.setString(2, u.getSalt());
                        ps.setString(3, u.getHash());
                        ps.setString(4, u.getNamaTampil());
                        ps.setString(5, u.getRole().name());
                        ps.setString(6, u.getDokter() != null ? u.getDokter().getNik() : null);
                        ps.setString(7, u.getNik());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }

                // Upsert di atas tidak menghapus baris. Hapus akun & dokter yang sudah tidak ada
                // di memori (mis. setelah admin menghapus dokter) agar tidak muncul lagi saat dibuka ulang.
                hapusYangTidakAda(conn, "users", "username",
                        data.getDaftarUser().stream().map(User::getUsername).toList());
                hapusYangTidakAda(conn, "dokter", "nik",
                        data.getDaftarDokter().stream().map(Dokter::getNik).toList());

                // Simpan / update Obat
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO obat (kode, nama, satuan, harga, stok, batas_minimal) VALUES (?, ?, ?, ?, ?, ?) " +
                        "ON CONFLICT(kode) DO UPDATE SET nama=excluded.nama, satuan=excluded.satuan, harga=excluded.harga, " +
                        "stok=excluded.stok, batas_minimal=excluded.batas_minimal")) {
                    for (Obat o : data.getDaftarObat()) {
                        ps.setString(1, o.getKode());
                        ps.setString(2, o.getNama());
                        ps.setString(3, o.getSatuan());
                        ps.setDouble(4, o.getHarga());
                        ps.setInt(5, o.getStok());
                        ps.setInt(6, o.getBatasMinimal());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }

                // Simpan / update Pasien
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO pasien (no_rekam_medis, nama, nik, no_hp, alamat, keluhan, jenis_pasien, no_bpjs) VALUES (?, ?, ?, ?, ?, ?, ?, ?) " +
                        "ON CONFLICT(no_rekam_medis) DO UPDATE SET nama=excluded.nama, nik=excluded.nik, no_hp=excluded.no_hp, alamat=excluded.alamat, keluhan=excluded.keluhan, no_bpjs=excluded.no_bpjs")) {
                    for (Pasien p : data.getDaftarPasien()) {
                        ps.setString(1, p.getNoRekamMedis());
                        ps.setString(2, p.getNama());
                        ps.setString(3, p.getNik());
                        ps.setString(4, p.getNoHp());
                        ps.setString(5, p.getAlamat());
                        ps.setString(6, p.getKeluhan());
                        ps.setString(7, p.getJenisPasien());
                        ps.setString(8, p instanceof PasienBPJS ? ((PasienBPJS) p).getNoBPJS() : null);
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }

                // Simpan Penggantian Dokter
                try (Statement st = conn.createStatement()) {
                    st.executeUpdate("DELETE FROM penggantian_dokter");
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO penggantian_dokter (dokter_asal_nik, dokter_pengganti_nik, tanggal, alasan) VALUES (?, ?, ?, ?)")) {
                    for (PenggantianDokter pg : data.getDaftarPenggantian()) {
                        ps.setString(1, pg.getDokterAsal().getNik());
                        ps.setString(2, pg.getDokterPengganti().getNik());
                        ps.setString(3, pg.getTanggal().toString());
                        ps.setString(4, pg.getAlasan());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }

                // Simpan / update Kunjungan
                for (Kunjungan k : data.getDaftarKunjungan()) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO kunjungan (nomor_antrean, pasien_rm, dokter_nik, poli, dokter_pemeriksa_nik, waktu_daftar, status, dipanggil, diserahkan_oleh) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) " +
                            "ON CONFLICT(nomor_antrean) DO UPDATE SET status=excluded.status, dipanggil=excluded.dipanggil, dokter_pemeriksa_nik=excluded.dokter_pemeriksa_nik, diserahkan_oleh=excluded.diserahkan_oleh")) {
                        ps.setString(1, k.getNomorAntrean());
                        ps.setString(2, k.getPasien().getNoRekamMedis());
                        ps.setString(3, k.getDokter().getNik());
                        ps.setString(4, k.getPoli().name());
                        ps.setString(5, k.getDokterPemeriksa() != null ? k.getDokterPemeriksa().getNik() : null);
                        ps.setString(6, k.getWaktuDaftar().toString());
                        ps.setString(7, k.getStatus().name());
                        ps.setInt(8, k.isDipanggil() ? 1 : 0);
                        ps.setString(9, k.getDiserahkanOleh());
                        ps.executeUpdate();
                    }

                    // Simpan Pemeriksaan & Resep jika ada
                    if (k.getPemeriksaan() != null) {
                        Pemeriksaan pem = k.getPemeriksaan();
                        int pId = -1;
                        try (PreparedStatement ps = conn.prepareStatement(
                                "INSERT INTO pemeriksaan (kunjungan_antrean, tinggi_badan, berat_badan, tekanan_darah, alergi, riwayat_penyakit, diagnosis) " +
                                "VALUES (?, ?, ?, ?, ?, ?, ?) " +
                                "ON CONFLICT(kunjungan_antrean) DO UPDATE SET tinggi_badan=excluded.tinggi_badan, berat_badan=excluded.berat_badan, tekanan_darah=excluded.tekanan_darah, alergi=excluded.alergi, riwayat_penyakit=excluded.riwayat_penyakit, diagnosis=excluded.diagnosis",
                                Statement.RETURN_GENERATED_KEYS)) {
                            ps.setString(1, k.getNomorAntrean());
                            ps.setDouble(2, pem.getTinggiBadan());
                            ps.setDouble(3, pem.getBeratBadan());
                            ps.setString(4, pem.getTekananDarah());
                            ps.setString(5, pem.getAlergi());
                            ps.setString(6, pem.getRiwayatPenyakit());
                            ps.setString(7, pem.getDiagnosis());
                            ps.executeUpdate();
                            try (ResultSet rs = ps.getGeneratedKeys()) {
                                if (rs.next()) pId = rs.getInt(1);
                            }
                        }

                        if (pId == -1) {
                            try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM pemeriksaan WHERE kunjungan_antrean = ?")) {
                                ps.setString(1, k.getNomorAntrean());
                                try (ResultSet rs = ps.executeQuery()) {
                                    if (rs.next()) pId = rs.getInt(1);
                                }
                            }
                        }

                        if (pId != -1 && pem.getResep() != null) {
                            try (PreparedStatement psDel = conn.prepareStatement("DELETE FROM resep_item WHERE pemeriksaan_id = ?")) {
                                psDel.setInt(1, pId);
                                psDel.executeUpdate();
                            }
                            try (PreparedStatement ps = conn.prepareStatement(
                                    "INSERT INTO resep_item (pemeriksaan_id, obat_kode, jumlah, aturan_pakai) VALUES (?, ?, ?, ?)")) {
                                for (ItemResep item : pem.getResep().getItems()) {
                                    ps.setInt(1, pId);
                                    ps.setString(2, item.getObat().getKode());
                                    ps.setInt(3, item.getJumlah());
                                    ps.setString(4, item.getAturanPakai());
                                    ps.addBatch();
                                }
                                ps.executeBatch();
                            }
                        }
                    }

                    // Simpan Pembayaran jika ada
                    if (k.getPembayaran() != null) {
                        Pembayaran b = k.getPembayaran();
                        try (PreparedStatement ps = conn.prepareStatement(
                                "INSERT INTO pembayaran (kunjungan_antrean, kode_transaksi, metode, tagihan, dibayar, kembalian, waktu) " +
                                "VALUES (?, ?, ?, ?, ?, ?, ?) " +
                                "ON CONFLICT(kunjungan_antrean) DO UPDATE SET metode=excluded.metode, tagihan=excluded.tagihan, dibayar=excluded.dibayar, kembalian=excluded.kembalian")) {
                            ps.setString(1, k.getNomorAntrean());
                            ps.setString(2, b.getKodeTransaksi());
                            ps.setString(3, b.getMetode().name());
                            ps.setDouble(4, b.getTagihan());
                            ps.setDouble(5, b.getDibayar());
                            ps.setDouble(6, b.getKembalian());
                            ps.setString(7, b.getWaktu().toString());
                            ps.executeUpdate();
                        }
                    }
                }

                // Simpan Pengeluaran
                try (Statement st = conn.createStatement()) {
                    st.executeUpdate("DELETE FROM pengeluaran");
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO pengeluaran (id, tanggal, kategori, keterangan, jumlah) VALUES (?, ?, ?, ?, ?)")) {
                    for (Pengeluaran p : data.getDaftarPengeluaran()) {
                        ps.setString(1, p.getId());
                        ps.setString(2, p.getTanggal().toString());
                        ps.setString(3, p.getKategori().name());
                        ps.setString(4, p.getKeterangan());
                        ps.setDouble(5, p.getJumlah());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }

                // Simpan Counters
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO counters (kunci, nilai) VALUES (?, ?) ON CONFLICT(kunci) DO UPDATE SET nilai=MAX(counters.nilai, excluded.nilai)")) {
                    ps.setString(1, "counter_rm");
                    ps.setInt(2, data.getCounterRM());
                    ps.addBatch();

                    ps.setString(1, "counter_transaksi");
                    ps.setInt(2, data.getCounterTransaksi());
                    ps.addBatch();

                    for (Map.Entry<Poli, Integer> entry : data.getCounterAntrean().entrySet()) {
                        ps.setString(1, "antrean_" + entry.getKey().name());
                        ps.setInt(2, entry.getValue());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }

                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    /**
     * Menghapus baris pada {@code tabel} yang nilai {@code kolom}-nya tidak ada di {@code nilai}.
     * Dipakai agar penghapusan di memori benar-benar tersimpan (upsert saja tidak menghapus baris).
     * Nama tabel/kolom berasal dari konstanta internal, bukan input pengguna.
     */
    private static void hapusYangTidakAda(Connection conn, String tabel, String kolom,
                                          List<String> nilai) throws SQLException {
        if (nilai.isEmpty()) {
            try (Statement st = conn.createStatement()) {
                st.executeUpdate("DELETE FROM " + tabel);
            }
            return;
        }
        String tanda = String.join(", ", Collections.nCopies(nilai.size(), "?"));
        try (PreparedStatement ps = conn.prepareStatement(
                "DELETE FROM " + tabel + " WHERE " + kolom + " NOT IN (" + tanda + ")")) {
            for (int i = 0; i < nilai.size(); i++) ps.setString(i + 1, nilai.get(i));
            ps.executeUpdate();
        }
    }
}
