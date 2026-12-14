# FINANCEAI: ASISTEN PEMBUKUAN CERDAS

Aplikasi praktikum PBO (Java 17, Maven, Java Swing, MySQL JDBC, dan Gemini AI) dengan struktur datar 1 folder `src/`.

## 1. Prasyarat (Windows)
- JDK 17 atau lebih baru (`java -version`)
- Apache Maven (`mvn -version`)
- MySQL Server (misalnya lewat XAMPP Control Panel)
- `GEMINI_API_KEY` (opsional; tanpa API key, input manual tetap berjalan normal)

## 2. Setup MySQL
1. Nyalakan **MySQL** di XAMPP Control Panel.
2. Impor file `src/financeai_db.sql` lewat phpMyAdmin (tab SQL/Import) atau lewat PowerShell:
   ```powershell
   cd "D:\SEMESTER 5\PBO\PRAKTIKUM\financeai-pbo"
   Get-Content .\src\financeai_db.sql | & "C:\xampp\mysql\bin\mysql.exe" -u root
   ```

## 3. Konfigurasi & Menjalankan Aplikasi (PowerShell)
Konfigurasi dibaca dari environment variable Windows terlebih dahulu, atau fallback ke file `config.properties` (salin dari `config.properties.example`).

```powershell
cd "D:\SEMESTER 5\PBO\PRAKTIKUM\financeai-pbo"
$env:DB_URL = "jdbc:mysql://localhost:3306/financeai_pbo?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Makassar"
$env:DB_USER = "root"
$env:DB_PASSWORD = ""
$env:GEMINI_API_KEY = "ISI_GEMINI_API_KEY_ANDA"
$env:GEMINI_MODEL = "gemini-3.1-flash-lite"

mvn compile exec:java
```
*(Untuk mode manual tanpa AI, kosongkan `$env:GEMINI_API_KEY = ""`.)*

## 4. Akun Demo 2 Level User

Aplikasi memiliki 2 level pengguna yang tersimpan di tabel `pengguna` (password di-hash SHA-256) dan tombol **Logout / Ganti Akun** di bar atas jendela:

| Level User | Username | Password | Hak Akses |
|------------|----------|----------|-----------|
| **Pemilik** (`PEMILIK`) | `pemilik` | `pemilik123` | Akses penuh: Tab **Dashboard**, **Catat Transaksi**, dan **Buku Kas** (termasuk **Edit** & **Hapus**). |
| **Kasir** (`KASIR`) | `kasir` | `kasir123` | Terbatas: Tab **Catat Transaksi** dan **Buku Kas** (hanya lihat & filter, tanpa Dashboard, Edit, maupun Hapus). |

Setiap transaksi yang disimpan otomatis mencatat nama lengkap pencatatnya pada kolom **Dicatat Oleh**. Akun kasir baru dapat didaftarkan langsung melalui tombol **Daftar Kasir** di layar Login atau tombol **Tambah Kasir** (khusus Pemilik) di bar atas aplikasi.

## 5. Lokasi 7 Syarat PBO (Panduan Demo)

| No | Syarat PBO | File di `src/` | Keterangan |
|----|------------|----------------|------------|
| 1 | **Abstract Class** | `Transaksi.java` | Menyimpan data umum transaksi (nominal selalu positif) dan method abstrak `dampakKeSaldo()`. |
| 2 | **Inheritance** | `Pemasukan.java`, `Pengeluaran.java` | Keduanya `extends Transaksi`. |
| 3 | **Polymorphism** | `Pemasukan.java`, `Pengeluaran.java`, `TransaksiDAO.java` | `Pemasukan.dampakKeSaldo()` mengembalikan `+nominal`, `Pengeluaran.dampakKeSaldo()` mengembalikan `-nominal`, dipanggil melalui referensi `Transaksi` pada `TransaksiDAO.hitungSaldo(...)`. |
| 4 | **Interface** | `ParserTransaksi.java`, `GeminiParser.java` | `ParserTransaksi` mengubah teks menjadi `DraftTransaksi`; `GeminiParser` mengimplementasikannya dengan Gemini REST API asli. `PanelCatatTransaksi` memakai referensi interface `ParserTransaksi`. |
| 5 | **GUI (Swing)** | `Main.java`, `PanelDashboard.java`, `PanelCatatTransaksi.java`, `PanelBukuKas.java` | Satu `JFrame` dengan 3 tab: Dashboard, Catat Transaksi, dan Buku Kas (termasuk filter, edit, dan konfirmasi hapus). |
| 6 | **Thread (`SwingWorker`)** | `PanelCatatTransaksi.java` (`jalankanBacaAi()`) | Memanggil Gemini di background thread, menampilkan `"Sedang membaca transaksi…"`, mencegah klik ganda, update form di `done()`, dan re-enable tombol di `finally`. |
| 7 | **JDBC** | `DatabaseHelper.java`, `TransaksiDAO.java` | MySQL Connector/J, `PreparedStatement` untuk CRUD & filter, serta `BigDecimal` / `DECIMAL(15, 2)`. |
