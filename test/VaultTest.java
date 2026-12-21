package com.scalesync.app.storage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Checks that a backup opens with its password only. */
public class VaultTest {
    static int n;
    static void ok(boolean b, String what) { if (!b) throw new AssertionError(what); n++; System.out.println("ok   " + what); }
    static String error(byte[] f, String p) { try { Vault.open(f, p.toCharArray()); return "opened"; } catch (IOException e) { return e.getClass().getSimpleName(); } }

    public static void main(String[] a) throws IOException {
        String text = "{\"key\":\"not-a-real-key\",\"note\":\"70,0 kg \u00b7 \u00e9\"}", pass = "p\u00e4ssword 1";
        byte[] f = Vault.lock(text, pass.toCharArray());
        ok(Vault.open(f, pass.toCharArray()).equals(text), "a backup opens with its password");
        ok(!new String(f, StandardCharsets.ISO_8859_1).contains("not-a-real-key"), "the key is not readable in the file");
        ok(!Arrays.equals(f, Vault.lock(text, pass.toCharArray())), "no two backups are the same");
        ok(error(f, "password 1").equals("WrongPassword"), "a wrong password is refused");
        byte[] bad = f.clone(); bad[bad.length - 20] ^= 1;
        ok(error(bad, pass).equals("WrongPassword"), "a changed file is refused");
        ok(error(Arrays.copyOf(f, f.length - 1), pass).equals("WrongPassword"), "a cut off file is refused");
        ok(error(new byte[0], pass).equals("IOException") && error(new byte[500], pass).equals("IOException"), "another file is refused");
        System.out.println(n + " checks passed");
    }
}
