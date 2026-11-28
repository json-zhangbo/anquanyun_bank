package com.bankand.service;

import com.bankand.config.EvoProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import javax.net.ssl.HttpsURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 大华 EVO / ICC 平台鉴权：获取公钥 → RSA 加密密码 → extend/token 取 access_token。
 * 凭据只保存在 Java 后端，前端不接触 clientSecret / username / password。
 */
@Service
public class EvoAuthService {

    private final EvoProperties props;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final SSLContext trustAllSslContext;

    private volatile String accessToken;
    private volatile String refreshToken;
    private volatile long expireAt;

    public EvoAuthService(EvoProperties props) throws Exception {
        this.props = props;
        /* 平台为自签证书且以 IP 访问：构造仅用于本服务连接的信任全部证书 Context（等同 Node 的 rejectUnauthorized:false） */
        SSLContext ctx = SSLContext.getInstance("TLS");
        ctx.init(null, new TrustManager[]{new X509TrustManager() {
            public void checkClientTrusted(X509Certificate[] chain, String authType) { }
            public void checkServerTrusted(X509Certificate[] chain, String authType) { }
            public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
        }}, new SecureRandom());
        this.trustAllSslContext = ctx;
    }

    /** 获取可用 token（提前 60 秒过期，避免临界失效） */
    public String getToken() {
        if (accessToken != null && System.currentTimeMillis() < expireAt) return accessToken;
        synchronized (this) {
            if (accessToken != null && System.currentTimeMillis() < expireAt) return accessToken;
            fetchToken();
            return accessToken;
        }
    }

    public String getRefreshToken() { return refreshToken; }
    public long getExpireAt() { return expireAt; }

    /** 业务接口鉴权头，与网关约定一致 */
    public Map<String, String> authHeaders() {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Authorization", "bearer " + getToken());
        headers.put("User-Id", getUserId());
        headers.put("User-Client", "6");
        headers.put("X-Forwarded-For", "47.92.80.247");
        headers.put("Content-Type", "application/json;charset=UTF-8");
        return headers;
    }

    /** token 形如 1140:uuid，冒号前即 userId */
    public String getUserId() {
        String t = accessToken;
        if (t == null) return "";
        int i = t.indexOf(':');
        return i > 0 ? t.substring(0, i) : "";
    }

    private void fetchToken() {
        try {
            String base = props.getBaseUrl().replaceAll("/+$", "");

            String pkText = request(base + props.getPublicKeyPath(), "GET", null, null);
            JsonNode pkJson = objectMapper.readTree(pkText);
            String publicKey = pkJson.path("data").path("publicKey").asText();
            if (publicKey.isEmpty()) throw new RuntimeException("获取公钥失败：" + pkText);

            String encrypted = rsaEncrypt(publicKey, props.getPassword());

            Map<String, String> body = new LinkedHashMap<>();
            body.put("grant_type", "password");
            body.put("username", props.getUsername());
            body.put("password", encrypted);
            body.put("client_id", props.getClientId());
            body.put("client_secret", props.getClientSecret());
            body.put("public_key", publicKey);

            Map<String, String> headers = new LinkedHashMap<>();
            headers.put("Content-Type", "application/json;charset=UTF-8");
            String tokenText = request(base + props.getTokenPath(), "POST", objectMapper.writeValueAsString(body), headers);
            JsonNode tokenJson = objectMapper.readTree(tokenText);
            String token = tokenJson.path("data").path("access_token").asText();
            if (!tokenJson.path("success").asBoolean(false) || token.isEmpty()) {
                throw new RuntimeException("获取 token 失败：" + tokenText);
            }

            long expiresIn = tokenJson.path("data").path("expires_in").asLong(7200);
            this.accessToken = token;
            this.refreshToken = tokenJson.path("data").path("refresh_token").asText("");
            this.expireAt = System.currentTimeMillis() + (expiresIn - 60) * 1000;
        } catch (Exception e) {
            throw new RuntimeException("EVO 鉴权失败：" + e.getMessage(), e);
        }
    }

    /** 单次 HTTPS 请求：只对当前连接关闭证书/主机名校验，不影响全局 */
    private String request(String urlStr, String method, String bodyText, Map<String, String> headers) throws Exception {
        HttpsURLConnection conn = (HttpsURLConnection) new URL(urlStr).openConnection();
        conn.setSSLSocketFactory(trustAllSslContext.getSocketFactory());
        conn.setHostnameVerifier((hostname, session) -> true);
        conn.setRequestMethod(method);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(15000);
        if (headers != null) headers.forEach(conn::setRequestProperty);
        if (bodyText != null) {
            conn.setDoOutput(true);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(bodyText.getBytes(StandardCharsets.UTF_8));
            }
        }
        int status = conn.getResponseCode();
        InputStream is = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
        String text = "";
        if (is != null) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) != -1) bos.write(buf, 0, n);
            text = bos.toString(StandardCharsets.UTF_8.name());
            is.close();
        }
        conn.disconnect();
        return text;
    }

    /** RSA PKCS#1 v1.5 加密，公钥为平台下发的裸 base64 DER（SubjectPublicKeyInfo） */
    private String rsaEncrypt(String publicKeyBase64, String plain) throws Exception {
        byte[] der = Base64.getDecoder().decode(publicKeyBase64.replaceAll("\\s", ""));
        PublicKey key = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
        Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
        cipher.init(Cipher.ENCRYPT_MODE, key);
        return Base64.getEncoder().encodeToString(cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8)));
    }
}
