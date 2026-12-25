package com.bankand.controller;

import com.bankand.common.Result;
import com.bankand.service.ThirdPartyPushService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 第三方平台推送接收端点：只做接收和应答，存储逻辑由 ThirdPartyPushService.store 后续补充。
 */
@RestController
@RequestMapping("/api/thirdparty")
@Tag(name = "第三方平台推送", description = "HMAC-SHA256 签名鉴权。签名原文 = X-Timestamp + 换行 + X-Nonce + 换行 + 原始 body；平台密钥：zlws / jdrc。校验通过后报文归一化进入 RabbitMQ，并写入 thirdparty-received.log。")
public class ThirdPartyPushController {

    private final ThirdPartyPushService service;

    public ThirdPartyPushController(ThirdPartyPushService service) {
        this.service = service;
    }

    /**
     * 平台名取 X-Platform 头，未传则记为 default。
     * 必带请求头：X-Timestamp（秒级时间戳）、X-Nonce（唯一随机串）、X-Signature（Base64 HMAC-SHA256）。
     */
    @Operation(summary = "接收第三方平台推送（平台名在请求头）",
            description = "需带 X-Platform / X-Timestamp / X-Nonce / X-Signature。签名原文为 X-Timestamp 原样字符串 + \\n + X-Nonce + \\n + 原始 body，密钥按平台配置。时间偏差需小于 5 分钟，nonce 5 分钟内不可重复。")
    @PostMapping(value = "/push", consumes = MediaType.ALL_VALUE)
    public Map<String, Object> push(@Parameter(hidden = true) @RequestHeader Map<String, String> headers,
                                    @Parameter(hidden = true) @RequestParam Map<String, String> params,
                                    @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "第三方平台原始报文，签名必须基于该字符串", required = true)
                                    @RequestBody(required = false) String body) {
        return accept(platformFrom(headers), headers, params, body);
    }

    /** 平台名在路径上的写法，便于按平台区分接入地址。签名规则同上。 */
    @Operation(summary = "接收第三方平台推送（平台名在路径）",
            description = "例如 /api/thirdparty/push/zlws。需带 X-Timestamp / X-Nonce / X-Signature，签名规则与 /push 相同。")
    @PostMapping(value = "/push/{platform}", consumes = MediaType.ALL_VALUE)
    public Map<String, Object> push(
                                    @Parameter(description = "平台短码，如 zlws / jdrc", example = "zlws") @PathVariable String platform,
                                    @Parameter(hidden = true) @RequestHeader Map<String, String> headers,
                                    @Parameter(hidden = true) @RequestParam Map<String, String> params,
                                    @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "第三方平台原始报文", required = true)
                                    @RequestBody(required = false) String body) {
        return accept(platform, headers, params, body);
    }

    /** 查看最近收到的原始报文，仅用于联调。 */
    @Operation(summary = "查看最近接收记录", description = "最近 200 条，含 routingKey、原始报文和请求头，仅内存保存。")
    @GetMapping("/recent")
    public Map<String, Object> recent() {
        return Result.ok("最近接收记录", Map.of("items", service.recent()));
    }

    private Map<String, Object> accept(String platform, Map<String, String> headers,
                                       Map<String, String> params, String body) {
        String contentType = headers.entrySet().stream()
                .filter(e -> "content-type".equalsIgnoreCase(e.getKey()))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
        Map<String, String> safeHeaders = new LinkedHashMap<>(headers);
        safeHeaders.remove("authorization");
        String id = service.receive(platform, contentType, safeHeaders, params, body);
        return Result.ok("已接收", Map.of("id", id));
    }

    private static String platformFrom(Map<String, String> headers) {
        String platform = headers.get("x-platform");
        if (platform == null) {
            platform = headers.get("platform");
        }
        return platform == null || platform.isBlank() ? "default" : platform;
    }
}
