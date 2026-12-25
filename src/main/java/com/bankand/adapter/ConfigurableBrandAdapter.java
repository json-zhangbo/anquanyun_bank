package com.bankand.adapter;

import com.bankand.config.SensorMqProperties;
import com.bankand.model.SensorData;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 配置驱动的品牌适配器：字段路径来自 sensor.mq.brands.*；路径缺失时按常见键名递归猜测。
 * 未配置的品牌走同样的猜测逻辑，保证新品牌接入零代码也能先跑通。
 */
public class ConfigurableBrandAdapter implements BrandAdapter {

    private static final String[] DEVICE_KEYS = {
            "deviceId", "deviceCode", "deviceNo", "code", "sn", "imei", "设备编号", "设备ID", "设备id", "设备号", "设备编码"};
    private static final String[] TYPE_KEYS = {
            "sensorType", "deviceType", "typeName", "productName", "type", "metric", "measure", "point", "传感器类型", "设备类型", "类型"};
    private static final String[] VALUE_KEYS = {
            "value", "val", "reading", "measureValue", "sensorValue", "data", "数值", "测量值", "读数"};
    private static final String[] UNIT_KEYS = {"unit", "uom", "单位"};
    private static final String[] TIME_KEYS = {
            "timestamp", "time", "dateTime", "collectTime", "reportTime", "ts", "时间", "上报时间", "采集时间"};

    private final String brand;
    private final SensorMqProperties.Brand config;
    private final ObjectMapper objectMapper;

    public ConfigurableBrandAdapter(String brand, SensorMqProperties.Brand config, ObjectMapper objectMapper) {
        this.brand = brand;
        this.config = config == null ? new SensorMqProperties.Brand() : config;
        this.objectMapper = objectMapper;
    }

    @Override
    public String brand() {
        return brand;
    }

    @Override
    public SensorData adapt(JsonNode raw) {
        SensorData data = new SensorData();
        data.setMessageId(UUID.randomUUID().toString());
        data.setBrand(brand);
        data.setReceivedAt(Instant.now().toString());
        data.setDeviceId(text(or(find(raw, config.getDeviceIdPath()), find(raw, DEVICE_KEYS))));
        data.setSensorType(text(or(find(raw, config.getSensorTypePath()), find(raw, TYPE_KEYS))));
        data.setValue(valueOf(or(find(raw, config.getValuePath()), find(raw, VALUE_KEYS))));
        data.setUnit(text(or(find(raw, config.getUnitPath()), find(raw, UNIT_KEYS))));
        data.setTimestamp(text(or(find(raw, config.getTimestampPath()), find(raw, TIME_KEYS))));
        data.setRaw(toMap(raw));
        return data;
    }

    private static JsonNode or(JsonNode first, JsonNode second) {
        return first != null ? first : second;
    }

    private static String text(JsonNode node) {
        return node == null || node.isNull() ? null : node.asText();
    }

    private static Object valueOf(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isNumber()) {
            return node.numberValue();
        }
        if (node.isBoolean()) {
            return node.asBoolean();
        }
        return node.isTextual() ? node.asText() : node.toString();
    }

    /** 点分路径读取，如 data.sensors[0].value 可写成 data.sensors.0.value */
    private static JsonNode find(JsonNode root, String path) {
        if (root == null || path == null || path.isBlank()) {
            return null;
        }
        JsonNode current = root;
        for (String part : path.split("\\.")) {
            if (part.isBlank() || current == null) {
                return null;
            }
            if (current.isArray() && part.matches("\\d+")) {
                current = current.get(Integer.parseInt(part));
            } else {
                current = current.get(part);
            }
        }
        return current == null || current.isNull() ? null : current;
    }

    /** 按候选键名递归查找，兼容不同品牌把字段放在不同层级的情况。 */
    private static JsonNode find(JsonNode node, String... keys) {
        if (node == null) {
            return null;
        }
        if (node.isObject()) {
            for (String key : keys) {
                JsonNode hit = node.get(key);
                if (hit != null && !hit.isNull()) {
                    return hit;
                }
            }
            for (JsonNode child : node) {
                JsonNode hit = find(child, keys);
                if (hit != null) {
                    return hit;
                }
            }
        } else if (node.isArray()) {
            for (JsonNode child : node) {
                JsonNode hit = find(child, keys);
                if (hit != null) {
                    return hit;
                }
            }
        }
        return null;
    }

    private Map<String, Object> toMap(JsonNode raw) {
        if (raw == null || raw.isNull()) {
            return new LinkedHashMap<>();
        }
        try {
            return objectMapper.convertValue(raw, new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception e) {
            Map<String, Object> fallback = new LinkedHashMap<>();
            fallback.put("raw", raw.toString());
            return fallback;
        }
    }
}
