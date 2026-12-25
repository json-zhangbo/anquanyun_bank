package com.bankand.listener;

import com.rabbitmq.client.Channel;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** 小盒子数据死信消费者。 */
@Component
public class BoxDlqListener {

    @RabbitListener(queues = "${box.mq.dlq-queue}", ackMode = "MANUAL")
    public void handle(Message message, Channel channel) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        try {
            System.err.println("[BoxDLQ] reason=" + message.getMessageProperties().getHeaders().get("x-death")
                    + " body=" + new String(message.getBody(), StandardCharsets.UTF_8));
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            System.err.println("[BoxDLQ] 处理失败: " + e.getMessage());
            channel.basicNack(deliveryTag, false, false);
        }
    }
}
