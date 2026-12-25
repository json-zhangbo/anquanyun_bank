package com.bankand.filter;

import com.bankand.config.GlobalAuthProperties;
import com.bankand.config.SensorMqProperties;
import com.bankand.config.ThirdPartyAuthProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 统一 HMAC-SHA256 鉴权：覆盖 /api/** 全部接口。
 * 签名原文 = X-Timestamp + "\n" + X-Nonce + "\n" + 原始 body（GET 等无 body 请求为空串）。
 * 第三方推送使用各平台自己的密钥，其余接口使用 app.auth.secret。
 */
@Component
public class UnifiedAuthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(UnifiedAuthFilter.class);
    private static final String THIRDPARTY_PREFIX = "/api/thirdparty/push";

    private final GlobalAuthProperties globalProps;
    private final ThirdPartyAuthProperties thirdpartyProps;
    private final SensorMqProperties sensorProps;
    private final ConcurrentHashMap<String, Long> nonces = new ConcurrentHashMap<>();

    public UnifiedAuthFilter(GlobalAuthProperties globalProps, ThirdPartyAuthProperties thirdpartyProps,
                             SensorMqProperties sensorProps) {
        this.globalProps = globalProps;
        this.thirdpartyProps = thirdpartyProps;
        this.sensorProps = sensorProps;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        boolean thirdparty = path.startsWith(THIRDPARTY_PREFIX);
        if (thirdparty && !thirdpartyProps.isEnabled()) {
            chain.doFilter(request, response);
            return;
        }
        if (!thirdparty && !globalProps.isEnabled()) {
            chain.doFilter(request, response);
            return;
        }

        String code = thirdparty ? thirdpartyCode(request) : clientCode(request);
        if (thirdparty && "zlws".equals(code)) {
            String clientIp = clientIp(request);
            ThirdPartyAuthProperties.Platform config = thirdpartyProps.getPlatforms().get(code);
            if (config != null && IpAddressMatcher.matchesAny(clientIp, config.getWhitelistIps())) {
                log.info("[Auth] zlws 来源 IP 白名单放行 path={} clientIp={}", path, clientIp);
                chain.doFilter(request, response);
                return;
            }
        }
        String secret = thirdparty ? thirdpartySecret(code) : globalSecret(code);
        if (secret == null || secret.isBlank()) {
            reject(response, "未配置鉴权密钥: " + code);
            return;
        }

        String timestamp = request.getHeader("X-Timestamp");
        String nonce = request.getHeader("X-Nonce");
        String signature = request.getHeader("X-Signature");
        if (timestamp == null || timestamp.isBlank() || nonce == null || nonce.isBlank()
                || signature == null || signature.isBlank()) {
            reject(response, "缺少签名请求头 X-Timestamp / X-Nonce / X-Signature");
            return;
        }

        long seconds;
        try {
            seconds = Long.parseLong(timestamp.trim());
        } catch (NumberFormatException e) {
            reject(response, "X-Timestamp 格式错误");
            return;
        }
        if (seconds > 1_000_000_000_000L) {
            seconds /= 1000;
        }
        int tolerance = thirdparty ? thirdpartyProps.getTimestampToleranceSeconds()
                : globalProps.getTimestampToleranceSeconds();
        long now = Instant.now().getEpochSecond();
        if (Math.abs(now - seconds) > tolerance) {
            reject(response, "时间戳超出允许范围");
            return;
        }

        String contentType = request.getContentType();
        boolean multipart = contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("multipart/");
        boolean withBody = "POST".equalsIgnoreCase(request.getMethod())
                || "PUT".equalsIgnoreCase(request.getMethod())
                || "PATCH".equalsIgnoreCase(request.getMethod());
        byte[] bodyBytes = withBody && !multipart
                ? StreamUtils.copyToByteArray(request.getInputStream()) : new byte[0];
        String body = new String(bodyBytes, StandardCharsets.UTF_8);

        byte[] expected = hmac(secret, timestamp.trim() + "\n" + nonce + "\n" + body);
        String actual = signature.trim();
        boolean matched = constantEquals(actual, Base64.getEncoder().encodeToString(expected))
                || constantEquals(actual, HexFormat.of().formatHex(expected));
        if (!matched) {
            log.warn("[Auth] 签名校验失败 path={} client={} timestamp={} nonce={}", path, code, timestamp, nonce);
            reject(response, "签名校验失败");
            return;
        }

        int nonceWindow = thirdparty ? thirdpartyProps.getNonceCacheSeconds() : globalProps.getNonceCacheSeconds();
        String nonceKey = (thirdparty ? "tp:" : "api:") + code + ":" + nonce;
        nonces.entrySet().removeIf(e -> now - e.getValue() > nonceWindow);
        if (nonces.putIfAbsent(nonceKey, now) != null) {
            reject(response, "nonce 重复");
            return;
        }

        if (multipart) {
            chain.doFilter(request, response);
        } else {
            chain.doFilter(new CachedBodyRequestWrapper(request, bodyBytes), response);
        }
    }

    private String clientCode(HttpServletRequest request) {
        String client = request.getHeader("X-Client-Id");
        return client == null || client.isBlank() ? "api" : client;
    }

    /** X-Client-Id=vue 走前端专用密钥，其余客户端走全局密钥。 */
    private String globalSecret(String client) {
        String webClientId = globalProps.getWebClientId();
        String webSecret = globalProps.getWebSecret();
        if (webClientId != null && webClientId.equalsIgnoreCase(client)
                && webSecret != null && !webSecret.isBlank()) {
            return webSecret;
        }
        return globalProps.getSecret();
    }

    private String thirdpartyCode(HttpServletRequest request) {
        String platform = request.getHeader("X-Platform");
        String path = request.getRequestURI();
        if (path.startsWith(THIRDPARTY_PREFIX + "/")) {
            String segment = path.substring((THIRDPARTY_PREFIX + "/").length());
            int slash = segment.indexOf('/');
            if (slash >= 0) {
                segment = segment.substring(0, slash);
            }
            try {
                platform = URLDecoder.decode(segment, StandardCharsets.UTF_8);
            } catch (Exception ignored) {
                platform = segment;
            }
        }
        return sensorProps.brandCode(platform);
    }

    private String thirdpartySecret(String code) {
        ThirdPartyAuthProperties.Platform config = thirdpartyProps.getPlatforms().get(code);
        return config == null ? null : config.getSecret();
    }

    /** 非可信代理直接忽略 X-Forwarded-For；可信代理取最右侧有效 IP，即离后端最近的客户端地址。 */
    private String clientIp(HttpServletRequest request) {
        String remoteAddress = request.getRemoteAddr();
        if (!IpAddressMatcher.matchesAny(remoteAddress, thirdpartyProps.getTrustedProxies())) {
            return remoteAddress;
        }
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor == null || forwardedFor.isBlank()) {
            return remoteAddress;
        }
        String[] addresses = forwardedFor.split(",");
        for (int i = addresses.length - 1; i >= 0; i--) {
            String candidate = addresses[i].trim();
            if (IpAddressMatcher.parseAddress(candidate) != null) {
                return candidate;
            }
        }
        return "";
    }

    private static byte[] hmac(String secret, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("HMAC-SHA256 计算失败", e);
        }
    }

    private static boolean constantEquals(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    /** 过滤器已读过 body，这里让 controller 能重复读取同一份字节。 */
    private static class CachedBodyRequestWrapper extends HttpServletRequestWrapper {

        private final byte[] body;

        CachedBodyRequestWrapper(HttpServletRequest request, byte[] body) {
            super(request);
            this.body = body;
        }

        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream source = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override
                public boolean isFinished() { return source.available() == 0; }
                @Override
                public boolean isReady() { return true; }
                @Override
                public void setReadListener(ReadListener listener) { }
                @Override
                public int read() { return source.read(); }
            };
        }

        @Override
        public BufferedReader getReader() {
            return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        }
    }

    private static void reject(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"success\":false,\"code\":401,\"message\":\"" + message + "\"}");
    }
}
