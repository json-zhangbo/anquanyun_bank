package com.bankand.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** 全局 HMAC 鉴权配置（前缀 app.auth），用于 /api/** 下除第三方推送外的接口。 */
@Component
@ConfigurationProperties(prefix = "app.auth")
public class GlobalAuthProperties {

    private boolean enabled = true;
    private String secret = "";
    private String webSecret = "";
    private String webClientId = "vue";
    private int timestampToleranceSeconds = 300;
    private int nonceCacheSeconds = 300;

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getSecret() { return secret; }
    public void setSecret(String secret) { this.secret = secret; }
    public String getWebSecret() { return webSecret; }
    public void setWebSecret(String webSecret) { this.webSecret = webSecret; }
    public String getWebClientId() { return webClientId; }
    public void setWebClientId(String webClientId) { this.webClientId = webClientId; }
    public int getTimestampToleranceSeconds() { return timestampToleranceSeconds; }
    public void setTimestampToleranceSeconds(int timestampToleranceSeconds) { this.timestampToleranceSeconds = timestampToleranceSeconds; }
    public int getNonceCacheSeconds() { return nonceCacheSeconds; }
    public void setNonceCacheSeconds(int nonceCacheSeconds) { this.nonceCacheSeconds = nonceCacheSeconds; }
}
