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
import java.util.concurrent.atomic.AtomicLong;

/** 报警事件消费者：alarm.# */
@Component
@ConditionalOnProperty(name = "evo.enabled", havingValue = "true", matchIfMissing = true)
public class EvoAlarmListener {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtomicLong counter = new AtomicLong();

    @RabbitListener(queues = "${app.rabbitmq.evo.alarm-queue}", ackMode = "MANUAL")
    public void handle(Message message, Channel channel) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        try {
            String text = new String(message.getBody(), StandardCharsets.UTF_8);
            JsonNode env = objectMapper.readTree(text);
            JsonNode event = env.path("event");
            String method = event.path("method").asText("");
            JsonNode info = event.path("info");

            if ("alarm.msg".equals(method)) {
                String stat = info.path("alarmStat").asText("");
                String code = info.path("alarmCode").asText("");
                String node = info.path("nodeCode").asText("");
                String name = info.path("channelName").asText("");
                System.out.printf("[Alarm #%d] stat=%s code=%s node=%s channel=%s%n",
                        counter.incrementAndGet(), stat, code, node, name);
                // TODO: 在此接入报警入库 / 通知推送 / 工单创建等业务
            } else {
                System.out.println("[Alarm] method=" + method + " (非 alarm.msg，忽略)");
            }
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            System.err.println("[Alarm] 处理失败，拒绝消息: " + e.getMessage());
            channel.basicNack(deliveryTag, false, false); // 不重回队列，进入死信
        }
    }
}
