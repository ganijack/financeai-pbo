import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.ActionListener;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;

// Tab Kelola Menu khusus Pemilik (CRUD daftar menu dan harga satuan UMKM)
public class PanelMenu extends JPanel {
    private static final String[] KATEGORI_MENU = {
            "Food", "Drink", "Transportation", "Shopping",
            "Entertainment", "Education", "Bills", "Health",
            "Subscription", "Other"
    };

    private final DatabaseHelper dbHelper;
    private final Runnable saatMenuBerubah;

    private final DefaultTableModel modelTabel;
    private final JTable tabel;
    private final JLabel lblInfo = Theme.label(" ", Theme.FONT_KECIL, Theme.TEKS_REDUP);
    private final JButton btnTambah = Theme.tombolUtama("Tambah Menu");
    private final JButton btnRefresh = Theme.tombolSekunder("Muat Ulang");
    private List<Menu> daftarMenu = new ArrayList<>();

    public PanelMenu(DatabaseHelper dbHelper, Runnable saatMenuBerubah) {
        this.dbHelper = dbHelper;
        this.saatMenuBerubah = saatMenuBerubah;

        setLayout(new BorderLayout(0, 12));
        setBackground(Theme.LATAR);
        setBorder(new EmptyBorder(16, 22, 16, 22));

        // Bar judul atas + tombol Muat Ulang & Tambah Menu
        JPanel atas = Theme.panelTransparan(new BorderLayout(12, 0));
        JPanel judulBox = Theme.panelTransparan(new GridLayout(2, 1, 0, 2));
        judulBox.add(Theme.label("Kelola Daftar Menu UMKM", Theme.FONT_JUDUL, Theme.TEKS));
        judulBox.add(Theme.label("Daftar menu dan harga dipakai Pemilik & Kasir saat mencatat penjualan dan bantuan Gemini AI.", Theme.FONT_KECIL, Theme.TEKS_REDUP));

        JPanel tombolAtas = Theme.panelTransparan(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btnRefresh.addActionListener(e -> muatData());
        btnTambah.addActionListener(e -> bukaDialogMenu(null));
        tombolAtas.add(btnRefresh);
        tombolAtas.add(btnTambah);

        atas.add(judulBox, BorderLayout.WEST);
        atas.add(tombolAtas, BorderLayout.EAST);
        add(atas, BorderLayout.NORTH);

        // Tabel menu standar JTable
        modelTabel = new DefaultTableModel(new String[]{"ID", "Nama Menu", "Kategori", "Harga Satuan"}, 0) {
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

        tabel.getColumnModel().getColumn(0).setPreferredWidth(52);
        tabel.getColumnModel().getColumn(0).setMaxWidth(64);
        tabel.getColumnModel().getColumn(1).setPreferredWidth(260);
        tabel.getColumnModel().getColumn(2).setPreferredWidth(150);
        tabel.getColumnModel().getColumn(3).setPreferredWidth(140);

        JScrollPane scrollTabel = new JScrollPane(tabel);
        scrollTabel.setBorder(BorderFactory.createLineBorder(Theme.GARIS));
        scrollTabel.getViewport().setBackground(Theme.KARTU);
        add(scrollTabel, BorderLayout.CENTER);

        // Bar bawah: Edit & Hapus Menu
        JPanel bawah = Theme.panelTransparan(new BorderLayout(10, 0));
        JPanel tombolKiri = Theme.panelTransparan(new FlowLayout(FlowLayout.LEFT, 8, 0));
        JButton btnEdit = Theme.tombolSekunder("Edit Menu");
        btnEdit.addActionListener(e -> editTerpilih());
        JButton btnHapus = Theme.tombolBahaya("Hapus Menu");
        btnHapus.addActionListener(e -> hapusTerpilih());
        tombolKiri.add(btnEdit);
        tombolKiri.add(btnHapus);

        bawah.add(tombolKiri, BorderLayout.WEST);
        bawah.add(lblInfo, BorderLayout.EAST);
        add(bawah, BorderLayout.SOUTH);
    }

    public void muatData() {
        btnRefresh.setEnabled(false);
        lblInfo.setForeground(Theme.AMBER_AKSEN);
        lblInfo.setText("Memuat menu dari MySQL...");

        SwingWorker<List<Menu>, Void> worker = new SwingWorker<>() {
            @Override
            protected List<Menu> doInBackground() throws Exception {
                return dbHelper.ambilSemuaMenu();
            }

            @Override
            protected void done() {
                try {
                    daftarMenu = get();
                    modelTabel.setRowCount(0);
                    for (Menu m : daftarMenu) {
                        modelTabel.addRow(new Object[]{
                                m.getId(),
                                m.getNamaMenu(),
                                m.getKategori(),
                                Transaksi.formatRupiah(m.getHarga())
                        });
                    }
                    lblInfo.setForeground(Theme.TEKS_REDUP);
                    lblInfo.setText(daftarMenu.isEmpty()
                            ? "Belum ada menu terdaftar."
                            : "Total menu: " + daftarMenu.size());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause() != null ? e.getCause() : e;
                    String msg = cause.getMessage() != null ? cause.getMessage() : cause.toString();
                    lblInfo.setForeground(Theme.MERAH_TUA);
                    lblInfo.setText("Gagal memuat menu: " + msg);
                } finally {
                    btnRefresh.setEnabled(true);
                }
            }
        };
        worker.execute();
    }

    private Menu ambilTerpilih() {
        int row = tabel.getSelectedRow();
        if (row < 0 || row >= daftarMenu.size()) {
            JOptionPane.showMessageDialog(this, "Pilih menu di tabel terlebih dahulu.", "Info", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        return daftarMenu.get(row);
    }

    private void editTerpilih() {
        Menu m = ambilTerpilih();
        if (m != null) {
            bukaDialogMenu(m);
        }
    }

    private void bukaDialogMenu(Menu menuLama) {
        boolean modeEdit = menuLama != null;
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dlg = new JDialog(owner, modeEdit ? "Edit Menu #" + menuLama.getId() : "Tambah Menu Baru", Dialog.ModalityType.APPLICATION_MODAL);

        JTextField fNama = new JTextField(modeEdit ? menuLama.getNamaMenu() : "", 20);
        JComboBox<String> fKategori = new JComboBox<>(KATEGORI_MENU);
        fKategori.setEditable(true);
        fKategori.setSelectedItem(modeEdit ? PanelCatatTransaksi.normalisasiKategori(menuLama.getKategori()) : "Food");
        JTextField fHarga = new JTextField(modeEdit ? Transaksi.formatAngkaInput(menuLama.getHarga()) : "", 20);

        Theme.aturInput(fNama);
        Theme.aturCombo(fKategori);
        Theme.aturInput(fHarga);

        JLabel lblErr = Theme.label(" ", Theme.FONT_KECIL, Theme.MERAH_TUA);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.LATAR);

        JPanel header = new JPanel(new GridLayout(2, 1, 0, 2));
        header.setBackground(Theme.HIJAU_TUA);
        header.setBorder(new EmptyBorder(14, 20, 14, 20));
        header.add(Theme.label(modeEdit ? "Edit Menu #" + menuLama.getId() : "Tambah Menu Baru", Theme.FONT_SUBJUDUL, Theme.PUTIH));
        header.add(Theme.label("Harga menu dipakai untuk menghitung total penjualan otomatis.", Theme.FONT_KECIL, Theme.HIJAU_PILIH));
        root.add(header, BorderLayout.NORTH);

        JPanel badan = Theme.panelTransparan(new BorderLayout());
        badan.setBorder(new EmptyBorder(16, 20, 14, 20));
        JPanel kartu = Theme.kartu(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(6, 4, 6, 6);
        g.fill = GridBagConstraints.HORIZONTAL;
        g.anchor = GridBagConstraints.WEST;

        String[] labels = {"Nama Menu", "Kategori", "Harga Satuan (Rp)"};
        JComponent[] fields = {fNama, fKategori, fHarga};
        for (int i = 0; i < labels.length; i++) {
            g.gridx = 0; g.gridy = i; g.weightx = 0;
            kartu.add(Theme.label(labels[i], Theme.FONT_LABEL, Theme.TEKS), g);
            g.gridx = 1; g.weightx = 1;
            kartu.add(fields[i], g);
        }
        g.gridx = 0; g.gridy = 3; g.gridwidth = 2;
        kartu.add(lblErr, g);

        badan.add(kartu, BorderLayout.CENTER);
        root.add(badan, BorderLayout.CENTER);

        JPanel tombol = Theme.panelTransparan(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        tombol.setBorder(new EmptyBorder(0, 20, 16, 20));
        JButton btnBatal = Theme.tombolSekunder("Batal");
        btnBatal.addActionListener(e -> dlg.dispose());
        JButton btnSimpan = Theme.tombolUtama(modeEdit ? "Simpan Perubahan" : "Simpan Menu");

        ActionListener aksiSimpan = e -> {
            lblErr.setText(" ");
            try {
                String nama = fNama.getText().trim();
                Object katObj = fKategori.getEditor().getItem();
                String kat = katObj == null ? "" : katObj.toString().trim();
                BigDecimal harga = Transaksi.parseNominal(fHarga.getText());
                Menu objek = new Menu(modeEdit ? menuLama.getId() : null, nama, kat, harga);
                if (modeEdit) {
                    dbHelper.editMenu(objek);
                } else {
                    dbHelper.tambahMenu(objek);
                }
                dlg.dispose();
                muatData();
                if (saatMenuBerubah != null) {
                    saatMenuBerubah.run();
                }
            } catch (IllegalArgumentException ex) {
                lblErr.setText(ex.getMessage());
            } catch (SQLException ex) {
                lblErr.setText("Gagal menyimpan menu ke MySQL: " + ex.getMessage());
            }
        };

        btnSimpan.addActionListener(aksiSimpan);
        fHarga.addActionListener(aksiSimpan);

        tombol.add(btnBatal);
        tombol.add(btnSimpan);
        root.add(tombol, BorderLayout.SOUTH);

        dlg.setContentPane(root);
        dlg.getRootPane().setDefaultButton(btnSimpan);
        dlg.pack();
        dlg.setMinimumSize(new Dimension(450, dlg.getHeight()));
        dlg.setResizable(false);
        dlg.setLocationRelativeTo(this);
        dlg.setVisible(true);
    }

    private void hapusTerpilih() {
        Menu m = ambilTerpilih();
        if (m == null) {
            return;
        }
        int konfirm = JOptionPane.showConfirmDialog(
                this,
                "Hapus menu '" + m.getNamaMenu() + "' (" + Transaksi.formatRupiah(m.getHarga()) + ")?\n"
                        + "Riwayat transaksi lama di Buku Kas tidak akan terhapus.",
                "Konfirmasi Hapus Menu",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (konfirm != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            dbHelper.hapusMenu(m.getId());
            muatData();
            if (saatMenuBerubah != null) {
                saatMenuBerubah.run();
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Gagal menghapus menu:\n" + e.getMessage(),
                    "Error Database", JOptionPane.ERROR_MESSAGE);
        }
    }
}
