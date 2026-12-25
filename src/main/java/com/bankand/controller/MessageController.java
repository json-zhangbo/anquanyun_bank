package com.bankand.controller;

import com.bankand.common.Result;
import com.bankand.service.MessageQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/messages")
public class MessageController {

    private final MessageQueryService queryService;

    public MessageController(MessageQueryService queryService) {
        this.queryService = queryService;
    }

    @Operation(summary = "从 MQ 拉取接收到的消息",
            description = "从展示专用队列主动拉取小盒子、第三方/传感器、EVO 事件消息（消费行为，消息从展示队列移除，"
                    + "不影响业务队列）。按接收时间倒序；type 可选 box/thirdparty/sensor/evo（thirdparty 为 sensor 别名），默认全部；limit 默认 200。")
    @GetMapping("/received")
    public Map<String, Object> received(
            @Parameter(description = "来源过滤：box/thirdparty/sensor/evo，默认全部") @RequestParam(required = false) String type,
            @Parameter(description = "最多拉取条数") @RequestParam(required = false, defaultValue = "200") int limit) {
        return Result.ok("接收到的消息", queryService.query(type, limit));
    }
}
