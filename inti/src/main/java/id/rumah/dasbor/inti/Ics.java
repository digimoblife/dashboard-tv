package id.rumah.dasbor.inti;

import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** Pembaca iCal kecil: hanya acara dalam jendela waktu yang disimpan. */
public final class Ics {
    public static final class Event {
        public final long start, end; public final boolean allDay; public final String title;
        Event(long s, long e, boolean a, String t) { start = s; end = e; allDay = a; title = t; }
    }

    public static final class Isi {
        /** Nama kalender menurut pemiliknya; bisa kosong. */
        public final String nama; public final List<Event> acara;
        Isi(String n, List<Event> a) { nama = n; acara = a; }
    }

    private static final class Raw {
        ZonedDateTime start, end; boolean allDay, cancelled; Duration dur;
        String uid = "", title = "(Tanpa judul)", rrule; Long recurrenceId;
        final Set<Long> ex = new HashSet<>();
    }

    public static List<Event> parse(Reader in, ZoneId zone, long from, long to) throws IOException { return baca(in, zone, from, to).acara; }

    public static Isi baca(Reader in, ZoneId zone, long from, long to) throws IOException {
        String nama = "";
        List<Event> out = new ArrayList<>();
        List<Raw> recurring = new ArrayList<>();
        Map<String, Set<Long>> overrides = new HashMap<>();
        BufferedReader r = new BufferedReader(in);
        String line = r.readLine();
        if (line == null || !line.replace("\uFEFF", "").trim().equalsIgnoreCase("BEGIN:VCALENDAR"))
            throw new IOException("bukan iCal");
        Raw cur = null; int nested = 0; boolean ended = false;
        line = r.readLine();
        while (line != null) {
            StringBuilder sb = new StringBuilder(line);
            String next;
            while ((next = r.readLine()) != null && (next.startsWith(" ") || next.startsWith("\t")))
                if (sb.length() < 20000) sb.append(next, 1, next.length());
            String l = sb.toString(); line = next;
            if (l.equals("END:VCALENDAR")) ended = true;
            if (l.equals("BEGIN:VEVENT")) { cur = new Raw(); nested = 0; continue; }
            if (cur == null) { if (l.startsWith("X-WR-CALNAME") && l.indexOf(':') > 0) nama = unescape(l.substring(l.indexOf(':') + 1)); continue; }
            if (l.startsWith("BEGIN:")) { nested++; continue; }
            if (l.equals("END:VEVENT")) {
                try { finish(cur, out, recurring, overrides, from, to); } catch (RuntimeException ignored) { }
                cur = null; continue;
            }
            if (l.startsWith("END:")) { nested--; continue; }
            if (nested > 0) continue;
            try { prop(cur, l, zone); } catch (RuntimeException ignored) { }
        }
        if (!ended) throw new IOException("iCal terpotong");
        for (Raw e : recurring) {
            Set<Long> o = overrides.get(e.uid);
            if (o != null) e.ex.addAll(o);
            try { expand(e, out, from, to); } catch (RuntimeException ignored) { }
        }
        out.sort((a, b) -> a.start != b.start ? Long.compare(a.start, b.start) : a.title.compareTo(b.title));
        return new Isi(nama, out);
    }

    private static void prop(Raw e, String l, ZoneId zone) {
        int c = -1; boolean q = false;
        for (int i = 0; i < l.length(); i++) {
            char ch = l.charAt(i);
            if (ch == '"') q = !q; else if (ch == ':' && !q) { c = i; break; }
        }
        if (c < 0) return;
        String head = l.substring(0, c), v = l.substring(c + 1), name = head.split(";", 2)[0].toUpperCase(Locale.ROOT);
        switch (name) {
            case "UID": e.uid = v; break;
            case "SUMMARY": if (!v.trim().isEmpty()) e.title = unescape(v); break;
            case "STATUS": e.cancelled = v.equalsIgnoreCase("CANCELLED"); break;
            case "RRULE": e.rrule = v; break;
            case "DTSTART": e.start = time(head, v, zone); e.allDay = v.length() == 8; break;
            case "DTEND": e.end = time(head, v, zone); break;
            case "DURATION": e.dur = duration(v); break;
            case "RECURRENCE-ID": e.recurrenceId = time(head, v, zone).toInstant().toEpochMilli(); break;
            case "EXDATE": for (String x : v.split(",")) e.ex.add(time(head, x, zone).toInstant().toEpochMilli()); break;
            default:
        }
    }

    private static Duration duration(String v) {
        if (v.endsWith("W")) return Duration.ofDays(7L * Long.parseLong(v.replaceAll("[^0-9]", "")));
        return Duration.parse(v);
    }

    private static String unescape(String v) {
        return v.replace("\\n", " ").replace("\\N", " ").replace("\\,", ",").replace("\\;", ";").replace("\\\\", "\\").trim();
    }

    private static ZonedDateTime time(String head, String v, ZoneId zone) {
        v = v.trim();
        if (v.length() == 8) return LocalDate.parse(v, DateTimeFormatter.BASIC_ISO_DATE).atStartOfDay(zone);
        boolean utc = v.endsWith("Z");
        LocalDateTime t = LocalDateTime.parse(utc ? v.substring(0, v.length() - 1) : v, DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss"));
        if (utc) return t.atZone(ZoneOffset.UTC);
        for (String p : head.split(";")) if (p.toUpperCase(Locale.ROOT).startsWith("TZID=")) {
            try { return t.atZone(ZoneId.of(p.substring(5).replace("\"", ""))); } catch (DateTimeException ignored) { }
        }
        return t.atZone(zone);
    }

    private static void finish(Raw e, List<Event> out, List<Raw> recurring, Map<String, Set<Long>> ov, long from, long to) {
        if (e.start == null) return;
        if (e.recurrenceId != null) ov.computeIfAbsent(e.uid, k -> new HashSet<>()).add(e.recurrenceId);
        if (e.cancelled) return;
        if (e.end == null) e.end = e.dur != null ? e.start.plus(e.dur) : e.allDay ? e.start.plusDays(1) : e.start;
        if (e.rrule != null && e.recurrenceId == null) recurring.add(e);
        else add(e, e.start, out, from, to);
    }

    private static void add(Raw e, ZonedDateTime s, List<Event> out, long from, long to) {
        long a = s.toInstant().toEpochMilli();
        long b = e.allDay ? s.plusDays(ChronoUnit.DAYS.between(e.start.toLocalDate(), e.end.toLocalDate())).toInstant().toEpochMilli()
                : a + Duration.between(e.start, e.end).toMillis();
        if (a < to && (b > from || a >= from)) out.add(new Event(a, b, e.allDay, e.title));
    }

    private static void expand(Raw e, List<Event> out, long from, long to) {
        Map<String, String> p = new HashMap<>();
        for (String s : e.rrule.toUpperCase(Locale.ROOT).split(";")) { String[] kv = s.split("=", 2); if (kv.length == 2) p.put(kv[0], kv[1]); }
        int left = p.containsKey("COUNT") ? Integer.parseInt(p.get("COUNT")) : Integer.MAX_VALUE;
        long until = Long.MAX_VALUE;
        if (p.containsKey("UNTIL")) {
            String u = p.get("UNTIL");
            until = u.length() == 8 ? LocalDate.parse(u, DateTimeFormatter.BASIC_ISO_DATE).plusDays(1).atStartOfDay(e.start.getZone()).toInstant().toEpochMilli() - 1
                    : time("", u, e.start.getZone()).toInstant().toEpochMilli();
        }
        LocalDate first = e.start.toLocalDate();
        for (LocalDate d = first; left > 0; d = d.plusDays(1)) {
            ZonedDateTime s = d.atTime(e.start.toLocalTime()).atZone(e.start.getZone());
            long ms = s.toInstant().toEpochMilli();
            if (ms >= to || ms > until) return;
            if (!d.equals(first) && !matches(d, first, p, true)) continue;
            left--;
            if (!e.ex.contains(ms)) add(e, s, out, from, to);
        }
    }

    private static boolean matches(LocalDate d, LocalDate first, Map<String, String> p, boolean pos) {
        int n = Math.max(1, Integer.parseInt(p.getOrDefault("INTERVAL", "1")));
        String by = p.get("BYDAY"), dom = p.get("BYMONTHDAY"), mon = p.get("BYMONTH");
        if (mon != null && !Arrays.asList(mon.split(",")).contains(String.valueOf(d.getMonthValue()))) return false;
        long months = ChronoUnit.MONTHS.between(first.withDayOfMonth(1), d.withDayOfMonth(1));
        switch (p.getOrDefault("FREQ", "")) {
            case "DAILY":
                return ChronoUnit.DAYS.between(first, d) % n == 0 && (by == null || day(d, by)) && (dom == null || monthDay(d, dom));
            case "WEEKLY":
                int wk = "SU".equals(p.get("WKST")) ? 7 : 1;
                LocalDate a = first.minusDays((first.getDayOfWeek().getValue() - wk + 7) % 7), b = d.minusDays((d.getDayOfWeek().getValue() - wk + 7) % 7);
                return ChronoUnit.WEEKS.between(a, b) % n == 0 && (by == null ? d.getDayOfWeek() == first.getDayOfWeek() : day(d, by));
            case "YEARLY":
                if ((d.getYear() - first.getYear()) % n != 0) return false;
                if (mon == null && d.getMonth() != first.getMonth()) return false;
                break;
            case "MONTHLY": if (months % n != 0) return false; break;
            default: return false;
        }
        boolean ok = (dom == null || monthDay(d, dom)) && (by == null || day(d, by));
        if (dom == null && by == null) ok = d.getDayOfMonth() == first.getDayOfMonth();
        String sp = p.get("BYSETPOS");
        if (!ok || sp == null || !pos) return ok;
        List<LocalDate> all = new ArrayList<>();
        for (int i = 1; i <= d.lengthOfMonth(); i++) if (matches(d.withDayOfMonth(i), first, p, false)) all.add(d.withDayOfMonth(i));
        for (String x : sp.split(",")) {
            int k = Integer.parseInt(x), idx = k > 0 ? k - 1 : all.size() + k;
            if (idx >= 0 && idx < all.size() && all.get(idx).equals(d)) return true;
        }
        return false;
    }

    private static boolean monthDay(LocalDate d, String list) {
        for (String x : list.split(",")) { int k = Integer.parseInt(x); if (d.getDayOfMonth() == (k > 0 ? k : d.lengthOfMonth() + 1 + k)) return true; }
        return false;
    }

    private static boolean day(LocalDate d, String list) {
        String dow = d.getDayOfWeek().name().substring(0, 2);
        for (String x : list.split(",")) {
            if (!x.endsWith(dow)) continue;
            String o = x.substring(0, x.length() - 2);
            if (o.isEmpty()) return true;
            int k = Integer.parseInt(o);
            if (k > 0 ? (d.getDayOfMonth() - 1) / 7 + 1 == k : (d.lengthOfMonth() - d.getDayOfMonth()) / 7 + 1 == -k) return true;
        }
        return false;
    }
}
