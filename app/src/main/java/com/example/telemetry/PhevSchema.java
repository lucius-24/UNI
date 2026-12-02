package com.example.telemetry;

/** UNI profile with explicitly separated package-derived and external references. */
public final class PhevSchema {
    public static final String PROFILE="UNI-K iDD · 2022 尊贵型（用户提供）";
    private PhevSchema() {}
    static String diagnostics(Object payload) {
        return "基础响应能源字段检查（不代表已调用独立能源接口）：\n"
                +EnergyReport.inspect(payload).diagnostics();
    }
}
