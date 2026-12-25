package com.bankand.controller;

import com.bankand.service.EvoAuthService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/evo")
@ConditionalOnProperty(name = "evo.enabled", havingValue = "true", matchIfMissing = true)
public class EvoController {

    private final EvoAuthService evoAuthService;

    public EvoController(EvoAuthService evoAuthService) {
        this.evoAuthService = evoAuthService;
    }

    /** 返回 EVO 平台 access_token（凭据不出 Java 后端） */
    @GetMapping("/token")
    public Map<String, Object> token() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("accessToken", evoAuthService.getToken());
        result.put("tokenType", "bearer");
        result.put("expireAt", evoAuthService.getExpireAt());
        return result;
    }

    /** 只看状态，不下发 token */
    @GetMapping("/status")
    public Map<String, Object> status() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("tokenReady", System.currentTimeMillis() < evoAuthService.getExpireAt());
        result.put("expireAt", evoAuthService.getExpireAt());
        return result;
    }
}
