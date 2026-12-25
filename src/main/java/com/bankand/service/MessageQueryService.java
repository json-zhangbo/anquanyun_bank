package com.bankand.service;

import com.bankand.config.MessageDisplayProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 从展示专用队列主动拉取（RabbitTemplate.receive）已接收消息，用于展示/排查。
 * 消费不可逆：消息被拉取后即从展示队列移除，不影响业务队列与归档队列。
 */
@Service
public class MessageQueryService {

    private static final Comparator<Map<String, Object>> BY_TIME_DESC =
            Comparator.comparing((Map<String, Object> m) -> String.valueOf(m.getOrDefault("receivedAt", "")))
                    .reversed();

    private final RabbitTemplate rabbitTemplate;
    private final MessageDisplayProperties props;
    private final ObjectMapper objectMapper;

    public MessageQueryService(RabbitTemplate rabbitTemplate,
                               MessageDisplayProperties props,
                               ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.props = props;
        this.objectMapper = objectMapper;
    }

    /**
     * @param type  来源过滤：box / sensor / evo，为空或 all 表示全部
     * @param limit 最多拉取条数（消费总数，不会超限）
     */
    public Map<String, Object> query(String type, int limit) {
        // thirdparty 的报文归一化后进入 sensor exchange，展示层与 sensor 同源，保留旧别名兼容。
        if ("thirdparty".equalsIgnoreCase(type == null ? "" : type)) {
            type = "sensor";
        }
        List<Source> sources = new ArrayList<>();
        if (includeType(type, "box")) {
            sources.add(new Source(props.getBoxQueue(), "box", "小盒子上报"));
        }
        if (includeType(type, "sensor")) {
            sources.add(new Source(props.getSensorQueue(), "sensor", "传感器接入"));
        }
        if (includeType(type, "evo")) {
            sources.add(new Source(props.getEvoQueue(), "evo", "EVO 事件"));
        }

        List<Map<String, Object>> items = new ArrayList<>();
        boolean[] exhausted = new boolean[sources.size()];
        int pulled = 0;
        // round-robin：每轮每个队列取一条，保证各类消息都有机会展示，且总数不超过 limit。
        outer:
        while (pulled < limit) {
            boolean anyAlive = false;
            for (int i = 0; i < sources.size(); i++) {
                if (exhausted[i]) continue;
                anyAlive = true;
                Message msg;
                try {
                    msg = rabbitTemplate.receive(sources.get(i).queue);
                } catch (Exception e) {
                    exhausted[i] = true;
                    continue;
                }
                if (msg == null) {
                    exhausted[i] = true;
                    continue;
                }
                items.add(toItem(sources.get(i), msg));
                pulled++;
                if (pulled >= limit) break outer;
            }
            if (!anyAlive) break;
        }

        items.sort(BY_TIME_DESC);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("mode", "rabbitmq-receive");
        data.put("total", pulled);
        data.put("limit", limit);
        data.put("items", items);
        return data;
    }

    private Map<String, Object> toItem(Source source, Message msg) {
        MessageProperties mp = msg.getMessageProperties();
        Map<String, Object> body = parseBody(msg);

        String routingKey = firstText(mp.getReceivedRoutingKey(), body.get("routingKey"));
        String subject;
        switch (source.type) {
            case "box" -> subject = firstText(body.get("deviceId"), mp.getHeaders().get("deviceId"));
            case "sensor" -> subject = firstText(body.get("deviceId"), body.get("brand"), mp.getHeaders().get("deviceId"));
            case "evo" -> {
                Object eventObj = body.get("event");
                if (eventObj instanceof Map<?, ?> ev) {
                    subject = firstText(ev.get("category"), mp.getHeaders().get("category"));
                } else {
                    subject = firstText(body.get("category"), mp.getHeaders().get("category"));
                }
            }
            default -> subject = "";
        }

        String receivedAt = firstText(body.get("receivedAt"), body.get("timestamp"), timestampOf(mp));
        String id = firstText(body.get("id"), body.get("messageId"),
                mp.getMessageId(), mp.getHeaders().get("messageId"));

        Map<String, Object> item = new LinkedHashMap<>();
        item.put("source", source.type);
        item.put("sourceLabel", source.label);
        item.put("id", id);
        item.put("subject", subject);
        item.put("receivedAt", receivedAt);
        item.put("routingKey", routingKey);
        item.put("payload", body);
        return item;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseBody(Message msg) {
        byte[] bytes = msg.getBody();
        if (bytes == null || bytes.length == 0) {
            return new LinkedHashMap<>();
        }
        try {
            Object parsed = objectMapper.readValue(bytes, Object.class);
            if (parsed instanceof Map<?, ?> map) {
                return (Map<String, Object>) map;
            }
            Map<String, Object> wrapper = new LinkedHashMap<>();
            wrapper.put("raw", parsed);
            return wrapper;
        } catch (Exception e) {
            Map<String, Object> wrapper = new LinkedHashMap<>();
            wrapper.put("raw", new String(bytes, StandardCharsets.UTF_8));
            return wrapper;
        }
    }

    private static boolean includeType(String type, String source) {
        return type == null || type.isBlank() || "all".equalsIgnoreCase(type) || source.equalsIgnoreCase(type);
    }

    private static String timestampOf(MessageProperties mp) {
        Date ts = mp.getTimestamp();
        return ts == null ? "" : ts.toInstant().toString();
    }

    private static String firstText(Object... values) {
        for (Object v : values) {
            if (v != null && !String.valueOf(v).isBlank()) {
                return String.valueOf(v);
            }
        }
        return "";
    }

    private record Source(String queue, String type, String label) {
    }
}
