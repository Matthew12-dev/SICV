package com.demo.VulnTrack;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.*;
import java.util.*;

public final class PasswordHash {
    private PasswordHash() {
    }

    public static String crear(char[] clave) {
        if (clave == null || clave.length < 12 || clave.length > 128)
            throw new IllegalArgumentException("La contraseña debe tener entre 12 y 128 caracteres.");
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        return "pbkdf2-sha256$600000$" + Base64.getEncoder().encodeToString(salt) + "$" + Base64.getEncoder().encodeToString(derivar(clave, salt, 600000));
    }

    public static boolean verificar(char[] clave, String hash) {
        try {
            String[] p = hash.split("\\$");
            int n = Integer.parseInt(p[1]);
            if (!p[0].equals("pbkdf2-sha256") || n < 100000 || n > 2000000) return false;
            return MessageDigest.isEqual(Base64.getDecoder().decode(p[3]), derivar(clave, Base64.getDecoder().decode(p[2]), n));
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private static byte[] derivar(char[] clave, byte[] salt, int n) {
        PBEKeySpec spec = new PBEKeySpec(clave, salt, n, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        } finally {
            spec.clearPassword();
        }
    }
}
