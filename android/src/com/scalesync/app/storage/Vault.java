package com.scalesync.app.storage;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/** Locks text with a password: PBKDF2, then AES-256-GCM, which also notices any change to the file. No Android code. */
public final class Vault {
    private static final byte[] MAGIC = "SCALESYNC-BACKUP-1\n".getBytes(StandardCharsets.US_ASCII);
    private static final int SALT = 16, IV = 12, TAG = 16, ROUNDS = 600000;

    /** The password is wrong, or the file was changed: the two look the same. */
    public static final class WrongPassword extends IOException {
        WrongPassword() { super("Wrong password, or the file is damaged."); }
    }

    private Vault() { }

    /** File: MAGIC, salt, iv, encrypted text with its tag. Slow on purpose; not on the main thread. */
    public static byte[] lock(String text, char[] password) throws IOException {
        byte[] salt = new byte[SALT], iv = new byte[IV];
        SecureRandom r = new SecureRandom();
        r.nextBytes(salt);
        r.nextBytes(iv);
        try {
            byte[] secret = cipher(Cipher.ENCRYPT_MODE, password, salt, iv).doFinal(text.getBytes(StandardCharsets.UTF_8));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            out.write(MAGIC);
            out.write(salt);
            out.write(iv);
            out.write(secret);
            return out.toByteArray();
        } catch (GeneralSecurityException e) { throw new IOException("Could not lock the backup.", e); }
    }

    public static String open(byte[] file, char[] password) throws IOException {
        int start = MAGIC.length + SALT + IV;
        if (file.length < start + TAG || !Arrays.equals(Arrays.copyOf(file, MAGIC.length), MAGIC)) throw new IOException("This is not a Body+ Bluetooth Sync backup.");
        byte[] salt = Arrays.copyOfRange(file, MAGIC.length, MAGIC.length + SALT), iv = Arrays.copyOfRange(file, MAGIC.length + SALT, start);
        try {
            return new String(cipher(Cipher.DECRYPT_MODE, password, salt, iv).doFinal(file, start, file.length - start), StandardCharsets.UTF_8);
        } catch (AEADBadTagException e) { throw new WrongPassword();
        } catch (GeneralSecurityException e) { throw new IOException("Could not open the backup.", e); }
    }

    private static Cipher cipher(int mode, char[] password, byte[] salt, byte[] iv) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(password, salt, ROUNDS, 256);
        byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        spec.clearPassword();
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(TAG * 8, iv));
        c.updateAAD(MAGIC);
        return c;
    }
}
