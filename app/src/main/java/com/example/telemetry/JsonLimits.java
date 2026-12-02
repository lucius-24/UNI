package com.example.telemetry;

/** Bound nesting before handing untrusted input to Android's recursive JSON parser. */
public final class JsonLimits {
    private JsonLimits() {}
    public static void check(String text) {
        if(text==null || text.length()>1024*1024) throw new IllegalArgumentException("JSON size");
        int depth=0,containers=0; boolean quoted=false,escaped=false;
        for(int i=0;i<text.length();i++) {
            char c=text.charAt(i);
            if(quoted) { if(escaped) escaped=false; else if(c=='\\') escaped=true; else if(c=='"') quoted=false; }
            else if(c=='"') quoted=true;
            else if(c=='{' || c=='[') { if(++depth>24 || ++containers>8192) throw new IllegalArgumentException("JSON complexity"); }
            else if(c=='}' || c==']') { if(--depth<0) throw new IllegalArgumentException("JSON structure"); }
        }
        if(quoted || depth!=0) throw new IllegalArgumentException("JSON structure");
    }
}
