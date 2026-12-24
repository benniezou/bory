package com.bory.gad.vehicle.history.constants;

/** 车辆业务历史快照拼装工具（轻量 JSON，避免引入序列化依赖）。 */
public final class VehicleHistorySnapshots {

    private VehicleHistorySnapshots() {
    }

    /** 构造 {"id":..,"no":"..","status":".."} 形式的最小快照。 */
    public static String snapshot(Long id, String no, String status) {
        return "{\"id\":" + (id == null ? "null" : String.valueOf(id))
                + ",\"no\":" + quote(no)
                + ",\"status\":" + quote(status) + "}";
    }

    private static String quote(String value) {
        if (value == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder();
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        sb.append('"');
        return sb.toString();
    }
}
