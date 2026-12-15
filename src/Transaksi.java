import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;

// Syarat PBO #1 (Abstract Class): kelas induk umum transaksi dengan method abstrak dampakKeSaldo()
public abstract class Transaksi {
    private Integer id;
    private LocalDate tanggal;
    private String kategori;
    private BigDecimal nominal; // selalu disimpan sebagai angka positif (> 0)
    private String keterangan;
    private String dicatatOleh;

    private static final DecimalFormatSymbols SIMBOL_RUPIAH = new DecimalFormatSymbols();
    static {
        SIMBOL_RUPIAH.setGroupingSeparator('.');
        SIMBOL_RUPIAH.setDecimalSeparator(',');
    }

    protected Transaksi(Integer id, LocalDate tanggal, String kategori, BigDecimal nominal, String keterangan) {
        this(id, tanggal, kategori, nominal, keterangan, "Pemilik Toko");
    }

    protected Transaksi(Integer id, LocalDate tanggal, String kategori, BigDecimal nominal, String keterangan, String dicatatOleh) {
        if (tanggal == null) {
            throw new IllegalArgumentException("Tanggal transaksi wajib diisi.");
        }
        if (kategori == null || kategori.isBlank()) {
            throw new IllegalArgumentException("Kategori transaksi wajib diisi.");
        }
        if (nominal == null || nominal.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Nominal harus lebih besar dari Rp0.");
        }
        if (keterangan == null || keterangan.isBlank()) {
            throw new IllegalArgumentException("Keterangan transaksi wajib diisi.");
        }
        this.id = id;
        this.tanggal = tanggal;
        this.kategori = kategori.trim();
        this.nominal = nominal.setScale(2, RoundingMode.HALF_UP);
        this.keterangan = keterangan.trim();
        this.dicatatOleh = (dicatatOleh == null || dicatatOleh.isBlank()) ? "Pemilik Toko" : dicatatOleh.trim();
    }

    // Method abstrak yang dioverride oleh Pemasukan (+nominal) dan Pengeluaran (-nominal)
    public abstract BigDecimal dampakKeSaldo();

    public abstract String getJenis();

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public LocalDate getTanggal() {
        return tanggal;
    }

    public String getKategori() {
        return kategori;
    }

    public BigDecimal getNominal() {
        return nominal;
    }

    public String getKeterangan() {
        return keterangan;
    }

    public String getDicatatOleh() {
        return dicatatOleh;
    }

    // Factory helper agar pembuatan objek Pemasukan/Pengeluaran konsisten
    public static Transaksi buat(Integer id, LocalDate tanggal, String jenis, String kategori, BigDecimal nominal, String keterangan) {
        return buat(id, tanggal, jenis, kategori, nominal, keterangan, "Pemilik Toko");
    }

    public static Transaksi buat(Integer id, LocalDate tanggal, String jenis, String kategori, BigDecimal nominal, String keterangan, String dicatatOleh) {
        String j = normalisasiJenis(jenis);
        if ("PEMASUKAN".equals(j)) {
            return new Pemasukan(id, tanggal, kategori, nominal, keterangan, dicatatOleh);
        }
        if ("PENGELUARAN".equals(j)) {
            return new Pengeluaran(id, tanggal, kategori, nominal, keterangan, dicatatOleh);
        }
        throw new IllegalArgumentException("Jenis transaksi harus Pemasukan atau Pengeluaran.");
    }

    public static String normalisasiJenis(String teks) {
        if (teks == null || teks.isBlank()) {
            return null;
        }
        String up = teks.trim().toUpperCase();
        if ("PEMASUKAN".equals(up) || "MASUK".equals(up) || "INCOME".equals(up)) {
            return "PEMASUKAN";
        }
        if ("PENGELUARAN".equals(up) || "KELUAR".equals(up) || "EXPENSE".equals(up)) {
            return "PENGELUARAN";
        }
        return null;
    }

    public static String labelJenis(String jenis) {
        return "PEMASUKAN".equals(normalisasiJenis(jenis)) ? "Pemasukan" : "Pengeluaran";
    }

    public static String formatRupiah(BigDecimal nilai) {
        BigDecimal aman = nilai == null ? BigDecimal.ZERO : nilai;
        boolean negatif = aman.compareTo(BigDecimal.ZERO) < 0;
        BigDecimal abs = aman.abs();
        boolean adaDesimal = abs.stripTrailingZeros().scale() > 0;
        DecimalFormat df = new DecimalFormat(adaDesimal ? "#,##0.##" : "#,##0", SIMBOL_RUPIAH);
        return (negatif ? "-Rp" : "Rp") + df.format(abs);
    }

    public static String formatAngkaInput(BigDecimal nilai) {
        if (nilai == null) {
            return "";
        }
        BigDecimal bersih = nilai.stripTrailingZeros();
        return bersih.scale() <= 0
                ? bersih.setScale(0, RoundingMode.HALF_UP).toPlainString()
                : bersih.toPlainString();
    }

    public static BigDecimal parseNominal(String teks) {
        if (teks == null || teks.isBlank()) {
            throw new IllegalArgumentException("Nominal wajib diisi.");
        }
        String bersih = teks.trim().replace("Rp", "").replace("rp", "").replace(" ", "");
        if (bersih.matches("^[0-9]{1,3}(\\.[0-9]{3})+(,[0-9]{1,2})?$")) {
            bersih = bersih.replace(".", "").replace(",", ".");
        } else if (bersih.contains(",") && !bersih.contains(".")) {
            bersih = bersih.replace(",", ".");
        } else {
            bersih = bersih.replace(".", "");
        }
        try {
            BigDecimal hasil = new BigDecimal(bersih);
            if (hasil.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Nominal harus lebih besar dari Rp0.");
            }
            return hasil.setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Format nominal tidak valid. Contoh: 35000 atau 35.000");
        }
    }
}
