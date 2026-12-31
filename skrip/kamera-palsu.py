#!/usr/bin/env python3
"""Kamera tiruan untuk menguji CCTV tanpa kamera asli: menyiarkan pola uji H.264 lewat RTSP di atas TCP.

Pakai: skrip/kamera-palsu.py [--port 5543] [--nama uji] [--sandi uji-kamera] [--digest]
Perlu ffmpeg (libx264). Tekan Ctrl+C untuk berhenti."""
import argparse, base64, hashlib, os, re, socketserver, struct, subprocess, tempfile, threading, time

p = argparse.ArgumentParser(); p.add_argument("--port", type=int, default=5543); p.add_argument("--nama", default="uji"); p.add_argument("--sandi", default="uji-kamera"); p.add_argument("--digest", action="store_true"); p.add_argument("--fps", type=int, default=15)
a = p.parse_args(); KODE = hashlib.md5((a.nama + a.sandi).encode()).hexdigest(); md5 = lambda t: hashlib.md5(t.encode()).hexdigest()

def video(ukuran, laju):
    berkas = os.path.join(tempfile.gettempdir(), f"kamera-palsu-{ukuran}-{a.fps}.h264")
    if not os.path.exists(berkas):
        sementara = f"{berkas}.{os.getpid()}"
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "lavfi", "-i", f"testsrc2=size={ukuran}:rate={a.fps}:duration=8", "-vf", "noise=alls=12:allf=t", "-c:v", "libx264", "-preset", "veryfast", "-pix_fmt", "yuv420p",
                        "-b:v", laju, "-maxrate", laju, "-bufsize", laju, "-g", str(a.fps * 2), "-bf", "0", "-x264-params", "repeat-headers=1:slices=1", "-f", "h264", sementara], check=True); os.replace(sementara, berkas)
    nal = [n for n in (x.rstrip(b"\0") for x in re.split(rb"\x00\x00\x01", open(berkas, "rb").read())) if n]; gambar, kini = [], []
    for n in nal:
        kini.append(n)
        if n[0] & 31 in (1, 5): gambar.append(kini); kini = []
    return gambar

VIDEO = {0: video("2304x1296", "3M"), 1: video("640x360", "500k")}

class Tamu(socketserver.BaseRequestHandler):
    def balas(self, urut, kode="200 OK", kepala="", isi=""):
        with self.kunci: self.request.sendall(f"RTSP/1.0 {kode}\r\nCSeq: {urut}\r\n{kepala}{f'Content-Length: {len(isi)}' + chr(13) + chr(10) if isi else ''}\r\n{isi}".encode())

    def handle(self):
        self.kunci, self.jalan, kanal = threading.Lock(), True, 0; f = self.request.makefile("rb")
        try:
            while True:
                b = f.readline()
                if not b: break
                if not b.strip(): continue
                cara, url, _ = b.decode().split(); k = {}
                while (h := f.readline().decode().strip()): n, _, v = h.partition(":"); k[n.lower()] = v.strip()
                urut = k.get("cseq", "0"); m = re.match(r"rtsp://[^/]+/([^/]*)/live/channel([01])", url)
                if cara == "OPTIONS": self.balas(urut, kepala="Public: DESCRIBE,SETUP,TEARDOWN,PLAY\r\n"); continue
                if a.digest:
                    j = md5(f"{md5(f'{a.nama}:kamera:{a.sandi}')}:acak123:{md5(cara + ':' + url)}")
                    if f'response="{j}"' not in k.get("authorization", ""): self.balas(urut, "401 Unauthorized", 'WWW-Authenticate: Digest realm="kamera", nonce="acak123"\r\n'); continue
                if not m or m[1] != KODE: self.balas(urut, "404 Not Found"); continue
                kanal = int(m[2])
                if cara == "DESCRIBE":
                    sps, pps = (next(n for n in VIDEO[kanal][0] if n[0] & 31 == t) for t in (7, 8)); s = ",".join(base64.b64encode(x).decode() for x in (sps, pps))
                    self.balas(urut, kepala=f"Content-Base: {url}/\r\nContent-Type: application/sdp\r\n", isi=f"v=0\r\no=- 0 0 IN IP4 0.0.0.0\r\ns=kamera\r\nt=0 0\r\nm=video 0 RTP/AVP 96\r\na=rtpmap:96 H264/90000\r\na=fmtp:96 packetization-mode=1;sprop-parameter-sets={s}\r\na=control:track0\r\nm=audio 0 RTP/AVP 8\r\na=rtpmap:8 PCMA/8000\r\na=control:track1\r\n")
                elif cara == "SETUP": self.balas(urut, kepala="Session: 12345678;timeout=60\r\nTransport: RTP/AVP/TCP;unicast;interleaved=0-1\r\n")
                elif cara == "PLAY": self.balas(urut, kepala="Session: 12345678\r\n"); print(f"{time.strftime('%H:%M:%S')} {self.client_address[0]} memutar video {kanal}", flush=True); threading.Thread(target=self.siar, args=(VIDEO[kanal],), daemon=True).start()
                else: self.balas(urut); break
        except (OSError, ValueError): pass
        self.jalan = False; print(f"{time.strftime('%H:%M:%S')} {self.client_address[0]} selesai", flush=True)

    def paket(self, isi, cap, akhir):
        self.nomor = (self.nomor + 1) & 65535; r = struct.pack(">BBHII", 128, 96 | (128 if akhir else 0), self.nomor, cap & 0xFFFFFFFF, 7) + isi
        with self.kunci: self.request.sendall(b"$\0" + struct.pack(">H", len(r)) + r)

    def siar(self, gambar):
        self.nomor, n, mulai = 0, 0, time.time()
        try:
            while self.jalan:
                g = gambar[n % len(gambar)]; cap = 0xFFFF0000 + n * 90000 // a.fps # penghitung waktu sengaja segera berputar ke nol
                for i, x in enumerate(g):
                    akhir = i == len(g) - 1
                    if len(x) <= 1400: self.paket(x, cap, akhir); continue
                    for q in range(1, len(x), 1398): sisa = q + 1398 >= len(x); self.paket(bytes([x[0] & 224 | 28, (128 if q == 1 else 0) | (64 if sisa else 0) | x[0] & 31]) + x[q:q + 1398], cap, akhir and sisa)
                n += 1; time.sleep(max(0, mulai + n / a.fps - time.time()))
        except OSError: pass

class Pelayan(socketserver.ThreadingTCPServer): allow_reuse_address = True; daemon_threads = True
print(f"Kamera tiruan siap di port {a.port}. Nama pengguna: {a.nama}, kata sandi: {a.sandi}", flush=True); Pelayan(("", a.port), Tamu).serve_forever()
