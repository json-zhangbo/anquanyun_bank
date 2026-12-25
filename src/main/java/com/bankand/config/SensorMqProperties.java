package com.bankand.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 传感器 MQ 拓扑与品牌字段映射配置（前缀 sensor.mq）。 */
@Component
@ConfigurationProperties(prefix = "sensor.mq")
public class SensorMqProperties {

    private String exchange = "sensor.data.exchange";
    private String queue = "sensor.data.queue";
    private String archiveQueue = "sensor.archive.queue";
    private String dlxExchange = "sensor.dlx";
    private String dlqQueue = "sensor.dlq";
    private String dlqRouting = "sensor.dlq";
    private String routingPrefix = "sensor";
    private int messageTtlMs = 300000;

    /** key 必须是 ASCII 短码；中文名放在 value 的 name 字段里。 */
    private Map<String, Brand> brands = new LinkedHashMap<>();
    private List<NameCode> brandMappings = new ArrayList<>();
    private List<NameCode> sensorTypeMappings = new ArrayList<>();

    public static class Brand {
        private String name;
        private String apiKey;
        private String deviceIdPath;
        private String sensorTypePath;
        private String valuePath;
        private String unitPath;
        private String timestampPath;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getApiKey() { return apiKey; }
        public void setApiKey(String apiKey) { this.apiKey = apiKey; }
        public String getDeviceIdPath() { return deviceIdPath; }
        public void setDeviceIdPath(String deviceIdPath) { this.deviceIdPath = deviceIdPath; }
        public String getSensorTypePath() { return sensorTypePath; }
        public void setSensorTypePath(String sensorTypePath) { this.sensorTypePath = sensorTypePath; }
        public String getValuePath() { return valuePath; }
        public void setValuePath(String valuePath) { this.valuePath = valuePath; }
        public String getUnitPath() { return unitPath; }
        public void setUnitPath(String unitPath) { this.unitPath = unitPath; }
        public String getTimestampPath() { return timestampPath; }
        public void setTimestampPath(String timestampPath) { this.timestampPath = timestampPath; }
    }

    /** 中文名 <-> routing key 短码；用 List 承载，避免中文 Map key 绑定失败。 */
    public static class NameCode {
        private String name;
        private String code;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }
    }

    public String getExchange() { return exchange; }
    public void setExchange(String exchange) { this.exchange = exchange; }
    public String getQueue() { return queue; }
    public void setQueue(String queue) { this.queue = queue; }
    public String getArchiveQueue() { return archiveQueue; }
    public void setArchiveQueue(String archiveQueue) { this.archiveQueue = archiveQueue; }
    public String getDlxExchange() { return dlxExchange; }
    public void setDlxExchange(String dlxExchange) { this.dlxExchange = dlxExchange; }
    public String getDlqQueue() { return dlqQueue; }
    public void setDlqQueue(String dlqQueue) { this.dlqQueue = dlqQueue; }
    public String getDlqRouting() { return dlqRouting; }
    public void setDlqRouting(String dlqRouting) { this.dlqRouting = dlqRouting; }
    public String getRoutingPrefix() { return routingPrefix; }
    public void setRoutingPrefix(String routingPrefix) { this.routingPrefix = routingPrefix; }
    public int getMessageTtlMs() { return messageTtlMs; }
    public void setMessageTtlMs(int messageTtlMs) { this.messageTtlMs = messageTtlMs; }
    public Map<String, Brand> getBrands() { return brands; }
    public void setBrands(Map<String, Brand> brands) { this.brands = brands; }
    public List<NameCode> getBrandMappings() { return brandMappings; }
    public void setBrandMappings(List<NameCode> brandMappings) { this.brandMappings = brandMappings; }
    public List<NameCode> getSensorTypeMappings() { return sensorTypeMappings; }
    public void setSensorTypeMappings(List<NameCode> sensorTypeMappings) { this.sensorTypeMappings = sensorTypeMappings; }

    /** 品牌名或短码 -> routing key 短码；未配置时退化为清洗后的原名。 */
    public String brandCode(String name) {
        return code(brandMappings, name);
    }

    /** 传感器类型名或短码 -> routing key 短码；未配置时退化为清洗后的原名。 */
    public String sensorTypeCode(String name) {
        return code(sensorTypeMappings, name);
    }

    private static String code(List<NameCode> mappings, String name) {
        if (name == null || name.isBlank()) {
            return "unknown";
        }
        String key = name.trim();
        for (NameCode mapping : mappings) {
            if (key.equalsIgnoreCase(mapping.getName()) || key.equalsIgnoreCase(mapping.getCode())) {
                return mapping.getCode().trim().replaceAll("[^A-Za-z0-9_-]+", "-");
            }
        }
        String safe = key.toLowerCase(Locale.ROOT).replaceAll("[\\s.#>*/\\\\]+", "_");
        return safe.isEmpty() ? "unknown" : safe;
    }
}
