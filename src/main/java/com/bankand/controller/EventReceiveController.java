package com.bankand.controller;

import com.bankand.common.Result;
import com.bankand.service.EvoEventPublisher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * 接收 EVO 平台推送的通用事件（monitor 指向本接口）。
 * 收到后立即发布到 RabbitMQ（Topic 分流），并保留最近 200 条内存记录用于排查。
 */
@RestController
public class EventReceiveController {

    private final ConcurrentLinkedQueue<Map<String, Object>> received = new ConcurrentLinkedQueue<>();
    private final EvoEventPublisher publisher;

    @Value("${evo.enabled:true}")
    private boolean enabled;

    public EventReceiveController(EvoEventPublisher publisher) {
        this.publisher = publisher;
    }

    @PostMapping("${evo.event.monitor-path:/sm/report/alarm}")
    public Map<String, Object> receive(@RequestBody Map<String, Object> event) {
        if (!enabled) {
            return Result.ok("EVO 数据对接已关闭，事件未接收");
        }
        received.offer(event);
        while (received.size() > 200) received.poll();

        String routingKey;
        try {
            routingKey = publisher.publish(event);
        } catch (Exception e) {
            System.out.println("[EVO Event] 发布 RabbitMQ 失败: " + e.getMessage());
            return Result.fail("事件入队失败：" + e.getMessage());
        }
        System.out.println("[EVO Event] category=" + event.get("category")
                + " method=" + event.get("method") + " id=" + event.get("id")
                + " -> routingKey=" + routingKey);
        return Result.ok("事件已入队", Map.of("routingKey", routingKey));
    }

    public ConcurrentLinkedQueue<Map<String, Object>> received() {
        return received;
    }
}
