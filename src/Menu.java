import java.math.BigDecimal;
import java.math.RoundingMode;

// Model menu/produk UMKM untuk mempercepat pencatatan pemasukan penjualan di Catat Transaksi & Gemini AI
public class Menu {
    private Integer id;
    private final String namaMenu;
    private final String kategori;
    private final BigDecimal harga;

    public Menu(Integer id, String namaMenu, String kategori, BigDecimal harga) {
        if (namaMenu == null || namaMenu.isBlank()) {
            throw new IllegalArgumentException("Nama menu wajib diisi.");
        }
        if (kategori == null || kategori.isBlank()) {
            throw new IllegalArgumentException("Kategori menu wajib diisi.");
        }
        if (harga == null || harga.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Harga menu harus lebih besar dari Rp0.");
        }
        this.id = id;
        this.namaMenu = namaMenu.trim();
        this.kategori = kategori.trim();
        this.harga = harga.setScale(2, RoundingMode.HALF_UP);
    }

    public Menu(String namaMenu, String kategori, BigDecimal harga) {
        this(null, namaMenu, kategori, harga);
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getNamaMenu() {
        return namaMenu;
    }

    public String getKategori() {
        return kategori;
    }

    public BigDecimal getHarga() {
        return harga;
    }

    public BigDecimal hitungTotal(int qty) {
        if (qty <= 0) {
            throw new IllegalArgumentException("Jumlah (Qty) minimal 1.");
        }
        return harga.multiply(BigDecimal.valueOf(qty)).setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public String toString() {
        return namaMenu + " (" + Transaksi.formatRupiah(harga) + ")";
    }
}
