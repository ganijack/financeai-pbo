import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionListener;
import java.sql.SQLException;

// Syarat PBO #5 (GUI): JFrame utama dan Dialog Login/Registrasi Kasir bergaya Buku Kas UMKM
public class Main extends JFrame {
    private final PanelCatatTransaksi panelCatat;
    private final PanelBukuKas panelBukuKas;
    private final PanelMenu panelMenu;

    public Main(
            TransaksiDAO dao,
            ParserTransaksi parser,
            DatabaseHelper dbHelper,
            Pengguna penggunaAktif,
            Runnable saatLogout
    ) {
        super("FINANCEAI: ASISTEN PEMBUKUAN CERDAS - " + penggunaAktif.getLabelRole());
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1000, 680);
        setMinimumSize(new Dimension(800, 520));
        setLocationRelativeTo(null);

        panelCatat = new PanelCatatTransaksi(dao, dbHelper, parser, penggunaAktif, () -> segarkanData());
        panelBukuKas = new PanelBukuKas(dao, penggunaAktif, () -> segarkanData());
        panelMenu = penggunaAktif.bolehKelolaMenu()
                ? new PanelMenu(dbHelper, () -> panelCatat.muatDaftarMenu())
                : null;

        // Header atas: identitas aplikasi, peran pengguna, tombol Tambah Kasir (Pemilik) & Logout
        JPanel topBar = new JPanel(new BorderLayout(16, 0));
        topBar.setBackground(Theme.HIJAU_TUA);
        topBar.setBorder(new EmptyBorder(12, 22, 12, 22));

        JPanel brandBox = Theme.panelTransparan(new FlowLayout(FlowLayout.LEFT, 10, 0));
        brandBox.add(Theme.label("FINANCEAI", Theme.FONT_JUDUL, Theme.PUTIH));
        brandBox.add(Theme.label("Buku Kas UMKM", Theme.FONT_KECIL, Theme.HIJAU_PILIH));

        JPanel kanan = Theme.panelTransparan(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        kanan.add(Theme.label(penggunaAktif.getNamaLengkap(), Theme.FONT_BODY_TEBAL, Theme.PUTIH));
        JLabel badgeRole = penggunaAktif.isPemilik()
                ? Theme.buatBadge("Pemilik", Theme.AMBER_MUDA, Theme.AMBER_GARIS, Theme.AMBER_AKSEN)
                : Theme.buatBadge("Kasir", Theme.HIJAU_MUDA, Theme.HIJAU_GARIS, Theme.HIJAU_TUA);
        kanan.add(badgeRole);

        if (penggunaAktif.isPemilik()) {
            JButton btnTambahKasir = Theme.tombolHeader("Tambah Kasir");
            btnTambahKasir.addActionListener(e -> DialogLogin.bukaFormRegistrasiKasir(this, dbHelper));
            kanan.add(btnTambahKasir);
        }
        JButton btnLogout = Theme.tombolHeader("Logout / Ganti Akun");
        btnLogout.addActionListener(e -> {
            dispose();
            saatLogout.run();
        });
        kanan.add(btnLogout);

        topBar.add(brandBox, BorderLayout.WEST);
        topBar.add(kanan, BorderLayout.EAST);

        // Tab navigasi standar JTabbedPane
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(Theme.FONT_BODY_TEBAL);
        tabs.setBackground(Theme.KARTU);
        tabs.setForeground(Theme.TEKS);
        tabs.addTab("Catat Transaksi", panelCatat);
        tabs.addTab("Buku Kas", panelBukuKas);
        if (panelMenu != null) {
            tabs.addTab("Kelola Menu", panelMenu);
        }

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.LATAR);
        root.add(topBar, BorderLayout.NORTH);
        root.add(tabs, BorderLayout.CENTER);
        setContentPane(root);

        segarkanData();
        panelCatat.muatDaftarMenu();
        if (panelMenu != null) {
            panelMenu.muatData();
        }
    }

    private void segarkanData() {
        panelBukuKas.muatData();
    }

    private static void mulaiSesiLogin(DatabaseHelper dbHelper, TransaksiDAO dao, ParserTransaksi parser) {
        DialogLogin dialog = new DialogLogin(null, dbHelper);
        Pengguna pengguna = dialog.tampilkanDanAmbilPengguna();
        if (pengguna == null) {
            System.exit(0);
            return;
        }
        Main frame = new Main(dao, parser, dbHelper, pengguna, () ->
                SwingUtilities.invokeLater(() -> mulaiSesiLogin(dbHelper, dao, parser))
        );
        frame.setVisible(true);
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        Theme.terapkanGlobal();

        DatabaseHelper dbHelper = DatabaseHelper.muatKonfigurasi();
        TransaksiDAO dao = new TransaksiDAO(dbHelper);
        ParserTransaksi parser = new GeminiParser(dbHelper.getGeminiApiKey(), dbHelper.getGeminiModel());

        String pesanErrorDb = null;
        try {
            dbHelper.pastikanTabelAda();
        } catch (SQLException e) {
            pesanErrorDb = "Gagal terhubung ke MySQL: " + e.getMessage()
                    + "\nPastikan MySQL aktif dan database financeai_pbo sudah dibuat (src/financeai_db.sql).";
        }

        final String errorAwal = pesanErrorDb;
        SwingUtilities.invokeLater(() -> {
            if (errorAwal != null) {
                JOptionPane.showMessageDialog(null, errorAwal, "Koneksi MySQL", JOptionPane.WARNING_MESSAGE);
            }
            mulaiSesiLogin(dbHelper, dao, parser);
        });
    }

    // ==================== Dialog Login & Registrasi Kasir ====================

    public static class DialogLogin extends JDialog {
        private final DatabaseHelper dbHelper;
        private final JTextField txtUsername = new JTextField(22);
        private final JPasswordField txtPassword = new JPasswordField(22);
        private final JLabel lblStatus = new JLabel(" ");
        private Pengguna hasilLogin = null;

        public DialogLogin(Frame owner, DatabaseHelper dbHelper) {
            super(owner, "Login - FINANCEAI", true);
            this.dbHelper = dbHelper;

            Theme.aturInput(txtUsername);
            Theme.aturInput(txtPassword);

            JPanel root = new JPanel(new BorderLayout());
            root.setBackground(Theme.LATAR);

            JPanel header = new JPanel(new GridLayout(2, 1, 0, 3));
            header.setBackground(Theme.HIJAU_TUA);
            header.setBorder(new EmptyBorder(18, 22, 18, 22));
            header.add(Theme.label("FINANCEAI", Theme.FONT_JUDUL, Theme.PUTIH));
            header.add(Theme.label("Asisten Pembukuan Cerdas UMKM (Masuk sebagai Pemilik atau Kasir)", Theme.FONT_KECIL, Theme.HIJAU_PILIH));
            root.add(header, BorderLayout.NORTH);

            JPanel isi = Theme.panelTransparan(new BorderLayout(0, 14));
            isi.setBorder(new EmptyBorder(18, 22, 18, 22));

            JPanel kartuForm = Theme.kartu(new GridBagLayout());
            GridBagConstraints g = new GridBagConstraints();
            g.insets = new Insets(6, 4, 6, 4);
            g.fill = GridBagConstraints.HORIZONTAL;
            g.anchor = GridBagConstraints.WEST;

            g.gridx = 0; g.gridy = 0; g.weightx = 0;
            kartuForm.add(Theme.label("Username", Theme.FONT_LABEL, Theme.TEKS), g);
            g.gridx = 1; g.weightx = 1;
            kartuForm.add(txtUsername, g);

            g.gridx = 0; g.gridy = 1; g.weightx = 0;
            kartuForm.add(Theme.label("Password", Theme.FONT_LABEL, Theme.TEKS), g);
            g.gridx = 1; g.weightx = 1;
            kartuForm.add(txtPassword, g);

            g.gridx = 0; g.gridy = 2; g.gridwidth = 2;
            g.insets = new Insets(8, 4, 2, 4);
            lblStatus.setFont(Theme.FONT_KECIL);
            lblStatus.setForeground(Theme.MERAH_TUA);
            kartuForm.add(lblStatus, g);

            JPanel hintBox = Theme.kartuBerwarna(
                    new BorderLayout(), Theme.BARIS_SELANG, Theme.GARIS, new EmptyBorder(8, 12, 8, 12)
            );
            hintBox.add(Theme.label("Akun demo:  pemilik / pemilik123   |   kasir / kasir123", Theme.FONT_KECIL, Theme.TEKS_REDUP), BorderLayout.CENTER);

            isi.add(kartuForm, BorderLayout.CENTER);
            isi.add(hintBox, BorderLayout.SOUTH);
            root.add(isi, BorderLayout.CENTER);

            JPanel tombol = Theme.panelTransparan(new BorderLayout(10, 0));
            tombol.setBorder(new EmptyBorder(0, 22, 18, 22));

            JButton btnDaftarKasir = Theme.tombolSekunder("Daftar Kasir");
            btnDaftarKasir.addActionListener(e -> {
                Pengguna kasirBaru = bukaFormRegistrasiKasir(this, dbHelper);
                if (kasirBaru != null) {
                    txtUsername.setText(kasirBaru.getUsername());
                    txtPassword.setText("");
                    lblStatus.setForeground(Theme.HIJAU_HOVER);
                    lblStatus.setText("Kasir '" + kasirBaru.getNamaLengkap() + "' berhasil didaftarkan. Silakan masuk.");
                    txtPassword.requestFocusInWindow();
                }
            });

            JPanel tombolKanan = Theme.panelTransparan(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            JButton btnKeluar = Theme.tombolSekunder("Keluar");
            btnKeluar.addActionListener(e -> {
                hasilLogin = null;
                dispose();
            });
            JButton btnMasuk = Theme.tombolUtama("Masuk");
            btnMasuk.addActionListener(e -> prosesLogin());
            txtPassword.addActionListener(e -> prosesLogin());
            txtUsername.addActionListener(e -> txtPassword.requestFocusInWindow());

            tombolKanan.add(btnKeluar);
            tombolKanan.add(btnMasuk);
            tombol.add(btnDaftarKasir, BorderLayout.WEST);
            tombol.add(tombolKanan, BorderLayout.EAST);
            root.add(tombol, BorderLayout.SOUTH);

            setContentPane(root);
            getRootPane().setDefaultButton(btnMasuk);
            pack();
            setMinimumSize(new Dimension(460, getHeight()));
            setResizable(false);
            setLocationRelativeTo(owner);
        }

        private void prosesLogin() {
            lblStatus.setForeground(Theme.MERAH_TUA);
            String user = txtUsername.getText().trim();
            String pass = new String(txtPassword.getPassword());
            if (user.isEmpty() || pass.isEmpty()) {
                lblStatus.setText("Username dan password wajib diisi.");
                return;
            }
            try {
                Pengguna p = dbHelper.login(user, pass);
                if (p == null) {
                    lblStatus.setText("Username atau password salah.");
                    txtPassword.setText("");
                    txtPassword.requestFocusInWindow();
                    return;
                }
                hasilLogin = p;
                dispose();
            } catch (SQLException e) {
                lblStatus.setText("Gagal terhubung ke MySQL.");
                JOptionPane.showMessageDialog(
                        this,
                        "Gagal memeriksa login ke MySQL:\n" + e.getMessage()
                                + "\n\nPastikan MySQL aktif dan database financeai_pbo sudah dibuat.",
                        "Error Koneksi Database",
                        JOptionPane.ERROR_MESSAGE
                );
            }
        }

        public Pengguna tampilkanDanAmbilPengguna() {
            setVisible(true);
            return hasilLogin;
        }

        public static Pengguna bukaFormRegistrasiKasir(Component parent, DatabaseHelper dbHelper) {
            Window owner = (parent instanceof Window)
                    ? (Window) parent
                    : SwingUtilities.getWindowAncestor(parent);
            JDialog dlg = new JDialog(owner, "Registrasi Akun Kasir Baru", Dialog.ModalityType.APPLICATION_MODAL);
            final Pengguna[] hasil = new Pengguna[1];

            JTextField fNama = new JTextField(20);
            JTextField fUser = new JTextField(20);
            JPasswordField fPass = new JPasswordField(20);
            JPasswordField fKonfirm = new JPasswordField(20);
            Theme.aturInput(fNama);
            Theme.aturInput(fUser);
            Theme.aturInput(fPass);
            Theme.aturInput(fKonfirm);

            JLabel lblErr = Theme.label(" ", Theme.FONT_KECIL, Theme.MERAH_TUA);

            JPanel root = new JPanel(new BorderLayout());
            root.setBackground(Theme.LATAR);

            JPanel header = new JPanel(new GridLayout(2, 1, 0, 2));
            header.setBackground(Theme.HIJAU_TUA);
            header.setBorder(new EmptyBorder(14, 20, 14, 20));
            header.add(Theme.label("Registrasi Akun Kasir", Theme.FONT_SUBJUDUL, Theme.PUTIH));
            header.add(Theme.label("Transaksi yang dicatat akan memakai nama lengkap kasir ini.", Theme.FONT_KECIL, Theme.HIJAU_PILIH));
            root.add(header, BorderLayout.NORTH);

            JPanel badan = Theme.panelTransparan(new BorderLayout(0, 10));
            badan.setBorder(new EmptyBorder(16, 20, 14, 20));

            JPanel kartu = Theme.kartu(new GridBagLayout());
            GridBagConstraints g = new GridBagConstraints();
            g.insets = new Insets(6, 4, 6, 4);
            g.fill = GridBagConstraints.HORIZONTAL;
            g.anchor = GridBagConstraints.WEST;

            String[] labels = {"Nama Lengkap Kasir", "Username", "Password", "Konfirmasi Password"};
            JComponent[] fields = {fNama, fUser, fPass, fKonfirm};
            for (int i = 0; i < labels.length; i++) {
                g.gridx = 0; g.gridy = i; g.weightx = 0;
                kartu.add(Theme.label(labels[i], Theme.FONT_LABEL, Theme.TEKS), g);
                g.gridx = 1; g.weightx = 1;
                kartu.add(fields[i], g);
            }
            g.gridx = 0; g.gridy = 4; g.gridwidth = 2;
            kartu.add(lblErr, g);

            badan.add(kartu, BorderLayout.CENTER);
            root.add(badan, BorderLayout.CENTER);

            JPanel tombol = Theme.panelTransparan(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            tombol.setBorder(new EmptyBorder(0, 20, 16, 20));
            JButton btnBatal = Theme.tombolSekunder("Batal");
            btnBatal.addActionListener(e -> dlg.dispose());
            JButton btnDaftar = Theme.tombolUtama("Daftarkan Kasir");

            ActionListener aksiDaftar = e -> {
                lblErr.setText(" ");
                String nama = fNama.getText().trim();
                String user = fUser.getText().trim();
                String pass = new String(fPass.getPassword());
                String konfirm = new String(fKonfirm.getPassword());

                if (!pass.equals(konfirm)) {
                    lblErr.setText("Konfirmasi password tidak cocok.");
                    fKonfirm.requestFocusInWindow();
                    return;
                }
                try {
                    Pengguna baru = dbHelper.daftarKasir(nama, user, pass);
                    hasil[0] = baru;
                    JOptionPane.showMessageDialog(
                            dlg,
                            "Akun kasir berhasil didaftarkan!\n\nNama: " + baru.getNamaLengkap()
                                    + "\nUsername: " + baru.getUsername()
                                    + "\nRole: Kasir",
                            "Registrasi Berhasil",
                            JOptionPane.INFORMATION_MESSAGE
                    );
                    dlg.dispose();
                } catch (IllegalArgumentException ex) {
                    lblErr.setText(ex.getMessage());
                } catch (SQLException ex) {
                    lblErr.setText("Gagal mendaftarkan kasir ke MySQL.");
                    JOptionPane.showMessageDialog(dlg, "Gagal mendaftarkan kasir ke MySQL:\n" + ex.getMessage(),
                            "Error Database", JOptionPane.ERROR_MESSAGE);
                }
            };

            btnDaftar.addActionListener(aksiDaftar);
            fKonfirm.addActionListener(aksiDaftar);

            tombol.add(btnBatal);
            tombol.add(btnDaftar);
            root.add(tombol, BorderLayout.SOUTH);

            dlg.setContentPane(root);
            dlg.getRootPane().setDefaultButton(btnDaftar);
            dlg.pack();
            dlg.setMinimumSize(new Dimension(450, dlg.getHeight()));
            dlg.setResizable(false);
            dlg.setLocationRelativeTo(parent);
            dlg.setVisible(true);
            return hasil[0];
        }
    }
}
