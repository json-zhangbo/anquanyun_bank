package com.bankand.controller;

import com.bankand.common.Result;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 网页日志面板数据接口（/logs/api/**）。
 * 不在 /api/** 下，因此不走统一 HMAC 签名；改由 app.internal-token 校验（X-Internal-Token 头），
 * 令牌为空时仅允许本机访问，与 /internal/platform-accounts 同一套规则。
 */
@RestController
@RequestMapping("/logs/api")
public class LogViewController {

    private static final Pattern PUSH_RE = Pattern.compile(
            "^(?<time>\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}\\.\\d+).*?"
                    + "platform=(?<platform>\\S+).*?routingKey=(?<routingKey>\\S+).*?body=(?<body>.*)$");

    private final Path logDir;
    private final String internalToken;

    public LogViewController(@Value("${logging.file.path:logs}") String logDir,
                             @Value("${app.internal-token:}") String internalToken) {
        this.logDir = Paths.get(logDir);
        this.internalToken = internalToken == null ? "" : internalToken;
    }

    /** 最近推送报文 + 鉴权事件，倒序返回，供页面每几秒全量刷新。 */
    @GetMapping(value = "/overview", produces = "application/json;charset=UTF-8")
    public ResponseEntity<Map<String, Object>> overview(
            HttpServletRequest request,
            @RequestParam(defaultValue = "100") int pushLimit,
            @RequestParam(defaultValue = "50") int authLimit) throws IOException {
        if (!allowed(request)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Result.fail("无效的内部访问令牌"));
        }
        pushLimit = Math.max(1, Math.min(pushLimit, 500));
        authLimit = Math.max(1, Math.min(authLimit, 200));

        List<Map<String, Object>> pushes = new ArrayList<>();
        for (String line : tailLines(logDir.resolve("thirdparty-received.log"), 512 * 1024)) {
            pushes.add(parsePush(line));
            if (pushes.size() >= pushLimit) {
                break;
            }
        }

        List<String> authEvents = new ArrayList<>();
        for (String line : tailLines(logDir.resolve("app.log"), 1024 * 1024)) {
            if (line.contains("[Auth]")) {
                authEvents.add(line);
                if (authEvents.size() >= authLimit) {
                    break;
                }
            }
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("serverTime", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        data.put("serviceStatus", "up");
        data.put("pushes", pushes);
        data.put("authEvents", authEvents);
        return ResponseEntity.ok(Result.ok("读取成功", data));
    }

    /** 从文件尾部读取，按时间倒序返回行；首行可能残缺直接丢弃。 */
    private static List<String> tailLines(Path file, int maxBytes) throws IOException {
        if (!Files.isRegularFile(file)) {
            return List.of();
        }
        long size = Files.size(file);
        long start = Math.max(0, size - maxBytes);
        byte[] buf;
        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "r")) {
            raf.seek(start);
            buf = new byte[(int) (size - start)];
            raf.readFully(buf);
        }
        String[] lines = new String(buf, StandardCharsets.UTF_8).split("\r?\n");
        List<String> result = new ArrayList<>(lines.length);
        for (int i = 0; i < lines.length; i++) {
            if (start > 0 && i == 0) {
                continue;
            }
            if (!lines[i].isBlank()) {
                result.add(lines[i]);
            }
        }
        Collections.reverse(result);
        return result;
    }

    private static Map<String, Object> parsePush(String line) {
        Map<String, Object> map = new LinkedHashMap<>();
        Matcher m = PUSH_RE.matcher(line);
        if (m.matches()) {
            map.put("time", m.group("time"));
            map.put("platform", m.group("platform"));
            map.put("routingKey", m.group("routingKey"));
            String body = m.group("body");
            map.put("body", body.length() > 2000 ? body.substring(0, 2000) : body);
        } else {
            map.put("time", "");
            map.put("platform", "");
            map.put("routingKey", "");
            map.put("body", line.length() > 2000 ? line.substring(0, 2000) : line);
        }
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
