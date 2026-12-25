package com.bankand.service;

import com.bankand.config.BoxMqProperties;
import com.bankand.model.BoxMessage;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

/** 按 box.<设备ID>.<上报类型> 路由小盒子数据。 */
@Service
public class BoxDataPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final BoxMqProperties props;
    private final ObjectMapper objectMapper;

    public BoxDataPublisher(RabbitTemplate rabbitTemplate, BoxMqProperties props, ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.props = props;
        this.objectMapper = objectMapper;
    }

    public String publish(BoxMessage message) {
        String reportTypeValue = "unknown";
        if (message.getPayload() instanceof JsonNode node && node.hasNonNull("reportType")) {
            reportTypeValue = node.get("reportType").asText("unknown");
        }
        final String reportType = reportTypeValue;
        String routingKey = String.join(".",
                props.getRoutingPrefix(),
                segment(message.getDeviceId()),
                segment(reportType));

        MessagePostProcessor postProcessor = msg -> {
            var properties = msg.getMessageProperties();
            properties.setContentType("application/json");
            properties.setMessageId(message.getId());
            properties.setHeader("messageId", message.getId());
            properties.setHeader("deviceId", message.getDeviceId());
            properties.setHeader("reportType", reportType);
            return msg;
        };
        try {
            rabbitTemplate.convertAndSend(props.getExchange(), routingKey,
                    objectMapper.writeValueAsString(message), postProcessor);
        } catch (Exception e) {
            throw new RuntimeException("小盒子数据发布到 RabbitMQ 失败", e);
        }
        return routingKey;
    }

    private static String segment(String value) {
        if (value == null || value.isBlank()) {
            return "unknown";
        }
        String safe = value.trim().replaceAll("[\\s.#>*/\\\\]+", "_");
        return safe.isEmpty() ? "unknown" : safe;
    }
}
