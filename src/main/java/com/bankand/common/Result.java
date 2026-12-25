package com.bankand.common;

import java.util.LinkedHashMap;
import java.util.Map;

/** 简单统一响应结构，供各控制器复用。 */
public final class Result {

    private Result() {
    }

    public static Map<String, Object> ok(String message) {
        return of(true, 0, message, null);
    }

    public static Map<String, Object> ok(String message, Map<String, Object> data) {
        return of(true, 0, message, data);
    }

    public static Map<String, Object> fail(String message) {
        return of(false, -1, message, null);
    }

    public static Map<String, Object> fail(String message, Map<String, Object> data) {
        return of(false, -1, message, data);
    }

    private static Map<String, Object> of(boolean success, int code, String message, Map<String, Object> data) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("success", success);
        map.put("code", code);
        map.put("message", message);
        if (data != null) {
            map.put("data", data);
        }
        return map;
    }
}
