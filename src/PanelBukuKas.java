import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.ActionListener;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;

// Syarat PBO #5 (GUI): Tab Buku Kas (filter rentang tanggal & jenis, ringkasan saldo periode, edit/hapus khusus Pemilik)
public class PanelBukuKas extends JPanel {
    private final TransaksiDAO dao;
    private final Runnable saatDataBerubah;

    private final JTextField txtMulai = new JTextField(9);
    private final JTextField txtAkhir = new JTextField(9);
    private final JComboBox<String> cmbJenis = new JComboBox<>(new String[]{"Semua", "Pemasukan", "Pengeluaran"});
    private final JButton btnFilter = Theme.tombolUtama("Filter Riwayat");
    private final JButton btnReset = Theme.tombolSekunder("Reset Filter");

    private final JLabel lblSaldoAwal = Theme.label("Rp0", Theme.FONT_SUBJUDUL, Theme.TEKS);
    private final JLabel lblMasuk = Theme.label("Rp0", Theme.FONT_SUBJUDUL, Theme.HIJAU_HOVER);
    private final JLabel lblKeluar = Theme.label("Rp0", Theme.FONT_SUBJUDUL, Theme.MERAH_TUA);
    private final JLabel lblSaldoAkhir = Theme.label("Rp0", Theme.FONT_SUBJUDUL, Theme.HIJAU_TUA);
    private final JLabel lblInfo = Theme.label(" ", Theme.FONT_KECIL, Theme.TEKS_REDUP);

    private final DefaultTableModel modelTabel;
    private final JTable tabel;
    private List<Transaksi> daftarTampil = new ArrayList<>();

    public PanelBukuKas(TransaksiDAO dao, Pengguna penggunaAktif, Runnable saatDataBerubah) {
        this.dao = dao;
        this.saatDataBerubah = saatDataBerubah;

        setLayout(new BorderLayout(0, 12));
        setBackground(Theme.LATAR);
        setBorder(new EmptyBorder(16, 22, 16, 22));
        resetFilterDefault();

        Theme.aturInput(txtMulai);
        Theme.aturInput(txtAkhir);
        Theme.aturCombo(cmbJenis);
        txtMulai.setPreferredSize(new Dimension(112, 34));
        txtAkhir.setPreferredSize(new Dimension(112, 34));
        cmbJenis.setPreferredSize(new Dimension(120, 34));

        // Bar filter tanggal dan jenis transaksi
        JPanel kartuFilter = Theme.kartuBerwarna(new GridBagLayout(), Theme.KARTU, Theme.GARIS, new EmptyBorder(10, 14, 10, 14));
        GridBagConstraints fg = new GridBagConstraints();
        fg.insets = new Insets(2, 3, 2, 5);
        fg.anchor = GridBagConstraints.WEST;
        fg.fill = GridBagConstraints.HORIZONTAL;

        fg.gridx = 0; fg.weightx = 0;
        kartuFilter.add(Theme.label("Dari:", Theme.FONT_LABEL, Theme.TEKS), fg);
        fg.gridx = 1; fg.weightx = 0.28;
        kartuFilter.add(txtMulai, fg);
        fg.gridx = 2; fg.weightx = 0;
        kartuFilter.add(Theme.label("Sampai:", Theme.FONT_LABEL, Theme.TEKS), fg);
        fg.gridx = 3; fg.weightx = 0.28;
        kartuFilter.add(txtAkhir, fg);
        fg.gridx = 4; fg.weightx = 0;
        kartuFilter.add(Theme.label("Jenis:", Theme.FONT_LABEL, Theme.TEKS), fg);
        fg.gridx = 5; fg.weightx = 0.24;
        kartuFilter.add(cmbJenis, fg);
        fg.gridx = 6; fg.weightx = 0; fg.fill = GridBagConstraints.NONE;
        kartuFilter.add(btnFilter, fg);
        fg.gridx = 7; fg.insets = new Insets(2, 3, 2, 0);
        kartuFilter.add(btnReset, fg);

        btnFilter.addActionListener(e -> muatData());
        txtMulai.addActionListener(e -> muatData());
        txtAkhir.addActionListener(e -> muatData());
        btnReset.addActionListener(e -> {
            resetFilterDefault();
            muatData();
        });

        // Ringkasan periode (selalu menghitung semua jenis transaksi agar saldo kas sebenarnya tetap akurat)
        JPanel kartuRingkasan = Theme.kartuBerwarna(new BorderLayout(0, 8), Theme.BARIS_SELANG, Theme.GARIS, new EmptyBorder(12, 16, 12, 16));
        kartuRingkasan.add(Theme.label("Ringkasan Periode (Semua Jenis Transaksi)", Theme.FONT_LABEL, Theme.TEKS_REDUP), BorderLayout.NORTH);
        JPanel gridRing = Theme.panelTransparan(new GridLayout(1, 4, 12, 0));
        gridRing.add(buatBoxRingkasan("Saldo Awal", lblSaldoAwal));
        gridRing.add(buatBoxRingkasan("Total Pemasukan", lblMasuk));
        gridRing.add(buatBoxRingkasan("Total Pengeluaran", lblKeluar));
        gridRing.add(buatBoxRingkasan("Saldo Akhir", lblSaldoAkhir));
        kartuRingkasan.add(gridRing, BorderLayout.CENTER);

        JPanel atas = Theme.panelTransparan(new BorderLayout(0, 10));
        atas.add(kartuFilter, BorderLayout.NORTH);
        atas.add(kartuRingkasan, BorderLayout.SOUTH);
        add(atas, BorderLayout.NORTH);

        // Tabel riwayat transaksi standar JTable
        modelTabel = new DefaultTableModel(new String[]{"ID", "Tanggal", "Jenis", "Kategori", "Nominal", "Keterangan", "Dicatat Oleh"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        tabel = new JTable(modelTabel);
        tabel.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabel.setRowHeight(30);
        tabel.setGridColor(Theme.GARIS_TABEL);
        tabel.setBackground(Theme.KARTU);
        tabel.setForeground(Theme.TEKS);
        tabel.setSelectionBackground(Theme.HIJAU_PILIH);
        tabel.setSelectionForeground(Theme.HIJAU_TUA);
        tabel.setFont(Theme.FONT_BODY);
        tabel.setFillsViewportHeight(true);

        JTableHeader header = tabel.getTableHeader();
        header.setBackground(Theme.HEADER_TABEL);
        header.setForeground(Theme.TEKS);
        header.setFont(Theme.FONT_LABEL);
        header.setReorderingAllowed(false);

        tabel.getColumnModel().getColumn(0).setPreferredWidth(44);
        tabel.getColumnModel().getColumn(0).setMaxWidth(52);
        tabel.getColumnModel().getColumn(1).setPreferredWidth(96);
        tabel.getColumnModel().getColumn(2).setPreferredWidth(105);
        tabel.getColumnModel().getColumn(3).setPreferredWidth(110);
        tabel.getColumnModel().getColumn(4).setPreferredWidth(112);
        tabel.getColumnModel().getColumn(5).setPreferredWidth(210);
        tabel.getColumnModel().getColumn(6).setPreferredWidth(120);

        JScrollPane scrollTabel = new JScrollPane(tabel);
        scrollTabel.setBorder(BorderFactory.createLineBorder(Theme.GARIS));
        scrollTabel.getViewport().setBackground(Theme.KARTU);
        add(scrollTabel, BorderLayout.CENTER);

        // Bar bawah: tombol Edit & Hapus (khusus Pemilik) atau banner info Kasir
        JPanel bawah = Theme.panelTransparan(new BorderLayout(10, 0));
        JPanel tombolKiri = Theme.panelTransparan(new FlowLayout(FlowLayout.LEFT, 8, 0));
        if (penggunaAktif != null && penggunaAktif.bolehEditHapusTransaksi()) {
            JButton btnEdit = Theme.tombolSekunder("Edit Transaksi");
            btnEdit.addActionListener(e -> bukaDialogEdit());
            JButton btnHapus = Theme.tombolBahaya("Hapus Transaksi");
            btnHapus.addActionListener(e -> hapusTerpilih());
            tombolKiri.add(btnEdit);
            tombolKiri.add(btnHapus);
        } else {
            JLabel lblKasir = new JLabel("Mode Kasir: hanya dapat melihat riwayat (Edit & Hapus khusus Pemilik)");
            tombolKiri.add(Theme.buatBannerStatus(lblKasir, Theme.AMBER_MUDA, Theme.AMBER_GARIS, Theme.AMBER_AKSEN));
        }
        bawah.add(tombolKiri, BorderLayout.WEST);
        bawah.add(lblInfo, BorderLayout.EAST);
        add(bawah, BorderLayout.SOUTH);
    }

    private void resetFilterDefault() {
        YearMonth bulanIni = YearMonth.now();
        txtMulai.setText(bulanIni.atDay(1).toString());
        txtAkhir.setText(LocalDate.now().toString());
        cmbJenis.setSelectedItem("Semua");
    }

    private JPanel buatBoxRingkasan(String judul, JLabel nilai) {
        JPanel p = Theme.kartuBerwarna(new BorderLayout(0, 4), Theme.KARTU, Theme.GARIS, new EmptyBorder(8, 12, 8, 12));
        p.add(Theme.label(judul, Theme.FONT_KECIL, Theme.TEKS_REDUP), BorderLayout.NORTH);
        p.add(nilai, BorderLayout.CENTER);
        return p;
    }

    private static final class HasilBukuKas {
        final BigDecimal[] ringkasan;
        final List<Transaksi> daftar;

        HasilBukuKas(BigDecimal[] ringkasan, List<Transaksi> daftar) {
            this.ringkasan = ringkasan;
            this.daftar = daftar;
        }
    }

    public void muatData() {
        LocalDate mulai, akhir;
        try {
            mulai = LocalDate.parse(txtMulai.getText().trim());
            akhir = LocalDate.parse(txtAkhir.getText().trim());
        } catch (DateTimeParseException e) {
            JOptionPane.showMessageDialog(this, "Format tanggal filter harus YYYY-MM-DD.", "Filter", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (mulai.isAfter(akhir)) {
            JOptionPane.showMessageDialog(this, "Tanggal mulai tidak boleh melebihi tanggal akhir.", "Filter", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String jenisFilter = Transaksi.normalisasiJenis((String) cmbJenis.getSelectedItem());
        btnFilter.setEnabled(false);
        btnReset.setEnabled(false);
        lblInfo.setForeground(Theme.AMBER_AKSEN);
        lblInfo.setText("Memuat data dari MySQL...");

        SwingWorker<HasilBukuKas, Void> worker = new SwingWorker<>() {
            @Override
            protected HasilBukuKas doInBackground() throws Exception {
                BigDecimal[] ring = dao.hitungRingkasanPeriode(mulai, akhir);
                List<Transaksi> rows = dao.ambilByFilter(mulai, akhir, jenisFilter);
                return new HasilBukuKas(ring, rows);
            }

            @Override
            protected void done() {
                try {
                    HasilBukuKas hasil = get();
                    lblSaldoAwal.setText(Transaksi.formatRupiah(hasil.ringkasan[0]));
                    lblMasuk.setText(Transaksi.formatRupiah(hasil.ringkasan[1]));
                    lblKeluar.setText(Transaksi.formatRupiah(hasil.ringkasan[2]));
                    lblSaldoAkhir.setText(Transaksi.formatRupiah(hasil.ringkasan[3]));

                    daftarTampil = hasil.daftar;
                    modelTabel.setRowCount(0);
                    for (Transaksi t : daftarTampil) {
                        modelTabel.addRow(new Object[]{
                                t.getId(),
                                t.getTanggal().toString(),
                                Transaksi.labelJenis(t.getJenis()),
                                t.getKategori(),
                                Transaksi.formatRupiah(t.getNominal()),
                                t.getKeterangan(),
                                t.getDicatatOleh()
                        });
                    }
                    lblInfo.setForeground(Theme.TEKS_REDUP);
                    lblInfo.setText(daftarTampil.isEmpty()
                            ? "Belum ada transaksi pada periode ini."
                            : "Total baris: " + daftarTampil.size());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause() != null ? e.getCause() : e;
                    String msg = cause.getMessage() != null ? cause.getMessage() : cause.toString();
                    lblInfo.setForeground(Theme.MERAH_TUA);
                    lblInfo.setText("Gagal memuat Buku Kas: " + msg);
                } finally {
                    btnFilter.setEnabled(true);
                    btnReset.setEnabled(true);
                }
            }
        };
        worker.execute();
    }

    private Transaksi ambilTerpilih() {
        int row = tabel.getSelectedRow();
        if (row < 0 || row >= daftarTampil.size()) {
            JOptionPane.showMessageDialog(this, "Pilih transaksi di tabel terlebih dahulu.", "Info", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        return daftarTampil.get(row);
    }

    private void bukaDialogEdit() {
        Transaksi lama = ambilTerpilih();
        if (lama == null) {
            return;
        }

        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dlg = new JDialog(owner, "Edit Transaksi #" + lama.getId(), Dialog.ModalityType.APPLICATION_MODAL);

        JTextField fTanggal = new JTextField(lama.getTanggal().toString(), 18);
        JComboBox<String> fJenis = new JComboBox<>(new String[]{"Pemasukan", "Pengeluaran"});
        fJenis.setSelectedItem(Transaksi.labelJenis(lama.getJenis()));
        JComboBox<String> fKategori = new JComboBox<>(PanelCatatTransaksi.DAFTAR_KATEGORI);
        fKategori.setEditable(true);
        fKategori.setSelectedItem(lama.getKategori());
        JTextField fNominal = new JTextField(Transaksi.formatAngkaInput(lama.getNominal()), 18);
        JTextField fKet = new JTextField(lama.getKeterangan(), 22);

        Theme.aturInput(fTanggal);
        Theme.aturCombo(fJenis);
        Theme.aturCombo(fKategori);
        Theme.aturInput(fNominal);
        Theme.aturInput(fKet);

        JLabel lblErr = Theme.label(" ", Theme.FONT_KECIL, Theme.MERAH_TUA);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.LATAR);

        JPanel header = new JPanel(new GridLayout(2, 1, 0, 2));
        header.setBackground(Theme.HIJAU_TUA);
        header.setBorder(new EmptyBorder(14, 20, 14, 20));
        header.add(Theme.label("Edit Transaksi #" + lama.getId(), Theme.FONT_SUBJUDUL, Theme.PUTIH));
        header.add(Theme.label("Dicatat oleh: " + lama.getDicatatOleh() + " (jejak pencatat tetap dipertahankan)", Theme.FONT_KECIL, Theme.HIJAU_PILIH));
        root.add(header, BorderLayout.NORTH);

        JPanel badan = Theme.panelTransparan(new BorderLayout());
        badan.setBorder(new EmptyBorder(16, 20, 14, 20));
        JPanel kartu = Theme.kartu(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(6, 4, 6, 6);
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.WEST;

        String[] labels = {"Tanggal (YYYY-MM-DD)", "Jenis Transaksi", "Kategori", "Nominal (Rp)", "Keterangan"};
        JComponent[] fields = {fTanggal, fJenis, fKategori, fNominal, fKet};
        for (int i = 0; i < labels.length; i++) {
            g.gridx = 0; g.gridy = i; g.weightx = 0;
            kartu.add(Theme.label(labels[i], Theme.FONT_LABEL, Theme.TEKS), g);
            g.gridx = 1; g.weightx = 1;
            kartu.add(fields[i], g);
        }
        g.gridx = 0; g.gridy = 5; g.gridwidth = 2;
        kartu.add(lblErr, g);
        badan.add(kartu, BorderLayout.CENTER);
        root.add(badan, BorderLayout.CENTER);

        JPanel tombol = Theme.panelTransparan(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        tombol.setBorder(new EmptyBorder(0, 20, 16, 20));
        JButton btnBatal = Theme.tombolSekunder("Batal");
        btnBatal.addActionListener(e -> dlg.dispose());
        JButton btnSimpanEdit = Theme.tombolUtama("Simpan Perubahan");

        ActionListener aksiEdit = e -> {
            lblErr.setText(" ");
            try {
                LocalDate tgl = LocalDate.parse(fTanggal.getText().trim());
                String jenis = Transaksi.normalisasiJenis((String) fJenis.getSelectedItem());
                Object katObj = fKategori.getEditor().getItem();
                String kat = katObj == null ? "" : katObj.toString().trim();
                BigDecimal nom = Transaksi.parseNominal(fNominal.getText());
                String ket = fKet.getText().trim();

                Transaksi baru = Transaksi.buat(lama.getId(), tgl, jenis, kat, nom, ket, lama.getDicatatOleh());
                dao.edit(baru);
                dlg.dispose();
                saatDataBerubah.run();
            } catch (DateTimeParseException ex) {
                lblErr.setText("Format tanggal harus YYYY-MM-DD.");
            } catch (IllegalArgumentException ex) {
                lblErr.setText(ex.getMessage());
            } catch (SQLException ex) {
                lblErr.setText("Gagal menyimpan ke MySQL: " + ex.getMessage());
            }
        };

        btnSimpanEdit.addActionListener(aksiEdit);
        fKet.addActionListener(aksiEdit);

        tombol.add(btnBatal);
        tombol.add(btnSimpanEdit);
        root.add(tombol, BorderLayout.SOUTH);

        dlg.setContentPane(root);
        dlg.getRootPane().setDefaultButton(btnSimpanEdit);
        dlg.pack();
        dlg.setMinimumSize(new Dimension(470, dlg.getHeight()));
        dlg.setResizable(false);
        dlg.setLocationRelativeTo(this);
        dlg.setVisible(true);
    }

    private void hapusTerpilih() {
        Transaksi t = ambilTerpilih();
        if (t == null) {
            return;
        }
        int konfirm = JOptionPane.showConfirmDialog(
                this,
                "Hapus transaksi #" + t.getId() + " (" + Transaksi.labelJenis(t.getJenis()) + " "
                        + Transaksi.formatRupiah(t.getNominal()) + " - " + t.getKeterangan() + ")?",
                "Konfirmasi Hapus Transaksi",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (konfirm != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            dao.hapus(t.getId());
            saatDataBerubah.run();
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Gagal menghapus transaksi:\n" + e.getMessage(),
                    "Error Database", JOptionPane.ERROR_MESSAGE);
        }
    }
}
