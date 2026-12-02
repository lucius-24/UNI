package com.example.telemetry;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Iterator;

/** Passive, bounded shape evidence for two explicitly allowed reference keys.
 * Keeps no response, field value, unknown key, path, ID or account information.
 * Nested hits are diagnostic evidence only and are never used as vehicle readings.
 */
final class SocStructure {
    private final String key;
    private final String direct;
    private final int[] nested;
    private final boolean limited, duplicate;
    private final int skippedVehicles;
    private static final String[] TYPES={"ABSENT","NULL","NUMBER","STRING","BOOLEAN","OBJECT","ARRAY","OTHER"};
    private SocStructure(String key,String direct,int[] nested,boolean limited,int skippedVehicles,boolean duplicate) {
        this.key=key;
        this.direct=direct;this.nested=nested.clone();this.limited=limited;
        this.skippedVehicles=skippedVehicles;this.duplicate=duplicate;
    }
    static SocStructure inspect(Object payload) { return inspect(payload,false,"soc"); }
    static SocStructure inspectVehicle(JSONObject payload) { return inspect(payload,true,"soc"); }
    static SocStructure inspectRemainPower(Object payload) { return inspect(payload,false,"remainPower"); }
    static SocStructure duplicate() { return new SocStructure("soc","UNKNOWN",new int[8],false,0,true); }
    private static SocStructure inspect(Object payload,boolean isolateVehicle,String key) {
        JSONObject object=payload instanceof JSONObject?(JSONObject)payload:null;
        String direct=object==null || !object.has(key)?"ABSENT":TYPES[type(object.opt(key))];
        Scan scan=new Scan(isolateVehicle,key);
        scan.walk(payload,0);
        return new SocStructure(key,direct,scan.counts,scan.limited,scan.skipped,false);
    }
    private static int type(Object value) {
        if(value==null || value==JSONObject.NULL) return 1;
        if(value instanceof Number) return 2;
        if(value instanceof String) return 3;
        if(value instanceof Boolean) return 4;
        if(value instanceof JSONObject) return 5;
        if(value instanceof JSONArray) return 6;
        return 7;
    }
    private static final class Scan {
        final int[] counts=new int[8]; final boolean isolate; final String key;
        int containers,entries,skipped; boolean limited;
        Scan(boolean isolate,String key) { this.isolate=isolate;this.key=key; }
        void walk(Object node,int depth) {
            if(limited || !(node instanceof JSONObject || node instanceof JSONArray)) return;
            if(depth>8 || ++containers>512) { limited=true; return; }
            if(node instanceof JSONObject) {
                JSONObject json=(JSONObject)node;
                // Never associate a nested vehicle record with the selected list record.
                if(isolate && depth>0 && json.has("carId")) { skipped++; return; }
                if(depth>0 && json.has(key)) counts[type(json.opt(key))]++;
                Iterator<String> keys=json.keys();
                while(keys.hasNext() && !limited) {
                    if(++entries>4096) { limited=true; break; }
                    walk(json.opt(keys.next()),depth+1);
                }
            } else {
                JSONArray array=(JSONArray)node;
                for(int i=0;i<array.length() && !limited;i++) {
                    if(++entries>4096) { limited=true; break; }
                    walk(array.opt(i),depth+1);
                }
            }
        }
    }
    String diagnostics() {
        if(duplicate) return "soc结构：DUPLICATE_VEHICLE_RECORD；不选择重复记录中的电量结构\n";
        StringBuilder out=new StringBuilder(key+"结构：直接字段="+direct+"；嵌套同名字段类型计数（不含值/路径）：");
        for(int i=1;i<TYPES.length;i++) { if(i>1) out.append('；'); out.append(TYPES[i]).append('=').append(nested[i]); }
        return out.append("；检查截断=").append(limited).append("；跳过嵌套车辆记录=").append(skippedVehicles)
                .append("\n嵌套命中仅作结构证据，不作为电量读数；未检查字符串内部的JSON。\n").toString();
    }
}
