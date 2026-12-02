package com.example.telemetry;

import org.json.JSONObject;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** UNI H5's twelve fixed fields plus one separately identified external reference.
 * remainPower source: bilibiligta/changan-qiyuan, commit
 * 6dcb9aecd518cd75c2ea02538d6cda947e107d4b, const.py (not UNI-K proof).
 */
public final class EnergyReport {
    public enum Status { VALID, MISSING, INVALID }
    private static final String[] KEYS={"soc","remainedPowerMile","batteryChargeStatus","totalVoltage","totalCurrent","chargDeltMins","powerLineStatus","batteryheatingStatus","acChargeGunConnectionState","dcDhargeGunConnectionState","chargeDisplayStatus","checkTime","remainPower"};
    private static final String[] LABELS={"动力电池电量","电能侧续航","充电状态","能源接口电压","能源接口电流（保留符号）","预计充满剩余时间","充电连接状态","电池加热状态","交流枪连接状态","直流枪连接状态","充电显示状态","接口数据时间原值","remainPower 电量参考值（车型口径待核实）"};
    private static final String[] UNITS={"%","km","","V","A","分钟","","","","","","","%（参考单位待核实）"};
    public static final class Field {
        public final String key,label; public final Status status; private final String display;
        Field(int index,Status status,String display) { this.key=KEYS[index];this.label=LABELS[index];this.status=status;this.display=display; }
    }
    public final List<Field> fields;
    public final int recognized;
    private final String payloadKind;
    private final SocStructure socStructure;
    private final SocStructure remainPowerStructure;
    private final String percentEvidence;
    private EnergyReport(List<Field> fields,int recognized,String payloadKind,SocStructure socStructure,SocStructure remainPowerStructure,String percentEvidence) { this.fields=Collections.unmodifiableList(fields);this.recognized=recognized;this.payloadKind=payloadKind;this.socStructure=socStructure;this.remainPowerStructure=remainPowerStructure;this.percentEvidence=percentEvidence; }
    public static int fieldCount() { return KEYS.length; }
    public String pureElectricRange() {
        for (Field field : fields) {
            if (field.key.equals("remainedPowerMile") && field.status == Status.VALID) {
                return field.display;
            }
        }
        return "—";
    }

    String reportedSocPercent() {
        Field soc = fields.get(0);
        return soc.status == Status.VALID ? soc.display.substring(0, soc.display.length() - 2) : null;
    }

    static String validatedSocPercent(Object raw) {
        String display = format(0, raw);
        return display == null ? null : display.substring(0, display.length() - 2);
    }
    public boolean hasEnergyData() {
        for(Field field:fields) if(!field.key.equals("checkTime") && field.status==Status.VALID) return true;
        return false;
    }
    public static EnergyReport parse(JSONObject envelope) { return inspect(envelope.has("data")?envelope.opt("data"):envelope); }
    static EnergyReport inspect(Object payload) {
        JSONObject data=payload instanceof JSONObject?(JSONObject)payload:null;
        List<Field> fields=new ArrayList<>();int recognized=0;
        for(int i=0;i<KEYS.length;i++) {
            Object value=data==null?null:data.opt(KEYS[i]);
            Status status=value==null || value==JSONObject.NULL?Status.MISSING:Status.VALID;
            String display=status==Status.VALID?format(i,value):null;
            if(status==Status.VALID && display==null) status=Status.INVALID;
            if(status==Status.VALID) recognized++;
            fields.add(new Field(i,status,display));
        }
        String evidence=percentEvidence("soc",data==null?null:data.opt("soc"))+percentEvidence("remainPower",data==null?null:data.opt("remainPower"));
        return new EnergyReport(fields,recognized,data!=null?"OBJECT":payload instanceof org.json.JSONArray?"ARRAY":payload==null || payload==JSONObject.NULL?"EMPTY":"OTHER",SocStructure.inspect(payload),SocStructure.inspectRemainPower(payload),evidence);
    }
    /** Fixed categories only: never retain the numeric literal, arbitrary keys or input object. */
    private static String percentEvidence(String key,Object value) {
        String prefix=key+"数值校验（不含值）：";
        if(value==null || value==JSONObject.NULL) return prefix+"原因=MISSING\n";
        if(!(value instanceof Number || value instanceof String)) return prefix+"原因=UNSUPPORTED_TYPE\n";
        String text=value.toString().trim();
        if(text.length()>40 || text.isEmpty()) return prefix+"原因=TEXT_LENGTH_OR_EMPTY\n";
        boolean plain=text.matches("[+-]?[0-9]+(?:\\.[0-9]+)?");
        // Exponents are inspected only to explain rejection; they are NOT accepted as readings.
        if(!text.matches("[+-]?[0-9]+(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]{1,3})?")) return prefix+"原因=NOT_BOUNDED_DECIMAL\n";
        BigDecimal number;
        try { number=new BigDecimal(text); } catch(NumberFormatException error) { return prefix+"原因=NOT_BOUNDED_DECIMAL\n"; }
        BigDecimal absolute=number.abs();
        String band=absolute.compareTo(new BigDecimal("100"))<=0?"LE_100":absolute.compareTo(new BigDecimal("1000"))<=0?"GT_100_LE_1000":absolute.compareTo(new BigDecimal("10000"))<=0?"GT_1000_LE_10000":absolute.compareTo(new BigDecimal("10000000"))<=0?"GT_10000_LE_10000000":"GT_10000000";
        String reason=!plain?"NOT_PLAIN_DECIMAL":absolute.compareTo(new BigDecimal("10000000"))>0?"ABSOLUTE_LIMIT":number.signum()<0?"BELOW_ZERO":number.compareTo(new BigDecimal("100"))>0?"ABOVE_100":"ACCEPTED";
        return prefix+"原因="+reason+"；符号="+(number.signum()<0?"NEGATIVE":number.signum()==0?"ZERO":"POSITIVE")+"；绝对值范围="+band+"；数学形式="+(number.stripTrailingZeros().scale()>0?"FRACTIONAL":"INTEGER")+"；表示法="+(plain?"PLAIN":"EXPONENT")+"\n";
    }
    private static String format(int index,Object value) {
        if(!(value instanceof Number || value instanceof String)) return null;
        String text=value.toString().trim();if(text.length()>40 || text.isEmpty()) return null;
        if(index==11) return text.matches("[0-9][0-9TtZz :./+_-]{5,34}")?text+"（时区与新鲜度待核对）":null;
        if(!text.matches("[+-]?[0-9]+(?:\\.[0-9]+)?")) return null;
        BigDecimal number=new BigDecimal(text);
        if(number.abs().compareTo(new BigDecimal("10000000"))>0 || (index!=4 && number.signum()<0)) return null;
        if((index==0 || index==12) && number.compareTo(new BigDecimal("100"))>0) return null;
        String numeric=number.stripTrailingZeros().toPlainString();
        if(!UNITS[index].isEmpty()) return numeric+" "+UNITS[index];
        if(number.stripTrailingZeros().scale()>0 || number.compareTo(new BigDecimal("255"))>0) return null;
        int code=number.intValue();
        if(index==2) {
            String label;
            switch(code) {
                case 0:label="未指示正在充电（需结合连接状态）";break;
                case 1:label="充电中（交流/直流需结合连接状态）";break;
                case 2:label="已充满";break;
                case 3:label="充电已结束";break;
                case 5:label="预约充电等待中";break;
                case 6:label="低温加热状态";break;
                case 7:label="充电连接异常状态";break;
                case 8:label="放电枪连接状态";break;
                case 9:label="对外放电状态";break;
                default:return "编码 "+code+"（含义未确认）";
            }
            return label+" [编码 "+code+"]";
        }
        // Preserve raw codes rather than inventing this car's connection/heating semantics.
        return "编码 "+code+"（车型含义待核对）";
    }
    public String display() {
        StringBuilder out=new StringBuilder("引力域包内 H5 能源页参考数据\nUNI-K iDD 兼容性与状态含义待实测\n可解析字段："+recognized+"/"+fields.size()+"\n");
        for(Field field:fields) out.append(field.label).append("  ").append(field.status==Status.VALID?field.display:field.status==Status.MISSING?"未返回":"格式/数值待适配").append('\n');
        return out+"\n"+percentEvidence+"范围分类只解释校验结果，不能据此确定单位、缩放比例或无效占位编码；超界值不显示为百分比。\nremainPower 来自第三方启源客户端的字段定义，尚未证明是 UNI-K 的 SOC；与 soc 独立显示、不合并、不换算。\n保留接口原始 SOC，不采用原页将 99% 显示成 100% 的修饰。\n缺失值不补零；不推算综合续航或整车 READY。两路数据分别读取，不能视为同一采样时刻。";
    }
    String referenceDisplay() {
        Field field=fields.get(12);
        return field.status==Status.VALID?"\n基础响应附带的外部协议参考项\n"+field.label+"  "+field.display+"\n此字段的 UNI-K 含义尚未确认，不作为已核实的 SOC。\n":"";
    }
    public String diagnostics() {
        StringBuilder out=new StringBuilder("能源字段结构（包内12项＋外部参考1项）："+recognized+"/"+fields.size()+" 可解析；不含值；载荷类型="+payloadKind+"\n");
        for(Field field:fields) out.append(field.key).append('=').append(field.status.name()).append('\n');
        return out.append(socStructure.diagnostics()).append("外部协议参考字段（UNI-K 语义未确认）：\n").append(remainPowerStructure.diagnostics()).append(percentEvidence).append("范围分类不证明单位、缩放或占位码含义；不自动换算。\n").toString();
    }
}
