package com.bankand.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** 物联网平台账号配置（前缀 platform.accounts），由 Java 内部接口读取。 */
@Component
@ConfigurationProperties(prefix = "platform")
public class PlatformAccountProperties {

    private Map<String, Account> accounts = new LinkedHashMap<>();

    public Map<String, Account> getAccounts() {
        return accounts;
    }

    public void setAccounts(Map<String, Account> accounts) {
        this.accounts = accounts == null ? new LinkedHashMap<>() : accounts;
    }

    public Account get(String id) {
        return id == null ? null : accounts.get(id.toLowerCase(Locale.ROOT));
    }

    public static class Account {
        private String name;
        private String username;
        private String password;
        private String baseUrl;
        private String passwordChangeUrl;
        private String note;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
        public String getBaseUrl() { return baseUrl; }
        public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
        public String getPasswordChangeUrl() { return passwordChangeUrl; }
        public void setPasswordChangeUrl(String passwordChangeUrl) { this.passwordChangeUrl = passwordChangeUrl; }
        public String getNote() { return note; }
        public void setNote(String note) { this.note = note; }
    }
}
