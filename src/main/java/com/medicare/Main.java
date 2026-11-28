package com.medicare;

import com.medicare.service.KlinikService;
import com.medicare.ui.LoginFrame;
import com.medicare.ui.Tema;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

public class Main {
    public static void main(String[] args) {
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
}
