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

/** 小盒子业务处理消费者。 */
@Component
public class BoxProcessListener {

    private final ObjectMapper objectMapper;
    private final AtomicLong counter = new AtomicLong();

    public BoxProcessListener(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = "${box.mq.queue}", ackMode = "MANUAL", concurrency = "2-5")
    public void handle(Message message, Channel channel) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        try {
            JsonNode data = objectMapper.readTree(new String(message.getBody(), StandardCharsets.UTF_8));
            String deviceId = data.path("deviceId").asText("unknown");
            JsonNode payload = data.path("payload");
            String reportType = payload.path("reportType").asText("unknown");
            System.out.printf("[BoxData #%d] device=%s reportType=%s size=%d%n",
                    counter.incrementAndGet(), deviceId, reportType, message.getBody().length);
            // TODO: 入库、告警规则、转发业务系统等
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            System.err.println("[BoxData] 处理失败，转死信: " + e.getMessage());
            channel.basicNack(deliveryTag, false, false);
        }
    }
}
