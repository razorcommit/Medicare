package com.medicare.ui;

import com.medicare.model.Dokter;
import com.medicare.model.PenggantianDokter;
import com.medicare.service.KlinikService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** Admin: jadwal dokter dan penggantian dokter yang berhalangan. */
public class JadwalDokterPanel extends JPanel implements Refreshable {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final KlinikService service;
    private final DefaultTableModel jadwalModel = UiUtil.model("Dokter", "Poli", "Jadwal", "Status hari ini");
    private final JTable jadwalTable = UiUtil.table(jadwalModel);

    private final JLabel lbBerhalangan = UiUtil.redup("Pilih dokter pada tabel di kiri.", 12.5f);
    private final JComboBox<Dokter> cbPengganti = new JComboBox<>();
    private final JSpinner spTanggal = new JSpinner(new SpinnerDateModel(new Date(), null, null, java.util.Calendar.DAY_OF_MONTH));
    private final JTextField tfAlasan = new JTextField(16);
    private final JLabel lbInfo = new JLabel();
    private List<Dokter> dokterList = new ArrayList<>();
    private Dokter dipilih;

    public JadwalDokterPanel(KlinikService service) {
        super(new BorderLayout(16, 0));
        this.service = service;
        setOpaque(false);
        spTanggal.setEditor(new JSpinner.DateEditor(spTanggal, "dd/MM/yyyy"));
        spTanggal.setPreferredSize(new Dimension(145, Tema.TINGGI_KONTROL));
        spTanggal.addChangeListener(e -> { refreshTabel(); muatPengganti(); });

        add(buatKartuJadwal(), BorderLayout.CENTER);
        add(buatKartuPengganti(), BorderLayout.EAST);

        jadwalTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) { pilihBaris(); muatPengganti(); }
        });
        refresh();
    }

    private JComponent buatKartuJadwal() {
        JPanel isi = new JPanel(new BorderLayout(0, 12));
        isi.setOpaque(false);

        JPanel kepala = new JPanel(new BorderLayout());
        kepala.setOpaque(false);
        JLabel judul = UiUtil.judul("Jadwal Dokter");
        JPanel tanggal = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        tanggal.setOpaque(false);
        tanggal.add(UiUtil.label("Tanggal", 13f, Font.PLAIN, Tema.REDUP));
        tanggal.add(spTanggal);
        kepala.add(judul, BorderLayout.WEST);
        kepala.add(tanggal, BorderLayout.EAST);
        isi.add(kepala, BorderLayout.NORTH);

        jadwalTable.setRowHeight(38);
        UiUtil.lebar(jadwalTable, 170, 160, 260, 160);
        jadwalTable.getColumnModel().getColumn(3).setCellRenderer(UiUtil.lencana());
        isi.add(UiUtil.gulirTabel(jadwalTable), BorderLayout.CENTER);
        isi.add(UiUtil.redup("Pilih baris dokter yang berhalangan untuk mengatur penggantinya di panel kanan.", 12f),
                BorderLayout.SOUTH);

        PanelKaca kartu = new PanelKaca(new BorderLayout());
        kartu.setBorder(BorderFactory.createEmptyBorder(20, 20, 18, 20));
        kartu.add(isi);
        return kartu;
    }

    private JComponent buatKartuPengganti() {
        JPanel isi = new JPanel(new GridBagLayout());
        isi.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.anchor = GridBagConstraints.WEST;
        g.gridx = 0;
        g.gridy = 0;
        g.gridwidth = 2;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(0, 0, 14, 0);
        isi.add(lbBerhalangan, g);

        g.gridwidth = 1;
        g.gridx = 0;
        g.gridy = 1;
        g.weightx = 0;
        g.insets = new Insets(0, 0, 14, 12);
        isi.add(UiUtil.label("Pengganti:", 13f, Font.PLAIN, Tema.REDUP), g);
        g.gridx = 1;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(0, 0, 14, 0);
        cbPengganti.setPreferredSize(new Dimension(220, Tema.TINGGI_KONTROL));
        isi.add(cbPengganti, g);

        g.gridx = 0;
        g.gridy = 2;
        g.weightx = 0;
        g.insets = new Insets(0, 0, 14, 12);
        isi.add(UiUtil.label("Alasan:", 13f, Font.PLAIN, Tema.REDUP), g);
        g.gridx = 1;
        g.weightx = 1;
        tfAlasan.setPreferredSize(new Dimension(220, Tema.TINGGI_KONTROL));
        isi.add(tfAlasan, g);

        PanelKaca info = new PanelKaca(new BorderLayout());
        info.solid(new Color(0xE7EFFC));
        info.setBorder(BorderFactory.createEmptyBorder(11, 14, 11, 14));
        lbInfo.setFont(Tema.font(Font.PLAIN, 12.5f));
        lbInfo.setForeground(Tema.REDUP);
        lbInfo.setText("<html>Pasien poli dokter ini akan tampil dengan keterangan "
                + "&quot;pengganti dari poli&quot; di form pendaftaran.</html>");
        info.add(lbInfo);
        g.gridx = 0;
        g.gridy = 3;
        g.gridwidth = 2;
        g.weightx = 1;
        g.insets = new Insets(2, 0, 16, 0);
        isi.add(info, g);

        JButton btnSimpan = new JButton("Simpan Pengganti");
        JButton btnBatal = Tema.sekunder(new JButton("Batalkan"));
        btnSimpan.addActionListener(e -> simpanPenggantian());
        btnBatal.addActionListener(e -> batalkan());
        JPanel tombol = new JPanel(new GridLayout(1, 2, 10, 0));
        tombol.setOpaque(false);
        tombol.add(btnSimpan);
        tombol.add(btnBatal);
        g.gridx = 0;
        g.gridy = 4;
        g.gridwidth = 2;
        g.weightx = 1;
        g.insets = new Insets(0, 0, 0, 0);
        isi.add(tombol, g);
        g.gridy = 5;
        g.weighty = 1;
        g.fill = GridBagConstraints.BOTH;
        isi.add(Box.createGlue(), g);

        PanelKaca kartu = new PanelKaca(new BorderLayout());
        kartu.setBorder(BorderFactory.createEmptyBorder(20, 20, 18, 20));
        kartu.add(isi);
        kartu.setPreferredSize(new Dimension(390, 380));
        kartu.add(UiUtil.judul("Atur Dokter Pengganti"), BorderLayout.NORTH);
        return kartu;
    }

    private LocalDate tanggalTerpilih() {
        return ((Date) spTanggal.getValue()).toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private void pilihBaris() {
        int row = jadwalTable.getSelectedRow();
        dipilih = (row < 0 || row >= dokterList.size()) ? null : dokterList.get(row);
    }

    private void muatPengganti() {
        cbPengganti.removeAllItems();
        if (dipilih == null) {
            lbBerhalangan.setText("Pilih dokter pada tabel di kiri.");
            lbBerhalangan.setForeground(Tema.REDUP);
            return;
        }
        for (Dokter d : dokterList) if (d != dipilih && d.getPoli() == dipilih.getPoli()) cbPengganti.addItem(d);
        boolean berhalangan = service.isBerhalangan(dipilih, tanggalTerpilih());
        lbBerhalangan.setText("Dipilih: " + dipilih.getNama() + " (" + dipilih.getPoli() + "), "
                + (berhalangan ? "berhalangan pada tanggal ini." : "bertugas pada tanggal ini."));
        lbBerhalangan.setForeground(Tema.TEKS);
    }

    private void simpanPenggantian() {
        if (dipilih == null) { UiUtil.warn(this, "Pilih dokter yang berhalangan pada tabel Jadwal Dokter."); return; }
        Dokter pengganti = (Dokter) cbPengganti.getSelectedItem();
        if (pengganti == null) {
            UiUtil.warn(this, "Belum ada dokter pengganti di poli " + dipilih.getPoli()
                    + ". Tambahkan dokter poli ini di tab Kelola Dokter.");
            return;
        }
        LocalDate tgl = tanggalTerpilih();
        try {
            service.gantiDokter(dipilih, pengganti, tgl, tfAlasan.getText().trim());
        } catch (IllegalArgumentException ex) {
            UiUtil.warn(this, ex.getMessage());
            return;
        }
        UiUtil.info(this, dipilih.getNama() + " berhalangan pada " + tgl.format(FORMAT) + ".\n"
                + "Praktiknya digantikan " + pengganti.getNama() + ".");
        tfAlasan.setText("");
        refresh();
    }

    private void batalkan() {
        if (dipilih == null) { UiUtil.warn(this, "Pilih dokter pada tabel terlebih dahulu."); return; }
        LocalDate tgl = tanggalTerpilih();
        PenggantianDokter target = null;
        for (PenggantianDokter p : service.getDaftarPenggantian()) {
            if (p.getDokterAsal() == dipilih && p.getTanggal().equals(tgl)) { target = p; break; }
        }
        if (target == null) {
            tfAlasan.setText("");
            cbPengganti.setSelectedIndex(cbPengganti.getItemCount() > 0 ? 0 : -1);
            UiUtil.info(this, "Tidak ada penggantian aktif untuk " + dipilih.getNama()
                    + " pada " + tgl.format(FORMAT) + ".");
            return;
        }
        int ok = JOptionPane.showConfirmDialog(this,
                "Batalkan penggantian " + target.getDokterAsal().getNama() + " oleh "
                        + target.getDokterPengganti().getNama() + " pada " + tgl.format(FORMAT) + "?",
                "Batalkan Pengganti Dokter", JOptionPane.YES_NO_OPTION);
        if (ok != JOptionPane.YES_OPTION) return;
        service.batalkanPenggantian(target);
        tfAlasan.setText("");
        refresh();
    }

    @Override public void refresh() {
        Dokter sebelumnya = dipilih;
        refreshTabel();
        int idx = sebelumnya == null ? -1 : dokterList.indexOf(sebelumnya);
        if (idx >= 0) jadwalTable.setRowSelectionInterval(idx, idx);
        muatPengganti();
    }

    private void refreshTabel() {
        dokterList = new ArrayList<>(service.getDaftarDokter());
        jadwalModel.setRowCount(0);
        LocalDate tgl = tanggalTerpilih();
        boolean hariIni = tgl.equals(LocalDate.now());
        for (Dokter d : dokterList) {
            String status = hariIni ? service.getStatusHariIni(d)
                    : (service.isBerhalangan(d, tgl) ? "Berhalangan" : "Bertugas");
            if (status.startsWith("Berhalangan")) status = "Berhalangan";
            else if (status.startsWith("Bertugas")) status = "Bertugas";
            jadwalModel.addRow(new Object[]{d.getNama(), d.getPoli(), d.getJadwal(), status});
        }
    }
}
