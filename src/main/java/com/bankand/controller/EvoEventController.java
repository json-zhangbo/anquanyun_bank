package com.bankand.controller;

import com.bankand.service.EvoEventService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/evo/event")
@ConditionalOnProperty(name = "evo.enabled", havingValue = "true", matchIfMissing = true)
public class EvoEventController {

    private final EvoEventService eventService;
    private final EventReceiveController receiveController;

    public EvoEventController(EvoEventService eventService, EventReceiveController receiveController) {
        this.eventService = eventService;
        this.receiveController = receiveController;
    }

    /** 查看最近收到的推送事件（最多 200 条） */
    @GetMapping("/received")
    public Object received() {
        return receiveController.received();
    }

    /**
     * 订阅事件。请求体可选：
     * {"categories":["alarm","state"],
     *  "authorities":{"types":["1"],"orgs":["001001"],"nodeCodes":["1000001"]},
     *  "domainSubscribe":0, "scheme":0}
     */
    @PostMapping("/subscribe")
    public Map<String, Object> subscribe(@RequestBody(required = false) Map<String, Object> body) {
        String[] categories = null;
        Map<String, Object> authorities = null;
        Integer domainSubscribe = null;
        Integer scheme = null;
        if (body != null) {
            if (body.get("categories") instanceof java.util.List) {
                java.util.List<?> list = (java.util.List<?>) body.get("categories");
                categories = list.stream().map(String::valueOf).toArray(String[]::new);
            }
            if (body.get("authorities") instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> auth = (Map<String, Object>) body.get("authorities");
                authorities = auth;
            }
            if (body.get("domainSubscribe") != null) {
                domainSubscribe = Integer.valueOf(String.valueOf(body.get("domainSubscribe")));
            }
            if (body.get("scheme") != null) {
                scheme = Integer.valueOf(String.valueOf(body.get("scheme")));
            }
        }
        return eventService.subscribe(categories, authorities, domainSubscribe, scheme);
    }

    @DeleteMapping("/subscribe")
    public Map<String, Object> unsubscribe() {
        return eventService.unsubscribe();
    }
}
