import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

// Syarat PBO #4 (Implementasi Interface): memanggil Gemini REST API asli untuk membaca draf transaksi JSON
public class GeminiParser implements ParserTransaksi {
    private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/";
    private static final String SYSTEM_PROMPT = """
            Kamu adalah asisten ekstraksi transaksi UMKM Indonesia untuk FinanceAI.
            Ubah TEPAT SATU kalimat transaksi bahasa Indonesia sehari-hari menjadi JSON sesuai skema.

            ATURAN:
            1. Maksimal SATU transaksi per input. Jika ada dua atau lebih transaksi (contoh: "jual kopi 50rb dan beli gula 35rb"), kembalikan status "LEBIH_DARI_SATU" dan pesan yang meminta pengguna memisahkannya.
            2. Jika arah uang belum jelas (contoh: "transfer 100rb" tanpa kata terima/bayar/beli/jual), kembalikan status "PERLU_JENIS", jenis = null, isi nominal yang diketahui, kategori = "Other", keterangan singkat, dan pesan yang meminta pengguna memilih Pemasukan atau Pengeluaran.
            3. Jika jelas satu transaksi:
               - status = "SIAP"
               - jenis = "PEMASUKAN" (jual, laku, terima, omzet, masuk) atau "PENGELUARAN" (beli, bayar, kulakan, belanja, keluar)
               - nominal = angka Rupiah positif penuh (contoh: "35 ribu" / "35rb" -> 35000)
               - kategori: WAJIB pilih satu dari: "Food" (makanan, roti, nasi, snack, bahan makanan), "Drink" (minuman, kopi, teh, susu, jus, es), "Transportation" (transportasi, bensin, parkir, ojek, ongkir), "Shopping" (belanja barang/perlengkapan), "Entertainment" (hiburan, game, nonton), "Education" (pendidikan, buku, kursus), "Bills" (tagihan, listrik, air, internet, sewa, gaji, operasional), "Health" (kesehatan, obat, dokter), "Subscription" (langganan, paket, aplikasi), atau "Other" (lainnya)
               - keterangan = ringkas dengan kapital di awal (contoh: "tadi beli gula 35 ribu" -> "Beli gula")
            4. Jika bukan transaksi keuangan, kembalikan status "TIDAK_VALID" dengan pesan singkat.
            """;

    private final String apiKey;
    private final String model;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();
    private final Gson gson = new Gson();

    public GeminiParser(String apiKey, String model) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = (model == null || model.isBlank()) ? DatabaseHelper.DEFAULT_GEMINI_MODEL : model.trim();
    }

    @Override
    public DraftTransaksi parse(String teks) throws Exception {
        return parse(teks, Collections.emptyList());
    }

    @Override
    public DraftTransaksi parse(String teks, List<Menu> daftarMenu) throws Exception {
        if (teks == null || teks.isBlank()) {
            throw new IllegalArgumentException("Masukkan kalimat transaksi terlebih dahulu.");
        }
        if (apiKey.isBlank()) {
            throw new IllegalStateException("GEMINI_API_KEY belum diisi. Anda tetap dapat mencatat transaksi secara manual.");
        }

        URI uri = URI.create(BASE_URL + URLEncoder.encode(model, StandardCharsets.UTF_8) + ":generateContent");
        HttpRequest req = HttpRequest.newBuilder()
                .uri(uri)
                .timeout(Duration.ofSeconds(25))
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(buatPayload(teks.trim(), daftarMenu)), StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> resp;
        try {
            resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException e) {
            throw new IOException("Permintaan ke Gemini timeout. Coba lagi atau isi form secara manual.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Pembacaan transaksi dibatalkan.", e);
        } catch (IOException e) {
            throw new IOException("Gagal terhubung ke Gemini API. Periksa koneksi internet atau isi form secara manual.", e);
        }

        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            String detail = bacaPesanErrorApi(resp.body());
            if (resp.statusCode() == 401 || resp.statusCode() == 403) {
                throw new IOException("API key Gemini tidak valid atau ditolak (" + resp.statusCode() + ").");
            }
            if (resp.statusCode() == 429) {
                throw new IOException("Batas kuota Gemini API tercapai (429). Coba lagi sebentar atau isi form manual.");
            }
            throw new IOException("Gemini API gagal (HTTP " + resp.statusCode() + ")" + (detail.isBlank() ? "." : ": " + detail));
        }

        return bacaResponsJson(resp.body());
    }

    private JsonObject buatPayload(String teks, List<Menu> daftarMenu) {
        JsonObject root = new JsonObject();

        String instruksi = SYSTEM_PROMPT;
        if (daftarMenu != null && !daftarMenu.isEmpty()) {
            StringBuilder sb = new StringBuilder(SYSTEM_PROMPT);
            sb.append("\nDAFTAR MENU TOKO (gunakan harga ini otomatis jika user menyebut penjualan menu tanpa nominal, misal 'jual kopi susu 3' -> 3 x harga menu):\n");
            for (Menu m : daftarMenu) {
                sb.append("- ").append(m.getNamaMenu())
                        .append(" | Harga: ").append(Transaksi.formatAngkaInput(m.getHarga()));
                String katMenu = PanelCatatTransaksi.normalisasiKategori(m.getKategori());
                if (!"Other".equals(katMenu)) {
                    sb.append(" | Kategori: ").append(katMenu);
                }
                sb.append("\n");
            }
            instruksi = sb.toString();
        }

        JsonObject sysPart = new JsonObject();
        sysPart.addProperty("text", instruksi);
        JsonArray sysParts = new JsonArray();
        sysParts.add(sysPart);
        JsonObject sysInst = new JsonObject();
        sysInst.add("parts", sysParts);
        root.add("systemInstruction", sysInst);

        JsonObject userPart = new JsonObject();
        userPart.addProperty("text", teks);
        JsonArray userParts = new JsonArray();
        userParts.add(userPart);
        JsonObject content = new JsonObject();
        content.addProperty("role", "user");
        content.add("parts", userParts);
        JsonArray contents = new JsonArray();
        contents.add(content);
        root.add("contents", contents);

        JsonObject genConfig = new JsonObject();
        genConfig.addProperty("temperature", 0.1);
        genConfig.addProperty("responseMimeType", "application/json");
        genConfig.add("responseSchema", buatSkema());
        root.add("generationConfig", genConfig);

        return root;
    }

    private JsonObject buatSkema() {
        JsonObject schema = new JsonObject();
        schema.addProperty("type", "OBJECT");

        JsonObject props = new JsonObject();
        props.add("status", buatEnumProp(false, "SIAP", "PERLU_JENIS", "LEBIH_DARI_SATU", "TIDAK_VALID"));
        props.add("jenis", buatEnumProp(true, "PEMASUKAN", "PENGELUARAN"));
        props.add("kategori", buatEnumProp(true,
                "Food", "Drink", "Transportation", "Shopping",
                "Entertainment", "Education", "Bills", "Health",
                "Subscription", "Other"));
        props.add("nominal", buatProp("NUMBER", true));
        props.add("keterangan", buatProp("STRING", true));
        props.add("pesan", buatProp("STRING", true));
        schema.add("properties", props);

        JsonArray required = new JsonArray();
        required.add("status");
        schema.add("required", required);
        return schema;
    }

    private JsonObject buatProp(String type, boolean nullable) {
        JsonObject obj = new JsonObject();
        obj.addProperty("type", type);
        if (nullable) {
            obj.addProperty("nullable", true);
        }
        return obj;
    }

    private JsonObject buatEnumProp(boolean nullable, String... values) {
        JsonObject obj = buatProp("STRING", nullable);
        JsonArray arr = new JsonArray();
        for (String v : values) {
            arr.add(v);
        }
        obj.add("enum", arr);
        return obj;
    }

    private DraftTransaksi bacaResponsJson(String body) throws IOException {
        try {
            JsonObject envelope = JsonParser.parseString(body).getAsJsonObject();
            JsonArray candidates = envelope.getAsJsonArray("candidates");
            if (candidates == null || candidates.isEmpty()) {
                throw new IOException("Respons Gemini kosong. Silakan isi form secara manual.");
            }
            JsonArray parts = candidates.get(0).getAsJsonObject()
                    .getAsJsonObject("content")
                    .getAsJsonArray("parts");

            String jsonText = null;
            for (JsonElement el : parts) {
                JsonObject p = el.getAsJsonObject();
                if (p.has("text") && !p.get("text").isJsonNull()) {
                    jsonText = p.get("text").getAsString().trim();
                    break;
                }
            }
            if (jsonText == null || jsonText.isBlank()) {
                throw new IOException("Gemini tidak mengembalikan JSON.");
            }
            if (jsonText.startsWith("```")) {
                jsonText = jsonText.replace("```json", "").replace("```", "").trim();
            }

            JsonObject data = JsonParser.parseString(jsonText).getAsJsonObject();
            String statusRaw = ambilTeks(data, "status");
            String jenis = Transaksi.normalisasiJenis(ambilTeks(data, "jenis"));
            String kategoriRaw = ambilTeks(data, "kategori");
            String kategori = kategoriRaw != null ? PanelCatatTransaksi.normalisasiKategori(kategoriRaw) : null;
            BigDecimal nominal = ambilNominalPositif(data, "nominal");
            String keterangan = ambilTeks(data, "keterangan");
            String pesan = ambilTeks(data, "pesan");

            if ("LEBIH_DARI_SATU".equalsIgnoreCase(statusRaw)) {
                return new DraftTransaksi(
                        DraftTransaksi.STATUS_GANDA, LocalDate.now(), null, null, null, null,
                        pesan != null ? pesan : "Ada lebih dari satu transaksi. Mohon pisahkan menjadi satu transaksi per input."
                );
            }
            if ("TIDAK_VALID".equalsIgnoreCase(statusRaw)) {
                return new DraftTransaksi(
                        DraftTransaksi.STATUS_TIDAK_VALID, LocalDate.now(), null, null, null, null,
                        pesan != null ? pesan : "Teks tidak dikenali sebagai transaksi. Silakan isi form secara manual."
                );
            }
            if ("PERLU_JENIS".equalsIgnoreCase(statusRaw) || jenis == null) {
                return new DraftTransaksi(
                        DraftTransaksi.STATUS_PERLU_JENIS, LocalDate.now(), null, kategori, nominal, keterangan,
                        pesan != null ? pesan : "Nominal terbaca, tetapi jenis belum jelas. Pilih Pemasukan atau Pengeluaran."
                );
            }

            String pesanSiap = nominal == null
                    ? "Draf terisi sebagian, lengkapi nominal sebelum menekan Simpan."
                    : "Draf transaksi berhasil dibaca. Periksa kembali lalu tekan Simpan.";
            return new DraftTransaksi(
                    DraftTransaksi.STATUS_SIAP, LocalDate.now(), jenis, kategori, nominal, keterangan, pesanSiap
            );
        } catch (JsonSyntaxException | IllegalStateException | NullPointerException e) {
            throw new IOException("Respons Gemini tidak dapat dibaca. Silakan isi form secara manual.", e);
        }
    }

    private String ambilTeks(JsonObject obj, String key) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return null;
        }
        String s = obj.get(key).getAsString().trim();
        return s.isBlank() ? null : s;
    }

    private BigDecimal ambilNominalPositif(JsonObject obj, String key) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return null;
        }
        try {
            BigDecimal val = obj.get(key).getAsBigDecimal();
            return val.compareTo(BigDecimal.ZERO) > 0 ? val.setScale(2, RoundingMode.HALF_UP) : null;
        } catch (Exception e) {
            return null;
        }
    }

    private String bacaPesanErrorApi(String body) {
        try {
            JsonObject obj = JsonParser.parseString(body).getAsJsonObject();
            return obj.getAsJsonObject("error").get("message").getAsString();
        } catch (Exception e) {
            return "";
        }
    }
}
