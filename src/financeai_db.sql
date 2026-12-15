CREATE DATABASE IF NOT EXISTS financeai_pbo
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE financeai_pbo;

CREATE TABLE IF NOT EXISTS pengguna (
    id INT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash CHAR(64) NOT NULL,
    nama_lengkap VARCHAR(100) NOT NULL,
    role VARCHAR(20) NOT NULL,
    dibuat_pada TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_pengguna_role CHECK (role IN ('PEMILIK', 'KASIR'))
);

CREATE TABLE IF NOT EXISTS transaksi (
    id INT AUTO_INCREMENT PRIMARY KEY,
    tanggal DATE NOT NULL,
    jenis VARCHAR(20) NOT NULL,
    kategori VARCHAR(100) NOT NULL,
    nominal DECIMAL(15, 2) NOT NULL,
    keterangan VARCHAR(255) NOT NULL,
    dicatat_oleh VARCHAR(100) NOT NULL DEFAULT 'Pemilik Toko',
    dibuat_pada TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    diperbarui_pada TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_transaksi_tanggal (tanggal),
    INDEX idx_transaksi_jenis (jenis),
    CONSTRAINT chk_transaksi_jenis CHECK (jenis IN ('PEMASUKAN', 'PENGELUARAN')),
    CONSTRAINT chk_transaksi_nominal CHECK (nominal > 0)
);

-- Akun bawaan untuk demo 2 level user (PEMILIK & KASIR)
INSERT IGNORE INTO pengguna (username, password_hash, nama_lengkap, role) VALUES
    ('pemilik', SHA2('pemilik123', 256), 'Pemilik Toko', 'PEMILIK'),
    ('kasir',   SHA2('kasir123', 256),   'Kasir Harian', 'KASIR');
