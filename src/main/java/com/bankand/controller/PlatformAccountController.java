package com.bankand.controller;

import com.bankand.common.Result;
import com.bankand.config.PlatformAccountProperties;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 内部接口：从 yml 配置读取物联网平台账号，供本机服务或受信任调用方使用。 */
@RestController
@RequestMapping("/internal/platform-accounts")
public class PlatformAccountController {

    private final PlatformAccountProperties properties;
    private final String internalToken;

    public PlatformAccountController(PlatformAccountProperties properties,
                                     @Value("${app.internal-token:}") String internalToken) {
        this.properties = properties;
        this.internalToken = internalToken == null ? "" : internalToken;
    }

    @GetMapping(value = {"", "/"}, produces = "application/json;charset=UTF-8")
    public ResponseEntity<Map<String, Object>> list(HttpServletRequest request) {
        if (!allowed(request)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Result.fail("不允许访问内部账号接口"));
        }
        List<Map<String, Object>> accounts = new ArrayList<>();
        properties.getAccounts().forEach((id, account) -> accounts.add(toMap(id, account)));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("accounts", accounts);
        return ResponseEntity.ok(Result.ok("读取成功", data));
    }

    @GetMapping(value = "/{id}", produces = "application/json;charset=UTF-8")
    public ResponseEntity<Map<String, Object>> get(@PathVariable String id, HttpServletRequest request) {
        if (!allowed(request)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Result.fail("不允许访问内部账号接口"));
        }
        PlatformAccountProperties.Account account = properties.get(id.toLowerCase(Locale.ROOT));
        if (account == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Result.fail("未知平台: " + id));
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("account", toMap(id.toLowerCase(Locale.ROOT), account));
        return ResponseEntity.ok(Result.ok("读取成功", data));
    }

    private Map<String, Object> toMap(String id, PlatformAccountProperties.Account account) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("name", account.getName());
        map.put("username", account.getUsername());
        map.put("password", account.getPassword());
        map.put("baseUrl", account.getBaseUrl());
        map.put("passwordChangeUrl", account.getPasswordChangeUrl());
        map.put("note", account.getNote());
        return map;
    }

    private boolean allowed(HttpServletRequest request) {
        if (!internalToken.isBlank()) {
            return internalToken.equals(request.getHeader("X-Internal-Token"));
        }
        String address = request.getRemoteAddr();
        return "127.0.0.1".equals(address)
                || "::1".equals(address)
                || "0:0:0:0:0:0:0:1".equals(address);
    }
}
