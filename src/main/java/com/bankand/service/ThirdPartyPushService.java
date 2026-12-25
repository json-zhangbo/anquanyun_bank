package com.bankand.service;

import com.bankand.adapter.BrandAdapterRegistry;
import com.bankand.model.SensorData;
import com.bankand.model.ThirdPartyMessage;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * 第三方平台推送接收：组装原始消息、解析报文，并按平台发布到 RabbitMQ。
 */
@Service
public class ThirdPartyPushService {

    private static final Logger log = LoggerFactory.getLogger(ThirdPartyPushService.class);
    private static final int RECENT_LIMIT = 200;

    private final ObjectMapper objectMapper;
    private final BrandAdapterRegistry brandAdapters;
    private final SensorDataPublisher publisher;
    private final ConcurrentLinkedQueue<ThirdPartyMessage> recent = new ConcurrentLinkedQueue<>();

    public ThirdPartyPushService(ObjectMapper objectMapper, BrandAdapterRegistry brandAdapters,
                                 SensorDataPublisher publisher) {
        this.objectMapper = objectMapper;
        this.brandAdapters = brandAdapters;
        this.publisher = publisher;
    }

    /** 返回消息 id，调用方收到后即可给第三方平台应答。 */
    public String receive(String platform, String contentType,
                          Map<String, String> headers, Map<String, String> params, String body) {
        ThirdPartyMessage message = new ThirdPartyMessage();
        message.setId(UUID.randomUUID().toString());
        message.setPlatform(platform == null || platform.isBlank() ? "default" : platform);
        message.setContentType(contentType);
        message.setReceivedAt(Instant.now().toString());
        message.setHeaders(headers == null ? Map.of() : new java.util.LinkedHashMap<>(headers));
        message.setParams(params == null ? Map.of() : new java.util.LinkedHashMap<>(params));
        message.setRawBody(body);
        message.setPayload(parse(body));

        recent.offer(message);
        while (recent.size() > RECENT_LIMIT) {
            recent.poll();
        }

        store(message);
        return message.getId();
    }

    /** 按平台归一化后发布到 sensor.data.exchange；发布失败会向上抛出，让第三方重试。 */
    private void store(ThirdPartyMessage message) {
        SensorData data = brandAdapters.get(message.getPlatform()).adapt(asJsonNode(message.getPayload()));
        String routingKey = publisher.publish(data);
        message.setRoutingKey(routingKey);
        log.info("[ThirdParty] id={} platform={} routingKey={} body={}",
                message.getId(), message.getPlatform(), routingKey, message.getRawBody());
    }

    /** 非 JSON 报文包成 {"raw": "..."}，避免适配时丢数据。 */
    private JsonNode asJsonNode(Object payload) {
        if (payload instanceof JsonNode node) {
            return node;
        }
        ObjectNode wrapper = objectMapper.createObjectNode();
        if (payload != null) {
            wrapper.put("raw", payload.toString());
        }
        return wrapper;
    }

    /** 最近接收到的消息，仅用于联调排查，不做持久化。 */
    public List<ThirdPartyMessage> recent() {
        return new ArrayList<>(recent);
    }

    /** JSON 解析成 JsonNode；非 JSON 报文原样保留，避免丢数据。 */
    private Object parse(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(body);
            return node.isMissingNode() ? body : node;
        } catch (Exception e) {
            return body;
        }
    }
}
