import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;

// Sistem tema terpusat FinanceAI: gaya Buku Kas UMKM Hangat (komponen Swing standar)
public final class Theme {
    public static final Color HIJAU_TUA = new Color(20, 83, 45);          // #14532D (Header & Tombol Utama)
    public static final Color HIJAU_HOVER = new Color(22, 101, 52);       // #166534 (Teks Pemasukan)
    public static final Color HIJAU_MUDA = new Color(236, 253, 245);      // #ECFDF5 (Badge Pemasukan)
    public static final Color HIJAU_PILIH = new Color(220, 252, 231);     // #DCFCE7 (Baris terpilih & subteks header)
    public static final Color HIJAU_GARIS = new Color(187, 247, 208);     // #BBF7D0 (Garis badge Pemasukan)

    public static final Color MERAH_TUA = new Color(153, 27, 27);         // #991B1B (Pengeluaran, Error, Hapus)
    public static final Color MERAH_MUDA = new Color(254, 242, 242);      // #FEF2F2 (Latar error / tombol Hapus)
    public static final Color MERAH_GARIS = new Color(254, 202, 202);     // #FECACA (Garis error / tombol Hapus)

    public static final Color AMBER_AKSEN = new Color(146, 64, 14);       // #92400E (Aksen AI & peringatan)
    public static final Color AMBER_MUDA = new Color(254, 243, 199);      // #FEF3C7 (Latar banner peringatan)
    public static final Color AMBER_GARIS = new Color(245, 208, 122);     // #F5D07A (Garis banner amber)

    public static final Color LATAR = new Color(246, 243, 236);           // #F6F3EC (Kanvas krem kertas)
    public static final Color KARTU = Color.WHITE;                        // #FFFFFF (Kartu putih)
    public static final Color BARIS_SELANG = new Color(251, 249, 245);    // #FBF9F5 (Latar sekunder lembut)
    public static final Color HEADER_TABEL = new Color(239, 234, 224);    // #EFEAE0 (Header tabel)
    public static final Color GARIS = new Color(221, 214, 199);           // #DDD6C7 (Garis tepi)
    public static final Color GARIS_TABEL = new Color(234, 228, 215);     // #EAE4D7 (Garis tabel)
    public static final Color TEKS = new Color(28, 25, 23);               // #1C1917 (Teks utama)
    public static final Color TEKS_REDUP = new Color(87, 83, 78);         // #57534E (Teks sekunder)
    public static final Color PUTIH = Color.WHITE;

    private static final String NAMA_FONT = "Segoe UI";
    public static final Font FONT_JUDUL = new Font(NAMA_FONT, Font.BOLD, 17);
    public static final Font FONT_SUBJUDUL = new Font(NAMA_FONT, Font.BOLD, 14);
    public static final Font FONT_BODY = new Font(NAMA_FONT, Font.PLAIN, 13);
    public static final Font FONT_BODY_TEBAL = new Font(NAMA_FONT, Font.BOLD, 13);
    public static final Font FONT_LABEL = new Font(NAMA_FONT, Font.BOLD, 12);
    public static final Font FONT_KECIL = new Font(NAMA_FONT, Font.PLAIN, 12);

    private Theme() {
    }

    public static void terapkanGlobal() {
        UIManager.put("Panel.background", LATAR);
        UIManager.put("OptionPane.background", LATAR);
        UIManager.put("OptionPane.messageForeground", TEKS);
        UIManager.put("OptionPane.messageFont", FONT_BODY);
        UIManager.put("OptionPane.buttonFont", FONT_BODY_TEBAL);
        UIManager.put("Label.font", FONT_BODY);
        UIManager.put("Label.foreground", TEKS);
        UIManager.put("TextField.font", FONT_BODY);
        UIManager.put("PasswordField.font", FONT_BODY);
        UIManager.put("ComboBox.font", FONT_BODY);
        UIManager.put("Table.font", FONT_BODY);
        UIManager.put("TableHeader.font", FONT_LABEL);
        UIManager.put("TabbedPane.font", FONT_BODY_TEBAL);
        UIManager.put("TabbedPane.background", LATAR);
        UIManager.put("TabbedPane.foreground", TEKS);
        UIManager.put("TabbedPane.selected", KARTU);
        UIManager.put("ScrollPane.background", LATAR);
        UIManager.put("Viewport.background", KARTU);
    }

    public static JLabel label(String teks, Font font, Color warna) {
        JLabel l = new JLabel(teks);
        l.setFont(font);
        l.setForeground(warna);
        return l;
    }

    public static JPanel panelTransparan(LayoutManager layout) {
        JPanel p = new JPanel(layout);
        p.setOpaque(false);
        return p;
    }

    public static JPanel kartu(LayoutManager layout) {
        return kartuBerwarna(layout, KARTU, GARIS, new EmptyBorder(16, 18, 16, 18));
    }

    public static JPanel kartuBerwarna(LayoutManager layout, Color latar, Color garis, Border padding) {
        JPanel p = new JPanel(layout);
        p.setBackground(latar);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(garis, 1),
                padding
        ));
        return p;
    }

    public static JLabel buatBadge(String teks, Color bg, Color garis, Color fg) {
        JLabel l = new JLabel(teks);
        l.setOpaque(true);
        l.setBackground(bg);
        l.setForeground(fg);
        l.setFont(FONT_LABEL);
        l.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(garis, 1),
                new EmptyBorder(3, 10, 3, 10)
        ));
        return l;
    }

    public static JPanel buatBannerStatus(JLabel lblIsi, Color bg, Color garis, Color fg) {
        lblIsi.setFont(FONT_KECIL);
        lblIsi.setForeground(fg);
        JPanel p = kartuBerwarna(new BorderLayout(), bg, garis, new EmptyBorder(8, 12, 8, 12));
        p.add(lblIsi, BorderLayout.CENTER);
        return p;
    }

    private static JButton buatTombol(String teks, Color bg, Color fg, Color garis) {
        JButton b = new JButton(teks);
        b.setFont(FONT_BODY_TEBAL);
        b.setBackground(bg);
        b.setForeground(fg);
        b.setOpaque(true);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(garis, 1),
                new EmptyBorder(7, 14, 7, 14)
        ));
        return b;
    }

    public static JButton tombolUtama(String teks) {
        return buatTombol(teks, HIJAU_TUA, PUTIH, HIJAU_TUA);
    }

    public static JButton tombolAksen(String teks) {
        return buatTombol(teks, AMBER_AKSEN, PUTIH, AMBER_AKSEN);
    }

    public static JButton tombolSekunder(String teks) {
        return buatTombol(teks, KARTU, TEKS, GARIS);
    }

    public static JButton tombolBahaya(String teks) {
        return buatTombol(teks, MERAH_MUDA, MERAH_TUA, MERAH_GARIS);
    }

    public static JButton tombolHeader(String teks) {
        return buatTombol(teks, HIJAU_HOVER, PUTIH, HIJAU_PILIH);
    }

    public static void aturInput(JTextField field) {
        field.setFont(FONT_BODY);
        field.setForeground(TEKS);
        field.setBackground(KARTU);
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(GARIS, 1),
                new EmptyBorder(6, 10, 6, 10)
        ));
        field.setPreferredSize(new Dimension(field.getPreferredSize().width, 34));
    }

    public static void aturCombo(JComboBox<?> combo) {
        combo.setFont(FONT_BODY);
        combo.setForeground(TEKS);
        combo.setBackground(KARTU);
        combo.setPreferredSize(new Dimension(combo.getPreferredSize().width, 34));
    }
}
