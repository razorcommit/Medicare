package com.medicare.service;

import com.medicare.model.*;

/** Data awal (akun demo, dokter, obat) yang dibuat sekali saat aplikasi pertama kali dijalankan. */
final class DataAwalKlinik {
    static final String NIK_APOTEKER_DEMO = "3301000000000007";
    static final String NIK_KASIR_DEMO = "3301000000000008";

    private DataAwalKlinik() {}

    static void isi(DataKlinik data) {
        seedDokterDanUser(data);
        seedObat(data);
    }

    private static void seedDokterDanUser(DataKlinik data) {
        seedDokter(data, "dr. Budi", "3301000000000001", "08111111111", Poli.ANAK, "Senin-Rabu 13:00-16:00", "budi");
        seedDokter(data, "dr. Rina", "3301000000000002", "08222222222", Poli.IBU_HAMIL, "Senin-Jumat 09:00-12:00", "rina");
        seedDokter(data, "dr. Hendra", "3301000000000003", "08333333333", Poli.THT, "Selasa-Kamis 10:00-14:00", "hendra");
        seedDokter(data, "dr. Dewi", "3301000000000004", "08444444444", Poli.GIGI, "Kamis-Sabtu 09:00-13:00", "dewi");
        seedDokter(data, "dr. Sari", "3301000000000005", "08555555555", Poli.UMUM, "Senin-Jumat 08:00-12:00", "sari");
        seedDokter(data, "dr. Andi", "3301000000000006", "08666666666", Poli.UMUM, "Senin-Jumat 13:00-17:00", "andi");
        data.daftarUser.add(new User("admin", "admin123", "Admin Pendaftaran", Role.ADMIN, null));
        User apoteker = new User("apoteker", "apoteker123", "Apoteker Klinik", Role.APOTEKER, null);
        apoteker.setNik(NIK_APOTEKER_DEMO);
        data.daftarUser.add(apoteker);
        User kasir = new User("kasir", "kasir123", "Kasir Klinik", Role.KASIR, null);
        kasir.setNik(NIK_KASIR_DEMO);
        data.daftarUser.add(kasir);
    }

    private static void seedDokter(DataKlinik data, String nama, String nik, String hp, Poli poli, String jadwal, String username) {
        Dokter d = new Dokter(nama, nik, hp, poli, jadwal);
        data.daftarDokter.add(d);
        data.daftarUser.add(new User(username, "dokter123", nama, Role.DOKTER, d));
    }

    private static void seedObat(DataKlinik data) {
        data.daftarObat.add(new Obat("OB001", "Paracetamol 500 mg", "tablet", 1000, 200));
        data.daftarObat.add(new Obat("OB002", "Amoxicillin 500 mg", "kapsul", 2500, 100));
        data.daftarObat.add(new Obat("OB003", "Ibuprofen 400 mg", "tablet", 1500, 80));
        data.daftarObat.add(new Obat("OB004", "Cetirizine 10 mg", "tablet", 1200, 60));
        data.daftarObat.add(new Obat("OB005", "Vitamin C 500 mg", "tablet", 800, 150));
        data.daftarObat.add(new Obat("OB006", "Asam Folat 400 mcg", "tablet", 700, 120));
        data.daftarObat.add(new Obat("OB007", "Sirup Paracetamol Anak", "botol", 18000, 30));
        data.daftarObat.add(new Obat("OB008", "Obat Kumur Antiseptik", "botol", 22000, 25));
        data.daftarObat.add(new Obat("OB009", "Dekongestan", "tablet", 1800, 5));
        data.daftarObat.add(new Obat("OB010", "Antasida", "tablet", 900, 90));
    }

    /** File data lama belum punya NIK untuk akun apoteker/kasir demo; isi agar lupa password bisa dipakai. @return true bila ada yang diubah */
    static boolean lengkapiNikAkunDemo(DataKlinik data) {
        boolean berubah = false;
        for (User u : data.getDaftarUser()) {
            if (u.getRole() == Role.DOKTER || u.punyaNik()) continue;
            if (u.getRole() == Role.APOTEKER && u.getUsername().equals("apoteker")) { u.setNik(NIK_APOTEKER_DEMO); berubah = true; }
            if (u.getRole() == Role.KASIR && u.getUsername().equals("kasir")) { u.setNik(NIK_KASIR_DEMO); berubah = true; }
        }
        return berubah;
    }
}
