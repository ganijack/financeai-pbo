// Model pengguna untuk 2 level akses: PEMILIK (akses penuh) dan KASIR (catat & baca saja)
public class Pengguna {
    public static final String ROLE_PEMILIK = "PEMILIK";
    public static final String ROLE_KASIR = "KASIR";

    private final int id;
    private final String username;
    private final String namaLengkap;
    private final String role;

    public Pengguna(int id, String username, String namaLengkap, String role) {
        this.id = id;
        this.username = username;
        this.namaLengkap = namaLengkap;
        this.role = role != null ? role.trim().toUpperCase() : ROLE_KASIR;
    }

    public int getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getNamaLengkap() {
        return namaLengkap;
    }

    public String getRole() {
        return role;
    }

    public boolean isPemilik() {
        return ROLE_PEMILIK.equals(role);
    }

    public boolean bolehLihatDashboard() {
        return isPemilik();
    }

    public boolean bolehEditHapusTransaksi() {
        return isPemilik();
    }

    public String getLabelRole() {
        return isPemilik() ? "Pemilik" : "Kasir";
    }
}
