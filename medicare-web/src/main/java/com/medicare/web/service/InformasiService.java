package com.medicare.web.service;

import com.medicare.web.db.Database;
import com.medicare.web.model.AntreanPoli;
import com.medicare.web.model.AntreanSaya;
import com.medicare.web.model.Dokter;
import com.medicare.web.model.JadwalDokter;
import com.medicare.web.model.PasienLama;
import com.medicare.web.model.Poli;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Membaca data pendukung dari database desktop: jadwal dokter, ringkasan antrean,
 * posisi antrean pasien, dan data pasien lama.
 *
 * Semua query hanya membaca (SELECT), kecuali penyiapan tabel yang dilakukan {@link Database}.
 */
@Service
public class InformasiService {

    /** "Senin-Rabu 13:00-16:00" -> hari "Senin–Rabu", jam "13:00–16:00". */
    private static final Pattern POLA_JADWAL = Pattern.compile(
            "^(.*?)\\s+(\\d{1,2})[.:](\\d{2})\\s*[-–]\\s*(\\d{1,2})[.:](\\d{2})$");

    private static final Pattern POLA_NOMOR_ANTREAN = Pattern.compile("^[A-Za-z]-(\\d{6}-)?\\d{1,4}$");

    private final Database db;

    public InformasiService(Database db) {
        this.db = db;
    }

    // ------------------------------------------------------------------
    // Jadwal dokter
    // ------------------------------------------------------------------

    public List<JadwalDokter> jadwalDokter(String poliFilter) {
        String sql = "SELECT nama, nik, poli, jadwal FROM dokter "
                + (poliFilter == null ? "" : "WHERE poli = ? ")
                + "ORDER BY id";
        List<JadwalDokter> hasil = new ArrayList<>();

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (poliFilter != null) {
                ps.setString(1, poliFilter);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String poliName = rs.getString("poli");
                    Poli poli = poliDari(poliName);
                    String[] hariJam = pisahJadwal(rs.getString("jadwal"));
                    boolean adaJadwal = !"-".equals(hariJam[0]);
                    hasil.add(new JadwalDokter(
                            rs.getString("nama"),
                            rs.getString("nik"),
                            poliName,
                            poli.getLabel(),
                            hariJam[0],
                            hariJam[1],
                            adaJadwal ? "Praktek" : "Belum ada jadwal"));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca jadwal dokter: " + e.getMessage(), e);
        }
        return hasil;
    }

    /** Semua dokter, dipakai untuk pilihan dokter di form pendaftaran. */
    public List<Dokter> semuaDokter() {
        String sql = "SELECT nama, nik, poli, jadwal FROM dokter ORDER BY id";
        List<Dokter> hasil = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                hasil.add(new Dokter(
                        rs.getString("nama"),
                        rs.getString("nik"),
                        poliDari(rs.getString("poli")),
                        rs.getString("jadwal")));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca data dokter: " + e.getMessage(), e);
        }
        return hasil;
    }

    // ------------------------------------------------------------------
    // Live antrean
    // ------------------------------------------------------------------

    /** Ringkasan semua poli: nomor yang sedang dilayani/berikutnya dan jumlah yang menunggu. */
    public List<AntreanPoli> ringkasanAntrean() {
        List<AntreanPoli> hasil = new ArrayList<>();
        try (Connection conn = db.getConnection()) {
            for (Poli poli : Poli.values()) {
                String dilayani = satuNilai(conn,
                        "SELECT nomor_antrean FROM kunjungan "
                                + "WHERE poli = ? AND dipanggil = 1 AND status = 'MENUNGGU_PEMERIKSAAN' "
                                + "ORDER BY id DESC LIMIT 1",
                        poli.name());
                int menunggu = hitung(conn,
                        "SELECT COUNT(*) FROM kunjungan "
                                + "WHERE poli = ? AND status = 'MENUNGGU_PEMERIKSAAN' AND dipanggil = 0",
                        poli.name());
                String berikutnya = satuNilai(conn,
                        "SELECT nomor_antrean FROM kunjungan "
                                + "WHERE poli = ? AND status = 'MENUNGGU_PEMERIKSAAN' ORDER BY id ASC LIMIT 1",
                        poli.name());
                String terakhir = satuNilai(conn,
                        "SELECT nomor_antrean FROM kunjungan WHERE poli = ? ORDER BY id DESC LIMIT 1",
                        poli.name());

                String nomor;
                String keterangan;
                boolean aktif = dilayani != null;

                if (dilayani != null) {
                    nomor = dilayani;
                    keterangan = "Sedang dilayani";
                } else if (berikutnya != null) {
                    nomor = berikutnya;
                    keterangan = "Antrean berikutnya";
                } else if (terakhir != null) {
                    nomor = terakhir;
                    keterangan = "Tidak ada antrean aktif";
                } else {
                    nomor = null;
                    keterangan = "Belum ada antrean";
                }

                hasil.add(new AntreanPoli(poli.name(), poli.getLabel(), nomor,
                        keterangan, menunggu, aktif));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca antrean: " + e.getMessage(), e);
        }
        return hasil;
    }

    /** Poli yang paling layak ditampilkan di beranda: yang sedang dilayani, lalu yang paling ramai. */
    public AntreanPoli sorotan(List<AntreanPoli> daftar) {
        if (daftar.isEmpty()) {
            return new AntreanPoli(Poli.UMUM.name(), Poli.UMUM.getLabel(),
                    null, "Belum ada antrean", 0, false);
        }
        AntreanPoli ramai = daftar.get(0);
        for (AntreanPoli a : daftar) {
            if (a.isDilayani()) return a;
            if (a.getMenunggu() > ramai.getMenunggu()) ramai = a;
        }
        return ramai;
    }

    /** Cari posisi antrean berdasarkan nomor antrean atau NIK. */
    public AntreanSaya cariAntreanSaya(String kata) {
        String kunci = kata == null ? "" : kata.trim();
        if (kunci.isEmpty()) return AntreanSaya.tidakDitemukan();

        boolean lewatNomor = POLA_NOMOR_ANTREAN.matcher(kunci).matches();
        String sql = "SELECT k.id, k.nomor_antrean, k.poli, k.status, k.dipanggil, p.nama "
                + "FROM kunjungan k JOIN pasien p ON p.no_rekam_medis = k.pasien_rm "
                + (lewatNomor
                    ? "WHERE UPPER(k.nomor_antrean) = ? "
                    : "WHERE p.nik = ? ")
                + "ORDER BY k.id DESC LIMIT 1";

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, lewatNomor ? kunci.toUpperCase() : kunci);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return AntreanSaya.tidakDitemukan();

                int id = rs.getInt("id");
                String nomor = rs.getString("nomor_antrean");
                String poliName = rs.getString("poli");
                String status = rs.getString("status");
                boolean dipanggil = rs.getInt("dipanggil") == 1;
                Poli poli = poliDari(poliName);
                String keterangan;

                if ("MENUNGGU_PEMERIKSAAN".equals(status)) {
                    if (dipanggil) {
                        keterangan = "Sedang dipanggil. Silakan menuju " + poli.getLabel() + ".";
                    } else {
                        int sisa = hitung(conn,
                                "SELECT COUNT(*) FROM kunjungan "
                                        + "WHERE poli = ? AND status = 'MENUNGGU_PEMERIKSAAN' "
                                        + "AND dipanggil = 0 AND id < ?",
                                poliName, id);
                        keterangan = sisa == 0
                                ? "Anda antrean berikutnya. Silakan menunggu di " + poli.getLabel() + "."
                                : sisa + " nomor lagi sebelum giliran Anda.";
                    }
                } else if ("MENUNGGU_APOTEK".equals(status)) {
                    keterangan = "Sedang menunggu obat di apotek.";
                } else if ("MENUNGGU_PEMBAYARAN".equals(status)) {
                    keterangan = "Menunggu pembayaran di kasir.";
                } else if ("SELESAI".equals(status)) {
                    keterangan = "Pendaftaran dan pelayanan sudah selesai.";
                } else {
                    keterangan = status;
                }

                return new AntreanSaya(true, nomor, poliName, poli.getLabel(), keterangan);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal mencari antrean: " + e.getMessage(), e);
        }
    }

    // ------------------------------------------------------------------
    // Pasien lama
    // ------------------------------------------------------------------

    /** Cari pasien yang sudah pernah berobat berdasarkan NIK, nomor RM, atau nomor HP. */
    public PasienLama cariPasienLama(String nik, String rm, String hp) {
        List<String> syarat = new ArrayList<>();
        List<String> nilai = new ArrayList<>();

        if (tidakKosong(nik)) {
            syarat.add("nik = ?");
            nilai.add(nik.trim());
        }
        if (tidakKosong(rm)) {
            syarat.add("UPPER(no_rekam_medis) = ?");
            nilai.add(rm.trim().toUpperCase());
        }
        if (tidakKosong(hp)) {
            syarat.add("no_hp = ?");
            nilai.add(hp.trim());
        }
        if (syarat.isEmpty()) return null;

        String sql = "SELECT no_rekam_medis, nama, nik, no_hp, alamat, jenis_pasien, no_bpjs "
                + "FROM pasien WHERE " + String.join(" AND ", syarat)
                + " ORDER BY rowid DESC LIMIT 1";

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < nilai.size(); i++) {
                ps.setString(i + 1, nilai.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return new PasienLama(
                        rs.getString("no_rekam_medis"),
                        rs.getString("nama"),
                        rs.getString("nik"),
                        rs.getString("no_hp"),
                        rs.getString("alamat"),
                        rs.getString("jenis_pasien"),
                        rs.getString("no_bpjs"));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal mencari data pasien: " + e.getMessage(), e);
        }
    }

    // ------------------------------------------------------------------
    // Utilitas
    // ------------------------------------------------------------------

    private static String satuNilai(Connection conn, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    private static int hitung(Connection conn, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private static Poli poliDari(String nama) {
        try {
            return Poli.valueOf(nama);
        } catch (RuntimeException e) {
            return Poli.UMUM;
        }
    }

    private static String[] pisahJadwal(String jadwal) {
        if (jadwal == null || jadwal.isBlank()) {
            return new String[]{"-", "-"};
        }
        String teks = jadwal.trim();
        Matcher m = POLA_JADWAL.matcher(teks);
        if (m.matches()) {
            String hari = m.group(1).replace("-", "–").trim();
            String jam = m.group(2) + ":" + m.group(3) + "–" + m.group(4) + ":" + m.group(5);
            return new String[]{hari, jam};
        }
        return new String[]{teks.replace("-", "–"), "-"};
    }

    private static boolean tidakKosong(String s) {
        return s != null && !s.trim().isEmpty();
    }
}
