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
import java.util.Comparator;
import java.util.Date;
import java.util.List;

/** Admin: jadwal dokter dan penggantian dokter yang berhalangan (dokter A tidak masuk, digantikan dokter B). */
public class JadwalDokterPanel extends JPanel implements Refreshable {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private final KlinikService service;
    private final DefaultTableModel jadwalModel = UiUtil.model("Nama", "Poli", "Jadwal Praktik", "Status Hari Ini");
    private final JTable jadwalTable = UiUtil.table(jadwalModel);

    private final JLabel lbBerhalangan = new JLabel("Pilih dokter yang berhalangan pada tabel di atas.");
    private final JComboBox<Dokter> cbPengganti = new JComboBox<>();
    private final JSpinner spTanggal = new JSpinner(new SpinnerDateModel(new Date(), null, null, java.util.Calendar.DAY_OF_MONTH));
    private final JTextField tfAlasan = new JTextField(16);

    private final DefaultTableModel penggantianModel = UiUtil.model(
            "Tanggal", "Dokter Berhalangan", "Poli", "Dokter Pengganti", "Alasan");
    private final JTable penggantianTable = UiUtil.table(penggantianModel);

    private List<Dokter> dokterList = new ArrayList<>();
    private List<PenggantianDokter> penggantianList = new ArrayList<>();

    public JadwalDokterPanel(KlinikService service) {
        super(new BorderLayout(8, 8));
        this.service = service;
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        spTanggal.setEditor(new JSpinner.DateEditor(spTanggal, "dd-MM-yyyy"));

        JPanel atas = new JPanel(new BorderLayout());
        atas.setBorder(Tema.kartu("Jadwal Dokter"));
        atas.add(new JScrollPane(jadwalTable));
        atas.setPreferredSize(new Dimension(100, 330));

        JPanel baris1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        baris1.add(lbBerhalangan);
        JPanel baris2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        baris2.add(new JLabel("Diganti oleh:"));
        baris2.add(cbPengganti);
        baris2.add(new JLabel("Tanggal:"));
        baris2.add(spTanggal);
        baris2.add(new JLabel("Alasan:"));
        baris2.add(tfAlasan);
        JButton btnSimpan = new JButton("Simpan Penggantian");
        btnSimpan.addActionListener(e -> simpanPenggantian());
        baris2.add(btnSimpan);
        JPanel form = new JPanel(new GridLayout(2, 1));
        form.add(baris1);
        form.add(baris2);

        JPanel bawah = new JPanel(new BorderLayout(5, 5));
        bawah.setBorder(Tema.kartu("Penggantian Dokter"));
        bawah.add(form, BorderLayout.NORTH);
        bawah.add(new JScrollPane(penggantianTable), BorderLayout.CENTER);
        JButton btnBatal = new JButton("Batalkan Penggantian Terpilih");
        Tema.bahaya(btnBatal);
        btnBatal.addActionListener(e -> batalkan());
        JPanel bt = new JPanel(new FlowLayout(FlowLayout.LEFT));
        bt.add(btnBatal);
        bawah.add(bt, BorderLayout.SOUTH);

        add(atas, BorderLayout.NORTH);
        add(bawah, BorderLayout.CENTER);

        jadwalTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) muatPengganti();
        });
        refresh();
    }

    private Dokter terpilih() {
        int row = jadwalTable.getSelectedRow();
        return (row < 0 || row >= dokterList.size()) ? null : dokterList.get(row);
    }

    private void muatPengganti() {
        Dokter asal = terpilih();
        cbPengganti.removeAllItems();
        if (asal == null) {
            lbBerhalangan.setText("Pilih dokter yang berhalangan pada tabel di atas.");
            return;
        }
        // pengganti hanya dari poli yang sama dengan dokter yang berhalangan
        for (Dokter d : dokterList) if (d != asal && d.getPoli() == asal.getPoli()) cbPengganti.addItem(d);
        lbBerhalangan.setText("Dokter berhalangan: " + asal.getNama() + " (" + asal.getPoli() + ")"
                + (cbPengganti.getItemCount() == 0 ? " - tidak ada dokter lain di poli ini" : ""));
    }

    private void simpanPenggantian() {
        Dokter asal = terpilih();
        if (asal == null) { UiUtil.warn(this, "Pilih dokter yang berhalangan pada tabel Jadwal Dokter."); return; }
        Dokter pengganti = (Dokter) cbPengganti.getSelectedItem();
        if (pengganti == null) {
            UiUtil.warn(this, "Belum ada dokter pengganti di poli " + asal.getPoli()
                    + ". Tambahkan dokter poli ini di tab Kelola Dokter.");
            return;
        }
        LocalDate tgl = ((Date) spTanggal.getValue()).toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        try {
            service.gantiDokter(asal, pengganti, tgl, tfAlasan.getText().trim());
        } catch (IllegalArgumentException ex) {
            UiUtil.warn(this, ex.getMessage());
            return;
        }
        UiUtil.info(this, asal.getNama() + " berhalangan pada " + tgl.format(FORMAT) + ".\n"
                + "Praktiknya digantikan " + pengganti.getNama() + ".");
        tfAlasan.setText("");
        refresh();
    }

    private void batalkan() {
        int row = penggantianTable.getSelectedRow();
        if (row < 0 || row >= penggantianList.size()) { UiUtil.warn(this, "Pilih penggantian yang akan dibatalkan."); return; }
        PenggantianDokter pg = penggantianList.get(row);
        int ok = JOptionPane.showConfirmDialog(this,
                "Batalkan penggantian " + pg.getDokterAsal().getNama() + " oleh " + pg.getDokterPengganti().getNama()
                        + " pada " + pg.getTanggal().format(FORMAT) + "?", "Konfirmasi", JOptionPane.YES_NO_OPTION);
        if (ok != JOptionPane.YES_OPTION) return;
        try {
            service.batalkanPenggantian(pg);
        } catch (IllegalStateException ex) {
            UiUtil.warn(this, ex.getMessage());
        }
        refresh();
    }

    @Override public void refresh() {
        Dokter dipilih = terpilih();
        dokterList = new ArrayList<>(service.getDaftarDokter());
        jadwalModel.setRowCount(0);
        for (Dokter d : dokterList)
            jadwalModel.addRow(new Object[]{d.getNama(), d.getPoli(), d.getJadwal(), service.getStatusHariIni(d)});
        int idx = dipilih == null ? -1 : dokterList.indexOf(dipilih);
        if (idx >= 0) jadwalTable.setRowSelectionInterval(idx, idx);
        else muatPengganti();

        penggantianList = new ArrayList<>(service.getDaftarPenggantian());
        penggantianList.sort(Comparator.comparing(PenggantianDokter::getTanggal).reversed());
        penggantianModel.setRowCount(0);
        for (PenggantianDokter p : penggantianList)
            penggantianModel.addRow(new Object[]{p.getTanggal().format(FORMAT), p.getDokterAsal().getNama(),
                    p.getDokterAsal().getPoli(), p.getDokterPengganti().getNama(), p.getAlasan()});
    }
}
