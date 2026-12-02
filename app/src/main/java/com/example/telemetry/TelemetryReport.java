package com.example.telemetry;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/** Fixed schema: arbitrary server text and identifiers never enter display or diagnostics. */
public final class TelemetryReport {
    public enum Status { VALID, MISSING, INVALID, CONFLICT }
    private enum Kind { NUMBER, SWITCH, LOCK, ENGINE, CYCLE, TIME }
    private static final class Spec {
        final String key, label, group, unit; final Kind kind;
        Spec(String key, String label, String group, String unit, Kind kind) {
            this.key=key; this.label=label; this.group=group; this.unit=unit; this.kind=kind;
        }
    }
    private static Spec number(String key, String label, String group, String unit) { return new Spec(key,label,group,unit,Kind.NUMBER); }
    private static Spec state(String key, String label, String group, Kind kind) { return new Spec(key,label,group,"",kind); }
    private static final String[] DOOR_AND_WINDOW_KEYS = {
        "leftFrontDoor", "rightFrontDoor", "leftRearDoor", "rightRearDoor",
        "diverWindow", "passengerWindow", "leftRearWindow", "rightRearWindow"
    };
    private static final String[] TIRE_KEYS = {
        "lfTyrePressure", "rfTyrePressure", "lrTyrePressure", "rrTyrePressure"
    };
    private static final Spec[] SCHEMA = {
        number("totalOdometer","总里程","里程与能源","km"),
        number("remainedOilMile","燃油侧续航（口径待核实）","里程与能源","km"),
        number("fuelLeftover","剩余燃油","里程与能源","L"),
        number("batteryVoltage","电压字段（非电量百分比）","里程与能源","V"),
        number("igniteCumulativeMileage","上次里程","里程与能源","km"),
        number("igniteCumulativeOil","上次油耗（参考）","里程与能源","L"),
        number("lfTyrePressure","左前胎压","胎压","kPa"),
        number("rfTyrePressure","右前胎压","胎压","kPa"),
        number("lrTyrePressure","左后胎压","胎压","kPa"),
        number("rrTyrePressure","右后胎压","胎压","kPa"),
        number("environmentalTemp","环境温度","温度与空调","°C"),
        number("vehicleTemperature","车辆温度","温度与空调","°C"),
        number("engineWaterTemp","发动机水温","温度与空调","°C"),
        state("airStatus","空调状态","温度与空调",Kind.SWITCH),
        state("airRecycleStatus","空调循环状态","温度与空调",Kind.CYCLE),
        state("leftFrontDoor","左前车门","车门与车窗",Kind.SWITCH),
        state("rightFrontDoor","右前车门","车门与车窗",Kind.SWITCH),
        state("leftRearDoor","左后车门","车门与车窗",Kind.SWITCH),
        state("rightRearDoor","右后车门","车门与车窗",Kind.SWITCH),
        state("leftFrontDoorLock","左前门锁","车门与车窗",Kind.LOCK),
        state("rightFrontDoorLock","右前门锁","车门与车窗",Kind.LOCK),
        state("leftRearDoorLock","左后门锁","车门与车窗",Kind.LOCK),
        state("rightRearDoorLock","右后门锁","车门与车窗",Kind.LOCK),
        state("diverWindow","驾驶位车窗","车门与车窗",Kind.SWITCH),
        state("passengerWindow","副驾车窗","车门与车窗",Kind.SWITCH),
        state("leftRearWindow","左后车窗","车门与车窗",Kind.SWITCH),
        state("rightRearWindow","右后车窗","车门与车窗",Kind.SWITCH),
        state("sunroof","天窗","其他状态",Kind.SWITCH),
        state("trunk","后备箱","其他状态",Kind.SWITCH),
        state("hood","引擎盖","其他状态",Kind.SWITCH),
        state("lowBeam","近光灯","其他状态",Kind.SWITCH),
        state("positionLamp","位置灯","其他状态",Kind.SWITCH),
        state("positionLight","示宽灯","其他状态",Kind.SWITCH),
        state("engineStatus","发动机","其他状态",Kind.ENGINE),
        state("ignitionTime","最后点火时间（原始值）","其他状态",Kind.TIME)
    };
    public static final class Field {
        public final String key, label, group;
        public final Status status;
        private final String display;
        Field(Spec spec, Status status, String display) { this.key=spec.key; this.label=spec.label; this.group=spec.group; this.status=status; this.display=display; }
    }
    public final List<Field> fields;
    public final int recognized;
    private final String phevStructure;
    private final String sourceTime;
    private final Status sourceTimeStatus;
    private final String referenceDisplay;
    private TelemetryReport(List<Field> fields, int recognized,String phevStructure,String sourceTime,Status sourceTimeStatus,String referenceDisplay) { this.fields=Collections.unmodifiableList(fields); this.recognized=recognized; this.phevStructure=phevStructure; this.sourceTime=sourceTime;this.sourceTimeStatus=sourceTimeStatus;this.referenceDisplay=referenceDisplay; }
    public static int fieldCount() { return SCHEMA.length; }

    JSONObject cacheFields() throws org.json.JSONException {
        JSONObject values = new JSONObject();
        for (Field field : fields) {
            if (field.status == Status.VALID) values.put(field.key, field.display);
        }
        return values;
    }

    static TelemetryReport fromCache(JSONObject values) {
        List<Field> fields = new ArrayList<>();
        int valid = 0;
        for (Spec spec : SCHEMA) {
            String display = values.optString(spec.key, "");
            boolean present = !display.isEmpty() && display.length() <= 100;
            fields.add(new Field(spec, present ? Status.VALID : Status.MISSING, present ? display : null));
            if (present) valid++;
        }
        return valid == 0 ? null : new TelemetryReport(
                fields, valid, "", "未缓存", Status.MISSING, "");
    }

    public static TelemetryReport parse(JSONObject envelope) {
        Object payload = envelope.has("data") ? envelope.opt("data") : envelope;
        List<Field> fields = new ArrayList<>(); int valid=0;
        for (Spec spec : SCHEMA) {
            Values values = new Values(); collect(payload,spec.key,0,new int[]{0},values);
            Status status = values.conflict ? Status.CONFLICT : !values.present ? Status.MISSING : Status.VALID;
            String display = status == Status.VALID ? format(spec,values.value) : null;
            if (status == Status.VALID && display == null) status=Status.INVALID;
            if (status == Status.VALID) valid++;
            fields.add(new Field(spec,status,display));
        }
        Values time=new Values();collect(payload,"checkTime",0,new int[]{0},time);
        Status timeStatus=time.conflict?Status.CONFLICT:!time.present?Status.MISSING:Status.VALID;
        String timeDisplay=timeStatus==Status.VALID?format(state("checkTime","时间","",Kind.TIME),time.value):null;
        if(timeStatus==Status.VALID && timeDisplay==null) timeStatus=Status.INVALID;
        if(timeDisplay==null) timeDisplay=timeStatus==Status.MISSING?"未返回":timeStatus==Status.CONFLICT?"多处时间冲突，未采用":"格式待核对";
        return new TelemetryReport(fields,valid,PhevSchema.diagnostics(payload),timeDisplay,timeStatus,EnergyReport.inspect(payload).referenceDisplay());
    }
    private static final class Values { boolean present, conflict; Object value; }
    private static void collect(Object node,String key,int depth,int[] visited,Values result) {
        if (depth>12 || ++visited[0]>4096) { result.conflict=true; return; }
        if (node instanceof JSONObject) {
            JSONObject json=(JSONObject)node;
            if (json.has(key) && !json.isNull(key)) {
                Object value=json.opt(key);
                if (result.present && !String.valueOf(result.value).equals(String.valueOf(value))) result.conflict=true;
                else if (!result.present) { result.present=true; result.value=value; }
            }
            Iterator<String> names=json.keys();
            while (names.hasNext()) {
                String name=names.next(); Object value=json.opt(name);
                if (!name.equals(key) && (value instanceof JSONObject || value instanceof JSONArray)) collect(value,key,depth+1,visited,result);
            }
        } else if (node instanceof JSONArray) {
            JSONArray array=(JSONArray)node;
            for(int i=0;i<array.length();i++) collect(array.opt(i),key,depth+1,visited,result);
        }
    }
    private static String format(Spec spec,Object value) {
        if (!(value instanceof String || value instanceof Number || value instanceof Boolean)) return null;
        String text=value.toString().trim();
        if(text.length()>40 || text.isEmpty()) return null;
        if(spec.kind==Kind.NUMBER) {
            String unit=java.util.regex.Pattern.quote(spec.unit);
            if(!text.matches("(?i)[+-]?[0-9]+(?:\\.[0-9]+)?\\s*(?:"+unit+")?")) return null;
            return text+"  [参考单位 "+spec.unit+"]";
        }
        if(spec.kind==Kind.TIME) {
            return text.matches("[0-9][0-9TtZz :./+_-]{5,34}") ? text+"（时间格式待核对）" : null;
        }
        if(spec.kind==Kind.CYCLE) {
            if(text.matches("(?i)1(?:\\.0)?|inside|inner|内循环")) return "内循环（按原版约定）";
            if(text.matches("(?i)[02](?:\\.0)?|outside|outer|外循环")) return "外循环（按原版约定）";
            return null;
        }
        boolean on=text.matches("(?i)1(?:\\.0)?|true|open|开启");
        boolean off=text.matches("(?i)0(?:\\.0)?|false|closed|关闭");
        if(spec.kind==Kind.ENGINE) {
            if(text.matches("[12](?:\\.0)?")) return "发动机运行（按原版约定）";
            if(text.matches("0(?:\\.0)?")) return "发动机未运行（不代表整车下电）";
            return null;
        }
        if(!on && !off) return null;
        if(spec.kind==Kind.LOCK) return (on?"已解锁":"已闭锁")+"（按原版约定）";
        return (on?"开启":"关闭")+"（按原版约定）";
    }
    public String display() {
        return display(true);
    }

    String vehicleDisplay() {
        return display(false);
    }

    public String dashboardValue(String key) {
        for (Field field : fields) {
            if (!field.key.equals(key)) continue;
            if (field.status != Status.VALID) return "—";
            int unitNote = field.display.lastIndexOf("  [参考单位 ");
            if (unitNote >= 0) {
                String reading = field.display.substring(0, unitNote);
                String unit = field.display.substring(unitNote + "  [参考单位 ".length(), field.display.length() - 1);
                if (reading.toLowerCase(java.util.Locale.ROOT).endsWith(unit.toLowerCase(java.util.Locale.ROOT))) {
                    return reading;
                }
                return reading + " " + unit;
            }
            return field.display.replace("（按原版约定）", "");
        }
        return "—";
    }

    public String openingsSummary() {
        int open = 0;
        int unknown = 0;
        for (String key : DOOR_AND_WINDOW_KEYS) {
            String value = dashboardValue(key);
            if ("开启".equals(value)) open++;
            else if (!"关闭".equals(value)) unknown++;
        }
        if (unknown == DOOR_AND_WINDOW_KEYS.length) return "暂无门窗读数";
        if (open == 0 && unknown == 0) return "四门四窗均关闭";
        if (open == 0) return unknown + " 项状态未知";
        if (unknown == 0) return open + " 项开启";
        return open + " 项开启 · " + unknown + " 项未知";
    }

    public String tireSummary() {
        int available = 0;
        for (String key : TIRE_KEYS) {
            if (!"—".equals(dashboardValue(key))) available++;
        }
        if (available == 0) return "暂无胎压读数";
        return available + "/4 轮有读数";
    }

    private String display(boolean showProtocolReference) {
        StringBuilder out=new StringBuilder("已识别字段："+recognized+"/"+fields.size()+"\n基础响应 checkTime 原值："+sourceTime+"\n"); String group="";
        for(Field field:fields) {
            if(!field.group.equals(group)) { group=field.group; out.append('\n').append(group).append('\n'); }
            String value=field.status==Status.VALID?field.display:field.status==Status.MISSING?"未返回":field.status==Status.CONFLICT?"多处值冲突，未采用":"未识别的数值或状态格式";
            if(field.key.equals("engineWaterTemp") && field.status==Status.MISSING) value="本次未返回，不作故障判断";
            out.append(field.label).append("  ").append(value).append('\n');
        }
        if (showProtocolReference) {
            out.append(referenceDisplay)
                    .append("\n本基础源不作为动力电池 SOC、纯电/综合续航或整车 READY 的依据；能源参考源见独立区域，车型兼容待实测。")
                    .append("\n电压不等于电量百分比；燃油侧续航不作为综合续航，发动机状态不作为整车启动状态。");
        }
        return out+"\n参考单位与状态约定来自原版代码，未做单位换算，待实车核对。\n车辆采样时间：未确认；本次读取可能返回云端缓存。\n以上状态不构成车辆已锁好或可安全行驶的确认。";
    }
    public String diagnostics() {
        StringBuilder out=new StringBuilder("字段结构："+recognized+"/"+fields.size()+" 可解析；不含字段值\n");
        for(Field field:fields) out.append(field.key).append('=').append(field.status.name()).append('\n');
        return out.append("基础源时间字段状态=").append(sourceTimeStatus.name()).append('\n').append(phevStructure).toString();
    }
}
