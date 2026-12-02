package com.example.telemetry;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Ciphertext-only record. No fallback branch exists. */
public final class VaultRecord {
    private static final byte[] MAGIC = {'S', 'V', '0', '1'};
    private static final byte[] AAD = "safe-vehicle-mvp/selftest/v1".getBytes(java.nio.charset.StandardCharsets.UTF_8);
    private VaultRecord() {}
    public static byte[] encrypt(SecretKey key, byte[] plaintext) throws GeneralSecurityException {
        return encrypt(key,plaintext,AAD);
    }
    static byte[] encrypt(SecretKey key,byte[] plaintext,byte[] aad) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key);
        cipher.updateAAD(aad);
        byte[] iv = cipher.getIV();
        byte[] encrypted = cipher.doFinal(plaintext);
        if (iv.length != 12) throw new GeneralSecurityException("Unsupported IV size");
        return ByteBuffer.allocate(4 + 12 + encrypted.length).put(MAGIC).put(iv).put(encrypted).array();
    }
    public static byte[] decrypt(SecretKey key, byte[] record) throws GeneralSecurityException {
        return decrypt(key,record,AAD);
    }
    static byte[] decrypt(SecretKey key,byte[] record,byte[] aad) throws GeneralSecurityException {
        if (record.length < 32 || !Arrays.equals(MAGIC, Arrays.copyOf(record, 4))) {
            throw new GeneralSecurityException("Invalid record");
        }
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, record, 4, 12));
        cipher.updateAAD(aad);
        return cipher.doFinal(record, 16, record.length - 16);
    }
}
