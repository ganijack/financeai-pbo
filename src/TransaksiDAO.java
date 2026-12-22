import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

// Syarat PBO #7 (JDBC): CRUD & filter MySQL dengan PreparedStatement + BigDecimal/DECIMAL
// sekaligus perhitungan saldo secara polimorfik melalui Transaksi.dampakKeSaldo()
public class TransaksiDAO {
    private final DatabaseHelper db;

    public TransaksiDAO(DatabaseHelper db) {
        this.db = db;
    }

    // Syarat PBO #3 (Polymorphism): panggil dampakKeSaldo() lewat referensi abstract class Transaksi
    public static BigDecimal hitungSaldo(List<Transaksi> daftar) {
        BigDecimal saldo = BigDecimal.ZERO;
        for (Transaksi t : daftar) {
            saldo = saldo.add(t.dampakKeSaldo());
        }
        return saldo;
    }

    public Transaksi tambah(Transaksi t) throws SQLException {
        String sql = "INSERT INTO transaksi (tanggal, jenis, kategori, nominal, keterangan, dicatat_oleh) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setDate(1, Date.valueOf(t.getTanggal()));
            ps.setString(2, t.getJenis());
            ps.setString(3, t.getKategori());
            ps.setBigDecimal(4, t.getNominal());
            ps.setString(5, t.getKeterangan());
            ps.setString(6, t.getDicatatOleh());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    t.setId(keys.getInt(1));
                }
            }
            return t;
        }
    }

    public boolean edit(Transaksi t) throws SQLException {
        String sql = "UPDATE transaksi SET tanggal = ?, jenis = ?, kategori = ?, nominal = ?, keterangan = ? WHERE id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(t.getTanggal()));
            ps.setString(2, t.getJenis());
            ps.setString(3, t.getKategori());
            ps.setBigDecimal(4, t.getNominal());
            ps.setString(5, t.getKeterangan());
            ps.setInt(6, t.getId());
            return ps.executeUpdate() > 0;
        }
    }

    public boolean hapus(int id) throws SQLException {
        String sql = "DELETE FROM transaksi WHERE id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    public List<Transaksi> ambilSemua() throws SQLException {
        String sql = "SELECT id, tanggal, jenis, kategori, nominal, keterangan, dicatat_oleh FROM transaksi ORDER BY tanggal DESC, id DESC";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return bacaDaftar(rs);
        }
    }

    public List<Transaksi> ambilSebelumTanggal(LocalDate tanggalMulai) throws SQLException {
        String sql = "SELECT id, tanggal, jenis, kategori, nominal, keterangan, dicatat_oleh FROM transaksi WHERE tanggal < ? ORDER BY tanggal ASC, id ASC";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(tanggalMulai));
            try (ResultSet rs = ps.executeQuery()) {
                return bacaDaftar(rs);
            }
        }
    }

    public List<Transaksi> ambilByFilter(LocalDate mulai, LocalDate akhir, String jenisFilter) throws SQLException {
        String jenisNorm = Transaksi.normalisasiJenis(jenisFilter);
        StringBuilder sql = new StringBuilder(
                "SELECT id, tanggal, jenis, kategori, nominal, keterangan, dicatat_oleh FROM transaksi WHERE tanggal >= ? AND tanggal <= ?"
        );
        if (jenisNorm != null) {
            sql.append(" AND jenis = ?");
        }
        sql.append(" ORDER BY tanggal DESC, id DESC");

        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            ps.setDate(1, Date.valueOf(mulai));
            ps.setDate(2, Date.valueOf(akhir));
            if (jenisNorm != null) {
                ps.setString(3, jenisNorm);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return bacaDaftar(rs);
            }
        }
    }

    public BigDecimal hitungSaldoSaatIni() throws SQLException {
        return hitungSaldo(ambilSemua());
    }

    // Mengembalikan array [saldoAwal, totalPemasukan, totalPengeluaran, saldoAkhir] dari SEMUA jenis transaksi
    public BigDecimal[] hitungRingkasanPeriode(LocalDate mulai, LocalDate akhir) throws SQLException {
        BigDecimal saldoAwal = hitungSaldo(ambilSebelumTanggal(mulai));
        List<Transaksi> periode = ambilByFilter(mulai, akhir, null);

        BigDecimal totalMasuk = BigDecimal.ZERO;
        BigDecimal totalKeluar = BigDecimal.ZERO;
        for (Transaksi t : periode) {
            if (t.dampakKeSaldo().compareTo(BigDecimal.ZERO) > 0) {
                totalMasuk = totalMasuk.add(t.getNominal());
            } else {
                totalKeluar = totalKeluar.add(t.getNominal());
            }
        }
        BigDecimal saldoAkhir = saldoAwal.add(hitungSaldo(periode));
        return new BigDecimal[]{saldoAwal, totalMasuk, totalKeluar, saldoAkhir};
    }

    private List<Transaksi> bacaDaftar(ResultSet rs) throws SQLException {
        List<Transaksi> daftar = new ArrayList<>();
        while (rs.next()) {
            int id = rs.getInt("id");
            LocalDate tanggal = rs.getDate("tanggal").toLocalDate();
            String jenis = rs.getString("jenis");
            String kategori = rs.getString("kategori");
            BigDecimal nominal = rs.getBigDecimal("nominal");
            String keterangan = rs.getString("keterangan");
            String dicatatOleh = rs.getString("dicatat_oleh");
            daftar.add(Transaksi.buat(id, tanggal, jenis, kategori, nominal, keterangan, dicatatOleh));
        }
        return daftar;
    }
}
