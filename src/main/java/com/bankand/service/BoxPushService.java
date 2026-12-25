package com.bankand.service;

import com.bankand.model.BoxMessage;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * 前端小盒子设备上报接收：只做接收、解析和应答。
 * 存储逻辑集中在 store(...) 一个方法里，由业务方后续补充。
 */
@Service
public class BoxPushService {

    private static final Logger log = LoggerFactory.getLogger(BoxPushService.class);
    private static final int RECENT_LIMIT = 200;

    private final ObjectMapper objectMapper;
    private final BoxDataPublisher publisher;
    private final ConcurrentLinkedQueue<BoxMessage> recent = new ConcurrentLinkedQueue<>();

    public BoxPushService(ObjectMapper objectMapper, BoxDataPublisher publisher) {
        this.objectMapper = objectMapper;
        this.publisher = publisher;
    }

    /** 返回消息 id，调用方收到后即可给设备应答。 */
    public String receive(String deviceId, String contentType,
                          Map<String, String> headers, Map<String, String> params, String body) {
        BoxMessage message = new BoxMessage();
        message.setId(UUID.randomUUID().toString());
        message.setDeviceId(deviceId == null || deviceId.isBlank() ? "unknown" : deviceId);
        message.setContentType(contentType);
        message.setReceivedAt(Instant.now().toString());
        message.setHeaders(headers == null ? Map.of() : new LinkedHashMap<>(headers));
        message.setParams(params == null ? Map.of() : new LinkedHashMap<>(params));
        message.setRawBody(body);
        message.setPayload(parse(body));

        recent.offer(message);
        while (recent.size() > RECENT_LIMIT) {
            recent.poll();
        }

        store(message);
        return message.getId();
    }

    /** 存储入口：按 box.<设备ID>.<上报类型> 发布到 RabbitMQ。 */
    private void store(BoxMessage message) {
        String routingKey = publisher.publish(message);
        message.setRoutingKey(routingKey);
        log.info("[Box] id={} deviceId={} contentType={} routingKey={} body={}",
                message.getId(), message.getDeviceId(), message.getContentType(), routingKey, message.getRawBody());
    }

    /** 最近接收到的消息，仅用于联调排查，不做持久化。 */
    public List<BoxMessage> recent() {
        return new ArrayList<>(recent);
    }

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
