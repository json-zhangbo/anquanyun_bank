package com.bankand.listener;

import com.rabbitmq.client.Channel;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicLong;

/** 全量事件审计消费者：# —— 保留所有事件用于回溯 */
@Component
@ConditionalOnProperty(name = "evo.enabled", havingValue = "true", matchIfMissing = true)
public class EvoAuditListener {

    private final AtomicLong counter = new AtomicLong();

    @RabbitListener(queues = "${app.rabbitmq.evo.audit-queue}", ackMode = "MANUAL")
    public void handle(Message message, Channel channel) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        try {
            String category = String.valueOf(message.getMessageProperties().getHeaders().getOrDefault("category", "?"));
            System.out.println("[Audit #" + counter.incrementAndGet() + "] category=" + category
                    + " size=" + message.getBody().length);
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            System.err.println("[Audit] 处理失败: " + e.getMessage());
            channel.basicNack(deliveryTag, false, false);
        }
    }
}
