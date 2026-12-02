package com.example.telemetry;

import java.io.*;
import java.nio.charset.StandardCharsets;

/** Versioned bounded record: no phone, OTP, PIN, vehicle IDs, or original response body. */
public final class CredentialCodec {
    private CredentialCodec() {}
    public static byte[] encode(Credentials value) throws IOException {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(bytes)) {
            out.writeInt(0x53435331); write(out,value.access); write(out,value.refresh); out.writeLong(value.expiresAt);
        }
        return bytes.toByteArray();
    }
    private static void write(DataOutputStream out,String value) throws IOException {
        java.nio.ByteBuffer encoded=StandardCharsets.UTF_8.newEncoder().onMalformedInput(java.nio.charset.CodingErrorAction.REPORT).encode(java.nio.CharBuffer.wrap(value));
        byte[] bytes=new byte[encoded.remaining()]; encoded.get(bytes);
        if(bytes.length>32768) throw new IOException("Record limit");
        out.writeInt(bytes.length); out.write(bytes);
    }
    public static Credentials decode(byte[] bytes) throws IOException {
        if(bytes.length>66000) throw new IOException("Record limit");
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(bytes))) {
            if(in.readInt()!=0x53435331) throw new IOException("Record version");
            String access=read(in),refresh=read(in); long expiry=in.readLong();
            if(in.available()!=0) throw new IOException("Trailing bytes");
            try { return new Credentials(access,refresh,expiry); }
            catch(IllegalArgumentException invalid) { throw new IOException("Invalid saved record"); }
        }
    }
    private static String read(DataInputStream in) throws IOException {
        int size=in.readInt(); if(size<0 || size>32768 || size>in.available()) throw new IOException("Record field size");
        byte[] bytes=new byte[size]; in.readFully(bytes);
        try { return StandardCharsets.UTF_8.newDecoder().onMalformedInput(java.nio.charset.CodingErrorAction.REPORT).decode(java.nio.ByteBuffer.wrap(bytes)).toString(); }
        catch(java.nio.charset.CharacterCodingException invalid) { throw new IOException("Record text"); }
    }
}
