package com.bankand.service;

import com.bankand.config.SensorMqProperties;
import com.bankand.model.SensorData;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

/** 按 sensor.<品牌>.<传感器类型>.<设备ID> 路由传感器数据。 */
@Service
public class SensorDataPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final SensorMqProperties props;
    private final ObjectMapper objectMapper;

    public SensorDataPublisher(RabbitTemplate rabbitTemplate, SensorMqProperties props, ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.props = props;
        this.objectMapper = objectMapper;
    }

    public String publish(SensorData data) {
        String brandCode = props.brandCode(data.getBrand());
        String typeCode = props.sensorTypeCode(data.getSensorType());
        String routingKey = String.join(".",
                props.getRoutingPrefix(),
                brandCode,
                typeCode,
                segment(data.getDeviceId()));

        MessagePostProcessor postProcessor = message -> {
            var properties = message.getMessageProperties();
            properties.setContentType("application/json");
            properties.setMessageId(data.getMessageId());
            properties.setHeader("brand", data.getBrand());
            properties.setHeader("brandCode", brandCode);
            properties.setHeader("sensorType", data.getSensorType());
            properties.setHeader("sensorTypeCode", typeCode);
            properties.setHeader("deviceId", data.getDeviceId());
            properties.setHeader("messageId", data.getMessageId());
            return message;
        };
        try {
            rabbitTemplate.convertAndSend(props.getExchange(), routingKey,
                    objectMapper.writeValueAsString(data.toMap()), postProcessor);
        } catch (Exception e) {
            throw new RuntimeException("传感器数据发布到 RabbitMQ 失败", e);
        }
        return routingKey;
    }

    /** routing key 的每一段不能含 . 或通配符，否则会破坏按层级订阅。 */
    private static String segment(String value) {
        if (value == null || value.isBlank()) {
            return "unknown";
        }
        String safe = value.trim().replaceAll("[\\s.#>*/\\\\]+", "_");
        return safe.isEmpty() ? "unknown" : safe;
    }
}
