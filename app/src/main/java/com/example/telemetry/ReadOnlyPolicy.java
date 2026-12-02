package com.example.telemetry;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/** The complete network capability set of this MVP. No arbitrary URL entry point. */
public final class ReadOnlyPolicy {
    public enum Operation {
        SMS("POST", "/api/sms/sendAuthcode"),
        LOGIN("POST", "/app2/api/oauth2login/token/stageOne"),
        CARS("GET", "/app2/api/user/cars"),
        CAR_DATA("POST", "/app2/api/car/data"),
        REFRESH("GET", "/cac/api/v1/oauth2/refresh_token"),
        ENERGY_DATA("POST", "/appserver/api/index/getCarData"),
        VEHICLE_PROTOCOL("POST", "/app-apigw/vot-api-server/api/product/getProtocolTypeByCarId"),
        MQTT_CONDITION("GET", "/app-apigw/vot-vrtm-car-condition/api/car/condition/latest/get"),
        TLV_CONDITION("POST", "/app2/api/car/data");
        final String method;
        final String path;
        Operation(String method, String path) { this.method = method; this.path = path; }
        String host() { return this==REFRESH?"incallapi.changan.com.cn":HOST; }
        boolean usesVcsTokenHeader() {
            return this == VEHICLE_PROTOCOL || this == MQTT_CONDITION || this == TLV_CONDITION;
        }
    }
    public static final String HOST = "m.iov.changan.com.cn";
    private ReadOnlyPolicy() {}

    public static String encode(String value) {
        try { return URLEncoder.encode(value, "UTF-8"); }
        catch (java.io.UnsupportedEncodingException impossible) { throw new AssertionError(impossible); }
    }
    public static String form(String... pairs) {
        if (pairs.length % 2 != 0) throw new IllegalArgumentException("Invalid form");
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < pairs.length; i += 2) {
            if (out.length() > 0) out.append('&');
            out.append(encode(pairs[i])).append('=').append(encode(pairs[i + 1]));
        }
        return out.toString();
    }
    public static URI uri(Operation operation, String query) {
        URI uri = URI.create("https://" + operation.host() + operation.path
                + (query == null || query.isEmpty() ? "" : "?" + query));
        requireAllowed(operation.method, uri);
        return uri;
    }
    public static void requireAllowed(String method, URI uri) {
        boolean endpoint = false;
        for (Operation op : Operation.values()) {
            endpoint |= op.method.equals(method) && op.path.equals(uri.getRawPath()) && op.host().equals(uri.getHost());
        }
        if (!"https".equals(uri.getScheme())
                || uri.getPort() != -1 || uri.getUserInfo() != null || uri.getFragment() != null
                || !endpoint || !uri.getRawPath().equals(uri.normalize().getRawPath())) {
            throw new SecurityException("Request outside MVP capabilities");
        }
    }
    public static Map<String, String> headers(boolean login) {
        Map<String, String> result = new LinkedHashMap<>();
        result.put("Accept", "application/json, text/plain, */*");
        result.put("vcs-app-id", "inCall");
        result.put("Connection", "close");
        if (login) result.put("X-Requested-With", "cn.com.changan.cvim");
        return result;
    }
    public static String safeCode(String code) {
        return code != null && code.matches("[0-9]{1,6}|[A-Z_]{1,24}") ? code : "UNSPECIFIED";
    }
}
