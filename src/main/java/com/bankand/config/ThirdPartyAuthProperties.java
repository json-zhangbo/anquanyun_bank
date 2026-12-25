package com.bankand.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 第三方平台签名鉴权配置（前缀 thirdparty.auth）。 */
@Component
@ConfigurationProperties(prefix = "thirdparty.auth")
public class ThirdPartyAuthProperties {

    private boolean enabled = true;
    private int timestampToleranceSeconds = 300;
    private int nonceCacheSeconds = 300;
    /** 只有直连地址命中可信代理时，才信任 X-Forwarded-For。 */
    private List<String> trustedProxies = new ArrayList<>();
    private Map<String, Platform> platforms = new LinkedHashMap<>();

    public static class Platform {
        private String secret;
        /** 命中以下来源 IP / CIDR 的平台推送请求跳过 HMAC 鉴权。 */
        private List<String> whitelistIps = new ArrayList<>();

        public String getSecret() { return secret; }
        public void setSecret(String secret) { this.secret = secret; }
        public List<String> getWhitelistIps() { return whitelistIps; }
        public void setWhitelistIps(List<String> whitelistIps) { this.whitelistIps = whitelistIps; }
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public int getTimestampToleranceSeconds() { return timestampToleranceSeconds; }
    public void setTimestampToleranceSeconds(int timestampToleranceSeconds) { this.timestampToleranceSeconds = timestampToleranceSeconds; }
    public int getNonceCacheSeconds() { return nonceCacheSeconds; }
    public void setNonceCacheSeconds(int nonceCacheSeconds) { this.nonceCacheSeconds = nonceCacheSeconds; }
    public List<String> getTrustedProxies() { return trustedProxies; }
    public void setTrustedProxies(List<String> trustedProxies) { this.trustedProxies = trustedProxies; }
    public Map<String, Platform> getPlatforms() { return platforms; }
    public void setPlatforms(Map<String, Platform> platforms) { this.platforms = platforms; }
}
