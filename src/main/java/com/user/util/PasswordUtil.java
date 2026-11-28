package com.user.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** 与现有系统一致的密码算法：sha256(tenant:username:password) */
public class PasswordUtil {

    public static String hash(String tenant, String username, String password) {
        return sha256(tenant + ":" + username + ":" + password);
    }

    private static String sha256(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("SHA-256 不可用", e);
        }
    }
}
