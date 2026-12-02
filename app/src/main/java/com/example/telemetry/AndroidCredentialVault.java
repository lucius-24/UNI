package com.example.telemetry;

import android.content.Context;
import android.util.AtomicFile;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import java.io.*;
import java.security.KeyStore;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;

public final class AndroidCredentialVault {
    private static CredentialVault instance;
    static final String VEHICLE_SESSION_KEY = "garage-vehicle-session-v1";
    private AndroidCredentialVault() {}
    public static synchronized CredentialVault get(Context context) {
        if(instance==null) instance=create(context.getApplicationContext(),"vehicle-session-v1",VEHICLE_SESSION_KEY);
        return instance;
    }
    static CredentialVault create(Context context,String fileName,String alias) {
        File file=new File(context.getNoBackupFilesDir(),fileName+".bin");
        AtomicFile data=new AtomicFile(file),marker=new AtomicFile(new File(context.getNoBackupFilesDir(),fileName+".revoked"));
        CredentialVault.Backend backend=new CredentialVault.Backend() {
            @Override public byte[] read() throws Exception {
                try(InputStream input=data.openRead(); ByteArrayOutputStream out=new ByteArrayOutputStream()) {
                    byte[] buffer=new byte[2048]; int count;
                    while((count=input.read(buffer))!=-1) { if(out.size()+count>66100) throw new IOException("Saved file limit"); out.write(buffer,0,count); }
                    return out.toByteArray();
                } catch(FileNotFoundException missing) { if(file.exists()) throw missing; return null; }
            }
            private void writeAtomic(AtomicFile target,byte[] bytes) throws Exception {
                FileOutputStream output=null;
                try { output=target.startWrite(); output.write(bytes); target.finishWrite(output); }
                catch(Exception failure) { if(output!=null) target.failWrite(output); throw failure; }
            }
            @Override public void write(byte[] bytes) throws Exception { writeAtomic(data,bytes); }
            @Override public void delete() throws Exception { data.delete(); verifyDeleted(data); }
            @Override public boolean revoked() { return marker.getBaseFile().exists() || new File(marker.getBaseFile()+".new").exists() || new File(marker.getBaseFile()+".bak").exists(); }
            @Override public void markRevoked() throws Exception { writeAtomic(marker,new byte[]{1}); }
            @Override public void markValid() throws Exception { marker.delete(); verifyDeleted(marker); }
        };
        CredentialVault.Keys keys=new CredentialVault.Keys() {
            private KeyStore store() throws Exception { KeyStore store=KeyStore.getInstance("AndroidKeyStore"); store.load(null); return store; }
            @Override public SecretKey existing() throws Exception { return (SecretKey)store().getKey(alias,null); }
            @Override public SecretKey create() throws Exception {
                KeyGenerator generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
                generator.init(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
                return generator.generateKey();
            }
            @Override public void delete() throws Exception { KeyStore store=store(); if(store.containsAlias(alias)) store.deleteEntry(alias); if(store.containsAlias(alias)) throw new IOException("Key deletion incomplete"); }
        };
        return new CredentialVault(backend,keys);
    }
    private static void verifyDeleted(AtomicFile atomic) throws IOException {
        File file=atomic.getBaseFile();
        if(file.exists() || new File(file+".new").exists() || new File(file+".bak").exists()) throw new IOException("File deletion incomplete");
    }
    static void selfTest(Context context) throws Exception {
        String name="session-selftest-"+java.util.UUID.randomUUID(),alias=name;
        CredentialVault first=create(context,name,alias);
        try {
            Credentials synthetic=new Credentials("SYNTHETIC_ACCESS_ONLY","SYNTHETIC_REFRESH_ONLY",0);
            if(!first.save(synthetic,first.ticket(),()->true)) throw new IOException("Synthetic save rejected");
            CredentialVault recreated=create(context,name,alias);
            Credentials loaded=recreated.load(recreated.ticket(),()->true);
            if(loaded==null || !loaded.access.equals(synthetic.access) || !loaded.refresh.equals(synthetic.refresh)) throw new IOException("Synthetic restore failed");
            long revoked=recreated.revoke(); recreated.purge(revoked);
            CredentialVault third=create(context,name,alias);
            if(third.load(third.ticket(),()->true)!=null) throw new IOException("Synthetic logout failed");
        } finally {
            try { first.revoke(); } finally { first.purge(first.ticket()); }
            AtomicFile marker=new AtomicFile(new File(context.getNoBackupFilesDir(),name+".revoked")); marker.delete(); verifyDeleted(marker);
        }
    }
}
