package com.example.telemetry;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import javax.net.ssl.HttpsURLConnection;

public final class ReadOnlyApi {
    public interface Transport {
        Response call(ReadOnlyPolicy.Operation operation, String query, String body) throws Exception;
        default Response call(ReadOnlyPolicy.Operation operation, String query, String body, BooleanSupplier active) throws Exception {
            requireActive(active);
            return call(operation, query, body);
        }
        default Response call(ReadOnlyPolicy.Operation operation, String query, String body, BooleanSupplier active, String token) throws Exception {
            return call(operation, query, body, active);
        }
    }
    public static final class Response {
        final int status; final String body;
        public Response(int status, String body) { this.status = status; this.body = body; }
    }
    public static final class ApiFailure extends Exception {
        public final String operation; public final int status; public final String code;
        public final boolean rateLimited;
        public final String schemaDiagnostic;
        ApiFailure(String operation, int status, String code) {
            this(operation,status,code,status==429);
        }
        ApiFailure(String operation, int status, String code, boolean rateLimited) {
            this(operation,status,code,rateLimited,null);
        }
        private ApiFailure(String operation,int status,String code,boolean rateLimited,String schemaDiagnostic) {
            super("API request unsuccessful"); this.operation = operation; this.status = status; this.code = ReadOnlyPolicy.safeCode(code);
            this.rateLimited=rateLimited;
            this.schemaDiagnostic=schemaDiagnostic;
        }
        ApiFailure withSchema(TelemetryReport report) { return new ApiFailure(operation,status,code,rateLimited,report.diagnostics()); }
        ApiFailure withEnergy(EnergyReport report) { return new ApiFailure(operation,status,code,rateLimited,report.diagnostics()); }
    }
    public static final class PlatformTransport implements Transport {
        interface ConnectionFactory { HttpsURLConnection open(URI uri) throws Exception; }
        private final ConnectionFactory factory;
        public PlatformTransport() { this(uri -> (HttpsURLConnection) uri.toURL().openConnection(java.net.Proxy.NO_PROXY)); }
        PlatformTransport(ConnectionFactory factory) { this.factory=factory; }
        private volatile HttpsURLConnection active;
        public void cancel() { HttpsURLConnection c = active; if (c != null) c.disconnect(); }
        @Override public Response call(ReadOnlyPolicy.Operation operation, String query, String body) throws Exception {
            return call(operation, query, body, () -> true);
        }
        @Override public Response call(ReadOnlyPolicy.Operation operation, String query, String body, BooleanSupplier live) throws Exception {
            return call(operation, query, body, live, null);
        }
        @Override public Response call(ReadOnlyPolicy.Operation operation, String query, String body, BooleanSupplier live, String token) throws Exception {
            requireActive(live);
            if (operation.usesVcsTokenHeader() && !Credentials.validToken(token)) {
                throw new IllegalArgumentException("Vehicle session required");
            }
            URI uri = ReadOnlyPolicy.uri(operation, query);
            HttpsURLConnection connection = factory.open(uri);
            active = connection;
            try {
                connection.setInstanceFollowRedirects(false);
                connection.setConnectTimeout(15000); connection.setReadTimeout(20000);
                connection.setRequestMethod(operation.method);
                connection.setUseCaches(false);
                for (Map.Entry<String,String> h : (operation==ReadOnlyPolicy.Operation.REFRESH || operation==ReadOnlyPolicy.Operation.ENERGY_DATA?java.util.Collections.<String,String>emptyMap():ReadOnlyPolicy.headers(operation != ReadOnlyPolicy.Operation.SMS && !operation.usesVcsTokenHeader())).entrySet()) {
                    connection.setRequestProperty(h.getKey(), h.getValue());
                }
                if (operation.usesVcsTokenHeader()) {
                    connection.setRequestProperty("X-VCS-User-Token", token);
                    connection.setRequestProperty("Language", "zh_CN");
                    connection.setRequestProperty("Request-Id", java.util.UUID.randomUUID().toString());
                }
                if ("POST".equals(operation.method)) {
                    // VehicleInfoService uses POST with URL parameters and an empty body.
                    byte[] bytes = body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8);
                    connection.setDoOutput(true);
                    if (body != null) {
                        String contentType = operation == ReadOnlyPolicy.Operation.VEHICLE_PROTOCOL ? "application/json; charset=UTF-8"
                                : operation == ReadOnlyPolicy.Operation.ENERGY_DATA ? "application/x-www-form-urlencoded; charset=UTF-8"
                                : "application/x-www-form-urlencoded";
                        connection.setRequestProperty("Content-Type", contentType);
                    }
                    connection.setFixedLengthStreamingMode(bytes.length);
                    requireActive(live);
                    try (java.io.OutputStream stream = connection.getOutputStream()) { stream.write(bytes); }
                }
                requireActive(live);
                int status = connection.getResponseCode();
                // Never follow a redirect with an account token in the URL.
                if (status >= 300 && status < 400) return new Response(status, "{}");
                InputStream input = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
                return new Response(status, readBounded(input));
            } finally { active = null; connection.disconnect(); }
        }
        private static String readBounded(InputStream input) throws Exception {
            if (input == null) return "";
            try (InputStream source = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096]; int count;
                while ((count = source.read(buffer)) != -1) {
                    if (out.size() + count > 1024 * 1024) throw new java.io.IOException("Response limit");
                    out.write(buffer, 0, count);
                }
                return out.toString(StandardCharsets.UTF_8.name());
            }
        }
    }
    private final Transport transport;
    private final int[] attempts=new int[ReadOnlyPolicy.Operation.values().length];
    private final int[] statuses=new int[attempts.length];
    public ReadOnlyApi(Transport transport) { this.transport = transport; }
    private static void requireActive(BooleanSupplier active) {
        if (!active.getAsBoolean()) throw new java.util.concurrent.CancellationException("Session cancelled");
    }
    private JSONObject request(ReadOnlyPolicy.Operation operation, String query, String body, BooleanSupplier active) throws Exception {
        return request(operation, query, body, active, null);
    }
    private JSONObject request(ReadOnlyPolicy.Operation operation, String query, String body, BooleanSupplier active, String token) throws Exception {
        requireActive(active);
        synchronized(this) { attempts[operation.ordinal()]++; statuses[operation.ordinal()]=0; }
        Response response = transport.call(operation, query, body, active, token);
        requireActive(active);
        synchronized(this) { statuses[operation.ordinal()]=response.status; }
        if(response.status==429) throw new ApiFailure(operation.name(),429,"RATE_LIMITED");
        JSONObject object;
        try { JsonLimits.check(response.body); object = new JSONObject(response.body); }
        catch (Exception malformed) { throw new ApiFailure(operation.name(), response.status, "UNPARSED"); }
        if (response.status < 200 || response.status >= 300) {
            throw failure(operation.name(),response.status,object);
        }
        if(Boolean.FALSE.equals(object.opt("success"))) throw failure(operation.name(),response.status,object);
        return object;
    }
    private static ApiFailure failure(String operation,int status,JSONObject object) {
        String message=find(object,"message","msg","error_description").toLowerCase(java.util.Locale.ROOT);
        boolean limited=status==429 || message.contains("频繁") || message.contains("too many") || message.contains("rate limit")
                || (message.contains("次数") && (message.contains("超") || message.contains("限制")));
        return new ApiFailure(operation,status,find(object,"code","status_code","statusCode"),limited);
    }
    public synchronized String diagnostics() {
        StringBuilder out=new StringBuilder("本页面请求尝试（不代表服务器计费次数）：\n");
        for(ReadOnlyPolicy.Operation op:ReadOnlyPolicy.Operation.values()) out.append(op.name()).append('=').append(attempts[op.ordinal()])
                .append("；最近HTTP=").append(statuses[op.ordinal()]).append('\n');
        return out.toString();
    }
    public void sendCode(String phone) throws Exception {
        sendCode(phone, () -> true);
    }
    public void sendCode(String phone, BooleanSupplier active) throws Exception {
        validatePhone(phone);
        JSONObject data = request(ReadOnlyPolicy.Operation.SMS, null, ReadOnlyPolicy.form("phone", phone), active);
        String code = find(data, "code", "status_code", "statusCode");
        if (!data.optBoolean("success", false) && !code.matches("0|200|00000|000000")) {
            throw failure("SMS",200,data);
        }
    }
    public String login(String phone, String code) throws Exception {
        return login(phone, code, () -> true);
    }
    public String login(String phone, String code, BooleanSupplier active) throws Exception {
        return loginCredentials(phone,code,active).access;
    }
    public Credentials loginCredentials(String phone,String code,BooleanSupplier active) throws Exception {
        validatePhone(phone);
        if (code == null || !code.matches("[0-9]{4,8}")) throw new IllegalArgumentException("Invalid OTP");
        JSONObject data = request(ReadOnlyPolicy.Operation.LOGIN, null, ReadOnlyPolicy.form("mobile", phone, "vercode", code), active);
        return parseCredentials(data,null,"LOGIN",System.currentTimeMillis());
    }
    public Credentials refresh(Credentials old,BooleanSupplier active) throws Exception {
        if(old==null || !old.canRefresh()) throw new IllegalStateException("Refresh credential absent");
        JSONObject data=request(ReadOnlyPolicy.Operation.REFRESH,ReadOnlyPolicy.form("client_id",ProtocolConfig.CLIENT_ID,"refresh_token",old.refresh),null,active);
        return parseCredentials(data,old,"REFRESH",System.currentTimeMillis());
    }
    static Credentials parseCredentials(JSONObject data,Credentials old,String operation,long now) throws ApiFailure {
        String access=find(data,"access_token","accessToken"),refresh=find(data,"refresh_token","refreshToken");
        if(!Credentials.validToken(access) || (!refresh.isEmpty() && !Credentials.validToken(refresh))) throw failure(operation,200,data);
        if(refresh.isEmpty() && old!=null) refresh=old.refresh;
        long expiry=0; String seconds=find(data,"expires_in","expiresIn");
        if(seconds.matches("[0-9]{1,8}")) {
            long lifetime=Long.parseLong(seconds);
            if(lifetime>0 && lifetime<=31536000 && now>=0 && now<Long.MAX_VALUE-lifetime*1000) expiry=now+lifetime*1000;
        }
        return new Credentials(access,refresh,expiry);
    }
    public String carData(String token) throws Exception {
        return carData(token, () -> true);
    }
    public String carData(String token, BooleanSupplier active) throws Exception {
        java.util.List<Vehicle> vehicles=listVehicles(token,active);
        return readVehicle(token,vehicles.get(0),active).display();
    }
    public static final class Vehicle {
        private final String id;
        private final String vin;
        private final int ordinal;
        private final SocStructure socStructure;
        public final String label;
        private Protocol protocol;
        private Vehicle(String id, String vin, int ordinal, SocStructure socStructure) {
            this.id=id;
            this.vin=vin;
            this.ordinal=ordinal;
            this.socStructure=socStructure;
            String tail=id.substring(Math.max(0,id.length()-4));
            label="车辆 "+ordinal+" · 标识尾号 "+(tail.matches("[A-Za-z0-9_-]{1,4}")?tail:"已隐藏");
        }
        String structureDiagnostics() { return "当前选择车辆的列表记录（列表结构，不是实时车况）：\n"+socStructure.diagnostics(); }
        String vehicleId() { return id; }
        boolean hasVin() { return vin != null; }
        Protocol cachedProtocol() { return protocol; }
    }
    enum Protocol { TLV, MQTT, UNKNOWN }
    public java.util.List<Vehicle> listVehicles(String token,BooleanSupplier active) throws Exception {
        if (token == null || token.isEmpty()) throw new IllegalStateException("Session required");
        JSONObject cars = request(ReadOnlyPolicy.Operation.CARS, ReadOnlyPolicy.form("type", "0", "token", token), null, active);
        java.util.List<Vehicle> vehicles=parseVehicles(cars);
        if(vehicles.isEmpty()) throw failure("CARS",200,cars);
        return vehicles;
    }
    public static final class Batch {
        public final java.util.List<Vehicle> vehicles;
        public final TelemetryReport report;
        public final int selected;
        Batch(java.util.List<Vehicle> vehicles,TelemetryReport report,int selected) { this.vehicles=vehicles; this.report=report; this.selected=selected; }
    }
    public Batch readBatch(String token,java.util.List<Vehicle> cached,int selected,BooleanSupplier active,Runnable beforeRead) throws Exception {
        requireActive(active);
        boolean loading=cached==null || cached.isEmpty();
        java.util.List<Vehicle> list=loading?listVehicles(token,active):cached;
        // A single-car account needs no picker; multiple cars require an explicit next read.
        if(loading && list.size()>1) return new Batch(list,null,-1);
        int index=list.size()==1?0:selected;
        if(index<0 || index>=list.size()) throw new IllegalStateException("Selection required");
        requireActive(active); beforeRead.run();
        return new Batch(list,readVehicle(token,list.get(index),active),index);
    }
    public static final class EnergyBatch {
        public final java.util.List<Vehicle> vehicles; public final EnergyReport report; public final int selected;
        EnergyBatch(java.util.List<Vehicle> vehicles,EnergyReport report,int selected) { this.vehicles=vehicles;this.report=report;this.selected=selected; }
    }
    public EnergyBatch readEnergyBatch(String token,java.util.List<Vehicle> cached,int selected,BooleanSupplier active,Runnable beforeRead) throws Exception {
        requireActive(active);
        boolean loading=cached==null || cached.isEmpty();
        java.util.List<Vehicle> list=loading?listVehicles(token,active):cached;
        if(loading && list.size()>1) return new EnergyBatch(list,null,-1);
        int index=list.size()==1?0:selected;
        if(index<0 || index>=list.size()) throw new IllegalStateException("Selection required");
        requireActive(active); beforeRead.run();
        return new EnergyBatch(list,readEnergy(token,list.get(index),active),index);
    }
    static final class SourceResult<T> {
        private final T report;
        private final long receivedAt;
        private final Exception failure;

        SourceResult(T report, long receivedAt, Exception failure) {
            this.report = report;
            this.receivedAt = receivedAt;
            this.failure = failure;
        }

        T report() { return report; }
        long receivedAt() { return receivedAt; }
        Exception failure() { return failure; }

        boolean rateLimited() {
            return failure instanceof ApiFailure && ((ApiFailure) failure).rateLimited;
        }
    }

    static final class Overview {
        private final List<Vehicle> vehicles;
        private final int selected;
        private final SourceResult<TelemetryReport> base;
        private final SourceResult<EnergyReport> energy;

        Overview(List<Vehicle> vehicles, int selected, SourceResult<TelemetryReport> base,
                 SourceResult<EnergyReport> energy) {
            this.vehicles = vehicles;
            this.selected = selected;
            this.base = base;
            this.energy = energy;
        }

        List<Vehicle> vehicles() { return vehicles; }
        int selected() { return selected; }
        SourceResult<TelemetryReport> base() { return base; }
        SourceResult<EnergyReport> energy() { return energy; }
    }

    private interface SourceRead<T> {
        T run() throws Exception;
    }

    private static <T> SourceResult<T> attemptSource(BooleanSupplier active, SourceRead<T> read) {
        requireActive(active);
        try {
            T report = read.run();
            requireActive(active);
            return new SourceResult<>(report, System.currentTimeMillis(), null);
        } catch (Exception failure) {
            requireActive(active);
            if (failure instanceof java.util.concurrent.CancellationException) {
                throw (java.util.concurrent.CancellationException) failure;
            }
            return new SourceResult<>(null, 0, failure);
        }
    }

    Overview readOverview(String token, List<Vehicle> cached, int selected, BooleanSupplier active,
                          Runnable beforeBase, Runnable beforeEnergy) throws Exception {
        return readOverview(token, cached, selected, null, active, beforeBase, beforeEnergy);
    }

    Overview readOverview(String token, List<Vehicle> cached, int selected, String preferredVehicleId,
                          BooleanSupplier active, Runnable beforeBase, Runnable beforeEnergy) throws Exception {
        requireActive(active);
        boolean loading = cached.isEmpty();
        List<Vehicle> list = loading ? listVehicles(token, active) : cached;
        int index = list.size() == 1 ? 0 : selected;
        if (loading && list.size() > 1) {
            index = -1;
            for (int candidate = 0; candidate < list.size(); candidate++) {
                if (list.get(candidate).id.equals(preferredVehicleId)) {
                    index = candidate;
                    break;
                }
            }
        }
        if (index < 0 || index >= list.size()) return new Overview(list, -1, null, null);
        Vehicle vehicle = list.get(index);
        SourceResult<TelemetryReport> base = attemptSource(active, () -> {
            beforeBase.run();
            return readVehicle(token, vehicle, active);
        });
        SourceResult<EnergyReport> energy = base.rateLimited() ? null : attemptSource(active, () -> {
            beforeEnergy.run();
            return readEnergy(token, vehicle, active);
        });
        return new Overview(list, index, base, energy);
    }
    static java.util.List<Vehicle> parseVehicles(JSONObject envelope) throws ApiFailure {
        java.util.LinkedHashMap<String,Vehicle> ids=new java.util.LinkedHashMap<>();
        collectVehicles(envelope.has("data")?envelope.opt("data"):envelope,0,new int[]{0},ids);
        return java.util.Collections.unmodifiableList(new java.util.ArrayList<>(ids.values()));
    }
    private static void collectVehicles(Object node,int depth,int[] visited,java.util.Map<String,Vehicle> ids) throws ApiFailure {
        if(depth>12 || ++visited[0]>4096) throw new ApiFailure("CARS",200,"COMPLEX_LIST");
        if(node instanceof JSONObject) {
            JSONObject json=(JSONObject)node; Object value=json.opt("carId");
            if(value instanceof String || value instanceof Number) {
                String id=value.toString().trim();
                if(!id.isEmpty() && id.length()<=256 && !id.matches("(?s).*[\\p{Cntrl}].*")) {
                    String vin = json.optString("vin", "").trim().toUpperCase(java.util.Locale.ROOT);
                    if (!vin.matches("[A-HJ-NPR-Z0-9]{17}")) vin = null;
                    Vehicle previous = ids.get(id);
                    if (previous != null) {
                        // A duplicate record cannot supply or replace the lookup identifier.
                        vin = java.util.Objects.equals(previous.vin, vin) ? vin : null;
                    }
                    ids.put(id, new Vehicle(id, vin, previous == null ? ids.size() + 1 : previous.ordinal,
                            previous == null ? SocStructure.inspectVehicle(json) : SocStructure.duplicate()));
                }
                if(ids.size()>20) throw new ApiFailure("CARS",200,"TOO_MANY_VEHICLES");
            }
            Iterator<String> keys=json.keys();
            while(keys.hasNext()) { Object child=json.opt(keys.next()); if(child instanceof JSONObject || child instanceof JSONArray) collectVehicles(child,depth+1,visited,ids); }
        } else if(node instanceof JSONArray) {
            JSONArray array=(JSONArray)node;
            for(int i=0;i<array.length();i++) collectVehicles(array.opt(i),depth+1,visited,ids);
        }
    }
    Protocol readVehicleProtocol(String token, Vehicle vehicle, BooleanSupplier active) throws Exception {
        JSONObject response = request(ReadOnlyPolicy.Operation.VEHICLE_PROTOCOL,
                ReadOnlyPolicy.form("token", token), new JSONObject().put("carId", vehicle.id).toString(), active, token);
        requireVcsSuccess(ReadOnlyPolicy.Operation.VEHICLE_PROTOCOL, response);
        JSONObject data = response.optJSONObject("data");
        String type = data == null ? "" : data.optString("protocolType", "");
        if ("mqtt".equalsIgnoreCase(type)) vehicle.protocol = Protocol.MQTT;
        else if ("tlv".equalsIgnoreCase(type)) vehicle.protocol = Protocol.TLV;
        else vehicle.protocol = Protocol.UNKNOWN;
        return vehicle.protocol;
    }

    String readMqttSoc(String token, Vehicle vehicle, BooleanSupplier active) throws Exception {
        if (vehicle.protocol != Protocol.MQTT || !vehicle.hasVin()) throw new IllegalStateException("MQTT vehicle required");
        JSONObject response = request(ReadOnlyPolicy.Operation.MQTT_CONDITION,
                ReadOnlyPolicy.form("query", vehicle.vin, "type", "2", "token", token), null, active, token);
        requireVcsSuccess(ReadOnlyPolicy.Operation.MQTT_CONDITION, response);
        JSONObject data = response.optJSONObject("data");
        return mqttSoc(data, vehicle.vin);
    }

    String readTlvSoc(String token, Vehicle vehicle, BooleanSupplier active) throws Exception {
        if (vehicle.protocol != Protocol.TLV) throw new IllegalStateException("TLV vehicle required");
        // Match the UNI carList query for the selected vehicle, including its token header.
        JSONObject response = request(ReadOnlyPolicy.Operation.TLV_CONDITION,
                ReadOnlyPolicy.form("carId", vehicle.id, "keys", "*", "token", token), null, active, token);
        if (!response.optBoolean("success", false)) {
            requireVcsSuccess(ReadOnlyPolicy.Operation.TLV_CONDITION, response);
        }
        return tlvSoc(response.optJSONObject("data"), vehicle.id);
    }

    static String tlvSoc(JSONObject data, String expectedVehicleId) {
        if (data == null) return null;
        String responseVehicleId = data.optString("carId", "");
        if (!responseVehicleId.isEmpty() && !responseVehicleId.equals(expectedVehicleId)) return null;
        return EnergyReport.validatedSocPercent(data.opt("soc"));
    }

    static String mqttSoc(JSONObject data, String expectedVin) {
        if (data == null) return null;
        String responseVin = data.optString("vin", "");
        if (!responseVin.isEmpty() && !responseVin.equalsIgnoreCase(expectedVin)) return null;
        JSONArray services = data.optJSONArray("serviceConditionList");
        if (services == null) return null;
        String soc = null;
        for (int i = 0; i < services.length(); i++) {
            JSONObject service = services.optJSONObject(i);
            if (service == null || !"car_condition".equals(service.optString("serviceCode"))) continue;
            JSONArray fields = service.optJSONArray("serviceDetailList");
            if (fields == null) continue;
            for (int j = 0; j < fields.length(); j++) {
                JSONObject field = fields.optJSONObject(j);
                if (field == null || !"soc".equalsIgnoreCase(field.optString("attrCode"))) continue;
                String value = EnergyReport.validatedSocPercent(field.opt("realTimeCarCondition"));
                if (value == null || (soc != null && !soc.equals(value))) return null;
                soc = value;
            }
        }
        return soc;
    }

    private static void requireVcsSuccess(ReadOnlyPolicy.Operation operation, JSONObject response) throws ApiFailure {
        String code = response.optString("code", "");
        if (!code.isEmpty() && !code.matches("0|000000|200")) throw failure(operation.name(), 200, response);
    }
    public TelemetryReport readVehicle(String token,Vehicle vehicle,BooleanSupplier active) throws Exception {
        if(token==null || token.isEmpty() || vehicle==null) throw new IllegalStateException("Session and selection required");
        JSONObject data = request(ReadOnlyPolicy.Operation.CAR_DATA,
                ReadOnlyPolicy.form("carId", vehicle.id, "ErrorAutoProjectile", "false", "toast", "false", "keys", "*", "token", token, "isNev", "0"), null, active);
        TelemetryReport report=TelemetryReport.parse(data);
        if(report.recognized==0) throw failure("CAR_DATA",200,data).withSchema(report);
        return report;
    }
    /** Recovered DevApp reference wrapper uses isNev=2 here; not a universal NEV classification. */
    public EnergyReport readEnergy(String token,Vehicle vehicle,BooleanSupplier active) throws Exception {
        if(!Credentials.validToken(token) || vehicle==null) throw new IllegalStateException("Session and selection required");
        JSONObject data=request(ReadOnlyPolicy.Operation.ENERGY_DATA,null,
                ReadOnlyPolicy.form("carId",vehicle.id,"isNev","2","mapType","GCJ02","token",token),active);
        if(!"0".equals(data.optString("code",""))) throw failure("ENERGY_DATA",200,data);
        EnergyReport report=EnergyReport.parse(data);
        if(!report.hasEnergyData()) throw failure("ENERGY_DATA",200,data).withEnergy(report);
        return report;
    }
    static String formatTelemetry(JSONObject data) throws ApiFailure {
        TelemetryReport report=TelemetryReport.parse(data);
        if(report.recognized==0) throw failure("CAR_DATA",200,data).withSchema(report);
        return report.display();
    }
    private static void validatePhone(String phone) {
        if (phone == null || !phone.matches("1[0-9]{10}")) throw new IllegalArgumentException("Invalid phone");
    }
    static String find(Object object, String... aliases) { return search(object, aliases, 0, new int[]{0}); }
    private static String search(Object object, String[] aliases, int depth, int[] visited) {
        if (depth > 12 || ++visited[0] > 4096 || object == null || object == JSONObject.NULL) return "";
        if (object instanceof JSONObject) {
            JSONObject json = (JSONObject) object;
            for (String alias : aliases) {
                Object value = json.opt(alias);
                if (value != null && value != JSONObject.NULL && !(value instanceof JSONObject) && !(value instanceof JSONArray)) {
                    String text = value.toString().trim(); if (!text.isEmpty()) return text;
                }
            }
            Iterator<String> names = json.keys();
            while (names.hasNext()) { String value = search(json.opt(names.next()), aliases, depth + 1, visited); if (!value.isEmpty()) return value; }
        } else if (object instanceof JSONArray) {
            JSONArray array = (JSONArray) object;
            for (int i = 0; i < array.length(); i++) { String value = search(array.opt(i), aliases, depth + 1, visited); if (!value.isEmpty()) return value; }
        }
        return "";
    }
}
