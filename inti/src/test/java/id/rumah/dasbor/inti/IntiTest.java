package id.rumah.dasbor.inti;

import static org.junit.Assert.*;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
import org.junit.*;

public class IntiTest {
    static final class TokoUji implements PelayanTv.Toko {
        final Map<String, byte[]> kunci = new ConcurrentHashMap<>(); JSONObject data = new JSONObject(); final BlockingQueue<String> kode = new LinkedBlockingQueue<>(); volatile String tampil;
        public String idTv() { return "tv1"; }
        public String namaTv() { return "TV uji"; }
        public byte[] kunci(String id) { return kunci.get(id); }
        public void simpanTablet(String id, byte[] k, String nama) { kunci.put(id, k); }
        public synchronized JSONObject gabung(JSONObject m) { return data = Data.gabung(data, m, 1000); }
        final Map<String, byte[]> foto = new ConcurrentHashMap<>();
        public synchronized List<String> fotoKurang() { List<String> l = new ArrayList<>(); for (JSONObject f : Data.daftar(data, "foto")) if (!foto.containsKey(f.getString("id"))) l.add(f.getString("id")); return l; }
        public boolean simpanFoto(String id, byte[] isi, String sidik) { for (JSONObject f : Data.daftar(data, "foto")) if (f.getString("id").equals(id) && f.getString("sidik").equals(sidik)) { foto.put(id, isi); return true; } return false; }
        public byte[] foto(String id) { return foto.get(id); }
        public void kode(String k) { tampil = k; if (k != null) kode.add(k); }
    }

    TokoUji toko; PelayanTv tv;
    @Before public void mulai() throws IOException { toko = new TokoUji(); tv = new PelayanTv(toko, 0); }
    @After public void tutup() { tv.close(); }
    static String salah(String k) { return k.equals("0000") ? "1111" : "0000"; }
    static String gagal(Callable<?> c) throws Exception { try { c.call(); } catch (Gagal g) { return g.alasan; } return null; }
    static JSONObject tugas(String j) { return new JSONObject().put("judul", j).put("selesai", false); }

    @Test public void hubungkanLaluBertukarData() throws Exception {
        assertEquals("TV uji", KlienTv.cek("127.0.0.1", tv.port(), 1000).nama);
        KlienTv.Tablet t;
        try (KlienTv.Sesi s = new KlienTv.Sesi("127.0.0.1", tv.port(), "Tablet")) {
            String k = toko.kode.poll(2, TimeUnit.SECONDS);
            assertEquals(Gagal.KODE_SALAH, gagal(() -> s.kirimKode(salah(k))));
            t = s.kirimKode(k);
        }
        toko.data = Data.tambah(toko.data, "tugas", tugas("dari TV"), 5);
        JSONObject d = KlienTv.sinkron("127.0.0.1", tv.port(), t, Data.tambah(new JSONObject(), "tugas", tugas("dari tablet"), 9));
        assertEquals(2, Data.daftar(d, "tugas").size()); assertEquals("dari tablet", Data.daftar(toko.data, "tugas").get(0).getString("judul"));
        for (int i = 0; i < 50 && toko.tampil != null; i++) Thread.sleep(10);
        assertNull(toko.tampil);
    }

    @Test public void tvDitemukanDiJaringan() throws Exception {
        List<KlienTv.Tv> l = KlienTv.cari("127.0.0.9", tv.port()); // semua 127.0.0.x diketuk, hanya .1 yang menjawab
        assertTrue(l.stream().anyMatch(t -> t.alamat.equals("127.0.0.1") && t.id.equals("tv1")));
    }

    @Test public void batalMenutupKode() throws Exception {
        KlienTv.Sesi s = new KlienTv.Sesi("127.0.0.1", tv.port(), "x"); assertNotNull(toko.kode.poll(2, TimeUnit.SECONDS)); s.close();
        for (int i = 0; i < 100 && toko.tampil != null; i++) Thread.sleep(10);
        assertNull(toko.tampil);
    }

    @Test public void tamuTanpaKunciDitolak() throws Exception {
        assertEquals(Gagal.BELUM_TERHUBUNG, gagal(() -> KlienTv.sinkron("127.0.0.1", tv.port(), new KlienTv.Tablet("0123456789abcdef", new byte[32]), new JSONObject())));
        toko.kunci.put("0123456789abcdef", new byte[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32});
        assertEquals(Gagal.BELUM_TERHUBUNG, gagal(() -> KlienTv.sinkron("127.0.0.1", tv.port(), new KlienTv.Tablet("0123456789abcdef", new byte[32]), Data.tambah(new JSONObject(), "tugas", tugas("jahat"), 1))));
        assertEquals(0, toko.data.length());
    }

    @Test public void menebakKodeDihentikan() throws Exception {
        for (int putaran = 0; putaran < 2; putaran++) try (KlienTv.Sesi s = new KlienTv.Sesi("127.0.0.1", tv.port(), "x")) {
            String k = toko.kode.poll(2, TimeUnit.SECONDS);
            for (int i = 0; i < 4; i++) assertEquals(Gagal.KODE_SALAH, gagal(() -> s.kirimKode(salah(k))));
            assertEquals(Gagal.KODE_HABIS, gagal(() -> s.kirimKode(salah(k))));
        }
        assertEquals(Gagal.TUNGGU, gagal(() -> new KlienTv.Sesi("127.0.0.1", tv.port(), "x")));
    }

    @Test public void gabunganSamaDiKeduaSisi() {
        JSONObject a = Data.tambah(new JSONObject(), "tugas", tugas("beli buah"), 100); String id = Data.daftar(a, "tugas").get(0).getString("id");
        JSONObject b = Data.ubah(a, "tugas", id, "selesai", true, 200), c = Data.ubah(a, "tugas", id, "judul", "beli apel", 150);
        assertTrue(Data.daftar(Data.gabung(b, c, 300), "tugas").get(0).getBoolean("selesai"));
        JSONObject h = Data.ubah(b, "tugas", id, "hapus", true, 50);
        assertEquals("jam mundur tetap menang", 0, Data.daftar(Data.gabung(b, h, 300), "tugas").size()); assertEquals(0, Data.daftar(Data.gabung(h, b, 300), "tugas").size());
        JSONObject x = Data.ubah(a, "tugas", id, "judul", "x", 500), y = Data.ubah(a, "tugas", id, "judul", "y", 500);
        assertEquals(Data.daftar(Data.gabung(x, y, 600), "tugas").get(0).getString("judul"), Data.daftar(Data.gabung(y, x, 600), "tugas").get(0).getString("judul"));
        assertEquals("tanda hapus lama dibersihkan", 0, Data.gabung(h, new JSONObject(), 40L * 86400000L).getJSONArray("tugas").length());
        JSONObject s = Data.setAtur(Data.setAtur(new JSONObject(), "tampil", "bingkai", 10), "tampil", "beranda", 5);
        assertEquals("beranda", Data.atur(s, "tampil", "?")); assertEquals("?", Data.atur(s, "lain", "?"));
    }

    static JSONObject foto(String nama, int l, int t, byte[] isi) { return new JSONObject().put("judul", nama).put("lebar", l).put("tinggi", t).put("sidik", KlienTv.sidik(isi)); }
    static List<String> judul(List<JSONObject> l) { List<String> h = new ArrayList<>(); for (JSONObject x : l) h.add(x.getString("judul")); return h; }

    @Test public void fotoTerkirimUtuh() throws Exception {
        KlienTv.Tablet t = new KlienTv.Tablet("0123456789abcdef", new byte[32]); toko.kunci.put(t.id, t.kunci);
        byte[] a = new byte[900_000], b = {1, 2, 3}; new Random(1).nextBytes(a);
        JSONObject d = Data.tambah(new JSONObject(), "foto", foto("a", 4, 3, a), 10); String id = Data.daftar(d, "foto").get(0).getString("id");
        assertEquals("[\"" + id + "\"]", KlienTv.sinkron("127.0.0.1", tv.port(), t, d).getJSONArray("kurang").toString());
        assertEquals("isi rusak", Gagal.FOTO_DITOLAK, gagal(() -> { KlienTv.kirimFoto("127.0.0.1", tv.port(), t, id, b); return 0; }));
        assertEquals("tidak terdaftar", Gagal.FOTO_DITOLAK, gagal(() -> { KlienTv.kirimFoto("127.0.0.1", tv.port(), t, "../../../../data/tablet.json12345678", a); return 0; }));
        KlienTv.kirimFoto("127.0.0.1", tv.port(), t, id, a);
        assertEquals(0, KlienTv.sinkron("127.0.0.1", tv.port(), t, d).getJSONArray("kurang").length());
        assertArrayEquals(a, KlienTv.ambilFoto("127.0.0.1", tv.port(), t, id));
        assertEquals(Gagal.BELUM_TERHUBUNG, gagal(() -> KlienTv.ambilFoto("127.0.0.1", tv.port(), new KlienTv.Tablet("ffffffffffffffff", new byte[32]), id)));
    }

    @Test public void putaranFotoDanKolase() {
        JSONObject d = new JSONObject(); String[] n = {"a", "b", "c", "d"}; Map<String, String> id = new HashMap<>();
        for (int i = 0; i < 4; i++) { d = Data.tambah(d, "foto", foto(n[i], n[i].equals("b") ? 3 : 4, n[i].equals("b") ? 4 : 3, n[i].getBytes()), 10 - i); id.put(n[i], Data.daftar(d, "foto").get(i).getString("id")); }
        Set<String> semua = new HashSet<>(id.values());
        assertEquals(Arrays.asList("a", "b", "c", "d"), judul(Album.putar(d, semua, 0)));
        d = Data.setAtur(d, "foto", id.get("c"), 100000);
        assertEquals("yang dipilih tampil dulu", Arrays.asList("c", "d", "a", "b"), judul(Album.putar(d, semua, 100000)));
        assertEquals("jam TV sedikit tertinggal", "c", judul(Album.putar(d, semua, 95000)).get(0));
        assertEquals("d", judul(Album.putar(d, semua, 160000)).get(0)); assertEquals("a", judul(Album.putar(d, semua, 220000)).get(0));
        assertEquals("foto tegak di kanan", Arrays.asList("c", "b", "d"), judul(Album.kolase(Album.putar(d, semua, 100000))));
        semua.remove(id.get("b")); assertEquals(Arrays.asList("c", "d", "a"), judul(Album.kolase(Album.putar(d, semua, 100000))));
        assertEquals(Arrays.asList("c", "c", "c"), judul(Album.kolase(Album.putar(d, Collections.singleton(id.get("c")), 0))));
        assertTrue(Album.kolase(Album.putar(d, Collections.emptySet(), 0)).isEmpty());
    }

    @Test public void acaraPerHari() {
        LocalDate d = LocalDate.parse("2026-12-31"); long h = d.atStartOfDay(WIB).toInstant().toEpochMilli(), J = 3600000L;
        List<Kalender.Acara> l = Arrays.asList(new Kalender.Acara(h + 16 * J, h + 17 * J, false, "les", 0), new Kalender.Acara(h, h + 48 * J, true, "liburan", 0), new Kalender.Acara(h - 2 * J, h + 6 * J, false, "ronda", 0), new Kalender.Acara(h + 9 * J, h + 9 * J, false, "telepon", 0), new Kalender.Acara(h - 24 * J, h, true, "kemarin", 0));
        List<String> n = new ArrayList<>(); for (Kalender.Acara a : Kalender.pada(l, d, WIB)) n.add(a.jam(d, WIB) + " " + a.judul);
        assertEquals(Arrays.asList("Seharian liburan", "Lanjutan ronda", "09.00 telepon", "16.00 les"), n);
        assertEquals("hari kedua", "liburan", Kalender.pada(l, d.plusDays(1), WIB).get(0).judul); assertEquals(0, Kalender.pada(l, d.plusDays(2), WIB).size());
    }

    @Test public void alamatKalender() {
        String g = "https://calendar.google.com/calendar/ical/a%40b.c/private-0/basic.ics";
        assertEquals(g, Kalender.rapikan("  <" + g + ">\n")); assertEquals(g, Kalender.rapikan(g.replace("https", "webcal"))); assertEquals("https://contoh.id/k.ics", Kalender.rapikan("https://contoh.id/k.ics"));
        for (String x : new String[]{"", "halo", "http://contoh.id/k.ics", "https://calendar.google.com/calendar/embed?src=a", "https://a b.id/x.ics", "https:///x"}) assertNull(x, Kalender.rapikan(x));
    }

    @Test public void namaKalender() throws IOException {
        assertEquals("Keluarga, rumah", Ics.baca(new StringReader("BEGIN:VCALENDAR\r\nX-WR-CALNAME:Keluarga\\, rumah\r\nEND:VCALENDAR\r\n"), WIB, 0, 1).nama);
    }

    static long wib(String t) { return LocalDateTime.parse(t).atZone(WIB).toInstant().toEpochMilli(); }
    static final long MENIT = 60000;

    @Test public void jadwalPengingat() {
        long kamis = wib("2026-12-31T10:00"); // Jumat 1 Januari, Senin 4 Januari
        JSONObject sore = Pengingat.isi("a", 17 * 60, Pengingat.SEKALI, kamis), pagi = Pengingat.isi("b", 6 * 60 + 30, Pengingat.SEKALI, kamis);
        assertEquals(wib("2026-12-31T17:00"), Pengingat.berikut(sore, kamis)); assertEquals("yang jamnya lewat jatuh besok", wib("2027-01-01T06:30"), Pengingat.berikut(pagi, kamis));
        assertEquals(-1, Pengingat.berikut(sore, wib("2026-12-31T17:00"))); assertEquals("jam yang persis sama dianggap lewat", "2027-01-01", Pengingat.tanggal(600, kamis).toString());
        assertEquals(wib("2027-01-01T06:30"), Pengingat.berikut(Pengingat.isi("c", 390, Pengingat.HARIAN, kamis), kamis));
        assertEquals("Jumat pagi lewat, berikutnya Senin", wib("2027-01-04T06:30"), Pengingat.berikut(Pengingat.isi("d", 390, Pengingat.KERJA, kamis), wib("2027-01-01T07:00")));
    }

    @Test public void pengingatMunculSekali() {
        long buat = wib("2026-12-31T10:00"), t = wib("2026-12-31T15:45"); JSONObject c = new JSONObject();
        JSONObject d = Data.tambah(new JSONObject(), "pengingat", Pengingat.isi("jemput", 15 * 60 + 45, Pengingat.HARIAN, buat), buat); String id = Data.daftar(d, "pengingat").get(0).optString("id");
        assertNull(Pengingat.jatuhTempo(d, c, t - 1)); assertEquals(1, Pengingat.kotak(d, c, t - 1).size());
        Pengingat.Butir b = Pengingat.jatuhTempo(d, c, t + 20); assertEquals("jemput", b.judul); Pengingat.tampil(d, c, b, t + 20);
        assertNull("tidak muncul dua kali", Pengingat.jatuhTempo(d, c, t + 11000));
        assertTrue("menutup sendiri: tetap di kotak", Pengingat.kotak(d, c, t + 11000).get(0).lewat); assertTrue(Pengingat.kotak(d, c, t + 14 * MENIT).get(0).lewat); assertFalse("setelah 15 menit hilang", Pengingat.kotak(d, c, t + 16 * MENIT).get(0).lewat);
        Pengingat.selesai(c, b); assertFalse("OK: langsung hilang", Pengingat.kotak(d, c, t + 11000).get(0).lewat);
        assertNotNull("besok muncul lagi", Pengingat.jatuhTempo(d, c, t + 24 * 60 * MENIT)); assertNull(Pengingat.jatuhTempo(Data.ubah(d, "pengingat", id, "aktif", false, buat + 1), new JSONObject(), t));
    }

    @Test public void pengingatDitunda() {
        long buat = wib("2026-12-31T10:00"), t = wib("2026-12-31T15:45"); JSONObject c = new JSONObject();
        JSONObject d = Data.tambah(new JSONObject(), "pengingat", Pengingat.isi("jemput", 15 * 60 + 45, Pengingat.SEKALI, buat), buat); String id = Data.daftar(d, "pengingat").get(0).optString("id");
        Pengingat.Butir b = Pengingat.jatuhTempo(d, c, t); Pengingat.tampil(d, c, b, t); Pengingat.tunda(c, b, t + 4000);
        assertNull(Pengingat.jatuhTempo(d, c, t + 9 * MENIT)); Pengingat.Butir k = Pengingat.kotak(d, c, t + 9 * MENIT).get(0); assertEquals(t + 10 * MENIT, k.waktu); assertFalse(k.lewat);
        assertNull("diubah di tablet: tunda batal", Pengingat.jatuhTempo(Data.ubah(d, "pengingat", id, "judul", "lain", t + MENIT), c, t + 10 * MENIT));
        b = Pengingat.jatuhTempo(d, c, t + 10 * MENIT); assertEquals("jam aslinya diingat", t, b.asli); Pengingat.tampil(d, c, b, t + 10 * MENIT); assertNull(Pengingat.jatuhTempo(d, c, t + 11 * MENIT));
    }

    @Test public void pengingatTerlambatDanAntre() {
        long buat = wib("2026-12-31T10:00"), t = wib("2026-12-31T15:45"); JSONObject c = new JSONObject();
        JSONObject d = Data.tambah(new JSONObject(), "pengingat", Pengingat.isi("satu", 945, Pengingat.HARIAN, buat), buat);
        assertNotNull("Dasbor dibuka 10 menit kemudian", Pengingat.jatuhTempo(d, c, t + 10 * MENIT)); assertNull("terlalu lama", Pengingat.jatuhTempo(d, c, t + 20 * MENIT));
        assertNull("dibuat sesudah jamnya lewat", Pengingat.jatuhTempo(Data.tambah(new JSONObject(), "pengingat", Pengingat.isi("x", 945, Pengingat.HARIAN, t + MENIT), t + MENIT), c, t + 2 * MENIT));
        d = Data.tambah(d, "pengingat", Pengingat.isi("dua", 945, Pengingat.HARIAN, buat), buat + 1); Set<String> n = new HashSet<>();
        for (Pengingat.Butir b; (b = Pengingat.jatuhTempo(d, c, t)) != null; Pengingat.tampil(d, c, b, t)) assertTrue(n.add(b.judul)); assertEquals(2, n.size());
    }

    @Test public void pengingatDicoba() {
        long t = wib("2026-12-31T10:00"); JSONObject c = new JSONObject(), d = Data.tambah(new JSONObject(), "pengingat", Pengingat.isi("obat", 1200, Pengingat.HARIAN, t), t);
        d = Data.setAtur(d, "coba", Data.daftar(d, "pengingat").get(0).optString("id"), t + 1000); assertNull("kiriman lama diabaikan", Pengingat.jatuhTempo(d, c, t + 5 * MENIT));
        Pengingat.Butir b = Pengingat.jatuhTempo(d, c, t + 2000); assertTrue(b.coba); Pengingat.tampil(d, c, b, t + 2000); assertNull(Pengingat.jatuhTempo(d, c, t + 3000)); assertFalse(Pengingat.kotak(d, c, t + 3000).get(0).lewat);
    }

    @Test public void bangunUntukPengingat() {
        long buat = wib("2026-12-31T10:00"), t = wib("2026-12-31T15:45"); JSONObject c = new JSONObject(), d = new JSONObject(); assertEquals(-1, Pengingat.bangun(d, c, buat));
        d = Data.tambah(d, "pengingat", Pengingat.isi("malam", 21 * 60, Pengingat.HARIAN, buat), buat); assertEquals(wib("2026-12-31T21:00"), Pengingat.bangun(d, c, buat));
        d = Data.tambah(d, "pengingat", Pengingat.isi("jemput", 945, Pengingat.SEKALI, buat), buat + 1); assertEquals(t, Pengingat.bangun(d, c, buat + 2));
        Pengingat.Butir b = Pengingat.jatuhTempo(d, c, t); Pengingat.tampil(d, c, b, t); assertEquals("yang sudah tampil tidak membangunkan lagi", wib("2026-12-31T21:00"), Pengingat.bangun(d, c, t + 1));
        Pengingat.tunda(c, b, t + 3000); assertEquals("tunda ikut dihitung", t + 10 * MENIT, Pengingat.bangun(d, c, t + 4000));
        for (JSONObject p : Data.daftar(d, "pengingat")) d = Data.ubah(d, "pengingat", p.optString("id"), "aktif", false, t + 5000); assertEquals(-1, Pengingat.bangun(d, c, t + 6000));
    }

    @Test public void fotoLebarMemenuhiLayar() {
        for (int[] f : new int[][]{{1280, 720}, {1280, 853}, {1280, 960}, {1200, 960}, {1280, 548}}) for (int[] k : new int[][]{{1280, 720}, {768, 480}, {1188, 628}}) assertTrue(f[0] + "x" + f[1] + " di " + k[0] + "x" + k[1], Album.penuh(f[0], f[1], k[0], k[1]));
        for (int[] f : new int[][]{{720, 960}, {540, 960}, {960, 960}, {1280, 320}}) assertFalse(f[0] + "x" + f[1], Album.penuh(f[0], f[1], 1280, 720));
        assertArrayEquals("3:2 di layar penuh: atas hilang 40, bawah 93", new int[]{0, 40, 1280, 760}, Album.potong(1280, 853, 1280, 720)); assertArrayEquals(new int[]{0, 0, 1280, 720}, Album.potong(1280, 720, 1280, 720));
        assertArrayEquals("terlalu lebar: kiri kanan sama", new int[]{64, 0, 1216, 720}, Album.potong(1280, 720, 768, 480));
    }

    @Test public void acaraBerikutnya() {
        LocalDate hari = LocalDate.of(2026, 12, 31); long h = Kalender.awal(hari, WIB), J = 3600000, M = 60000;
        Kalender.Acara cuti = new Kalender.Acara(h - 24 * J, h + 72 * J, true, "cuti", 0), rapat = new Kalender.Acara(h + 9 * J, h + 17 * J, false, "rapat", 0), makan = new Kalender.Acara(h + 19 * J, h + 21 * J, false, "makan", 0),
                libur = new Kalender.Acara(h + 24 * J, h + 48 * J, true, "libur", 0), les = new Kalender.Acara(h + 39 * J, h + 40 * J, false, "les", 0), jauh = new Kalender.Acara(h + 9 * 24 * J, h + 10 * 24 * J, true, "jauh", 0);
        List<Kalender.Acara> l = Arrays.asList(jauh, les, cuti, makan, libur, rapat);
        Kalender.Berikutnya b = Kalender.berikutnya(l, h + 16 * J + 45 * M, WIB); assertEquals("yang sedang berlangsung dan seharian dilewati", "makan", b.acara.judul); assertEquals("2 jam 15 menit lagi", b.sisa()); assertEquals(0, b.hariLagi);
        assertEquals("2 jam lagi", Kalender.berikutnya(l, h + 17 * J, WIB).sisa()); assertEquals("1 menit lagi", Kalender.berikutnya(l, h + 19 * J - 500, WIB).sisa());
        b = Kalender.berikutnya(l, h + 19 * J, WIB); assertEquals("cuti yang berlanjut bukan acara berikutnya", "libur", b.acara.judul); assertEquals(1, b.hariLagi); assertEquals(hari.plusDays(1), b.hari);
        assertNull("lebih dari sepekan", Kalender.berikutnya(Arrays.asList(jauh, cuti), h + 12 * J, WIB)); assertNull(Kalender.berikutnya(Collections.emptyList(), h, WIB));
        for (String t : new String[]{"18:00", "23:59", "00:00", "05:59"}) assertTrue(t, Kalender.malam(LocalTime.parse(t))); for (String t : new String[]{"06:00", "12:00", "17:59"}) assertFalse(t, Kalender.malam(LocalTime.parse(t)));
    }

    @Test public void temaDanPasaran() {
        JSONObject d = new JSONObject(); assertEquals("bawaan", Tema.ALBUM, Tema.dari(d));
        d = Data.setAtur(d, Tema.KUNCI, "sobek", 1000); assertEquals(Tema.SOBEK, Tema.dari(d));
        assertEquals("pilihan terbaru menang di TV", Tema.ALBUM, Tema.dari(Data.gabung(d, Data.setAtur(new JSONObject(), Tema.KUNCI, "album", 2000), 3000)));
        assertEquals("tema dari versi yang lebih baru", Tema.ALBUM, Tema.dari(Data.setAtur(d, Tema.KUNCI, "belum-ada", 4000)));
        String[][] hari = {{"1945-08-17", "Legi"}, {"2026-12-31", "Pahing"}, {"2027-01-01", "Pon"}, {"2027-01-05", "Pahing"}, {"1945-08-16", "Kliwon"}}; for (String[] h : hari) assertEquals(h[0], h[1], Kalender.pasaran(LocalDate.parse(h[0])));
    }

    @Test public void fotoYangDitempel() throws Exception {
        JSONObject tegak = new JSONObject("{id:t,lebar:720,tinggi:960}"), tegak2 = new JSONObject("{id:u,lebar:720,tinggi:960}"), lebar = new JSONObject("{id:l,lebar:1280,tinggi:853}");
        assertEquals("foto tegak mencari teman lebar", Arrays.asList(tegak, lebar), Album.tempel(Arrays.asList(tegak, tegak2, lebar))); assertEquals("tanpa foto lebar", Arrays.asList(tegak, tegak2), Album.tempel(Arrays.asList(tegak, tegak2)));
        assertEquals("foto lebar ditemani foto berikutnya", Arrays.asList(lebar, tegak), Album.tempel(Arrays.asList(lebar, tegak, tegak2))); assertEquals(1, Album.tempel(Collections.singletonList(lebar)).size()); assertTrue(Album.tempel(new ArrayList<>()).isEmpty());
        assertArrayEquals(new int[]{636, 424}, Album.pas(1280, 853, 636, 424)); assertArrayEquals(new int[]{636, 159}, Album.pas(1280, 320, 636, 424)); assertArrayEquals(new int[]{315, 420}, Album.pas(720, 960, 636, 420)); assertFalse(Album.berdiri(960, 960)); assertTrue(Album.berdiri(720, 960));
    }

    static final ZoneId WIB = ZoneId.of("Asia/Jakarta");
    static List<Ics.Event> ics(String isi, String dari, int hari) throws IOException {
        long a = LocalDate.parse(dari).atStartOfDay(WIB).toInstant().toEpochMilli();
        return Ics.parse(new StringReader("BEGIN:VCALENDAR\r\n" + isi + "END:VCALENDAR\r\n"), WIB, a, a + hari * 86400000L);
    }
    static String e(String... p) { return "BEGIN:VEVENT\r\nUID:1\r\n" + String.join("\r\n", p) + "\r\nEND:VEVENT\r\n"; }
    static String waktu(Ics.Event e) { return Instant.ofEpochMilli(e.start).atZone(WIB).toLocalDateTime().toString(); }

    @Test public void kalender() throws IOException {
        List<Ics.Event> l = ics(e("SUMMARY:Rapat\\, tim", "DTSTART:20261231T020000Z", "DTEND:20261231T030000Z"), "2026-12-31", 1);
        assertEquals("Rapat, tim", l.get(0).title); assertEquals("2026-12-31T09:00", waktu(l.get(0)));
        l = ics(e("SUMMARY:Les", "DTSTART;TZID=Asia/Jakarta:20261201T160000", "RRULE:FREQ=WEEKLY;BYDAY=TU,TH", "EXDATE;TZID=Asia/Jakarta:20261229T160000"), "2026-12-28", 7);
        assertEquals(1, l.size()); assertEquals("2026-12-31T16:00", waktu(l.get(0)));
        l = ics(e("SUMMARY:Libur", "DTSTART;VALUE=DATE:20270101", "DTEND;VALUE=DATE:20270102"), "2026-12-31", 7);
        assertTrue(l.get(0).allDay); assertEquals("2027-01-01T00:00", waktu(l.get(0)));
        assertEquals(1, ics(e("SUMMARY:Gajian", "DTSTART;VALUE=DATE:20260130", "RRULE:FREQ=MONTHLY;BYDAY=MO,TU,WE,TH,FR;BYSETPOS=-1"), "2026-12-28", 7).size());
        assertEquals("COUNT habis", 0, ics(e("SUMMARY:x", "DTSTART:20261201T020000Z", "RRULE:FREQ=DAILY;COUNT=5"), "2026-12-31", 3).size());
        String pindah = e("SUMMARY:Tim", "DTSTART;TZID=Asia/Jakarta:20261203T090000", "RRULE:FREQ=WEEKLY") + e("SUMMARY:Tim pindah", "RECURRENCE-ID;TZID=Asia/Jakarta:20261231T090000", "DTSTART;TZID=Asia/Jakarta:20261231T130000");
        l = ics(pindah, "2026-12-31", 1); assertEquals(1, l.size()); assertEquals("2026-12-31T13:00", waktu(l.get(0)));
        try { Ics.parse(new StringReader("<html>"), WIB, 0, 1); fail(); } catch (IOException ok) { }
    }

    // --- Kamera: pelayan tiruan mengirim paket utuh, gabungan, dan pecahan, termasuk kepala tambahan dan penghitung waktu yang berputar.

    private static final byte[] SPS_360 = Base64.getDecoder().decode("Z2QAHqzZQKAv+WEAAAMAAQAAAwAeDxYtlg=="), PPS = {0x68, (byte) 0xeb, (byte) 0xe3, (byte) 0xcb, 0x22, (byte) 0xc0};

    private static void paket(OutputStream o, int kanal, int cap, boolean akhir, byte[] kepala, byte[] isi) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream(); DataOutputStream d = new DataOutputStream(b); d.writeByte('$'); d.writeByte(kanal); d.writeShort(12 + kepala.length + isi.length); d.writeByte(kepala.length > 0 ? 0x90 : 0x80); d.writeByte(96 | (akhir ? 128 : 0)); d.writeShort(1); d.writeInt(cap); d.writeInt(7); d.write(kepala); d.write(isi); o.write(b.toByteArray());
    }

    private static byte[] satukan(byte[]... l) { ByteArrayOutputStream b = new ByteArrayOutputStream(); for (byte[] x : l) b.write(x, 0, x.length); return b.toByteArray(); }

    /** Melayani satu tamu; mengembalikan port-nya. Digest wajib untuk semua permintaan selain OPTIONS. */
    private static ServerSocket kameraTiruan(String jalur, List<String> permintaan, boolean sprop) throws IOException {
        ServerSocket ss = new ServerSocket(0, 5, InetAddress.getLoopbackAddress());
        Thread t = new Thread(() -> {
            while (!ss.isClosed()) try (Socket s = ss.accept()) {
                BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8)); OutputStream o = s.getOutputStream(); String b;
                while ((b = r.readLine()) != null) {
                    if (b.isEmpty()) continue; String[] p = b.split(" "); String urut = "", bukti = ""; for (String h; !(h = r.readLine()).isEmpty(); ) { if (h.startsWith("CSeq:")) urut = h; if (h.startsWith("Authorization:")) bukti = h; } permintaan.add(p[0] + (bukti.isEmpty() ? "" : "+bukti"));
                    String kode = "200 OK", kepala = "", isi = "";
                    if (!bukti.contains("response=\"" + Rtsp.md5(Rtsp.md5("rumah:kamera:rahasia") + ":n1:" + Rtsp.md5(p[0] + ":" + p[1])) + "\"")) { kode = "401 Unauthorized"; kepala = "WWW-Authenticate: Basic realm=\"kamera\"\r\nWWW-Authenticate: Digest realm=\"kamera\", nonce=\"n1\"\r\n"; }
                    else if (!p[1].contains(jalur)) kode = "404 Not Found";
                    else if (p[0].equals("DESCRIBE")) isi = "v=0\r\nm=audio 0 RTP/AVP 8\r\na=control:suara\r\nm=video 0 RTP/AVP 96\r\na=rtpmap:96 H264/90000\r\n" + (sprop ? "a=fmtp:96 packetization-mode=1;sprop-parameter-sets=" + Base64.getEncoder().encodeToString(SPS_360) + "," + Base64.getEncoder().encodeToString(PPS) + "\r\n" : "") + "a=control:gambar\r\n";
                    else if (p[0].equals("SETUP")) { kepala = "Session: 99;timeout=60\r\n"; if (!p[1].endsWith("/gambar")) kode = "400 Bad Request"; }
                    o.write(("RTSP/1.0 " + kode + "\r\n" + urut + "\r\n" + kepala + (isi.isEmpty() ? "" : "Content-Length: " + isi.length() + "\r\n") + "\r\n" + isi).getBytes(StandardCharsets.UTF_8));
                    if (!p[0].equals("PLAY")) continue;
                    byte[] kosong = {}; int cap = -3000; paket(o, 0, cap - 6000, true, kosong, new byte[]{0x41, 1, 2}); // belum ada gambar kunci: harus diabaikan
                    paket(o, 0, cap, false, kosong, satukan(new byte[]{24, 0, (byte) SPS_360.length}, SPS_360, new byte[]{0, (byte) PPS.length}, PPS)); paket(o, 1, 0, true, kosong, new byte[]{1, 2, 3});
                    paket(o, 0, cap, false, new byte[]{0, 0, 0, 1, 9, 9, 9, 9}, new byte[]{0x7c, (byte) 0x85, 10, 11}); paket(o, 0, cap, false, kosong, new byte[]{0x7c, 0x05, 12}); paket(o, 0, cap, true, kosong, new byte[]{0x7c, 0x45, 13});
                    o.write("RTSP/1.0 200 OK\r\nCSeq: 9\r\n\r\n".getBytes(StandardCharsets.UTF_8)); // jawaban di sela video
                    paket(o, 0, cap + 6000, false, kosong, new byte[]{0x41, 21, 22}); paket(o, 0, cap + 12000, true, kosong, new byte[]{0x41, 31}); // yang pertama tanpa tanda akhir
                    break;
                }
            } catch (IOException e) { if (ss.isClosed()) return; }
        }); t.setDaemon(true); t.start(); return ss;
    }

    @Test public void videoKamera() throws Exception {
        for (boolean sprop : new boolean[]{true, false}) {
            List<String> permintaan = Collections.synchronizedList(new ArrayList<>()), hasil = new ArrayList<>(); String jalur = Rtsp.jalur("rumah", "rahasia"); assertEquals("/" + Rtsp.md5("rumahrahasia") + "/live/channel1", jalur);
            try (ServerSocket ss = kameraTiruan(jalur, permintaan, sprop); Rtsp r = new Rtsp("127.0.0.1", ss.getLocalPort(), jalur, "rumah", "rahasia", 3000)) {
                r.putar(new Rtsp.Penerima() {
                    @Override public void siap(byte[] sps, byte[] pps) { assertArrayEquals(SPS_360, sps); assertArrayEquals(PPS, pps); hasil.add("siap"); }
                    @Override public void gambar(byte[] isi, int n, long us, boolean kunci) { hasil.add(us + (kunci ? "K" : "") + Arrays.toString(Arrays.copyOfRange(isi, Math.max(0, n - 9), n))); }
                }); fail("sambungan seharusnya putus");
            } catch (EOFException putus) { }
            assertEquals(Arrays.asList("siap", "0K[0, 0, 0, 1, 101, 10, 11, 12, 13]", "66666[0, 0, 0, 1, 65, 21, 22]", "133333[0, 0, 0, 1, 65, 31]"), hasil); assertEquals(Arrays.asList("DESCRIBE", "DESCRIBE+bukti", "SETUP+bukti", "PLAY+bukti"), permintaan);
        }
    }

    @Test public void kameraMenolakAtauBukanKamera() throws Exception {
        try (ServerSocket ss = kameraTiruan("/benar/", new ArrayList<>(), true)) {
            for (String[] x : new String[][]{{"/salah/", "rahasia"}, {"/benar/", "keliru"}}) try { new Rtsp("127.0.0.1", ss.getLocalPort(), x[0], "rumah", x[1], 3000).close(); fail(); } catch (Rtsp.Ditolak benar) { }
        }
        try (ServerSocket ss = new ServerSocket(0, 5, InetAddress.getLoopbackAddress())) {
            Thread t = new Thread(() -> { try (Socket s = ss.accept()) { s.getOutputStream().write("SSH-2.0-lain\r\n\r\n".getBytes(StandardCharsets.UTF_8)); s.getInputStream().read(); } catch (IOException e) { } }); t.start();
            try { new Rtsp("127.0.0.1", ss.getLocalPort(), "/x", "a", "b", 3000).close(); fail(); } catch (Rtsp.Ditolak salah) { fail(); } catch (IOException benar) { }
        }
    }

    @Test public void ukuranVideo() { assertArrayEquals(new int[]{640, 360}, Rtsp.ukuran(SPS_360)); }

    // --- Halaman TV dan CCTV

    private static final long KINI = 1_800_000_000_000L;

    @Test public void halamanBerputarDanCctvMulaiDariRuangTamu() {
        JSONObject d = new JSONObject(); assertEquals(Halaman.BERANDA, Halaman.dari(d, KINI)); Halaman h = Halaman.BERANDA; List<Halaman> l = new ArrayList<>(); for (int i = 0; i < 4; i++) l.add(h = h.geser(1));
        assertEquals(Arrays.asList(Halaman.MINGGU, Halaman.BINGKAI, Halaman.CCTV, Halaman.BERANDA), l); assertEquals(Halaman.CCTV, Halaman.BERANDA.geser(-1));
        d = Cctv.buka(d, Cctv.Pilihan.BAYI, KINI); assertEquals(Cctv.Pilihan.BAYI, Cctv.Pilihan.dari(d)); d = Halaman.buka(d, Halaman.MINGGU, KINI + 1); assertEquals(Halaman.MINGGU, Halaman.dari(d, KINI + 1));
        d = Halaman.buka(d, Halaman.CCTV, KINI + 2); assertEquals(Halaman.CCTV, Halaman.dari(d, KINI + 2)); assertEquals(Cctv.Pilihan.TAMU, Cctv.Pilihan.dari(d));
        List<Cctv.Pilihan> k = new ArrayList<>(); for (int i = 0; i < 3; i++) k.add(Cctv.Pilihan.dari(d = Cctv.geser(d, 1, KINI + 3 + i))); assertEquals(Arrays.asList(Cctv.Pilihan.BAYI, Cctv.Pilihan.DUA, Cctv.Pilihan.TAMU), k); assertEquals(Cctv.Pilihan.DUA, Cctv.Pilihan.dari(Cctv.geser(d, -1, KINI + 9)));
    }

    @Test public void cctvKembaliSendiri() {
        long menit = 60_000; JSONObject d = Halaman.buka(new JSONObject(), Halaman.CCTV, KINI); assertEquals(KINI + 5 * menit, Cctv.sampai(d, KINI + menit)); assertEquals(Halaman.CCTV, Halaman.dari(d, KINI + 5 * menit - 1)); assertEquals(Halaman.BERANDA, Halaman.dari(d, KINI + 5 * menit));
        JSONObject ganti = Cctv.geser(d, 1, KINI + 4 * menit); assertEquals(Halaman.CCTV, Halaman.dari(ganti, KINI + 8 * menit)); assertEquals(Halaman.BERANDA, Halaman.dari(ganti, KINI + 9 * menit));
        JSONObject lama = Data.setAtur(d, Cctv.KEMBALI, Cctv.TIGA_PULUH, KINI); assertEquals(Halaman.CCTV, Halaman.dari(lama, KINI + 29 * menit)); assertEquals(Halaman.BERANDA, Halaman.dari(lama, KINI + 30 * menit));
        JSONObject tetap = Data.setAtur(d, Cctv.KEMBALI, Cctv.TETAP, KINI); assertEquals(Halaman.CCTV, Halaman.dari(tetap, KINI + 999 * menit)); assertEquals(Halaman.BERANDA, Halaman.dari(Data.setAtur(tetap, Cctv.KEMBALI, Cctv.LIMA, KINI + 60 * menit), KINI + 65 * menit));
        assertEquals("jam tablet lebih cepat", KINI + 5 * menit, Cctv.sampai(Halaman.buka(new JSONObject(), Halaman.CCTV, KINI + 2 * menit), KINI));
    }

    @Test public void kamarBayiTidakMunculDariPermintaanLama() {
        long menit = 60_000; JSONObject d = Data.setAtur(Cctv.buka(new JSONObject(), Cctv.Pilihan.BAYI, KINI), Cctv.KEMBALI, Cctv.TETAP, KINI); assertFalse(Cctv.basi(d, KINI + 5 * menit)); assertTrue(Cctv.basi(d, KINI + 6 * menit));
        assertTrue(Cctv.basi(Cctv.buka(d, Cctv.Pilihan.DUA, KINI + 1), KINI + 600 * menit)); assertFalse(Cctv.basi(Cctv.buka(d, Cctv.Pilihan.TAMU, KINI + 1), KINI + 600 * menit));
    }

    @Test public void alamatKamera() {
        JSONObject d = new JSONObject(); assertFalse(Cctv.adaSandi(d)); assertEquals(5543, Cctv.Kamera.TAMU.port(d)); assertNotEquals(Cctv.Kamera.TAMU.host(d), Cctv.Kamera.BAYI.host(d));
        d = Data.setAtur(d, "alamatBayi", "10.0.2.2:5544", KINI); assertEquals("10.0.2.2", Cctv.Kamera.BAYI.host(d)); assertEquals(5544, Cctv.Kamera.BAYI.port(d)); assertEquals(5543, Cctv.Kamera.TAMU.port(d));
        d = Data.setAtur(d, Cctv.NAMA, "a", KINI); assertFalse(Cctv.adaSandi(d)); assertTrue(Cctv.adaSandi(Data.setAtur(d, Cctv.SANDI, "b", KINI)));
    }
}
