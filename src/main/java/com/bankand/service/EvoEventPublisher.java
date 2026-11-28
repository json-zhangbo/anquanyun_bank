package com.bankand.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/** 将 EVO 推送的事件发布到 RabbitMQ，按 category.method 作为 routing key */
@Service
public class EvoEventPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${app.rabbitmq.evo.exchange}") private String exchange;

    public EvoEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    /** 发布原始事件；返回 routingKey */
    public String publish(Map<String, Object> event) {
        String category = String.valueOf(event.getOrDefault("category", "unknown"));
        String method = String.valueOf(event.getOrDefault("method", "unknown"));
        String routingKey = category + "." + method;

        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("receivedAt", Instant.now().toString());
        envelope.put("routingKey", routingKey);
        envelope.put("event", event);

        MessagePostProcessor props = msg -> {
            msg.getMessageProperties().setContentType("application/json");
            msg.getMessageProperties().setHeader("category", category);
            msg.getMessageProperties().setHeader("method", method);
            return msg;
        };
        try {
            rabbitTemplate.convertAndSend(exchange, routingKey, objectMapper.writeValueAsString(envelope), props);
        } catch (Exception e) {
            throw new RuntimeException("事件发布到 RabbitMQ 失败", e);
        }
        return routingKey;
    }
}
