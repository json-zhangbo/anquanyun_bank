package com.bankand.model;

import java.util.LinkedHashMap;
import java.util.Map;

/** 各品牌传感器数据归一化后的统一信封（MQ 中流转的标准格式）。 */
public class SensorData {

    private String messageId;
    private String brand;
    private String sensorType;
    private String deviceId;
    private Object value;
    private String unit;
    private String timestamp;
    private String receivedAt;
    private Map<String, Object> raw;

    public String getMessageId() {
        return messageId;
    }

    public void setMessageId(String messageId) {
        this.messageId = messageId;
    }

    public String getBrand() {
        return brand;
    }

    public void setBrand(String brand) {
        this.brand = brand;
    }

    public String getSensorType() {
        return sensorType;
    }

    public void setSensorType(String sensorType) {
        this.sensorType = sensorType;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public void setDeviceId(String deviceId) {
        this.deviceId = deviceId;
    }

    public Object getValue() {
        return value;
    }

    public void setValue(Object value) {
        this.value = value;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }

    public String getReceivedAt() {
        return receivedAt;
    }

    public void setReceivedAt(String receivedAt) {
        this.receivedAt = receivedAt;
    }

    public Map<String, Object> getRaw() {
        return raw;
    }

    public void setRaw(Map<String, Object> raw) {
        this.raw = raw;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        putIfPresent(map, "messageId", messageId);
        putIfPresent(map, "brand", brand);
        putIfPresent(map, "sensorType", sensorType);
        putIfPresent(map, "deviceId", deviceId);
        putIfPresent(map, "value", value);
        putIfPresent(map, "unit", unit);
        putIfPresent(map, "timestamp", timestamp);
        putIfPresent(map, "receivedAt", receivedAt);
        putIfPresent(map, "raw", raw);
        return map;
    }

    private static void putIfPresent(Map<String, Object> map, String key, Object value) {
        if (value != null) {
            map.put(key, value);
        }
    }
}
