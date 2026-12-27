package com.medicare.ui;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Ekspor laporan teks sederhana ke berkas PDF (tanpa pustaka tambahan). */
final class EksporPdf {
    private static final DateTimeFormatter WAKTU = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    private EksporPdf() {}

    static void simpan(JComponent induk, String namaBawaan, String judul, List<String> baris) {
        JFileChooser fc = new JFileChooser();
        UiUtil.rapikanFileChooser(fc);
        fc.setDialogTitle("Ekspor PDF");
        fc.setSelectedFile(new File(namaBawaan));
        fc.setFileFilter(new FileNameExtensionFilter("Dokumen PDF (*.pdf)", "pdf"));
        if (fc.showSaveDialog(induk) != JFileChooser.APPROVE_OPTION) return;
        File berkas = fc.getSelectedFile();
        if (!berkas.getName().toLowerCase().endsWith(".pdf"))
            berkas = new File(berkas.getParentFile(), berkas.getName() + ".pdf");
        try {
            tulis(berkas, judul, baris);
            UiUtil.info(induk, "Laporan disimpan ke:\n" + berkas.getAbsolutePath());
        } catch (IOException e) {
            UiUtil.warn(induk, "Gagal menyimpan PDF: " + e.getMessage());
        }
    }

    private static void tulis(File berkas, String judul, List<String> baris) throws IOException {
        List<String> semua = new ArrayList<>();
        for (String b : baris) semua.addAll(pecah(b));
        int perHalaman = 42;
        int jumlahHalaman = Math.max(1, (semua.size() + perHalaman - 1) / perHalaman);

        List<byte[]> objek = new ArrayList<>();
        objek.add(kode("<< /Type /Catalog /Pages 2 0 R >>"));
        StringBuilder kids = new StringBuilder();
        for (int i = 0; i < jumlahHalaman; i++) {
            int pageObj = 4 + i * 2;
            if (i > 0) kids.append(' ');
            kids.append(pageObj).append(" 0 R");
        }
        objek.add(kode("<< /Type /Pages /Kids [" + kids + "] /Count " + jumlahHalaman + " >>"));
        objek.add(kode("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"));

        String dicetak = "Dicetak: " + LocalDateTime.now().format(WAKTU);
        for (int i = 0; i < jumlahHalaman; i++) {
            int pageObj = 4 + i * 2;
            int contentObj = pageObj + 1;
            objek.add(kode("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] "
                    + "/Resources << /Font << /F1 3 0 R >> >> /Contents " + contentObj + " 0 R >>"));

            StringBuilder isi = new StringBuilder();
            isi.append("BT\n/F1 18 Tf\n1 0 0 1 50 790 Tm\n(").append(escape(judul)).append(") Tj\n");
            isi.append("/F1 10 Tf\n1 0 0 1 50 768 Tm\n(").append(escape(dicetak)).append(") Tj\n");
            int y = 738;
            int mulai = i * perHalaman;
            int sampai = Math.min(semua.size(), mulai + perHalaman);
            for (int n = mulai; n < sampai; n++) {
                isi.append("/F1 10.5 Tf\n1 0 0 1 50 ").append(y).append(" Tm\n(")
                        .append(escape(semua.get(n))).append(") Tj\n");
                y -= 16;
            }
            isi.append("ET\n");
            byte[] isiBytes = isi.toString().getBytes(StandardCharsets.ISO_8859_1);
            byte[] header = kode("<< /Length " + isiBytes.length + " >>\nstream\n");
            byte[] footer = kode("\nendstream");
            byte[] gabung = new byte[header.length + isiBytes.length + footer.length];
            System.arraycopy(header, 0, gabung, 0, header.length);
            System.arraycopy(isiBytes, 0, gabung, header.length, isiBytes.length);
            System.arraycopy(footer, 0, gabung, header.length + isiBytes.length, footer.length);
            objek.add(gabung);
        }

        try (FileOutputStream out = new FileOutputStream(berkas)) {
            byte[] header = kode("%PDF-1.4\n");
            out.write(header);
            long posisi = header.length;
            long[] offset = new long[objek.size() + 1];
            for (int i = 0; i < objek.size(); i++) {
                offset[i + 1] = posisi;
                byte[] pembuka = kode((i + 1) + " 0 obj\n");
                byte[] penutup = kode("\nendobj\n");
                out.write(pembuka);
                out.write(objek.get(i));
                out.write(penutup);
                posisi += pembuka.length + objek.get(i).length + penutup.length;
            }
            long xref = posisi;
            StringBuilder tabel = new StringBuilder("xref\n0 ").append(objek.size() + 1).append('\n');
            tabel.append("0000000000 65535 f \n");
            for (int i = 1; i <= objek.size(); i++)
                tabel.append(String.format("%010d 00000 n \n", offset[i]));
            tabel.append("trailer\n<< /Size ").append(objek.size() + 1)
                    .append(" /Root 1 0 R >>\nstartxref\n").append(xref).append("\n%%EOF");
            out.write(kode(tabel.toString()));
        }
    }

    private static byte[] kode(String teks) { return teks.getBytes(StandardCharsets.ISO_8859_1); }

    private static List<String> pecah(String baris) {
        List<String> hasil = new ArrayList<>();
        String sisa = baris == null ? "" : baris;
        int maks = 98;
        while (sisa.length() > maks) {
            int potong = sisa.lastIndexOf(' ', maks);
            if (potong < 30) potong = maks;
            hasil.add(sisa.substring(0, potong));
            sisa = sisa.substring(potong).trim();
        }
        hasil.add(sisa);
        return hasil;
    }

    private static String escape(String teks) {
        StringBuilder sb = new StringBuilder();
        for (char c : teks.toCharArray()) {
            if (c == '(' || c == ')' || c == '\\') sb.append('\\').append(c);
            else if (c < 32 || c > 255) sb.append('?');
            else sb.append(c);
        }
        return sb.toString();
    }
}
