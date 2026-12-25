package com.bankand.listener;

import com.rabbitmq.client.Channel;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicLong;

/** 全量归档消费者：所有传感器数据落一份，便于回溯和重新投递。 */
@Component
public class SensorArchiveListener {

    private final AtomicLong counter = new AtomicLong();

    @RabbitListener(queues = "${sensor.mq.archive-queue}", ackMode = "MANUAL")
    public void handle(Message message, Channel channel) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        try {
            String routingKey = message.getMessageProperties().getReceivedRoutingKey();
            System.out.printf("[Archive #%d] routingKey=%s size=%d%n",
                    counter.incrementAndGet(), routingKey, message.getBody().length);
            // TODO: 写入对象存储 / Elasticsearch / 时序库做长期归档
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            System.err.println("[Archive] 处理失败，转死信: " + e.getMessage());
            channel.basicNack(deliveryTag, false, false);
        }
    }
}
