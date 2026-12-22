import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;

// Syarat PBO #5 (GUI) & #6 (Thread SwingWorker):
// Form catat transaksi manual, pemilih menu cepat, atau dibantu Gemini via interface ParserTransaksi di background thread
public class PanelCatatTransaksi extends JPanel {
    public static final String[] DAFTAR_KATEGORI = {
            "", "Food", "Drink", "Transportation", "Shopping",
            "Entertainment", "Education", "Bills", "Health",
            "Subscription", "Other"
    };

    public static String normalisasiKategori(String kategori) {
        if (kategori == null || kategori.isBlank()) {
            return "";
        }
        String bersih = kategori.trim();
        for (String item : DAFTAR_KATEGORI) {
            if (!item.isEmpty() && item.equalsIgnoreCase(bersih)) {
                return item;
            }
        }
        return "Other";
    }
    private static final String PILIH_JENIS = "-- Pilih Jenis --";

    private final TransaksiDAO dao;
    private final DatabaseHelper dbHelper;
    private final ParserTransaksi parser;
    private final Pengguna penggunaAktif;
    private final Runnable saatDataBerubah;

    private final JTextField txtInputAi = new JTextField();
    private final JButton btnBaca = Theme.tombolAksen("Baca Transaksi");
    private final JLabel lblStatusAi = new JLabel("Ketik satu transaksi (contoh: tadi beli gula 35 ribu atau jual kopi susu 3), lalu klik Baca Transaksi.");
    private final JPanel bannerStatusAi;

    private final DefaultComboBoxModel<Object> modelMenu = new DefaultComboBoxModel<>();
    private final JComboBox<Object> cmbMenu = new JComboBox<>(modelMenu);
    private final JSpinner spnQty = new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
    private final JButton btnIsiMenu = Theme.tombolSekunder("Isi dari Menu");
    private List<Menu> daftarMenuCache = new ArrayList<>();

    private final JTextField txtTanggal = new JTextField(LocalDate.now().toString());
    private final JComboBox<String> cmbJenis = new JComboBox<>(new String[]{PILIH_JENIS, "Pemasukan", "Pengeluaran"});
    private final JComboBox<String> cmbKategori = new JComboBox<>(DAFTAR_KATEGORI);
    private final JTextField txtNominal = new JTextField();
    private final JTextField txtKeterangan = new JTextField();
    private final JButton btnSimpan = Theme.tombolUtama("Simpan Transaksi");
    private final JButton btnReset = Theme.tombolSekunder("Reset Form");
    private final JLabel lblStatusForm = Theme.label(" ", Theme.FONT_KECIL, Theme.TEKS_REDUP);

    private boolean sedangMembaca = false;

    public PanelCatatTransaksi(TransaksiDAO dao, DatabaseHelper dbHelper, ParserTransaksi parser, Pengguna penggunaAktif, Runnable saatDataBerubah) {
        this.dao = dao;
        this.dbHelper = dbHelper;
        this.parser = parser;
        this.penggunaAktif = penggunaAktif;
        this.saatDataBerubah = saatDataBerubah;

        setLayout(new BorderLayout());
        setBackground(Theme.LATAR);

        cmbKategori.setEditable(true);
        Theme.aturInput(txtInputAi);
        Theme.aturInput(txtTanggal);
        Theme.aturCombo(cmbMenu);
        Theme.aturCombo(cmbJenis);
        Theme.aturCombo(cmbKategori);
        Theme.aturInput(txtNominal);
        Theme.aturInput(txtKeterangan);
        spnQty.setFont(Theme.FONT_BODY);
        spnQty.setPreferredSize(new Dimension(68, 34));

        // Kartu 1: Bantu isi draf dengan Gemini AI
        JPanel kartuAi = Theme.kartuBerwarna(new BorderLayout(0, 8), Theme.BARIS_SELANG, Theme.AMBER_GARIS, new EmptyBorder(12, 18, 12, 18));
        JPanel kepalaAi = Theme.panelTransparan(new BorderLayout(8, 2));
        kepalaAi.add(Theme.label("1. Bantu Isi Draf dengan Gemini AI (Opsional)", Theme.FONT_SUBJUDUL, Theme.TEKS), BorderLayout.NORTH);
        kepalaAi.add(Theme.label("Baca Transaksi hanya mengisi draf di form (otomatis membaca harga dari Daftar Menu) dan tidak langsung mengubah saldo.", Theme.FONT_KECIL, Theme.TEKS_REDUP), BorderLayout.SOUTH);

        JPanel barisAi = Theme.panelTransparan(new BorderLayout(10, 0));
        barisAi.add(Theme.label("Kalimat:", Theme.FONT_LABEL, Theme.TEKS), BorderLayout.WEST);
        barisAi.add(txtInputAi, BorderLayout.CENTER);
        barisAi.add(btnBaca, BorderLayout.EAST);

        bannerStatusAi = Theme.buatBannerStatus(lblStatusAi, Theme.KARTU, Theme.GARIS, Theme.TEKS_REDUP);

        kartuAi.add(kepalaAi, BorderLayout.NORTH);
        kartuAi.add(barisAi, BorderLayout.CENTER);
        kartuAi.add(bannerStatusAi, BorderLayout.SOUTH);

        btnBaca.addActionListener(e -> jalankanBacaAi());
        txtInputAi.addActionListener(e -> jalankanBacaAi());

        // Kartu 2: Form transaksi (manual, pemilih menu cepat, atau koreksi draf AI)
        JPanel kartuForm = Theme.kartuBerwarna(new BorderLayout(0, 10), Theme.KARTU, Theme.GARIS, new EmptyBorder(12, 18, 12, 18));
        JPanel kepalaForm = Theme.panelTransparan(new BorderLayout(10, 0));
        kepalaForm.add(Theme.label("2. Form Transaksi (Manual, Menu Cepat, atau Koreksi Draf AI)", Theme.FONT_SUBJUDUL, Theme.TEKS), BorderLayout.WEST);
        String namaPencatat = penggunaAktif != null ? penggunaAktif.getNamaLengkap() : "Pemilik Toko";
        kepalaForm.add(Theme.buatBadge("Pencatat: " + namaPencatat, Theme.HIJAU_MUDA, Theme.HIJAU_GARIS, Theme.HIJAU_TUA), BorderLayout.EAST);

        // Bar pemilih cepat dari Daftar Menu UMKM
        JPanel barMenu = Theme.kartuBerwarna(new GridBagLayout(), Theme.BARIS_SELANG, Theme.GARIS, new EmptyBorder(8, 12, 8, 12));
        GridBagConstraints mg = new GridBagConstraints();
        mg.insets = new Insets(0, 4, 0, 6);
        mg.anchor = GridBagConstraints.WEST;
        mg.fill = GridBagConstraints.HORIZONTAL;
        mg.gridx = 0; mg.weightx = 0;
        barMenu.add(Theme.label("Pilih Menu:", Theme.FONT_LABEL, Theme.TEKS), mg);
        mg.gridx = 1; mg.weightx = 1.0;
        barMenu.add(cmbMenu, mg);
        mg.gridx = 2; mg.weightx = 0;
        barMenu.add(Theme.label("Qty:", Theme.FONT_LABEL, Theme.TEKS), mg);
        mg.gridx = 3; mg.weightx = 0; mg.fill = GridBagConstraints.NONE;
        barMenu.add(spnQty, mg);
        mg.gridx = 4; mg.insets = new Insets(0, 4, 0, 0);
        barMenu.add(btnIsiMenu, mg);
        btnIsiMenu.addActionListener(e -> isiDariMenuTerpilih());

        JPanel grid = Theme.panelTransparan(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 4, 4, 8);
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.WEST;

        tambahBaris(grid, g, 0, "Tanggal (YYYY-MM-DD)", txtTanggal);
        tambahBaris(grid, g, 1, "Jenis Transaksi", cmbJenis);
        tambahBaris(grid, g, 2, "Kategori", cmbKategori);
        tambahBaris(grid, g, 3, "Nominal (Rp)", txtNominal);
        tambahBaris(grid, g, 4, "Keterangan", txtKeterangan);

        JPanel tombol = Theme.panelTransparan(new FlowLayout(FlowLayout.LEFT, 10, 0));
        tombol.add(btnSimpan);
        tombol.add(btnReset);
        g.gridx = 1;
        g.gridy = 5;
        g.weightx = 1.0;
        g.insets = new Insets(10, 4, 4, 4);
        grid.add(tombol, g);

        g.gridy = 6;
        g.insets = new Insets(2, 4, 0, 4);
        grid.add(lblStatusForm, g);

        JPanel badanForm = Theme.panelTransparan(new BorderLayout(0, 10));
        badanForm.add(barMenu, BorderLayout.NORTH);
        badanForm.add(grid, BorderLayout.CENTER);

        kartuForm.add(kepalaForm, BorderLayout.NORTH);
        kartuForm.add(badanForm, BorderLayout.CENTER);

        btnSimpan.addActionListener(e -> simpanTransaksi());
        txtKeterangan.addActionListener(e -> simpanTransaksi());
        btnReset.addActionListener(e -> {
            bersihkanForm();
            lblStatusForm.setText(" ");
        });

        JPanel konten = new JPanel(new GridBagLayout());
        konten.setBackground(Theme.LATAR);
        konten.setBorder(new EmptyBorder(12, 22, 12, 22));
        GridBagConstraints kg = new GridBagConstraints();
        kg.gridx = 0;
        kg.weightx = 1.0;
        kg.fill = GridBagConstraints.HORIZONTAL;
        kg.anchor = GridBagConstraints.NORTH;

        kg.gridy = 0;
        kg.insets = new Insets(0, 0, 10, 0);
        konten.add(kartuAi, kg);

        kg.gridy = 1;
        kg.weighty = 1.0;
        kg.insets = new Insets(0, 0, 0, 0);
        konten.add(kartuForm, kg);

        JScrollPane scroll = new JScrollPane(konten);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(Theme.LATAR);
        add(scroll, BorderLayout.CENTER);

        isiDropdownKosong();
    }

    private void isiDropdownKosong() {
        modelMenu.removeAllElements();
        modelMenu.addElement("-- Belum ada menu --");
        btnIsiMenu.setEnabled(false);
    }

    public void muatDaftarMenu() {
        if (dbHelper == null) {
            isiDropdownKosong();
            return;
        }
        SwingWorker<List<Menu>, Void> worker = new SwingWorker<>() {
            @Override
            protected List<Menu> doInBackground() throws Exception {
                return dbHelper.ambilSemuaMenu();
            }

            @Override
            protected void done() {
                try {
                    daftarMenuCache = get();
                    modelMenu.removeAllElements();
                    if (daftarMenuCache.isEmpty()) {
                        isiDropdownKosong();
                    } else {
                        for (Menu m : daftarMenuCache) {
                            modelMenu.addElement(m);
                        }
                        btnIsiMenu.setEnabled(true);
                    }
                } catch (Exception ignored) {
                    isiDropdownKosong();
                }
            }
        };
        worker.execute();
    }

    private void isiDariMenuTerpilih() {
        Object item = cmbMenu.getSelectedItem();
        if (!(item instanceof Menu)) {
            lblStatusForm.setForeground(Theme.AMBER_AKSEN);
            lblStatusForm.setText("Belum ada menu yang bisa dipilih. Pemilik dapat menambahkannya di tab Kelola Menu.");
            return;
        }
        Menu menu = (Menu) item;
        int qty = ((Number) spnQty.getValue()).intValue();
        BigDecimal total = menu.hitungTotal(qty);
        if (txtTanggal.getText().trim().isEmpty()) {
            txtTanggal.setText(LocalDate.now().toString());
        }
        cmbJenis.setSelectedItem("Pemasukan");
        cmbKategori.setSelectedItem(normalisasiKategori(menu.getKategori()));
        txtNominal.setText(Transaksi.formatAngkaInput(total));
        txtKeterangan.setText("Jual " + menu.getNamaMenu() + " x" + qty);
        lblStatusForm.setForeground(Theme.HIJAU_HOVER);
        lblStatusForm.setText("Draf diisi dari menu (" + menu.getNamaMenu() + " x" + qty + " = "
                + Transaksi.formatRupiah(total) + "). Tekan Simpan Transaksi untuk menyimpan.");
    }

    private void tambahBaris(JPanel grid, GridBagConstraints g, int row, String label, Component comp) {
        g.gridx = 0;
        g.gridy = row;
        g.weightx = 0;
        grid.add(Theme.label(label, Theme.FONT_LABEL, Theme.TEKS), g);
        g.gridx = 1;
        g.weightx = 1.0;
        grid.add(comp, g);
    }

    // Syarat PBO #6 (Thread): jalankan GeminiParser di SwingWorker agar jendela tetap responsif
    private void jalankanBacaAi() {
        if (sedangMembaca) {
            return;
        }
        String teks = txtInputAi.getText().trim();
        if (teks.isEmpty()) {
            setStatusAi("Masukkan kalimat transaksi terlebih dahulu.", Theme.AMBER_MUDA, Theme.AMBER_AKSEN);
            return;
        }

        sedangMembaca = true;
        btnBaca.setEnabled(false);
        txtInputAi.setEnabled(false);
        setStatusAi("Sedang membaca transaksi...", Theme.AMBER_MUDA, Theme.AMBER_AKSEN);
        final List<Menu> snapshotMenu = new ArrayList<>(daftarMenuCache);

        SwingWorker<ParserTransaksi.DraftTransaksi, Void> worker = new SwingWorker<>() {
            @Override
            protected ParserTransaksi.DraftTransaksi doInBackground() throws Exception {
                return parser.parse(teks, snapshotMenu);
            }

            @Override
            protected void done() {
                try {
                    terapkanDraft(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    setStatusAi("Pembacaan transaksi dibatalkan.", Theme.MERAH_MUDA, Theme.MERAH_TUA);
                } catch (ExecutionException e) {
                    String pesan = e.getCause() != null && e.getCause().getMessage() != null
                            ? e.getCause().getMessage()
                            : "Gagal membaca transaksi dari Gemini. Silakan isi manual.";
                    setStatusAi(pesan, Theme.MERAH_MUDA, Theme.MERAH_TUA);
                } finally {
                    sedangMembaca = false;
                    btnBaca.setEnabled(true);
                    txtInputAi.setEnabled(true);
                }
            }
        };
        worker.execute();
    }

    private void terapkanDraft(ParserTransaksi.DraftTransaksi draf) {
        if (draf == null) {
            setStatusAi("Respons kosong. Silakan isi manual.", Theme.MERAH_MUDA, Theme.MERAH_TUA);
            return;
        }
        if (ParserTransaksi.DraftTransaksi.STATUS_GANDA.equals(draf.getStatus())) {
            setStatusAi(draf.getPesan(), Theme.AMBER_MUDA, Theme.AMBER_AKSEN);
            JOptionPane.showMessageDialog(this, draf.getPesan(), "Pisahkan Transaksi", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        if (ParserTransaksi.DraftTransaksi.STATUS_TIDAK_VALID.equals(draf.getStatus())) {
            setStatusAi(draf.getPesan(), Theme.AMBER_MUDA, Theme.AMBER_AKSEN);
            return;
        }

        txtTanggal.setText(draf.getTanggal().toString());
        cmbJenis.setSelectedItem(draf.getJenis() != null ? Transaksi.labelJenis(draf.getJenis()) : PILIH_JENIS);
        cmbKategori.setSelectedItem(normalisasiKategori(draf.getKategori()));
        txtNominal.setText(Transaksi.formatAngkaInput(draf.getNominal()));
        txtKeterangan.setText(draf.getKeterangan() != null ? draf.getKeterangan() : "");

        if (ParserTransaksi.DraftTransaksi.STATUS_PERLU_JENIS.equals(draf.getStatus()) || draf.getJenis() == null) {
            cmbJenis.requestFocusInWindow();
            setStatusAi(draf.getPesan(), Theme.AMBER_MUDA, Theme.AMBER_AKSEN);
        } else {
            setStatusAi(draf.getPesan(), Theme.HIJAU_MUDA, Theme.HIJAU_HOVER);
        }
    }

    private void simpanTransaksi() {
        LocalDate tanggal;
        try {
            tanggal = LocalDate.parse(txtTanggal.getText().trim());
        } catch (DateTimeParseException e) {
            peringatan("Format tanggal harus YYYY-MM-DD (contoh: " + LocalDate.now() + ").");
            return;
        }

        String jenis = Transaksi.normalisasiJenis((String) cmbJenis.getSelectedItem());
        if (jenis == null) {
            peringatan("Pilih jenis transaksi (Pemasukan atau Pengeluaran).");
            cmbJenis.requestFocusInWindow();
            return;
        }

        Object katObj = cmbKategori.getEditor().getItem();
        String kategori = katObj == null ? "" : katObj.toString().trim();
        if (kategori.isEmpty()) {
            peringatan("Kategori wajib diisi.");
            return;
        }

        BigDecimal nominal;
        try {
            nominal = Transaksi.parseNominal(txtNominal.getText());
        } catch (IllegalArgumentException e) {
            peringatan(e.getMessage());
            return;
        }

        String keterangan = txtKeterangan.getText().trim();
        if (keterangan.isEmpty()) {
            peringatan("Keterangan wajib diisi.");
            return;
        }

        try {
            String pencatat = penggunaAktif != null ? penggunaAktif.getNamaLengkap() : "Pemilik Toko";
            Transaksi baru = Transaksi.buat(null, tanggal, jenis, kategori, nominal, keterangan, pencatat);
            dao.tambah(baru);
            lblStatusForm.setForeground(Theme.HIJAU_HOVER);
            lblStatusForm.setText("Tersimpan: " + Transaksi.labelJenis(jenis) + " " + Transaksi.formatRupiah(nominal)
                    + " (dicatat oleh " + pencatat + ")");
            bersihkanForm();
            txtInputAi.setText("");
            saatDataBerubah.run();
        } catch (SQLException e) {
            lblStatusForm.setForeground(Theme.MERAH_TUA);
            lblStatusForm.setText("Gagal menyimpan ke MySQL. Isi form tetap dipertahankan.");
            JOptionPane.showMessageDialog(this, "Gagal menyimpan ke MySQL:\n" + e.getMessage(),
                    "Error Database", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void peringatan(String pesan) {
        lblStatusForm.setForeground(Theme.MERAH_TUA);
        lblStatusForm.setText(pesan);
        JOptionPane.showMessageDialog(this, pesan, "Validasi Form", JOptionPane.WARNING_MESSAGE);
    }

    private void bersihkanForm() {
        txtTanggal.setText(LocalDate.now().toString());
        cmbJenis.setSelectedItem(PILIH_JENIS);
        cmbKategori.setSelectedItem("");
        txtNominal.setText("");
        txtKeterangan.setText("");
        spnQty.setValue(1);
    }

    private void setStatusAi(String pesan, Color latar, Color warnaTeks) {
        lblStatusAi.setForeground(warnaTeks);
        lblStatusAi.setText(pesan);
        bannerStatusAi.setBackground(latar);
    }
}
