package com.medicare;

import com.medicare.service.KlinikService;
import com.medicare.ui.LoginFrame;
import com.medicare.ui.Tema;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class Main {
    private static final int PORT_WEB = 8080;
    private static Process prosesWeb;

    public static void main(String[] args) {
        jalankanWebOtomatis();
        Tema.install();
        KlinikService service = new KlinikService();
        service.setPenangananErrorSimpan(msg -> SwingUtilities.invokeLater(() ->
                JOptionPane.showMessageDialog(null, msg, "Gagal Menyimpan Data", JOptionPane.ERROR_MESSAGE)));
        SwingUtilities.invokeLater(() -> {
            if (service.getPeringatanMuat() != null)
                JOptionPane.showMessageDialog(null, service.getPeringatanMuat(), "Data Tidak Dapat Dimuat", JOptionPane.WARNING_MESSAGE);
            new LoginFrame(service).setVisible(true);
        });
    }

    /** Menjalankan medicare-web/run.bat sekali saat aplikasi desktop dibuka. */
    private static void jalankanWebOtomatis() {
        if (webSudahBerjalan()) return;
        File runBat = cariRunWeb();
        if (runBat == null) {
            System.err.println("MediCare Web tidak ditemukan (medicare-web/run.bat).");
            return;
        }
        File folderWeb = runBat.getParentFile();
        File log = new File(folderWeb, "medicare-web.log");
        ProcessBuilder pb = new ProcessBuilder("cmd.exe", "/c", "run.bat");
        pb.directory(folderWeb);
        pb.redirectErrorStream(true);
        pb.redirectOutput(ProcessBuilder.Redirect.appendTo(log));
        try {
            prosesWeb = pb.start();
            Runtime.getRuntime().addShutdownHook(new Thread(Main::hentikanWeb));
            System.out.println("MediCare Web dijalankan otomatis (log: " + log + ")");
        } catch (IOException e) {
            System.err.println("Gagal menjalankan MediCare Web: " + e.getMessage());
        }
    }

    /** Cek port 8080 supaya web tidak dijalankan dua kali. */
    private static boolean webSudahBerjalan() {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("127.0.0.1", PORT_WEB), 300);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /** Cari medicare-web/run.bat dari folder kerja atau dari lokasi jar/class. */
    private static File cariRunWeb() {
        List<File> akar = new ArrayList<>();
        akar.add(new File("").getAbsoluteFile());
        try {
            File lokasi = new File(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            File folder = lokasi.isFile() ? lokasi.getParentFile() : lokasi;
            for (int i = 0; i < 4 && folder != null; i++, folder = folder.getParentFile())
                akar.add(folder);
        } catch (Exception e) {
            // cukup pakai folder kerja
        }
        for (File f : akar) {
            File calon = new File(f, "medicare-web/run.bat");
            if (calon.isFile()) return calon;
        }
        return null;
    }

    /** Hentikan web yang dijalankan otomatis saat aplikasi desktop ditutup. */
    private static void hentikanWeb() {
        Process p = prosesWeb;
        if (p == null || !p.isAlive()) return;
        try {
            if (System.getProperty("os.name", "").toLowerCase().contains("win")) {
                new ProcessBuilder("taskkill", "/PID", String.valueOf(p.pid()), "/T", "/F")
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                        .redirectErrorStream(true)
                        .start()
                        .waitFor(3, TimeUnit.SECONDS);
            } else {
                p.descendants().forEach(ProcessHandle::destroy);
                p.destroy();
            }
        } catch (Exception e) {
            p.descendants().forEach(ProcessHandle::destroyForcibly);
            p.destroyForcibly();
        }
    }
}
