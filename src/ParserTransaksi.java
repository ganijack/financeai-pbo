import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// Syarat PBO #4 (Interface): kontrak parser teks bahasa Indonesia menjadi DraftTransaksi
public interface ParserTransaksi {
    DraftTransaksi parse(String teks) throws Exception;

    // Default method opsional agar parser dapat memanfaatkan daftar menu toko untuk menghitung nominal otomatis
    default DraftTransaksi parse(String teks, List<Menu> daftarMenu) throws Exception {
        return parse(teks);
    }

    // Draf hasil pembacaan teks AI sebelum dikonfirmasi dan disimpan pengguna ke MySQL
    final class DraftTransaksi {
        public static final String STATUS_SIAP = "SIAP";
        public static final String STATUS_PERLU_JENIS = "PERLU_JENIS";
        public static final String STATUS_GANDA = "LEBIH_DARI_SATU";
        public static final String STATUS_TIDAK_VALID = "TIDAK_VALID";

        private final String status;
        private final LocalDate tanggal;
        private final String jenis;       // "PEMASUKAN", "PENGELUARAN", atau null jika belum jelas
        private final String kategori;
        private final BigDecimal nominal; // positif atau null jika belum terbaca
        private final String keterangan;
        private final String pesan;

        public DraftTransaksi(
                String status,
                LocalDate tanggal,
                String jenis,
                String kategori,
                BigDecimal nominal,
                String keterangan,
                String pesan
        ) {
            this.status = status;
            this.tanggal = tanggal != null ? tanggal : LocalDate.now();
            this.jenis = jenis;
            this.kategori = kategori;
            this.nominal = nominal;
            this.keterangan = keterangan;
            this.pesan = pesan;
        }

        public String getStatus() {
            return status;
        }

        public LocalDate getTanggal() {
            return tanggal;
        }

        public String getJenis() {
            return jenis;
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

        public String getPesan() {
            return pesan;
        }
    }
}
