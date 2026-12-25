package com.bankand.controller;

import com.bankand.adapter.BrandAdapter;
import com.bankand.adapter.BrandAdapterRegistry;
import com.bankand.common.Result;
import com.bankand.model.SensorData;
import com.bankand.service.SensorDataPublisher;
import com.bankand.service.SensorIngestStore;
import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 多品牌传感器统一接入端点。品牌网关把原始报文 POST 到 /api/ingest/{brand}，
 * 这里归一化后写入 RabbitMQ，下游只面对统一信封。
 */
@RestController
@RequestMapping("/api/ingest")
@Tag(name = "传感器数据接入", description = "品牌网关上报传感器读数，归一化后按 sensor.<品牌>.<类型>.<设备> 路由入 RabbitMQ。")
public class SensorIngestController {

    private static final String[] BATCH_KEYS = {"data", "records", "items", "list", "sensors"};

    private final BrandAdapterRegistry registry;
    private final SensorDataPublisher publisher;
    private final SensorIngestStore store;

    public SensorIngestController(BrandAdapterRegistry registry, SensorDataPublisher publisher,
                                  SensorIngestStore store) {
        this.registry = registry;
        this.publisher = publisher;
        this.store = store;
    }

    @Operation(summary = "单条传感器数据上报", description = "品牌可用短码 zlws/jdrc 或 URL 编码的中文名。X-Api-Key 仅在品牌配置了 api-key 时必填。")
    @PostMapping("/{brand}")
    public Map<String, Object> ingest(
                                      @Parameter(description = "品牌短码，如 zlws / jdrc", example = "zlws") @PathVariable String brand,
                                      @Parameter(description = "品牌 API Key（如已配置）", required = false) @RequestHeader(value = "X-Api-Key", required = false) String apiKey,
                                      @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "品牌原始传感器报文", required = true) @RequestBody JsonNode payload) {
        checkApiKey(brand, apiKey);
        BrandAdapter adapter = registry.get(brand);
        SensorData data = adapter.adapt(payload);
        String routingKey = publisher.publish(data);
        store.offer(summary(data, routingKey));
        return Result.ok("已入队", Map.of(
                "messageId", data.getMessageId(),
                "brand", data.getBrand(),
                "routingKey", routingKey));
    }

    /** 兼容一次上报多条读数的品牌；请求体可为数组或含 data/records/items 数组的对象。 */
    @Operation(summary = "批量传感器数据上报", description = "请求体可为数组，或含 data/records/items/list/sensors 数组的对象。")
    @PostMapping("/{brand}/batch")
    public Map<String, Object> ingestBatch(
                                           @Parameter(description = "品牌短码", example = "zlws") @PathVariable String brand,
                                           @Parameter(description = "品牌 API Key（如已配置）", required = false) @RequestHeader(value = "X-Api-Key", required = false) String apiKey,
                                           @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "多条传感器报文", required = true) @RequestBody JsonNode payload) {
        checkApiKey(brand, apiKey);
        List<JsonNode> items = split(payload);
        List<Map<String, Object>> accepted = new ArrayList<>();
        BrandAdapter adapter = registry.get(brand);
        for (JsonNode item : items) {
            SensorData data = adapter.adapt(item);
            String routingKey = publisher.publish(data);
            Map<String, Object> one = summary(data, routingKey);
            store.offer(one);
            accepted.add(one);
        }
        return Result.ok("批量已入队", Map.of("count", accepted.size(), "items", accepted));
    }

    @Operation(summary = "查看最近传感器接入记录", description = "最近 200 条，含 routingKey 与归一化结果。")
    @GetMapping("/received")
    public Map<String, Object> received() {
        return Result.ok("最近接入记录", Map.of("items", store.list()));
    }

    private void checkApiKey(String brand, String apiKey) {
        String expected = registry.apiKey(brand);
        if (expected == null || expected.isBlank()) {
            return;
        }
        if (!expected.equals(apiKey)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid API key for brand: " + brand);
        }
    }

    private static List<JsonNode> split(JsonNode payload) {
        if (payload != null && payload.isArray()) {
            List<JsonNode> list = new ArrayList<>();
            payload.forEach(list::add);
            return list;
        }
        if (payload != null && payload.isObject()) {
            for (String key : BATCH_KEYS) {
                JsonNode candidate = payload.get(key);
                if (candidate != null && candidate.isArray()) {
                    List<JsonNode> list = new ArrayList<>();
                    candidate.forEach(list::add);
                    return list;
                }
            }
        }
        return List.of(payload);
    }

    private static Map<String, Object> summary(SensorData data, String routingKey) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("messageId", data.getMessageId());
        map.put("brand", data.getBrand());
        map.put("sensorType", data.getSensorType());
        map.put("deviceId", data.getDeviceId());
        map.put("value", data.getValue());
        map.put("routingKey", routingKey);
        map.put("receivedAt", data.getReceivedAt());
        return map;
    }
}
