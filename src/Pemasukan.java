import java.math.BigDecimal;
import java.time.LocalDate;

// Syarat PBO #2 (Inheritance) & #3 (Polymorphism): Pemasukan mewarisi Transaksi dan menambah saldo (+)
public class Pemasukan extends Transaksi {

    public Pemasukan(Integer id, LocalDate tanggal, String kategori, BigDecimal nominal, String keterangan, String dicatatOleh) {
        super(id, tanggal, kategori, nominal, keterangan, dicatatOleh);
    }

    public Pemasukan(Integer id, LocalDate tanggal, String kategori, BigDecimal nominal, String keterangan) {
        super(id, tanggal, kategori, nominal, keterangan);
    }

    public Pemasukan(LocalDate tanggal, String kategori, BigDecimal nominal, String keterangan) {
        this(null, tanggal, kategori, nominal, keterangan);
    }

    @Override
    public BigDecimal dampakKeSaldo() {
        return getNominal();
    }

    @Override
    public String getJenis() {
        return "PEMASUKAN";
    }
}
