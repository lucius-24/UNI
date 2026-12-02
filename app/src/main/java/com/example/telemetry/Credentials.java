package com.example.telemetry;

/** Tokens are deliberately never rendered, logged, or returned by toString(). */
public final class Credentials {
    final String access, refresh;
    public final long expiresAt;
    public Credentials(String access,String refresh,long expiresAt) {
        if(!validToken(access) || (refresh!=null && !refresh.isEmpty() && !validToken(refresh)) || expiresAt<0) throw new IllegalArgumentException("Invalid credentials");
        this.access=access; this.refresh=refresh==null?"":refresh; this.expiresAt=expiresAt;
    }
    public static boolean validToken(String value) {
        return value!=null && !value.trim().isEmpty() && value.length()<=8192 && !value.matches("(?s).*[\\p{Cntrl}].*");
    }
    public boolean canRefresh() { return !refresh.isEmpty(); }
    public boolean expired(long now) { return expiresAt!=0 && now>=expiresAt; }
    @Override public String toString() { return "Credentials[redacted]"; }
}
