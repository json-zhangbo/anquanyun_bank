package com.bankand.listener;

import com.rabbitmq.client.Channel;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicLong;

/** 小盒子数据全量归档消费者。 */
@Component
public class BoxArchiveListener {

    private final AtomicLong counter = new AtomicLong();

    @RabbitListener(queues = "${box.mq.archive-queue}", ackMode = "MANUAL")
    public void handle(Message message, Channel channel) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        try {
            System.out.printf("[BoxArchive #%d] routingKey=%s size=%d%n",
                    counter.incrementAndGet(),
                    message.getMessageProperties().getReceivedRoutingKey(),
                    message.getBody().length);
            // TODO: 写入对象存储 / 时序库做长期归档
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            System.err.println("[BoxArchive] 处理失败，转死信: " + e.getMessage());
            channel.basicNack(deliveryTag, false, false);
        }
    }
}
