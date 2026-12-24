package com.medicare.service;

import com.medicare.db.DataAksesException;
import com.medicare.db.DokterDAO;
import com.medicare.db.KunjunganDAO;
import com.medicare.db.PenggantianDokterDAO;
import com.medicare.db.UserDAO;
import com.medicare.model.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Pattern;

/** Logika bisnis dokter: data dokter, akun login dokter, jadwal tugas harian, dan penggantian dokter. */
public class DokterService {
    private static final Pattern POLA_USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,30}");
    private static final DateTimeFormatter FORMAT_TANGGAL = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private final KonteksKlinik konteks;
    private final DataKlinik data;
    private final DokterDAO dokterDAO = new DokterDAO();
    private final UserDAO userDAO = new UserDAO();
    private final PenggantianDokterDAO penggantianDAO = new PenggantianDokterDAO();
    private final KunjunganDAO kunjunganDAO = new KunjunganDAO();

    DokterService(KonteksKlinik konteks) {
        this.konteks = konteks;
        this.data = konteks.data;
    }

    // ---------- Akses data ----------
    public List<Dokter> getDaftarDokter() { return Collections.unmodifiableList(data.daftarDokter); }
    public List<PenggantianDokter> getDaftarPenggantian() { return Collections.unmodifiableList(data.daftarPenggantian); }

    private static LocalDate hariIni() { return LocalDate.now(); }

    // ---------- Tugas dokter per hari (termasuk penggantian) ----------
    /** Poli yang menjadi tugas dokter pada tanggal tertentu: poli sendiri (kecuali berhalangan) + poli dokter yang digantikan. */
    private Set<Poli> poliBertugas(Dokter d, LocalDate tgl, Collection<PenggantianDokter> daftar) {
        Set<Poli> r = EnumSet.noneOf(Poli.class);
        boolean berhalangan = false;
        for (PenggantianDokter p : daftar) {
            if (!p.getTanggal().equals(tgl)) continue;
            if (p.getDokterAsal() == d) berhalangan = true;
            if (p.getDokterPengganti() == d) r.add(p.getDokterAsal().getPoli());
        }
        if (!berhalangan) r.add(d.getPoli());
        return r;
    }

    public Set<Poli> getPoliBertugas(Dokter d, LocalDate tgl) { return poliBertugas(d, tgl, data.daftarPenggantian); }

    public boolean isBerhalangan(Dokter d, LocalDate tgl) {
        for (PenggantianDokter p : data.daftarPenggantian)
            if (p.getTanggal().equals(tgl) && p.getDokterAsal() == d) return true;
        return false;
    }

    /** Dokter yang bertugas melayani sebuah poli hari ini (dokter yang berhalangan tidak termasuk, pengganti termasuk). */
    public List<Dokter> getDokterBertugas(Poli poli) {
        List<Dokter> r = new ArrayList<>();
        for (Dokter d : data.daftarDokter) if (getPoliBertugas(d, hariIni()).contains(poli)) r.add(d);
        return r;
    }

    /** Status dokter hari ini untuk ditampilkan di tabel admin. */
    public String getStatusHariIni(Dokter d) {
        LocalDate t = hariIni();
        for (PenggantianDokter p : data.daftarPenggantian)
            if (p.getTanggal().equals(t) && p.getDokterAsal() == d)
                return "Berhalangan - digantikan " + p.getDokterPengganti().getNama();
        List<String> digantikan = new ArrayList<>();
        for (PenggantianDokter p : data.daftarPenggantian)
            if (p.getTanggal().equals(t) && p.getDokterPengganti() == d) digantikan.add(p.getDokterAsal().getNama());
        return digantikan.isEmpty() ? "Bertugas" : "Bertugas (menggantikan " + String.join(", ", digantikan) + ")";
    }

    // ---------- Admin: kelola dokter ----------
    public User getAkunDokter(Dokter d) {
        for (User u : data.daftarUser) if (u.getDokter() == d) return u;
        return null;
    }

    /** Username login otomatis dari nama dokter: huruf/angka kecil, maksimal 24 karakter, dan unik. */
    public String usernameOtomatis(String nama) {
        String dasar = nama == null ? "" : nama.toLowerCase().replaceAll("[^a-z0-9]", "");
        if (dasar.isBlank()) dasar = "dokter";
        if (dasar.length() > 24) dasar = dasar.substring(0, 24);
        String calon = dasar;
        int n = 1;
        while (usernameDipakai(calon)) calon = dasar + (++n);
        return calon;
    }

    private boolean usernameDipakai(String username) {
        for (User u : data.daftarUser) if (u.getUsername().equalsIgnoreCase(username)) return true;
        return false;
    }

    /** Menambah dokter baru sekaligus membuat akun login-nya (username & password ditentukan admin). */
    public Dokter tambahDokterBaru(String nama, String nik, String noHp, Poli poli, String jadwal,
                                   String username, String password) {
        nama = nama == null ? "" : nama.trim();
        nik = nik == null ? "" : nik.trim();
        noHp = noHp == null ? "" : noHp.trim();
        jadwal = jadwal == null ? "" : jadwal.trim();
        username = username == null ? "" : username.trim();

        if (nama.isEmpty()) throw new IllegalArgumentException("Nama dokter wajib diisi.");
        if (!nik.matches("\\d{16}")) throw new IllegalArgumentException("NIK harus 16 digit angka.");
        for (Dokter d : data.daftarDokter)
            if (d.getNik().equals(nik)) throw new IllegalArgumentException("NIK sudah terdaftar atas nama " + d.getNama() + ".");
        if (!noHp.isEmpty() && !noHp.matches("\\d{8,15}")) throw new IllegalArgumentException("No. HP harus 8-15 digit angka.");
        if (poli == null) throw new IllegalArgumentException("Poli wajib dipilih.");
        if (jadwal.isEmpty()) throw new IllegalArgumentException("Jadwal praktik wajib diisi (mis. Senin-Jumat 08:00-12:00).");
        if (!POLA_USERNAME.matcher(username).matches())
            throw new IllegalArgumentException("Username 3-30 karakter: huruf, angka, titik, garis bawah, atau strip.");
        for (User u : data.daftarUser)
            if (u.getUsername().equalsIgnoreCase(username)) throw new IllegalArgumentException("Username \"" + username + "\" sudah dipakai.");
        AuthService.validasiPassword(password);

        Dokter d = new Dokter(nama, nik, noHp, poli, jadwal);
        User akun = new User(username, password, nama, Role.DOKTER, d);
        if (konteks.menggunakanDatabase()) {
            try {
                dokterDAO.tambah(d, akun);
            } catch (DataAksesException e) {
                throw new IllegalStateException("Dokter gagal disimpan ke database. Silakan coba lagi.", e);
            }
        }
        data.daftarDokter.add(d);
        data.daftarUser.add(akun);
        konteks.simpanBerkas();
        return d;
    }

    /** Mengubah data dokter tanpa mengganti NIK (NIK dipakai sebagai kunci relasi riwayat). */
    public void ubahDokter(Dokter dokter, String nama, String noHp, Poli poli, String jadwal) {
        if (dokter == null || !data.daftarDokter.contains(dokter))
            throw new IllegalArgumentException("Dokter tidak ditemukan.");
        nama = nama == null ? "" : nama.trim();
        noHp = noHp == null ? "" : noHp.trim();
        jadwal = jadwal == null ? "" : jadwal.trim();
        if (nama.isEmpty()) throw new IllegalArgumentException("Nama dokter wajib diisi.");
        if (!noHp.isEmpty() && !noHp.matches("\\d{8,15}"))
            throw new IllegalArgumentException("No. HP harus 8-15 digit angka.");
        if (poli == null) throw new IllegalArgumentException("Poli wajib dipilih.");
        if (jadwal.isEmpty()) throw new IllegalArgumentException("Jadwal praktik wajib diisi (mis. Senin-Jumat 08:00-12:00).");

        String namaLama = dokter.getNama();
        String hpLama = dokter.getNoHp();
        Poli poliLama = dokter.getPoli();
        String jadwalLama = dokter.getJadwal();
        User akun = getAkunDokter(dokter);
        String namaTampilLama = akun == null ? null : akun.getNamaTampil();

        dokter.setNama(nama);
        dokter.setNoHp(noHp);
        dokter.setPoli(poli);
        dokter.setJadwal(jadwal);
        if (akun != null) akun.setNamaTampil(nama);

        if (konteks.menggunakanDatabase()) {
            try {
                dokterDAO.ubah(dokter, akun);
            } catch (DataAksesException e) {
                dokter.setNama(namaLama);
                dokter.setNoHp(hpLama);
                dokter.setPoli(poliLama);
                dokter.setJadwal(jadwalLama);
                if (akun != null) akun.setNamaTampil(namaTampilLama);
                throw new IllegalStateException("Perubahan dokter gagal disimpan ke database. Silakan coba lagi.", e);
            }
        }
        lepasPanggilanTidakValid();
        konteks.simpanBerkas();
    }

    public void resetPasswordDokter(Dokter dokter, String passwordBaru) {
        User u = getAkunDokter(dokter);
        if (u == null) throw new IllegalStateException("Akun untuk " + dokter.getNama() + " tidak ditemukan.");
        AuthService.validasiPassword(passwordBaru);
        u.setPassword(passwordBaru);
        if (konteks.menggunakanDatabase()) {
            try {
                userDAO.simpan(u);
            } catch (DataAksesException e) {
                throw new IllegalStateException("Password baru gagal disimpan ke database. Silakan coba lagi.", e);
            }
        }
        konteks.simpanBerkas();
    }

    /** Menghapus dokter beserta akun loginnya. Riwayat kunjungan yang sudah ada tetap tersimpan. */
    public void hapusDokter(Dokter dokter) {
        if (!data.daftarDokter.contains(dokter)) throw new IllegalStateException("Dokter tidak ditemukan.");

        // Pasien yang masih menunggu harus tetap bisa dilayani dokter lain di poli yang sama.
        List<PenggantianDokter> tanpaDokterIni = new ArrayList<>();
        for (PenggantianDokter p : data.daftarPenggantian)
            if (p.getDokterAsal() != dokter && p.getDokterPengganti() != dokter) tanpaDokterIni.add(p);
        LocalDate hariIni = hariIni();
        Map<Poli, Integer> menunggu = new EnumMap<>(Poli.class);
        for (Kunjungan k : data.daftarKunjungan) {
            if (k.getStatus() == Kunjungan.Status.MENUNGGU_PEMERIKSAAN
                    && (k.getDokter() == dokter || k.getDokterPemeriksa() == dokter))
                menunggu.merge(k.getPoli(), 1, Integer::sum);
        }
        for (Map.Entry<Poli, Integer> e : menunggu.entrySet()) {
            boolean adaPengganti = false;
            for (Dokter d : data.daftarDokter)
                if (d != dokter && poliBertugas(d, hariIni, tanpaDokterIni).contains(e.getKey())) { adaPengganti = true; break; }
            if (!adaPengganti)
                throw new IllegalStateException(dokter.getNama() + " tidak bisa dihapus: masih ada " + e.getValue()
                        + " pasien menunggu di " + e.getKey() + " dan tidak ada dokter lain yang bertugas di poli tersebut.\n"
                        + "Tambahkan/atur dokter pengganti atau selesaikan antrean terlebih dahulu.");
        }

        if (konteks.menggunakanDatabase()) {
            try {
                dokterDAO.hapus(dokter);
            } catch (DataAksesException e) {
                throw new IllegalStateException("Dokter gagal dihapus dari database. Silakan coba lagi.", e);
            }
        }
        data.daftarPenggantian.removeIf(p -> p.getDokterAsal() == dokter || p.getDokterPengganti() == dokter);
        data.daftarUser.removeIf(u -> u.getDokter() == dokter);
        data.daftarDokter.remove(dokter);
        lepasPanggilanTidakValid();
        konteks.simpanBerkas();
    }

    // ---------- Admin: penggantian dokter ----------
    /** Dokter A tidak bisa masuk pada tanggal tertentu, praktiknya digantikan dokter B. */
    public PenggantianDokter gantiDokter(Dokter asal, Dokter pengganti, LocalDate tanggal, String alasan) {
        if (asal == null || pengganti == null) throw new IllegalArgumentException("Pilih dokter yang berhalangan dan dokter penggantinya.");
        if (asal == pengganti) throw new IllegalArgumentException("Dokter pengganti harus berbeda dari dokter yang berhalangan.");
        if (asal.getPoli() != pengganti.getPoli())
            throw new IllegalArgumentException("Dokter pengganti harus dari poli yang sama (" + asal.getPoli() + ").");
        if (tanggal == null || tanggal.isBefore(hariIni())) throw new IllegalArgumentException("Tanggal tidak boleh sebelum hari ini.");
        if (isBerhalangan(asal, tanggal))
            throw new IllegalArgumentException(asal.getNama() + " sudah ditandai berhalangan pada " + tanggal.format(FORMAT_TANGGAL) + ".");
        if (isBerhalangan(pengganti, tanggal))
            throw new IllegalArgumentException(pengganti.getNama() + " sendiri berhalangan pada " + tanggal.format(FORMAT_TANGGAL) + ".");
        for (PenggantianDokter p : data.daftarPenggantian)
            if (p.getTanggal().equals(tanggal) && p.getDokterPengganti() == asal)
                throw new IllegalArgumentException(asal.getNama() + " sedang menggantikan " + p.getDokterAsal().getNama()
                        + " pada tanggal tersebut. Batalkan penggantian itu terlebih dahulu.");

        PenggantianDokter pg = new PenggantianDokter(asal, pengganti, tanggal, alasan == null ? "" : alasan.trim());
        if (konteks.menggunakanDatabase()) {
            try {
                penggantianDAO.tambah(pg);
            } catch (DataAksesException e) {
                throw new IllegalStateException("Jadwal penggantian gagal disimpan ke database. Silakan coba lagi.", e);
            }
        }
        data.daftarPenggantian.add(pg);
        lepasPanggilanTidakValid();
        konteks.simpanBerkas();
        return pg;
    }

    public void batalkanPenggantian(PenggantianDokter pg) {
        if (!data.daftarPenggantian.contains(pg)) throw new IllegalStateException("Data penggantian tidak ditemukan.");
        if (konteks.menggunakanDatabase()) {
            try {
                penggantianDAO.hapus(pg);
            } catch (DataAksesException e) {
                throw new IllegalStateException("Penggantian gagal dibatalkan di database. Silakan coba lagi.", e);
            }
        }
        data.daftarPenggantian.remove(pg);
        lepasPanggilanTidakValid();
        konteks.simpanBerkas();
    }

    /** Pasien yang sudah dipanggil dokter yang tidak lagi bertugas di poli itu dikembalikan ke antrean. */
    private void lepasPanggilanTidakValid() {
        LocalDate t = hariIni();
        for (Kunjungan k : data.daftarKunjungan) {
            Dokter pm = k.getDokterPemeriksa();
            if (k.getStatus() != Kunjungan.Status.MENUNGGU_PEMERIKSAAN || pm == null) continue;
            boolean valid = data.daftarDokter.contains(pm) && getPoliBertugas(pm, t).contains(k.getPoli());
            if (!valid) {
                k.batalPanggil();
                if (konteks.menggunakanDatabase()) {
                    try {
                        kunjunganDAO.simpanPanggilan(k);
                    } catch (DataAksesException e) {
                        throw new IllegalStateException("Panggilan pasien gagal diperbarui di database.", e);
                    }
                }
            }
        }
    }
}
