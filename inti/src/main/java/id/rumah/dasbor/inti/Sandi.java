package id.rumah.dasbor.inti;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.spec.*;
import java.util.Arrays;
import javax.crypto.*;
import javax.crypto.spec.*;

/** Penyandian: ECDH P-256 saat menghubungkan, lalu AES-256-GCM untuk semua isi. */
final class Sandi {
    static final SecureRandom ACAK = new SecureRandom();
    private Sandi() { }

    static KeyPair pasangan() throws GeneralSecurityException {
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC"); g.initialize(new ECGenParameterSpec("secp256r1")); return g.generateKeyPair();
    }

    /** Kunci bersama, terikat pada kedua kunci publik (tablet dulu, lalu TV). */
    static byte[] sepakat(PrivateKey milikku, byte[] lawan, byte[] pkTablet, byte[] pkTv) throws GeneralSecurityException {
        KeyAgreement k = KeyAgreement.getInstance("ECDH"); k.init(milikku);
        k.doPhase(KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(lawan)), true);
        MessageDigest h = MessageDigest.getInstance("SHA-256"); h.update(pkTablet); h.update(pkTv);
        byte[] inti = mac(h.digest(), k.generateSecret());
        return mac(inti, "dasbor-tv kunci v1\u0001".getBytes(StandardCharsets.UTF_8));
    }

    static byte[] mac(byte[] kunci, byte[] isi) throws GeneralSecurityException {
        Mac m = Mac.getInstance("HmacSHA256"); m.init(new SecretKeySpec(kunci, "HmacSHA256")); return m.doFinal(isi);
    }

    static byte[] bukti(byte[] kunci, String peran, String kode) throws GeneralSecurityException {
        return mac(kunci, (peran + "|" + kode).getBytes(StandardCharsets.UTF_8));
    }

    static byte[] segel(byte[] kunci, byte[] isi, String konteks) throws GeneralSecurityException {
        byte[] iv = new byte[12]; ACAK.nextBytes(iv);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(kunci, "AES"), new GCMParameterSpec(128, iv));
        c.updateAAD(konteks.getBytes(StandardCharsets.UTF_8));
        byte[] s = c.doFinal(isi), h = Arrays.copyOf(iv, 12 + s.length); System.arraycopy(s, 0, h, 12, s.length); return h;
    }

    static byte[] buka(byte[] kunci, byte[] segel, String konteks) throws GeneralSecurityException {
        if (segel.length < 28) throw new GeneralSecurityException("terlalu pendek");
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(kunci, "AES"), new GCMParameterSpec(128, segel, 0, 12));
        c.updateAAD(konteks.getBytes(StandardCharsets.UTF_8));
        return c.doFinal(segel, 12, segel.length - 12);
    }

    /** Sidik isi foto; TV memakainya untuk memastikan foto diterima utuh. */
    static String sidik(byte[] isi) throws GeneralSecurityException { return heks(MessageDigest.getInstance("SHA-256").digest(isi)); }

    static String heks(byte[] b) { StringBuilder s = new StringBuilder(); for (byte x : b) s.append(String.format("%02x", x)); return s.toString(); }
}
