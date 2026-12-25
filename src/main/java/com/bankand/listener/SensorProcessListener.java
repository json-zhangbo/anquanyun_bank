package com.bankand.listener;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicLong;

/** 业务处理消费者：按 header 中的品牌/传感器类型分发业务，失败则进入死信队列。 */
@Component
public class SensorProcessListener {

    private final ObjectMapper objectMapper;
    private final AtomicLong counter = new AtomicLong();

    public SensorProcessListener(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = "${sensor.mq.queue}", ackMode = "MANUAL", concurrency = "2-5")
    public void handle(Message message, Channel channel) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        try {
            JsonNode data = objectMapper.readTree(new String(message.getBody(), StandardCharsets.UTF_8));
            String brand = data.path("brand").asText("unknown");
            String sensorType = data.path("sensorType").asText("unknown");
            String deviceId = data.path("deviceId").asText("unknown");
            System.out.printf("[Sensor #%d] brand=%s type=%s device=%s value=%s%n",
                    counter.incrementAndGet(), brand, sensorType, deviceId, data.path("value").asText(""));
            // TODO: 按 brand/sensorType 接入入库、告警规则、时序库等业务逻辑
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            System.err.println("[Sensor] 处理失败，转死信: " + e.getMessage());
            channel.basicNack(deliveryTag, false, false);
        }
    }
}
