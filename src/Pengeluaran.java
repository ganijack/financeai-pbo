import java.math.BigDecimal;
import java.time.LocalDate;

// Syarat PBO #2 (Inheritance) & #3 (Polymorphism): Pengeluaran mewarisi Transaksi dan mengurangi saldo (-)
public class Pengeluaran extends Transaksi {

    public Pengeluaran(Integer id, LocalDate tanggal, String kategori, BigDecimal nominal, String keterangan, String dicatatOleh) {
        super(id, tanggal, kategori, nominal, keterangan, dicatatOleh);
    }

    public Pengeluaran(Integer id, LocalDate tanggal, String kategori, BigDecimal nominal, String keterangan) {
        super(id, tanggal, kategori, nominal, keterangan);
    }

    public Pengeluaran(LocalDate tanggal, String kategori, BigDecimal nominal, String keterangan) {
        this(null, tanggal, kategori, nominal, keterangan);
    }

    @Override
    public BigDecimal dampakKeSaldo() {
        return getNominal().negate();
    }

    @Override
    public String getJenis() {
        return "PENGELUARAN";
    }
}
