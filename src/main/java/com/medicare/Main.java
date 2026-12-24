package com.medicare;

import com.medicare.service.KlinikService;
import com.medicare.db.KoneksiDB;
import com.medicare.view.FormLogin;
import com.medicare.view.Tema;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

public class Main {
    public static void main(String[] args) {
        Tema.install();
        KoneksiDB.inisialisasi(); // tabel pengguna + akun bawaan admin/kasir ter-hash
        KlinikService service = new KlinikService();
        service.setPenangananErrorSimpan(msg -> SwingUtilities.invokeLater(() ->
                JOptionPane.showMessageDialog(null, msg, "Gagal Menyimpan Data", JOptionPane.ERROR_MESSAGE)));
        SwingUtilities.invokeLater(() -> {
            if (service.getPeringatanMuat() != null)
                JOptionPane.showMessageDialog(null, service.getPeringatanMuat(), "Data Tidak Dapat Dimuat", JOptionPane.WARNING_MESSAGE);
            new FormLogin(service).setVisible(true); // gerbang masuk aplikasi
        });
    }
}
