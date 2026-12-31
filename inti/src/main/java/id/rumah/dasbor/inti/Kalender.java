package id.rumah.dasbor.inti;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

/**
 * Mengambil kalender lewat alamat iCal dan membaginya per hari.
 * Alamat rahasia tidak boleh masuk log: pesan galat bawaan Java memuat alamatnya, jadi selalu diganti di sini.
 */
public final class Kalender {
    public static final ZoneId ZONA = ZoneId.of("Asia/Jakarta");
    public static final int[] WARNA = {0xFF8CCBFF, 0xFFFFB27F, 0xFFB5DE8A, 0xFFF5A3C7, 0xFFCDB4FF, 0xFFFFDF80};
    public static final String LIBUR_INDONESIA = "https://calendar.google.com/calendar/ical/id.indonesian%23holiday%40group.v.calendar.google.com/public/basic.ics";
    private static final int MAKS = 30_000_000;

    /** Alamatnya terjangkau, tetapi bukan kalender yang bisa dibaca. */
    public static final class AlamatSalah extends IOException { AlamatSalah() { super("alamat kalender tidak bisa dipakai"); } }

    public static final class Acara {
        public final long mulai, selesai; public final boolean seharian; public final String judul; public final int warna;
        public Acara(long mulai, long selesai, boolean seharian, String judul, int warna) { this.mulai = mulai; this.selesai = selesai; this.seharian = seharian; this.judul = judul; this.warna = warna; }

        boolean pada(long awal, long akhir) { return mulai < akhir && (selesai > awal || mulai >= awal); }

        public String jam(LocalDate hari, ZoneId z) {
            long awal = awal(hari, z), akhir = awal(hari.plusDays(1), z);
            if (seharian || mulai < awal && selesai >= akhir) return "Seharian";
            if (mulai < awal) return "Lanjutan";
            LocalTime t = Instant.ofEpochMilli(mulai).atZone(z).toLocalTime(); return String.format(Locale.ROOT, "%02d.%02d", t.getHour(), t.getMinute());
        }
    }

    private Kalender() { }

    static long awal(LocalDate d, ZoneId z) { return d.atStartOfDay(z).toInstant().toEpochMilli(); }

    /** Acara pada satu hari: yang seharian dulu, lalu menurut jam mulai. */
    public static List<Acara> pada(List<Acara> l, LocalDate hari, ZoneId z) {
        long awal = awal(hari, z), akhir = awal(hari.plusDays(1), z); List<Acara> h = new ArrayList<>();
        for (Acara a : l) if (a.pada(awal, akhir)) h.add(a);
        h.sort(Comparator.comparing((Acara a) -> !a.seharian).thenComparing(a -> a.mulai).thenComparing(a -> a.judul)); return h;
    }

    /** Acara terdekat yang belum mulai, untuk ditonjolkan di layar utama. */
    public static final class Berikutnya {
        public final Acara acara; public final LocalDate hari; /** Hari dari sekarang, dan menit dari sekarang (dibulatkan ke atas). */ public final int hariLagi; public final long menitLagi;
        Berikutnya(Acara a, LocalDate hari, int hariLagi, long kini) { acara = a; this.hari = hari; this.hariLagi = hariLagi; menitLagi = (a.mulai - kini + 59999) / 60000; }

        /** Misalnya "2 jam 15 menit lagi"; hanya berarti untuk acara hari ini. */
        public String sisa() { long j = menitLagi / 60, m = menitLagi % 60; return (j > 0 ? j + " jam " : "") + (m > 0 ? m + " menit " : "") + "lagi"; }
    }

    /** Hari ini hanya acara berjam yang belum mulai; setelah itu acara pertama di hari-hari berikutnya. Null bila sepekan ke depan kosong. */
    public static Berikutnya berikutnya(List<Acara> l, long kini, ZoneId z) {
        LocalDate hariIni = Instant.ofEpochMilli(kini).atZone(z).toLocalDate();
        for (int i = 0; i < 8; i++) { LocalDate d = hariIni.plusDays(i); long awal = awal(d, z); for (Acara a : pada(l, d, z)) if (i == 0 ? !a.seharian && a.mulai > kini : a.mulai >= awal) return new Berikutnya(a, d, i, kini); }
        return null;
    }

    /** Pukul 18.00 sampai 06.00 layar TV memakai warna malam. */
    public static boolean malam(LocalTime t) { return t.getHour() >= 18 || t.getHour() < 6; }

    private static final String[] PASARAN = {"Legi", "Pahing", "Pon", "Wage", "Kliwon"};

    /** Hari pasaran Jawa, dihitung dari 17 Agustus 1945 yang jatuh pada Jumat Legi. */
    public static String pasaran(LocalDate d) { return PASARAN[(int) Math.floorMod(d.toEpochDay() - LocalDate.of(1945, 8, 17).toEpochDay(), 5L)]; }

    /** Membersihkan alamat hasil tempel; null bila jelas bukan alamat iCal. */
    public static String rapikan(String t) {
        t = t.trim().replaceAll("^[<\"']+|[>\"']+$", ""); if (t.toLowerCase(Locale.ROOT).startsWith("webcal://")) t = "https" + t.substring(6);
        try {
            URI u = new URI(t); if (!"https".equalsIgnoreCase(u.getScheme()) || u.getHost() == null) return null;
            return u.getHost().equalsIgnoreCase("calendar.google.com") && !u.getPath().contains("/ical/") ? null : t;
        } catch (URISyntaxException e) { return null; }
    }

    /** Dari awal pekan ini sampai 15 hari ke depan, cukup untuk beberapa hari tanpa internet. */
    public static Ics.Isi ambil(String alamat, long kini) throws IOException {
        LocalDate hari = Instant.ofEpochMilli(kini).atZone(ZONA).toLocalDate(); long dari = awal(hari.minusDays(hari.getDayOfWeek().getValue() - 1), ZONA), sampai = awal(hari.plusDays(15), ZONA);
        if (rapikan(alamat) == null) throw new AlamatSalah();
        HttpURLConnection h = null; int kode = 0;
        try {
            h = (HttpURLConnection) new URL(alamat).openConnection(); h.setConnectTimeout(15000); h.setReadTimeout(30000); h.setUseCaches(false); h.setRequestProperty("Accept", "text/calendar");
            kode = h.getResponseCode(); if (kode >= 400 && kode < 500 && kode != 408 && kode != 429) throw new AlamatSalah();
            if (kode != 200) throw new IOException("jawaban " + kode);
            try (InputStream in = new Batas(h.getInputStream())) { return Ics.baca(new InputStreamReader(in, StandardCharsets.UTF_8), ZONA, dari, sampai); }
        } catch (AlamatSalah e) { throw e; }
        catch (IOException e) { if ("bukan iCal".equals(e.getMessage())) throw new AlamatSalah(); throw new IOException("kalender tidak terjangkau: " + e.getClass().getSimpleName() + (kode > 0 ? " " + kode : "")); }
        finally { if (h != null) h.disconnect(); }
    }

    private static final class Batas extends FilterInputStream {
        private int sisa = MAKS; Batas(InputStream in) { super(in); }
        @Override public int read() throws IOException { int b = super.read(); if (b >= 0) kurangi(1); return b; }
        @Override public int read(byte[] b, int o, int n) throws IOException { int r = super.read(b, o, n); if (r > 0) kurangi(r); return r; }
        private void kurangi(int n) throws IOException { if ((sisa -= n) < 0) throw new IOException("terlalu besar"); }
    }
}
