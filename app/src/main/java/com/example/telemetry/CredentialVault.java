package com.example.telemetry;

import java.util.Arrays;
import java.util.function.BooleanSupplier;
import javax.crypto.SecretKey;

/** Crypto outside commit lock; a durable revocation marker fences late writes after logout. */
public final class CredentialVault {
    public interface Backend {
        byte[] read() throws Exception;
        void write(byte[] bytes) throws Exception;
        void delete() throws Exception;
        boolean revoked() throws Exception;
        void markRevoked() throws Exception;
        void markValid() throws Exception;
    }
    public interface Keys {
        SecretKey existing() throws Exception;
        SecretKey create() throws Exception;
        void delete() throws Exception;
    }
    private static final byte[] AAD="safe-vehicle/persistent-session/v1".getBytes(java.nio.charset.StandardCharsets.UTF_8);
    private final Backend backend; private final Keys keys;
    private final Object operationLock=new Object(),commitLock=new Object();
    private volatile long generation;
    private volatile boolean memoryRevoked;
    public CredentialVault(Backend backend,Keys keys) { this.backend=backend; this.keys=keys; }
    public long ticket() { return generation; }
    public long beginWrite() { synchronized(commitLock) { return ++generation; } }
    private boolean live(long ticket,BooleanSupplier active) { return ticket==generation && active.getAsBoolean(); }
    public boolean save(Credentials credentials,long ticket,BooleanSupplier active) throws Exception {
        synchronized(operationLock) {
            if(!live(ticket,active)) return false;
            byte[] plain=CredentialCodec.encode(credentials);
            try {
                if(memoryRevoked || backend.revoked()) keys.delete();
                SecretKey key=keys.existing(); if(key==null) key=keys.create();
                byte[] ciphertext=VaultRecord.encrypt(key,plain,AAD);
                byte[] verified=VaultRecord.decrypt(key,ciphertext,AAD);
                try { if(!Arrays.equals(plain,verified)) throw new java.security.GeneralSecurityException("Roundtrip failed"); }
                finally { Arrays.fill(verified,(byte)0); }
                synchronized(commitLock) {
                    if(!live(ticket,active)) return false;
                    backend.write(ciphertext);
                }
                byte[] disk=backend.read();
                if(disk==null || !Arrays.equals(disk,ciphertext)) throw new java.io.IOException("Saved ciphertext mismatch");
                synchronized(commitLock) {
                    if(!live(ticket,active)) return false;
                    backend.markValid(); memoryRevoked=false;
                    return true;
                }
            } catch(Exception failure) {
                if(live(ticket,active)) { try { revoke(); } finally { purge(ticket()); } }
                throw new java.io.IOException("Encrypted save unavailable");
            } finally { Arrays.fill(plain,(byte)0); }
        }
    }
    public Credentials load(long ticket,BooleanSupplier active) throws Exception {
        synchronized(operationLock) {
            if(!live(ticket,active)) return null;
            try {
                if(memoryRevoked || backend.revoked()) { purge(ticket); return null; }
                byte[] disk=backend.read(); if(disk==null) return null;
                if(disk.length>66100) throw new java.io.IOException("Encrypted record limit");
                SecretKey key=keys.existing(); if(key==null) throw new java.security.GeneralSecurityException("Saved key absent");
                byte[] plain=VaultRecord.decrypt(key,disk,AAD);
                try { Credentials value=CredentialCodec.decode(plain); return live(ticket,active)?value:null; }
                finally { Arrays.fill(plain,(byte)0); }
            } catch(Exception failure) {
                if(live(ticket,active)) { try { revoke(); } finally { purge(ticket()); } }
                throw new java.io.IOException("Saved credentials unavailable");
            }
        }
    }
    /** Small marker write only; no Keystore operation on the UI thread. */
    public long revoke() throws Exception {
        synchronized(commitLock) { generation++; memoryRevoked=true; backend.markRevoked(); return generation; }
    }
    public void purge(long ticket) throws Exception {
        synchronized(operationLock) {
            synchronized(commitLock) { if(ticket!=generation) return; backend.delete(); }
            keys.delete();
        }
    }
}
