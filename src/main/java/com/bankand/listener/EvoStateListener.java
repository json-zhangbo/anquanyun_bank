package com.bankand.listener;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** 设备状态事件消费者：state.# */
@Component
@ConditionalOnProperty(name = "evo.enabled", havingValue = "true", matchIfMissing = true)
public class EvoStateListener {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @RabbitListener(queues = "${app.rabbitmq.evo.state-queue}", ackMode = "MANUAL")
    public void handle(Message message, Channel channel) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        try {
            JsonNode env = objectMapper.readTree(new String(message.getBody(), StandardCharsets.UTF_8));
            JsonNode event = env.path("event");
            JsonNode info = event.path("info");
            System.out.println("[State] node=" + info.path("nodeCode").asText("")
                    + " status=" + info.path("status").asText("")
                    + " time=" + event.path("time").asText(""));
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            System.err.println("[State] 处理失败: " + e.getMessage());
            channel.basicNack(deliveryTag, false, false);
        }
    }
}
