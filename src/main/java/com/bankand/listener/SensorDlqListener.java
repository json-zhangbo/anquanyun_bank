package com.bankand.listener;

import com.rabbitmq.client.Channel;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** 死信消费者：打印完整报文，供人工排查后重放。 */
@Component
public class SensorDlqListener {

    @RabbitListener(queues = "${sensor.mq.dlq-queue}", ackMode = "MANUAL")
    public void handle(Message message, Channel channel) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        try {
            String reason = String.valueOf(message.getMessageProperties().getHeaders().get("x-death"));
            System.err.println("[Sensor DLQ] reason=" + reason
                    + " body=" + new String(message.getBody(), StandardCharsets.UTF_8));
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            System.err.println("[Sensor DLQ] 处理失败: " + e.getMessage());
            channel.basicNack(deliveryTag, false, false);
        }
    }
}
