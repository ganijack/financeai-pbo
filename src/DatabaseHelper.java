public class DatabaseHelper {
    
}
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

// Syarat PBO #7 (JDBC): konfigurasi eksternal, koneksi MySQL, autentikasi/registrasi Pengguna, dan CRUD Menu
public class DatabaseHelper {
    public static final String DEFAULT_DB_URL =
            "jdbc:mysql://localhost:3306/financeai_pbo?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Makassar";
    public static final String DEFAULT_DB_USER = "root";
    public static final String DEFAULT_GEMINI_MODEL = "gemini-3.1-flash-lite";

    private final String dbUrl;
    private final String dbUser;
    private final String dbPassword;
    private final String geminiApiKey;
    private final String geminiModel;

    public DatabaseHelper(String dbUrl, String dbUser, String dbPassword, String geminiApiKey, String geminiModel) {
        this.dbUrl = dbUrl;
        this.dbUser = dbUser;
        this.dbPassword = dbPassword != null ? dbPassword : "";
        this.geminiApiKey = geminiApiKey != null ? geminiApiKey.trim() : "";
        this.geminiModel = (geminiModel == null || geminiModel.isBlank()) ? DEFAULT_GEMINI_MODEL : geminiModel.trim();
    }

    public static DatabaseHelper muatKonfigurasi() {
        Properties props = new Properties();
        Path file = Path.of("config.properties");
        if (Files.exists(file)) {
            try (InputStream in = Files.newInputStream(file)) {
                props.load(in);
            } catch (IOException e) {
                System.err.println("Peringatan: gagal membaca config.properties: " + e.getMessage());
            }
        }
        String url = ambil("DB_URL", props, "db.url", DEFAULT_DB_URL, false);
        String user = ambil("DB_USER", props, "db.user", DEFAULT_DB_USER, false);
        String pass = ambil("DB_PASSWORD", props, "db.password", "", true);
        String key = ambil("GEMINI_API_KEY", props, "gemini.api.key", "", true);
        String model = ambil("GEMINI_MODEL", props, "gemini.model", DEFAULT_GEMINI_MODEL, false);
        return new DatabaseHelper(url, user, pass, key, model);
    }

    private static String ambil(String envKey, Properties props, String propKey, String def, boolean bolehKosong) {
        String env = System.getenv(envKey);
        if (env != null && (bolehKosong || !env.isBlank())) {
            return env.trim();
        }
        String prop = props.getProperty(propKey);
        if (prop != null && (bolehKosong || !prop.isBlank())) {
            return prop.trim();
        }
        return def;
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(dbUrl, dbUser, dbPassword);
    }

    public void pastikanTabelAda() throws SQLException {
        String sqlPengguna = """
                CREATE TABLE IF NOT EXISTS pengguna (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    id_pemilik INT NULL,
                    username VARCHAR(50) NOT NULL UNIQUE,
                    password_hash CHAR(64) NOT NULL,
                    nama_lengkap VARCHAR(100) NOT NULL,
                    role VARCHAR(20) NOT NULL,
                    dibuat_pada TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    CONSTRAINT fk_pengguna_pemilik FOREIGN KEY (id_pemilik) REFERENCES pengguna(id) ON DELETE SET NULL
                )
                """;
        String sqlMenu = """
                CREATE TABLE IF NOT EXISTS menu (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    id_pemilik INT NULL,
                    nama_menu VARCHAR(100) NOT NULL UNIQUE,
                    kategori VARCHAR(100) NOT NULL DEFAULT 'Other',
                    harga DECIMAL(15, 2) NOT NULL,
                    dibuat_pada TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    CONSTRAINT fk_menu_pemilik FOREIGN KEY (id_pemilik) REFERENCES pengguna(id) ON DELETE SET NULL
                )
                """;
        String sqlTransaksi = """
                CREATE TABLE IF NOT EXISTS transaksi (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    id_pengguna INT NULL,
                    id_menu INT NULL,
                    tanggal DATE NOT NULL,
                    jenis VARCHAR(20) NOT NULL,
                    kategori VARCHAR(100) NOT NULL,
                    nominal DECIMAL(15, 2) NOT NULL,
                    keterangan VARCHAR(255) NOT NULL,
                    dicatat_oleh VARCHAR(100) NOT NULL DEFAULT 'Pemilik Toko',
                    dibuat_pada TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    diperbarui_pada TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                    CONSTRAINT fk_transaksi_pengguna FOREIGN KEY (id_pengguna) REFERENCES pengguna(id) ON DELETE SET NULL,
                    CONSTRAINT fk_transaksi_menu FOREIGN KEY (id_menu) REFERENCES menu(id) ON DELETE SET NULL
                )
                """;
        String[] migrasiOpsional = {
                "ALTER TABLE transaksi ADD COLUMN dicatat_oleh VARCHAR(100) NOT NULL DEFAULT 'Pemilik Toko' AFTER keterangan",
                "ALTER TABLE pengguna ADD COLUMN id_pemilik INT NULL AFTER id",
                "ALTER TABLE pengguna ADD CONSTRAINT fk_pengguna_pemilik FOREIGN KEY (id_pemilik) REFERENCES pengguna(id) ON DELETE SET NULL",
                "ALTER TABLE menu ADD COLUMN id_pemilik INT NULL AFTER id",
                "ALTER TABLE menu ADD CONSTRAINT fk_menu_pemilik FOREIGN KEY (id_pemilik) REFERENCES pengguna(id) ON DELETE SET NULL",
                "ALTER TABLE transaksi ADD COLUMN id_pengguna INT NULL AFTER id",
                "ALTER TABLE transaksi ADD COLUMN id_menu INT NULL AFTER id_pengguna",
                "ALTER TABLE transaksi ADD CONSTRAINT fk_transaksi_pengguna FOREIGN KEY (id_pengguna) REFERENCES pengguna(id) ON DELETE SET NULL",
                "ALTER TABLE transaksi ADD CONSTRAINT fk_transaksi_menu FOREIGN KEY (id_menu) REFERENCES menu(id) ON DELETE SET NULL"
        };
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute(sqlPengguna);
            stmt.execute(sqlMenu);
            stmt.execute(sqlTransaksi);
            for (String sql : migrasiOpsional) {
                try {
                    stmt.execute(sql);
                } catch (SQLException ignored) {
                    // Kolom atau foreign key sudah ada
                }
            }
        }
        pastikanAkunBawaanAda();
        pastikanMenuBawaanAda();
    }

    // ==================== Autentikasi & Registrasi Pengguna ====================

    public Pengguna login(String username, String passwordPolos) throws SQLException {
        if (username == null || username.isBlank() || passwordPolos == null || passwordPolos.isBlank()) {
            return null;
        }
        String sql = "SELECT id, username, nama_lengkap, role FROM pengguna WHERE username = ? AND password_hash = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username.trim().toLowerCase());
            ps.setString(2, hashSha256(passwordPolos));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new Pengguna(
                            rs.getInt("id"),
                            rs.getString("username"),
                            rs.getString("nama_lengkap"),
                            rs.getString("role")
                    );
                }
                return null;
            }
        }
    }

    public void pastikanAkunBawaanAda() throws SQLException {
        String cekSql = "SELECT COUNT(*) FROM pengguna";
        try (Connection conn = getConnection();
             PreparedStatement psCek = conn.prepareStatement(cekSql);
             ResultSet rs = psCek.executeQuery()) {
            if (rs.next() && rs.getInt(1) > 0) {
                return;
            }
        }
        tambahAkun("pemilik", "pemilik123", "Pemilik Toko", Pengguna.ROLE_PEMILIK);
        tambahAkun("kasir", "kasir123", "Kasir Harian", Pengguna.ROLE_KASIR);
    }

    public Pengguna daftarKasir(String namaLengkap, String username, String passwordPolos) throws SQLException {
        if (namaLengkap == null || namaLengkap.isBlank()) {
            throw new IllegalArgumentException("Nama lengkap kasir wajib diisi.");
        }
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username wajib diisi.");
        }
        String userNorm = username.trim().toLowerCase();
        if (!userNorm.matches("^[a-z0-9._-]{3,30}$")) {
            throw new IllegalArgumentException("Username minimal 3 karakter (hanya huruf, angka, titik, atau underscore).");
        }
        if (passwordPolos == null || passwordPolos.length() < 4) {
            throw new IllegalArgumentException("Password minimal 4 karakter.");
        }
        if (usernameSudahAda(userNorm)) {
            throw new IllegalArgumentException("Username '" + userNorm + "' sudah terdaftar. Pilih username lain.");
        }

        String sql = "INSERT INTO pengguna (username, password_hash, nama_lengkap, role) VALUES (?, ?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, userNorm);
            ps.setString(2, hashSha256(passwordPolos));
            ps.setString(3, namaLengkap.trim());
            ps.setString(4, Pengguna.ROLE_KASIR);
            ps.executeUpdate();
            int idBaru = 0;
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    idBaru = keys.getInt(1);
                }
            }
            return new Pengguna(idBaru, userNorm, namaLengkap.trim(), Pengguna.ROLE_KASIR);
        }
    }

    public boolean usernameSudahAda(String username) throws SQLException {
        String sql = "SELECT 1 FROM pengguna WHERE username = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username.trim().toLowerCase());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public void tambahAkun(String username, String passwordPolos, String namaLengkap, String role) throws SQLException {
        String sql = "INSERT IGNORE INTO pengguna (username, password_hash, nama_lengkap, role) VALUES (?, ?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username.trim().toLowerCase());
            ps.setString(2, hashSha256(passwordPolos));
            ps.setString(3, namaLengkap.trim());
            ps.setString(4, role.trim().toUpperCase());
            ps.executeUpdate();
        }
    }

    public static String hashSha256(String teks) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(teks.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 tidak tersedia.", e);
        }
    }

    // ==================== CRUD Daftar Menu UMKM ====================

    public void pastikanMenuBawaanAda() throws SQLException {
        String cekSql = "SELECT COUNT(*) FROM menu";
        try (Connection conn = getConnection();
             PreparedStatement psCek = conn.prepareStatement(cekSql);
             ResultSet rs = psCek.executeQuery()) {
            if (rs.next() && rs.getInt(1) > 0) {
                return;
            }
        }
        tambahMenuIgnore(new Menu("Kopi Susu", "Drink", new BigDecimal("15000")));
        tambahMenuIgnore(new Menu("Es Teh Manis", "Drink", new BigDecimal("6000")));
        tambahMenuIgnore(new Menu("Roti Bakar", "Food", new BigDecimal("12000")));
    }

    private void tambahMenuIgnore(Menu m) throws SQLException {
        String sql = "INSERT IGNORE INTO menu (nama_menu, kategori, harga) VALUES (?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, m.getNamaMenu());
            ps.setString(2, m.getKategori());
            ps.setBigDecimal(3, m.getHarga());
            ps.executeUpdate();
        }
    }

    public List<Menu> ambilSemuaMenu() throws SQLException {
        String sql = "SELECT id, nama_menu, kategori, harga FROM menu ORDER BY id ASC";
        List<Menu> hasil = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                hasil.add(new Menu(
                        rs.getInt("id"),
                        rs.getString("nama_menu"),
                        rs.getString("kategori"),
                        rs.getBigDecimal("harga")
                ));
            }
        }
        return hasil;
    }

    public boolean namaMenuSudahAda(String namaMenu, Integer kecualiId) throws SQLException {
        String sql = kecualiId == null
                ? "SELECT 1 FROM menu WHERE LOWER(nama_menu) = LOWER(?)"
                : "SELECT 1 FROM menu WHERE LOWER(nama_menu) = LOWER(?) AND id <> ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, namaMenu.trim());
            if (kecualiId != null) {
                ps.setInt(2, kecualiId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public Menu tambahMenu(Menu m) throws SQLException {
        if (namaMenuSudahAda(m.getNamaMenu(), null)) {
            throw new IllegalArgumentException("Menu '" + m.getNamaMenu() + "' sudah ada di daftar menu.");
        }
        String sql = "INSERT INTO menu (nama_menu, kategori, harga) VALUES (?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, m.getNamaMenu());
            ps.setString(2, m.getKategori());
            ps.setBigDecimal(3, m.getHarga());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    m.setId(keys.getInt(1));
                }
            }
            return m;
        }
    }

    public boolean editMenu(Menu m) throws SQLException {
        if (m.getId() == null) {
            throw new IllegalArgumentException("ID menu tidak valid.");
        }
        if (namaMenuSudahAda(m.getNamaMenu(), m.getId())) {
            throw new IllegalArgumentException("Nama menu '" + m.getNamaMenu() + "' sudah dipakai menu lain.");
        }
        String sql = "UPDATE menu SET nama_menu = ?, kategori = ?, harga = ? WHERE id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, m.getNamaMenu());
            ps.setString(2, m.getKategori());
            ps.setBigDecimal(3, m.getHarga());
            ps.setInt(4, m.getId());
            return ps.executeUpdate() > 0;
        }
    }

    public boolean hapusMenu(int id) throws SQLException {
        String sql = "DELETE FROM menu WHERE id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    // ==================== Konfigurasi Gemini ====================

    public String getGeminiApiKey() {
        return geminiApiKey;
    }

    public String getGeminiModel() {
        return geminiModel;
    }
}
